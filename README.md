# TERESA Extranet (Prototyp, Etappe 1)

Gemeinsamer Projektbereich für Ayanta und Kunden (zuerst LUPS): verschachtelte Seiten, Editor im Confluence-Stil
mit Tabellen, Aufgabenlisten, Datum, Status, Erwähnungen und Hinweiskästen, Vorlagen, Kopieren (auch in ein anderes
Projekt), Versionen, Pendenzenübersicht und Benutzerverwaltung.

Keine Patientendaten in diesem System. Fälle und Resultate bleiben in TERESA.

## Aufbau

| Teil | Technik |
|---|---|
| Oberfläche | React 19, TypeScript, Vite, Tiptap 3 (MIT) |
| Server | Java 21, Spring Boot 4, Spring Security (OAuth2 Client für Entra ID) |
| Datenbank | PostgreSQL 16, Flyway-Migrationen |
| Betrieb | ein Docker-Container, Port 8080, Healthcheck `/actuator/health` |

## Anmeldung

Die E-Mail-Domain entscheidet den Weg (`POST /api/auth/start`):

* **Ayanta-Domain** (`EXTRANET_AYANTA_DOMAINS`) oder **Kunden-Domain mit hinterlegtem Entra-Tenant**:
  Weiterleitung zu Microsoft (Multi-Tenant-App). Der Tenant bestimmt den Kunden, das Konto entsteht bei der ersten
  Anmeldung. Die Rolle kommt aus den App-Rollen `Extranet.Editor` oder `Extranet.Leser`; ohne Rolle kein Zugang.
* **Alle anderen**: lokales Konto per Einladungslink, Passwort (mind. 12 Zeichen) und Authenticator-App (TOTP).
  5 Fehlversuche sperren 15 Minuten.

Rollen: Admin (nur Ayanta, alle Projekte), Bearbeiten, Lesen. Ayanta-Mitarbeitende ohne Admin-Rolle sehen nur
zugeteilte Projekte. Seiten mit «intern» (samt Unterseiten) sieht nur Ayanta.

## Lokal starten

Voraussetzungen: Java 21, Node 22, Gradle 9, PostgreSQL 16.

```sh
createuser extranet -P          # Passwort: extranet
createdb -O extranet extranet
./build-local.sh
EXTRANET_ADMIN_EMAIL=vorname.nachname@ayanta.ch EXTRANET_ADMIN_NAME="Vorname Nachname" \
EXTRANET_DEMO_DATEN=true EXTRANET_SECURE_COOKIE=false EXTRANET_BASIS_URL=http://localhost:8080 \
java -jar backend/build/libs/teresa-extranet-0.1.0.jar
```

Beim ersten Start schreibt der Server einen Einladungslink für das Admin-Konto ins Log (gilt 7 Tage).
Ist Entra konfiguriert und die Admin-Adresse eine Ayanta-Adresse, meldet sich der Admin direkt mit Microsoft an.

Entwicklung mit Hot Reload: Backend wie oben starten, dann `cd frontend && npm run dev` (Port 5173, leitet `/api` weiter).

## Einstellungen (Umgebungsvariablen)

| Variable | Bedeutung | Standard |
|---|---|---|
| `DATABASE_URL` | JDBC-URL | `jdbc:postgresql://localhost:5432/extranet` |
| `DATABASE_USER`, `DATABASE_PASSWORD` | DB-Zugang | `extranet` |
| `EXTRANET_BASIS_URL` | öffentliche Adresse, für Einladungslinks | leer |
| `EXTRANET_ADMIN_EMAIL`, `EXTRANET_ADMIN_NAME` | erstes Admin-Konto | leer |
| `EXTRANET_AYANTA_DOMAINS` | Ayanta-Domains, mit Komma | `ayanta.ch` |
| `EXTRANET_ENTRA_CLIENT_ID`, `EXTRANET_ENTRA_CLIENT_SECRET` | Entra-App (leer = Entra aus) | leer |
| `EXTRANET_AYANTA_TENANT_ID` | Tenant-ID von Ayanta | leer |
| `EXTRANET_SECURE_COOKIE` | Cookie nur über HTTPS | `true` |
| `EXTRANET_MAIL_ABSENDER` | Postfach für den Versand über Microsoft Graph, z.B. `extranet@ayanta.ch` (leer = kein Versand) | leer |
| `EXTRANET_MAIL_VERZOEGERUNG` | Minuten Ruhe nach der letzten Änderung, bevor gemeldet wird | `10` |
| `EXTRANET_DEMO_DATEN` | Beispielseiten LUPS/CERENEO beim ersten Start | `false` |

## Grenzen des Prototyps

* Gleichzeitiges Bearbeiten derselben Seite: der letzte Speicherstand gewinnt (Echtzeit mit Yjs/Hocuspocus ist Etappe 2).
* E-Mails (Einladungen, Benachrichtigungen) brauchen ein Absender-Postfach, siehe `docs/deploy-azure.md`. Ohne Absender zeigt die Verwaltung den Einladungslink zum Weitergeben. Für die Entwicklung legt `EXTRANET_MAIL_ORDNER=/tmp/mails` die Mails als HTML-Dateien ab.

Deployment auf Azure: [docs/deploy-azure.md](docs/deploy-azure.md).

Spezifikation: [openspec/specs/](openspec/specs/) (OpenSpec, 9 Fähigkeiten). Änderungen laufen als Vorschlag unter `openspec/changes/` (z.B. mit `/openspec-propose` in Claude Code) und werden nach Umsetzung archiviert.
