# Häufige Aufgaben fürs Entwickeln. `make` ohne Ziel zeigt die Übersicht.
# Variablen überschreibbar, z. B. `make tv AVD=AndroidTV_1080p_API28`, `make demo PORT=8100` oder `make tv RELEASE=2.5.2`.

AVD  ?= AndroidTV_1080p_API34
PORT ?= 8099
PKG  := de.vincentsberger.iptvplayer
SDK  ?= $(HOME)/Android/Sdk
EMU  := $(SDK)/emulator/emulator
LOGS := build/make-logs
RELEASE ?=
RELEASES := build/releases

.DEFAULT_GOAL := help
.PHONY: help test compile lint check desktop emulator tv tv-releases tv-start tv-uninstall tv-test logcat demo icons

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

emulator: ## TV-Emulator starten (falls nicht schon an) und warten, bis er bereit ist
	@if ! adb get-state >/dev/null 2>&1; then \
	mkdir -p $(LOGS); echo "Starte Emulator $(AVD) …"; \
	nohup $(EMU) -avd $(AVD) -no-audio -no-snapshot-save > $(LOGS)/emulator.log 2>&1 & \
	fi
	@adb wait-for-device
	@until [ "$$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
	@echo "Emulator bereit."

tv: emulator ## TV-App einspielen und starten: Arbeitsstand, mit RELEASE=2.5.2 bzw. RELEASE=latest eine Release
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

tv-start: ## TV-App auf dem laufenden Emulator (neu) starten
	@adb shell am force-stop $(PKG)
	@adb shell monkey -p $(PKG) -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1

tv-uninstall: ## TV-App vom Emulator entfernen
	adb uninstall $(PKG)

tv-test: emulator ## TV-UI-Tests auf dem Emulator (~3 Min, entfernt danach die App)
	./gradlew :androidApp:connectedDebugAndroidTest

logcat: ## Log der TV-App (nur ihr Prozess)
	adb logcat --pid=$$(adb shell pidof -s $(PKG) | tr -d '\r')

# ---------- Sonstiges ----------

demo: ## Demo-Server, Login demo/demo (im Emulator 10.0.2.2:8099, Port mit PORT=…)
	cd tools/demo-server && python3 demo_server.py $(PORT)

icons: ## App-Icons aus der Palette neu erzeugen
	python3 tools/brand/make_icons.py
