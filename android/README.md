# ESP32 Spielstand (Android)

Eigenständige Android-App zur Steuerung der beiden Spielstand-Anzeigen aus der ESP32-Firmware.

## Bauen und installieren

Das Verzeichnis `android` als Projekt in Android Studio öffnen. Benötigt werden Gradle 8.9 oder neuer, JDK 17 und ein Android SDK für API 35. Danach das App-Modul `app` auf einem Android-Gerät mit BLE ausführen oder ein APK über **Build > Build Bundle(s) / APK(s) > Build APK(s)** erstellen.

Die App braucht Android 6.0 oder neuer. Auf Android 12 und neuer fragt sie nach Berechtigungen für BLE-Scan und Verbindung; ältere Android-Versionen benötigen Standortberechtigung zum BLE-Scan.

## Verwendung

ESP32 einschalten, in der App **ESP32 suchen und verbinden** wählen und **TTC MJK Herten** antippen. Die App sucht nach BLE-Service `5C0A` und verwendet die Characteristic `1111`. Die Punkt- und Farbtasten senden dieselben ASCII-Zahlen wie die Firmware:

| Aktion | Befehl |
| --- | ---: |
| Heim zurücksetzen / erhöhen / verringern / Farbe wechseln | `10` / `11` / `12` / `13` |
| Gast zurücksetzen / erhöhen / verringern / Farbe wechseln | `20` / `21` / `22` / `23` |

Beim Verbinden liest die App den aktuellen Zustand aus der Characteristic; anschließend aktualisieren BLE-Benachrichtigungen Punktestand und Farben live, auch wenn ein anderer Client die Steuerung ändert. Das Zustandsformat ist `Heim-Punkte,Heim-Farbindex,Gast-Punkte,Gast-Farbindex`; Farb-Indizes entsprechen der Reihenfolge des `color`-Arrays in der Firmware. Die Characteristic unterstützt dafür Lesen, Schreiben und Benachrichtigungen.
