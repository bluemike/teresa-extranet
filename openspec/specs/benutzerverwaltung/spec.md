# benutzerverwaltung

## Purpose
Ayanta-Admins verwalten Kunden, Personen, Zuteilungen und Anmeldeeinstellungen an einer Stelle und sehen im Protokoll, wer was geaendert hat.

## Requirements

### Requirement: Kunden verwalten
Admins SHALL Kunden mit Name, Kuerzel, optionaler Entra-Tenant-ID, E-Mail-Domains und der Einstellung «lokale Konten erlauben» anlegen und aendern koennen.

#### Scenario: Kunde mit Entra verbinden
- **WHEN** ein Admin bei einem Kunden Tenant-ID und Domain eintraegt
- **THEN** melden sich Personen dieser Domain danach ueber Entra an, ohne Einladung

### Requirement: Personen einladen
Admins SHALL Ayanta-Personen, Kundenpersonen und externe Dritte einladen koennen. Externe Dritte MUST ein Ablaufdatum des Zugangs haben.

#### Scenario: Einladung erstellen
- **WHEN** ein Admin Name, E-Mail, Art und Rolle erfasst
- **THEN** erstellt das System ein Konto im Status «Eingeladen» und zeigt den Einladungslink zum Weitergeben

#### Scenario: Adresse einer Entra-Domain
- **WHEN** die Adresse zu einem Kunden mit aktivem Entra gehoert
- **THEN** lehnt das System die Einladung ab und erklaert, dass der Zugang ueber die App-Rollen des Kunden laeuft

#### Scenario: Doppelte Adresse
- **WHEN** die E-Mail schon erfasst ist
- **THEN** lehnt das System mit einer verstaendlichen Meldung ab

#### Scenario: Zugang abgelaufen
- **WHEN** das Ablaufdatum einer externen Person erreicht ist
- **THEN** kann sie sich nicht mehr anmelden und erscheint als «Abgelaufen»

### Requirement: Personen aendern und sperren
Admins SHALL Rollen lokaler Konten aendern und Konten sperren oder entsperren koennen. Ein Admin MUST sich nicht selbst sperren koennen. Rollen von Entra-Konten SHALL nur der Kunde ueber App-Rollen steuern.

#### Scenario: Konto sperren
- **WHEN** ein Admin eine Person sperrt
- **THEN** kann sich diese nicht mehr anmelden und ihr Status ist «Gesperrt»

### Requirement: Ayanta-Zuteilungen
Admins SHALL Ayanta-Personen pro Projekt die Rolle Bearbeiten, Lesen oder keinen Zugang geben koennen.

#### Scenario: Zuteilung in der Matrix
- **WHEN** ein Admin in der Ayanta-Uebersicht bei einem Projekt eine Rolle waehlt
- **THEN** wird die Zuteilung sofort gespeichert und protokolliert

### Requirement: Protokoll
Das System SHALL Anmeldungen, Einladungen, Rollenaenderungen, Sperren, Zuteilungen sowie das Loeschen und Kopieren von Seiten pro Kunde mit Zeit, Person und Detail protokollieren.

#### Scenario: Protokoll ansehen
- **WHEN** ein Admin beim Kunden den Reiter «Protokoll» oeffnet
- **THEN** sieht er die Eintraege, neueste zuerst
