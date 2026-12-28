# betrieb

## Purpose
Das Extranet laeuft als ein Container in der Schweiz auf Ayanta-Infrastruktur, ohne Abo-Kosten fuer Software und mit einfachem Update und Rollback.

## Requirements

### Requirement: Ein Container
Das System SHALL als ein Docker-Image ausgeliefert werden, das Oberflaeche und API enthaelt, auf Port 8080 laeuft und unter `/actuator/health` seinen Zustand meldet.

#### Scenario: Healthcheck
- **WHEN** die Anwendung gestartet und mit der Datenbank verbunden ist
- **THEN** liefert `/actuator/health` den Status UP

### Requirement: Konfiguration ueber Umgebungsvariablen
Datenbankzugang, oeffentliche Adresse, Ayanta-Domains, Entra-App und erstes Admin-Konto SHALL ueber Umgebungsvariablen gesetzt werden. Geheimnisse MUST als Secrets der Plattform gefuehrt und nie im Code oder Log stehen.

#### Scenario: Entra nicht konfiguriert
- **WHEN** keine Entra-Client-ID gesetzt ist
- **THEN** laeuft das System nur mit lokalen Konten

### Requirement: Datenbankmigrationen
Das System SHALL das Schema beim Start mit Flyway migrieren. Migrationen MUST additiv sein, damit ein Rollback auf das vorherige Image moeglich bleibt.

#### Scenario: Update
- **WHEN** ein neues Image mit einer neuen Migration startet
- **THEN** wird die Migration einmal ausgefuehrt und die Daten bleiben erhalten

### Requirement: Erststart
Beim ersten Start mit leerer Datenbank SHALL das System das Admin-Konto aus der Konfiguration anlegen und, falls dieses lokal ist, einen Einladungslink ins Log schreiben. Beispieldaten SHALL nur mit `EXTRANET_DEMO_DATEN=true` entstehen.

#### Scenario: Erststart ohne Entra
- **WHEN** die Datenbank leer ist und Entra nicht konfiguriert ist
- **THEN** steht im Log ein 7 Tage gueltiger Einladungslink fuer das Admin-Konto

### Requirement: Hosting in der Schweiz
Das System SHALL in Azure Container Apps in Switzerland North (Umgebung `cae-ayanta`) mit PostgreSQL Flexible Server in derselben Region laufen, erreichbar unter `extranet.ayanta.ch` mit verwaltetem Zertifikat. Das System MUST NOT Patientendaten speichern.

#### Scenario: Eigene Domain
- **WHEN** CNAME `extranet` und TXT `asuid.extranet` bei Metanet gesetzt sind
- **THEN** bindet die Container App die Domain mit einem automatisch erneuerten Zertifikat

### Requirement: Eine Instanz in Etappe 1
Das System SHALL in Etappe 1 mit genau einer Instanz laufen, weil Sitzungen im Speicher liegen. Fuer mehrere Instanzen MUST vorher ein gemeinsamer Sitzungsspeicher eingefuehrt werden.

#### Scenario: Neustart
- **WHEN** die Instanz neu startet
- **THEN** muessen sich angemeldete Personen neu anmelden, Daten gehen keine verloren
