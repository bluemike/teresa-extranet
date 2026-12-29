-- Seiten beobachten, Erwaehnungen und Aenderungen gebuendelt per E-Mail melden, Dateianhaenge
CREATE TABLE beobachtung (
    benutzer_id     UUID NOT NULL REFERENCES benutzer(id) ON DELETE CASCADE,
    seite_id        UUID NOT NULL REFERENCES seite(id) ON DELETE CASCADE,
    mit_unterseiten BOOLEAN NOT NULL DEFAULT FALSE,
    erstellt        TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (benutzer_id, seite_id)
);

-- Offene Meldungen: pro Person, Seite und Art eine Zeile, wird bei jeder Aenderung nachgefuehrt
CREATE TABLE meldung (
    benutzer_id UUID NOT NULL REFERENCES benutzer(id) ON DELETE CASCADE,
    seite_id    UUID NOT NULL REFERENCES seite(id) ON DELETE CASCADE,
    art         TEXT NOT NULL CHECK (art IN ('GEAENDERT','NEU','ERWAEHNT')),
    von         TEXT NOT NULL,
    detail      TEXT,
    erste       TIMESTAMPTZ NOT NULL DEFAULT now(),
    letzte      TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (benutzer_id, seite_id, art)
);
CREATE INDEX meldung_letzte ON meldung(letzte);

ALTER TABLE benutzer ADD COLUMN mail_aus BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE anhang (
    id              UUID PRIMARY KEY,
    seite_id        UUID NOT NULL REFERENCES seite(id) ON DELETE CASCADE,
    name            TEXT NOT NULL,
    typ             TEXT NOT NULL,
    groesse         INT NOT NULL,
    daten           BYTEA NOT NULL,
    hochgeladen_von UUID REFERENCES benutzer(id) ON DELETE SET NULL,
    erstellt        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX anhang_seite ON anhang(seite_id, erstellt);
