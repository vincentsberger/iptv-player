# Datenschutzerklärung – VistoPlayer (Vorlage)

> Vorlage: Name, Anschrift und Kontakt ergänzen und unter einer öffentlich erreichbaren URL veröffentlichen
> (z. B. GitHub Pages). Beide Stores verlangen diesen Link.

**Verantwortlich:** [Dein Name, Anschrift, E-Mail]

**Welche Daten verarbeitet die App?**
Die App speichert die von dir eingegebenen Zugangsdaten (Server-Adresse, Benutzername, Passwort oder M3U-Link)
sowie deine Favoriten, deinen Verlauf, deine gesehenen Folgen und deine letzten Suchen ausschließlich lokal auf deinem Gerät – getrennt je
Anbieter und, falls du Profile angelegt hast, je Profil. Profilnamen bleiben ebenfalls nur auf dem Gerät.
Auf dem iPhone liegen die Zugangsdaten im Schlüsselbund (nur auf diesem Gerät, nicht im iCloud-Backup); auf Fire TV
und Android TV ab Android 6 (Fire OS 6) sind sie samt Favoriten und Verlauf mit einem Schlüssel aus dem Android
Keystore verschlüsselt, der das Gerät nie verlässt.
Diese Daten werden nur an den von dir eingetragenen Server deines Anbieters gesendet, um Senderlisten und
Streams abzurufen. Bei jedem Start fragt die App dort zusätzlich die Abo-Daten ab (Ablaufdatum, Zahl der
Verbindungen), um sie auf der Startseite anzuzeigen.

**Startbildschirm des Fernsehers (Google TV/Android TV ab Android 8):** Angefangene Filme und Folgen erscheinen dort
in der Zeile „Weiterschauen“ (Titel, Bild, Fortschritt). Diese Einträge liegen im System des Fernsehers und sind für
alle sichtbar, die ihn benutzen; Stream-Adressen und Zugangsdaten gehen nicht dorthin. Abschaltbar unter
Einstellungen → Wiedergabe → „Weiterschauen auf dem Startbildschirm“; Erwachseneninhalte erscheinen dort nie.

**Zwischengespeicherte Listen:** Damit die App schneller startet, speichert sie die Sender-, Film- und Serienlisten
deines Anbieters bis zu 24 Stunden auf deinem Gerät (je Anbieter getrennt; am Windows-PC verschlüsselt, auf dem iPhone mit
der Datei-Verschlüsselung des Geräts, sonst nur für dich bzw. die App lesbar). Diese Listen können – wie die Playlist selbst – deine Zugangsdaten in den
Stream-Adressen enthalten. Sie werden beim Entfernen des Anbieters gelöscht.

**Anmeldung vom Handy (TV-App):** Solange der Anmeldebildschirm offen ist, öffnet die App einen kleinen
Webserver in deinem Heimnetz. Über den angezeigten QR-Code (mit einem zufälligen Schlüssel in der Adresse)
kannst du die Zugangsdaten am Handy eingeben; sie gehen direkt an deinen Fernseher und sonst nirgendwohin.
Die Übertragung im WLAN ist unverschlüsselt (HTTP). Beim Verlassen des Anmeldebildschirms wird der Server beendet.

**Downloads (TV- und PC-App):** Heruntergeladene Filme und Folgen liegen im Speicher der App auf deinem Gerät und
werden beim Löschen des Downloads entfernt, am Fernseher auch beim Deinstallieren. Am PC bleiben sie dann im Datenordner
(Linux `~/.freeiptvplayer/downloads`, Windows `%LOCALAPPDATA%\FreeIPTVPlayer\downloads`), bis du sie löschst.

**Suche nach Updates:** Bei selbst installierten Versionen fragt die App höchstens einmal am Tag bei GitHub
(github.com, GitHub Inc.) nach, ob es eine neuere Version gibt. Dabei werden nur die technisch nötigen Daten
übertragen (u. a. deine IP-Adresse); es werden keine Zugangsdaten, Favoriten oder Nutzungsdaten gesendet.
Die automatische Suche lässt sich in den Einstellungen abschalten. Aus einem App-Store installierte Versionen
(z. B. aus dem Microsoft Store) suchen nicht selbst – dort aktualisiert der Store.

**Keine Weitergabe, kein Tracking:** Die App enthält keine Werbung, keine Analyse- oder Tracking-Dienste
und übermittelt keine Daten an den Entwickler oder an Dritte.

**Löschen:** Über „Entfernen“ (Einstellungen → Anbieter) werden die Daten dieses Anbieters samt
zwischengespeicherter Listen gelöscht, über „Löschen“ bei einem Profil (Einstellungen → Profile) dessen Favoriten,
Verlauf, gesehene Folgen und Suchen bei allen Anbietern,
durch Deinstallieren der App alle gespeicherten Daten samt Downloads (am PC zusätzlich den Datenordner löschen, siehe oben).

**Inhalte:** Die App ist ein reiner Medienplayer und stellt selbst keine Inhalte bereit. Für die Inhalte und deren
Rechtmäßigkeit ist der jeweilige Anbieter verantwortlich.

Stand: [Datum]
