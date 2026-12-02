# Häufige Aufgaben fürs Entwickeln. `make` ohne Ziel zeigt die Übersicht.
# Variablen überschreibbar, z. B. `make tv DEVICE=fireos5`, `make demo PORT=8100` oder `make tv RELEASE=2.5.2 DEVICE=fireos5`.

# Gerät für Emulator und TV-Ziele: `default` = aktuelles Android TV (API 34), `fireos7` = Android 9 wie Fire OS 7 (API 28),
# `fireos5` = Android 5.1 wie Fire OS 5 auf alten Fire TV Sticks (API 22, 1 GB RAM). Ein eigenes Abbild geht mit AVD=…
DEVICE ?= default
AVD_default := AndroidTV_1080p_API34
AVD_fireos7 := AndroidTV_1080p_API28
AVD_fireos5 := AndroidTV_1080p_API22
AVD ?= $(AVD_$(DEVICE))
PORT ?= 8099
PKG  := de.vincentsberger.iptvplayer
SDK  ?= $(HOME)/Android/Sdk
EMU  := $(SDK)/emulator/emulator
LOGS := build/make-logs
RELEASE ?=
RELEASES := build/releases
# Zugang für `make tv-login` – Standard ist der Demo-Server (`make demo`). Nicht USER/PASS: USER ist die Shell-Variable.
LOGIN_SERVER ?= 10.0.2.2:$(PORT)
LOGIN_USER   ?= demo
LOGIN_PASS   ?= demo

.DEFAULT_GOAL := help
.PHONY: help test compile lint check desktop emulator tv tv-releases tv-login tv-start tv-uninstall tv-test logcat demo icons

help: ## Diese Übersicht
	@awk 'BEGIN {FS = ":.*## "} /^[a-z-]+:.*## / {printf "  \033[1m%-13s\033[0m %s\n", $$1, $$2}' $(MAKEFILE_LIST)

# ---------- Prüfen ----------

test: ## Logik- und PC-Tests (schnell, ohne Gerät)
	./gradlew :shared:desktopTest :desktopApp:test

compile: ## Alle Oberflächen kompilieren (TV inkl. UI-Tests, PC, iPhone)
	./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin :iosUi:compileKotlinIosSimulatorArm64

lint: ## Statische Analyse (detekt)
	./gradlew detekt

check: test compile lint ## Alles vor einem PR: test + compile + lint

# ---------- PC ----------

desktop: ## PC-App starten
	./gradlew :desktopApp:run

# ---------- TV (Emulator) ----------

emulator: ## TV-Emulator starten (DEVICE=default|fireos7|fireos5) und warten, bis er bereit ist; läuft ein anderer, wird gewechselt
	@[ -n "$(AVD)" ] || { echo "Unbekanntes DEVICE=$(DEVICE) – erlaubt: default, fireos7, fireos5 (oder AVD=… angeben)."; exit 1; }
	@# Läuft schon ein Emulator mit einem anderen Abbild, wird er beendet – sonst landete die App auf dem falschen Gerät.
	@running=$$(adb emu avd name 2>/dev/null | head -1 | tr -d '\r'); \
	if [ -n "$$running" ] && [ "$$running" != "$(AVD)" ]; then \
	echo "Wechsle Emulator $$running → $(AVD) …"; adb emu kill >/dev/null 2>&1; \
	while adb get-state >/dev/null 2>&1; do sleep 1; done; \
	fi
	@# Kaltstart statt Snapshot: nur so übernimmt die Emulator-Uhr die Host-Zeit (EPG). Installierte Apps bleiben erhalten.
	@if ! adb get-state >/dev/null 2>&1; then \
	mkdir -p $(LOGS); echo "Starte Emulator $(AVD) …"; \
	nohup $(EMU) -avd $(AVD) -no-audio -no-snapshot-load -no-snapshot-save > $(LOGS)/emulator.log 2>&1 & \
	fi
	@adb wait-for-device
	@until [ "$$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
	@echo "Emulator bereit."

tv: emulator ## TV-App einspielen und starten: Arbeitsstand, mit RELEASE=2.5.2 bzw. RELEASE=latest eine Release, DEVICE=fireos5 auf altem Gerät
	@# Debug-Fassung und Releases haben verschiedene Signaturen, Android lehnt auch ältere Versionen ab: Dann wird die
	@# vorhandene Fassung einmal deinstalliert – Login und Einstellungen gehen dabei verloren.
ifeq ($(RELEASE),)
	./gradlew :androidApp:installDebug || { echo "Installation abgelehnt – deinstalliere die vorhandene Fassung."; \
	adb uninstall $(PKG); ./gradlew :androidApp:installDebug; }
else
	@# Release-APKs heißen <Name>-<Version>.apk und werden unter $(RELEASES)/<Version> zwischengespeichert.
	@tag=$$(if [ "$(RELEASE)" = latest ]; then gh release view --json tagName --jq .tagName; else echo "v$(RELEASE:v%=%)"; fi) && \
	version=$${tag#v} && mkdir -p $(RELEASES)/$$version && \
	gh release download "$$tag" --pattern "*-$$version.apk" --dir $(RELEASES)/$$version --skip-existing && \
	apk=$$(ls $(RELEASES)/$$version/*-$$version.apk | head -1) && echo "Installiere $$apk …" && \
	{ adb install -r "$$apk" >/dev/null 2>&1 || { echo "Installation abgelehnt – deinstalliere die vorhandene Fassung."; \
	adb uninstall $(PKG) >/dev/null; adb install "$$apk"; }; }
endif
	@$(MAKE) --no-print-directory tv-start

tv-releases: ## Veröffentlichte Versionen auflisten (für make tv RELEASE=…)
	@gh release list --limit 30 --json tagName,publishedAt --jq '.[] | "\(.tagName | ltrimstr("v"))\t\(.publishedAt[:10])"'

tv-login: ## Im Emulator anmelden ohne Handy (Demo-Server; sonst LOGIN_SERVER=… LOGIN_USER=… LOGIN_PASS=…)
	@# Der QR-Code zeigt 10.0.2.15 – das NAT-Netz des Emulators, vom Handy aus nicht erreichbar. Deshalb schickt dieses
	@# Ziel das Formular im Emulator selbst an den Handy-Login der App; die Adresse samt Token steht als Text im Bild.
	@adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; \
	addr=$$(adb shell cat /sdcard/ui.xml | grep -oE '10\.0\.2\.15:879[0-9]/[a-z0-9]+' | head -1); \
	[ -n "$$addr" ] || { echo "Keine Anmeldeadresse im Bild – App auf dem Anmeldebildschirm öffnen (make tv-start)."; exit 1; }; \
	body=$$(python3 -c 'import sys, urllib.parse as u; print(u.urlencode({"server": sys.argv[1], "user": sys.argv[2], "pass": sys.argv[3]}))' \
	"$(LOGIN_SERVER)" "$(LOGIN_USER)" "$(LOGIN_PASS)"); \
	host=$${addr%%/*}; \
	adb shell "printf 'POST /$${addr#*/} HTTP/1.0\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: $${#body}\r\n\r\n%s' '$$body' \
	| nc $${host%:*} $${host#*:}" | grep -q 200 && echo "Zugang übergeben ($(LOGIN_USER) @ $(LOGIN_SERVER)) – ob er stimmt, zeigt die App." || { echo "Die App hat den Zugang nicht angenommen."; exit 1; }

tv-start: ## TV-App auf dem laufenden Emulator (neu) starten
	@adb shell am force-stop $(PKG)
	@adb shell monkey -p $(PKG) -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1

tv-uninstall: ## TV-App vom Emulator entfernen
	adb uninstall $(PKG)

tv-test: emulator ## TV-UI-Tests auf dem Emulator (DEVICE=… wie bei tv) (~3 Min, entfernt danach die App)
	./gradlew :androidApp:connectedDebugAndroidTest

logcat: ## Log der TV-App (nur ihr Prozess)
	adb logcat --pid=$$(adb shell pidof -s $(PKG) | tr -d '\r')

# ---------- Sonstiges ----------

demo: ## Demo-Server, Login demo/demo (im Emulator 10.0.2.2:8099, Port mit PORT=…)
	cd tools/demo-server && python3 demo_server.py $(PORT)

icons: ## App-Icons aus der Palette neu erzeugen
	python3 tools/brand/make_icons.py
