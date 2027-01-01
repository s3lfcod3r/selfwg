# AGENTS.md — selfwg

Kurze Orientierung fuer KI-Assistenten. **Diese Datei zuerst lesen, nicht die grosse README.**
Zum Finden: `rg -n "BEGRIFF"`. Grosse Dateien nur zeilenweise (`sed -n`).

## WICHTIG: Quellcode ist `app/` — NICHT `_android-src/`

- **`app/` = der einzige echte, gebaute Quellcode. Liegt NUR LOKAL** (gitignored, samt Gradle-Dateien im Hauptordner).
  Auf GitHub kommen nur Doku und fertige APKs (Releases). Quellcode **nie** pushen, auch nicht mit `git add -f`.
  Hier wird gebaut, hier liegen die echten Kotlin-Quellen, Manifest und Resources.
- **`_android-src/` = VERALTETER, gitignorerter Duplikat-Ordner** (eigener alter Stand: versionCode 6 / v1.2.3,
  mit eigenem `.git` und Build-Muell). Er ist **nie** der Build-Ort und wird **nie** gebaut.
  -> **NIE aus `_android-src/` bauen oder Aenderungen dort vornehmen.**
  -> Sicherungskopie: `/projects/_offen/selfwg_android-src_v1.2.5_backup_2026-12-20.tar.gz`

**Versionsskala (nicht vermischen!):**
| Ort | versionCode | versionName |
|---|---|---|
| `app/` (nur lokal, gebaut) | 14 | 1.2.11 |
| `_android-src/` (veraltet) | 6 | 1.2.3 |

## Typ & Stack

- Android-App (Kotlin + Jetpack Compose), WireGuard-Tunnel-Bibliothek.

## Wächter bei wechselnder Internetadresse

- Die öffentliche Internetadresse kann sich etwa alle 24 Stunden ändern. Der Wächter prüft die Server-IP alle 60 s und baut bei einer Änderung kontrolliert neu auf, auch wenn gerade keine Daten fließen.
- Ein natives UP ohne Handshake bleibt eingeschaltet; passive Wächter-Ticks lesen nur und trennen den Tunnel nicht.
- Im virtuellen Android mit `vpn:umzug` die Server-Adresse wechseln, zwei Minuten warten: Der Tunnel muss ohne Bedienung an sein und Daten durchlassen.

## Alltag ohne private Daten

- SelfWG ist für einen dauerhaft eingeschalteten VPN-Tunnel im Alltag gedacht, auch wenn lange keine Daten fließen.
- Der Tunnel soll nur durch Sven selbst ausgeschaltet werden, nicht weil gerade keine Antwort oder kein frischer Handshake vorliegt.
- Bei fehlender Serverantwort soll die App ehrlich „Warte auf Server“ anzeigen und automatisch weiter versuchen, ohne den Tunnel auszuschalten.
- Eine wechselnde öffentliche Internetadresse wird jede Minute geprüft und bei Änderung kontrolliert neu verbunden, auch im Leerlauf.
- Bei jedem Umbau muss geprüft werden, ob dieser Always-on-Alltag und der automatische Wiederaufbau weiterhin funktionieren.

## Bauen / Testen / Starten

```bash
bash /mnt/user/appdata/android-build/apk-release.sh selfwg build   # APK bauen
bash /mnt/user/appdata/android-build/apk-release.sh selfwg         # komplettes Release
```

## Struktur (oberste Ebenen)

- `.github/` — CI/Workflows (SelfStore-Sync)
- `app/` — **App-Code (der echte, gebaute Stand, nur lokal)**
- `assets/`
- `_android-src/` — veralteter Duplikat-Ordner (gitignored, nicht bauen)

---
*Automatisch erzeugt als Navigationshilfe. Bei Bedarf von Hand praeziser machen.*