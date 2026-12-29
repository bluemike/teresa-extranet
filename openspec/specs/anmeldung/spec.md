# anmeldung

## Purpose
Personen von Ayanta, von Kunden und von externen Dritten melden sich sicher am Extranet an. Kunden mit Microsoft Entra ID brauchen dafuer keine eigene Benutzerverwaltung im Extranet.

## Requirements

### Requirement: Anmeldeweg nach E-Mail-Domain
Das System SHALL nach Eingabe der E-Mail-Adresse den Anmeldeweg bestimmen: Entra ID fuer Ayanta-Domains und fuer Kunden-Domains mit hinterlegtem Entra-Tenant, sonst lokales Konto.

#### Scenario: Ayanta-Adresse bei aktivem Entra
- **WHEN** eine Person eine Adresse mit einer Ayanta-Domain eingibt und Entra konfiguriert ist
- **THEN** zeigt das System «Mit Microsoft anmelden» und leitet mit login_hint zu Microsoft weiter

#### Scenario: Frueheres lokales Ayanta-Konto
- **WHEN** eine Ayanta-Person mit lokalem Konto sich nach Aktivierung von Entra zum ersten Mal mit Microsoft anmeldet
- **THEN** stellt das System das Konto auf Entra um, entfernt Passwort und Authenticator-Geheimnis und behaelt Rolle und Zuteilungen

#### Scenario: Gesperrtes Ayanta-Konto
- **WHEN** sich eine gesperrte Ayanta-Person mit Microsoft anmeldet
- **THEN** verweigert das System den Zugang

#### Scenario: Kunde mit Entra-Tenant
- **WHEN** die Domain der Adresse bei einem Kunden mit Entra-Tenant-ID hinterlegt ist
- **THEN** zeigt das System den Namen der Organisation und leitet zu Microsoft weiter

#### Scenario: Adresse ohne Entra
- **WHEN** keine Ayanta- oder Kunden-Domain mit Entra passt oder Entra nicht konfiguriert ist
- **THEN** fragt das System nach dem Passwort des lokalen Kontos

### Requirement: Entra-Anmeldung mit Mandantenpruefung
Das System SHALL Entra-Anmeldungen ueber eine mehrinstanzenfaehige App annehmen, den Aussteller gegen `https://login.microsoftonline.com/{tid}/v2.0` pruefen und den Tenant genau einem Kunden oder Ayanta zuordnen.

#### Scenario: Erste Anmeldung einer Kundenperson
- **WHEN** sich eine Person aus einem bekannten Kunden-Tenant zum ersten Mal anmeldet und die App-Rolle `Extranet.Editor` oder `Extranet.Leser` hat
- **THEN** legt das System das Konto automatisch beim zugehoerigen Kunden an, mit der Rolle aus dem Token

#### Scenario: Keine App-Rolle
- **WHEN** das Token keine der beiden App-Rollen enthaelt
- **THEN** verweigert das System den Zugang mit einer verstaendlichen Meldung

#### Scenario: Unbekannter Tenant
- **WHEN** der Tenant weder Ayanta noch einem Kunden zugeordnet ist
- **THEN** verweigert das System den Zugang

#### Scenario: Rollenaenderung beim Kunden
- **WHEN** die Kunden-IT die App-Rolle einer Person aendert oder entfernt
- **THEN** uebernimmt das System die neue Rolle bei der naechsten Anmeldung oder sperrt das Konto ohne Rolle

### Requirement: Lokales Konto mit zweitem Faktor
Lokale Konten MUST ein Passwort mit mindestens 12 Zeichen und einen TOTP-Code (RFC 6238, 6 Stellen, 30 Sekunden) aus einer Authenticator-App verwenden. Passwoerter MUST mit BCrypt gespeichert werden.

#### Scenario: Anmeldung mit Passwort und Code
- **WHEN** Passwort und Code korrekt sind
- **THEN** ist die Person angemeldet und die Sitzung wird neu erzeugt

#### Scenario: Authenticator noch nicht eingerichtet
- **WHEN** das Passwort stimmt, aber noch kein TOTP aktiv ist
- **THEN** zeigt das System einen QR-Code und den Schluessel und aktiviert TOTP erst nach einem gueltigen Code

### Requirement: Einladung fuer lokale Konten
Das System SHALL lokale Konten nur ueber einen Einladungslink aktivieren, der 7 Tage gilt und nach Gebrauch verfaellt.

#### Scenario: Einladung annehmen
- **WHEN** eine Person den gueltigen Link oeffnet, ein Passwort setzt und die Authenticator-App bestaetigt
- **THEN** ist das Konto aktiv und die Person angemeldet

#### Scenario: Abgelaufener Link
- **WHEN** der Link aelter als 7 Tage ist oder schon benutzt wurde
- **THEN** zeigt das System eine Fehlermeldung und aktiviert nichts

### Requirement: Schutz vor Rateversuchen
Das System SHALL ein Konto nach 5 Fehlversuchen fuer 15 Minuten sperren.

#### Scenario: Zu viele Fehlversuche
- **WHEN** fuenf Anmeldeversuche innert 15 Minuten scheitern
- **THEN** lehnt das System weitere Versuche fuer 15 Minuten ab, auch mit korrektem Passwort

### Requirement: Sitzung und Abmeldung
Das System SHALL Sitzungen per HttpOnly-Cookie fuehren, nach 12 Stunden beenden und bei Abmeldung sofort ungueltig machen. Veraendernde API-Aufrufe MUST den Header `X-Extranet: 1` tragen.

#### Scenario: Aufruf ohne Pflicht-Header
- **WHEN** ein POST, PUT oder DELETE auf `/api` ohne den Header eintrifft
- **THEN** antwortet das System mit 403

#### Scenario: Abgelaufene Sitzung
- **WHEN** die Sitzung abgelaufen ist
- **THEN** antwortet die API mit 401 und die Oberflaeche fuehrt zur Anmeldung
