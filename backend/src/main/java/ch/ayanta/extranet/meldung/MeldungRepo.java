package ch.ayanta.extranet.meldung;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class MeldungRepo {
    private final JdbcClient db;

    public MeldungRepo(JdbcClient db) { this.db = db; }

    // ---- Beobachtungen ----

    public void beobachten(UUID benutzer, UUID seite, boolean mitUnterseiten) {
        db.sql("""
                INSERT INTO beobachtung(benutzer_id, seite_id, mit_unterseiten) VALUES (?, ?, ?)
                ON CONFLICT (benutzer_id, seite_id) DO UPDATE SET mit_unterseiten = EXCLUDED.mit_unterseiten""")
                .params(benutzer, seite, mitUnterseiten).update();
    }

    public void nichtMehrBeobachten(UUID benutzer, UUID seite) {
        db.sql("DELETE FROM beobachtung WHERE benutzer_id = ? AND seite_id = ?").params(benutzer, seite).update();
    }

    /** Eigene Beobachtung dieser Seite: direkt, oder geerbt von einer Elternseite mit Unterseiten. */
    public Map<String, Object> status(UUID benutzer, UUID seite) {
        var direkt = db.sql("SELECT mit_unterseiten FROM beobachtung WHERE benutzer_id = ? AND seite_id = ?")
                .params(benutzer, seite).query(Boolean.class).optional();
        var geerbt = db.sql("""
                WITH RECURSIVE vorfahren(id, parent_id) AS (
                    SELECT s.id, s.parent_id FROM seite s WHERE s.id = (SELECT parent_id FROM seite WHERE id = ?)
                    UNION ALL SELECT s.id, s.parent_id FROM seite s JOIN vorfahren v ON s.id = v.parent_id)
                SELECT s.titel FROM beobachtung b JOIN vorfahren v ON v.id = b.seite_id JOIN seite s ON s.id = v.id
                WHERE b.benutzer_id = ? AND b.mit_unterseiten LIMIT 1""").params(seite, benutzer).query(String.class).optional();
        return Map.of("beobachtet", direkt.isPresent(), "mitUnterseiten", direkt.orElse(false), "geerbtVon", geerbt.orElse(""));
    }

    public List<Map<String, Object>> beobachtungen(UUID benutzer) {
        return db.sql("""
                SELECT s.id, s.kunde_id, s.titel, b.mit_unterseiten FROM beobachtung b JOIN seite s ON s.id = b.seite_id
                WHERE b.benutzer_id = ? ORDER BY s.titel""").param(benutzer)
                .query((rs, i) -> Map.<String, Object>of("id", rs.getObject("id", UUID.class), "kundeId", rs.getObject("kunde_id", UUID.class),
                        "titel", rs.getString("titel"), "mitUnterseiten", rs.getBoolean("mit_unterseiten"))).list();
    }

    /** Alle Personen, die diese Seite direkt oder ueber eine Elternseite mit Unterseiten beobachten. */
    public List<UUID> beobachter(UUID seite) {
        return db.sql("""
                WITH RECURSIVE vorfahren(id, parent_id) AS (
                    SELECT s.id, s.parent_id FROM seite s WHERE s.id = (SELECT parent_id FROM seite WHERE id = ?)
                    UNION ALL SELECT s.id, s.parent_id FROM seite s JOIN vorfahren v ON s.id = v.parent_id)
                SELECT benutzer_id FROM beobachtung WHERE seite_id = ?
                UNION SELECT b.benutzer_id FROM beobachtung b JOIN vorfahren v ON v.id = b.seite_id WHERE b.mit_unterseiten""")
                .params(seite, seite).query(UUID.class).list();
    }

    // ---- Meldungen ----

    public void melden(UUID benutzer, UUID seite, String art, String von, String detail) {
        db.sql("""
                INSERT INTO meldung(benutzer_id, seite_id, art, von, detail) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (benutzer_id, seite_id, art) DO UPDATE
                SET letzte = now(), detail = COALESCE(EXCLUDED.detail, meldung.detail),
                    von = CASE WHEN position(EXCLUDED.von IN meldung.von) > 0 THEN meldung.von ELSE meldung.von || ', ' || EXCLUDED.von END""")
                .params(benutzer, seite, art, von, detail).update();
    }

    public record Offen(UUID benutzerId, UUID seiteId, String art, String von, String detail, Instant letzte) {}

    /** Personen, deren letzte Aenderung laenger als die Wartezeit her ist (Erwaehnungen sofort). */
    public List<UUID> faelligeEmpfaenger(int minuten) {
        return db.sql("""
                SELECT DISTINCT benutzer_id FROM meldung
                WHERE art = 'ERWAEHNT' OR letzte < now() - make_interval(mins => ?)""").param(minuten).query(UUID.class).list();
    }

    public List<Offen> offen(UUID benutzer) {
        return db.sql("SELECT * FROM meldung WHERE benutzer_id = ? ORDER BY art DESC, letzte DESC").param(benutzer)
                .query((rs, i) -> new Offen(rs.getObject("benutzer_id", UUID.class), rs.getObject("seite_id", UUID.class),
                        rs.getString("art"), rs.getString("von"), rs.getString("detail"), rs.getTimestamp("letzte").toInstant())).list();
    }

    public void erledigt(UUID benutzer, Instant bis) {
        db.sql("DELETE FROM meldung WHERE benutzer_id = ? AND letzte <= ?").params(benutzer, Timestamp.from(bis)).update();
    }

    public boolean mailAus(UUID benutzer) {
        return db.sql("SELECT mail_aus FROM benutzer WHERE id = ?").param(benutzer).query(Boolean.class).optional().orElse(true);
    }

    public void setzeMailAus(UUID benutzer, boolean aus) {
        db.sql("UPDATE benutzer SET mail_aus = ? WHERE id = ?").params(aus, benutzer).update();
    }
}
