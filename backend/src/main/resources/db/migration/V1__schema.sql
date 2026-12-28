-- Kunden: jeder Kunde hat einen eigenen Bereich; Daten werden strikt nach Kunde getrennt.
CREATE TABLE kunde (
    id              UUID PRIMARY KEY,
    name            TEXT NOT NULL,
    kurz            TEXT NOT NULL UNIQUE,
    entra_tenant_id TEXT UNIQUE,            -- gesetzt = Kundenpersonen melden sich ueber ihr Entra ID an
    entra_domains   TEXT NOT NULL DEFAULT '', -- kommagetrennt, z.B. "lups.ch"
    entra_rolle_editor_gruppe TEXT,          -- Name/ID der Entra-Gruppe oder App-Rolle fuer Editor
    lokale_konten_erlaubt BOOLEAN NOT NULL DEFAULT TRUE,
    erstellt        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Benutzer: AYANTA (ohne Kunde, Zuteilung pro Kunde), KUNDE (genau ein Kunde), DRITTE (genau ein Kunde, befristet)
CREATE TABLE benutzer (
    id              UUID PRIMARY KEY,
    email           TEXT NOT NULL UNIQUE,
    name            TEXT NOT NULL,
    typ             TEXT NOT NULL CHECK (typ IN ('AYANTA','KUNDE','DRITTE')),
    kunde_id        UUID REFERENCES kunde(id),
    rolle           TEXT NOT NULL DEFAULT 'LESER' CHECK (rolle IN ('ADMIN','EDITOR','LESER')),
    anmeldung       TEXT NOT NULL CHECK (anmeldung IN ('ENTRA','LOKAL')),
    passwort_hash   TEXT,
    totp_secret     TEXT,
    totp_aktiv      BOOLEAN NOT NULL DEFAULT FALSE,
    einladung_token TEXT UNIQUE,
    einladung_bis   TIMESTAMPTZ,
    zugang_bis      DATE,
    gesperrt        BOOLEAN NOT NULL DEFAULT FALSE,
    entra_oid       TEXT,
    letzte_anmeldung TIMESTAMPTZ,
    erstellt        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((typ = 'AYANTA' AND kunde_id IS NULL) OR (typ <> 'AYANTA' AND kunde_id IS NOT NULL))
);

-- Zuteilung von Ayanta-Personen zu Kundenbereichen
CREATE TABLE zuteilung (
    benutzer_id UUID NOT NULL REFERENCES benutzer(id) ON DELETE CASCADE,
    kunde_id    UUID NOT NULL REFERENCES kunde(id) ON DELETE CASCADE,
    rolle       TEXT NOT NULL DEFAULT 'EDITOR' CHECK (rolle IN ('ADMIN','EDITOR','LESER')),
    PRIMARY KEY (benutzer_id, kunde_id)
);

CREATE TABLE seite (
    id          UUID PRIMARY KEY,
    kunde_id    UUID NOT NULL REFERENCES kunde(id) ON DELETE CASCADE,
    parent_id   UUID REFERENCES seite(id) ON DELETE CASCADE,
    position    INT NOT NULL DEFAULT 0,
    titel       TEXT NOT NULL,
    inhalt      JSONB NOT NULL DEFAULT '{"type":"doc","content":[]}',
    intern      BOOLEAN NOT NULL DEFAULT FALSE,   -- nur fuer Ayanta sichtbar
    vorlage     BOOLEAN NOT NULL DEFAULT FALSE,
    geaendert   TIMESTAMPTZ NOT NULL DEFAULT now(),
    geaendert_von UUID REFERENCES benutzer(id),
    erstellt    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX seite_kunde_parent ON seite(kunde_id, parent_id, position);

CREATE TABLE seitenversion (
    id        UUID PRIMARY KEY,
    seite_id  UUID NOT NULL REFERENCES seite(id) ON DELETE CASCADE,
    titel     TEXT NOT NULL,
    inhalt    JSONB NOT NULL,
    autor_id  UUID REFERENCES benutzer(id),
    erstellt  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX seitenversion_seite ON seitenversion(seite_id, erstellt DESC);

-- Aufgaben werden beim Speichern aus den Aufgabenlisten der Seite gelesen
CREATE TABLE aufgabe (
    id        UUID PRIMARY KEY,
    seite_id  UUID NOT NULL REFERENCES seite(id) ON DELETE CASCADE,
    kunde_id  UUID NOT NULL REFERENCES kunde(id) ON DELETE CASCADE,
    text      TEXT NOT NULL,
    person    TEXT,
    faellig   DATE,
    erledigt  BOOLEAN NOT NULL DEFAULT FALSE,
    reihenfolge INT NOT NULL DEFAULT 0
);
CREATE INDEX aufgabe_kunde ON aufgabe(kunde_id, erledigt, faellig);

CREATE TABLE protokoll (
    id          BIGSERIAL PRIMARY KEY,
    zeit        TIMESTAMPTZ NOT NULL DEFAULT now(),
    benutzer_id UUID,
    kunde_id    UUID,
    aktion      TEXT NOT NULL,
    detail      TEXT
);
CREATE INDEX protokoll_kunde ON protokoll(kunde_id, zeit DESC);
