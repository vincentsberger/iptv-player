# Häufige Aufgaben fürs Entwickeln. `make` ohne Ziel zeigt die Übersicht.
# Variablen überschreibbar, z. B. `make tv AVD=AndroidTV_1080p_API28` oder `make demo PORT=8100`.

AVD  ?= AndroidTV_1080p_API34
PORT ?= 8099
PKG  := de.vincentsberger.iptvplayer
SDK  ?= $(HOME)/Android/Sdk
EMU  := $(SDK)/emulator/emulator
LOGS := build/make-logs

.DEFAULT_GOAL := help
.PHONY: help test compile lint check desktop emulator tv tv-start tv-uninstall tv-test logcat demo icons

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

tv: emulator ## Emulator + TV-App bauen, installieren und starten
	@# Im Snapshot liegt eine Release mit anderer Signatur: dann einmal deinstallieren (Login geht verloren).
	./gradlew :androidApp:installDebug || { echo "Installation fehlgeschlagen – deinstalliere alte Fassung und versuche erneut."; \
	adb uninstall $(PKG); ./gradlew :androidApp:installDebug; }
	@$(MAKE) --no-print-directory tv-start

tv-start: ## TV-App auf dem laufenden Emulator (neu) starten
	@adb shell am force-stop $(PKG)
	@adb shell monkey -p $(PKG) -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null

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
