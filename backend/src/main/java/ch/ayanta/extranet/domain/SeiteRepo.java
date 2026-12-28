package ch.ayanta.extranet.domain;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.*;

@Repository
public class SeiteRepo {
    private final JdbcClient db;

    public SeiteRepo(JdbcClient db) { this.db = db; }

    public record Knoten(UUID id, UUID parentId, int position, String titel, boolean intern, boolean vorlage) {}

    public record Seite(UUID id, UUID kundeId, UUID parentId, String titel, String inhalt, boolean intern, boolean vorlage,
                        String geaendert, String geaendertVon) {}

    /** Seitenbaum eines Kunden; ohne mitIntern fehlen interne Seiten samt allen Unterseiten. */
    public List<Knoten> baum(UUID kundeId, boolean mitIntern) {
        return db.sql("""
                WITH RECURSIVE t AS (
                  SELECT id, parent_id, position, titel, intern, vorlage FROM seite
                   WHERE kunde_id = ? AND parent_id IS NULL AND (? OR intern = false)
                  UNION ALL
                  SELECT s.id, s.parent_id, s.position, s.titel, s.intern, s.vorlage FROM seite s JOIN t ON s.parent_id = t.id
                   WHERE (? OR s.intern = false))
                SELECT * FROM t ORDER BY position, titel""")
                .params(kundeId, mitIntern, mitIntern)
                .query((rs, i) -> new Knoten(rs.getObject("id", UUID.class), rs.getObject("parent_id", UUID.class),
                        rs.getInt("position"), rs.getString("titel"), rs.getBoolean("intern"), rs.getBoolean("vorlage")))
                .list();
    }

    public Optional<Seite> byId(UUID id) {
        return db.sql("""
                SELECT s.*, s.inhalt::text AS inhalt_text, b.name AS von FROM seite s
                LEFT JOIN benutzer b ON b.id = s.geaendert_von WHERE s.id = ?""").param(id)
                .query((rs, i) -> new Seite(rs.getObject("id", UUID.class), rs.getObject("kunde_id", UUID.class),
                        rs.getObject("parent_id", UUID.class), rs.getString("titel"), rs.getString("inhalt_text"),
                        rs.getBoolean("intern"), rs.getBoolean("vorlage"),
                        rs.getTimestamp("geaendert").toInstant().toString(), rs.getString("von")))
                .optional();
    }

    /** Pruefe, ob eine interne Seite (oder ein internes Elternteil) im Pfad liegt. */
    public boolean imInternenZweig(UUID id) {
        return Boolean.TRUE.equals(db.sql("""
                WITH RECURSIVE p AS (SELECT id, parent_id, intern FROM seite WHERE id = ?
                  UNION ALL SELECT s.id, s.parent_id, s.intern FROM seite s JOIN p ON s.id = p.parent_id)
                SELECT bool_or(intern) FROM p""").param(id).query(Boolean.class).single());
    }

    public UUID anlegen(UUID kundeId, UUID parentId, String titel, String inhalt, boolean intern, boolean vorlage, UUID von) {
        UUID id = UUID.randomUUID();
        int pos = db.sql("SELECT COALESCE(MAX(position), -1) + 1 FROM seite WHERE kunde_id = ? AND parent_id IS NOT DISTINCT FROM ?")
                .params(kundeId, parentId).query(Integer.class).single();
        db.sql("INSERT INTO seite (id, kunde_id, parent_id, position, titel, inhalt, intern, vorlage, geaendert_von) VALUES (?,?,?,?,?,?::jsonb,?,?,?)")
                .params(id, kundeId, parentId, pos, titel, inhalt, intern, vorlage, von).update();
        return id;
    }

    public void speichern(UUID id, String titel, String inhalt, UUID von) {
        db.sql("UPDATE seite SET titel = ?, inhalt = ?::jsonb, geaendert = now(), geaendert_von = ? WHERE id = ?")
                .params(titel, inhalt, von, id).update();
    }

    public void eigenschaften(UUID id, boolean intern, boolean vorlage) {
        db.sql("UPDATE seite SET intern = ?, vorlage = ? WHERE id = ?").params(intern, vorlage, id).update();
    }

    public void verschieben(UUID id, UUID neuerParent, int position) {
        // Geschwister ab Position nach hinten schieben, dann einsetzen
        Seite s = byId(id).orElseThrow();
        db.sql("UPDATE seite SET position = position + 1 WHERE kunde_id = ? AND parent_id IS NOT DISTINCT FROM ? AND position >= ? AND id <> ?")
                .params(s.kundeId(), neuerParent, position, id).update();
        db.sql("UPDATE seite SET parent_id = ?, position = ? WHERE id = ?").params(neuerParent, position, id).update();
    }

    /** true, wenn kandidat gleich id ist oder unterhalb von id liegt. */
    public boolean istNachfahre(UUID kandidat, UUID id) {
        return Boolean.TRUE.equals(db.sql("""
                WITH RECURSIVE p AS (SELECT id, parent_id FROM seite WHERE id = ?
                  UNION ALL SELECT s.id, s.parent_id FROM seite s JOIN p ON s.id = p.parent_id)
                SELECT EXISTS (SELECT 1 FROM p WHERE id = ?)""").params(kandidat, id).query(Boolean.class).single());
    }

    public void loeschen(UUID id) { db.sql("DELETE FROM seite WHERE id = ?").param(id).update(); }

    public void version(UUID seiteId, String titel, String inhalt, UUID autor) {
        db.sql("INSERT INTO seitenversion (id, seite_id, titel, inhalt, autor_id) VALUES (?,?,?,?::jsonb,?)")
                .params(UUID.randomUUID(), seiteId, titel, inhalt, autor).update();
    }

    /** Letzte Version derselben Person in den letzten 10 Minuten (wird beim Autosave ueberschrieben statt neu angelegt). */
    public Optional<UUID> frischeVersion(UUID seiteId, UUID autor) {
        return db.sql("""
                SELECT id FROM seitenversion WHERE seite_id = ? ORDER BY erstellt DESC LIMIT 1""").param(seiteId)
                .query(UUID.class).optional()
                .filter(v -> Boolean.TRUE.equals(db.sql("SELECT autor_id = ? AND erstellt > now() - interval '10 minutes' FROM seitenversion WHERE id = ?")
                        .params(autor, v).query(Boolean.class).single()));
    }

    public void versionAktualisieren(UUID versionId, String titel, String inhalt) {
        db.sql("UPDATE seitenversion SET titel = ?, inhalt = ?::jsonb WHERE id = ?").params(titel, inhalt, versionId).update();
    }

    public List<Map<String, Object>> versionen(UUID seiteId) {
        return db.sql("""
                SELECT v.id, v.titel, v.erstellt, COALESCE(b.name, '') AS autor FROM seitenversion v
                LEFT JOIN benutzer b ON b.id = v.autor_id WHERE v.seite_id = ? ORDER BY v.erstellt DESC LIMIT 100""")
                .param(seiteId)
                .query((rs, i) -> Map.<String, Object>of("id", rs.getObject("id", UUID.class), "titel", rs.getString("titel"),
                        "erstellt", rs.getTimestamp("erstellt").toInstant().toString(), "autor", rs.getString("autor")))
                .list();
    }

    public Optional<Map<String, String>> version(UUID versionId) {
        return db.sql("SELECT seite_id::text, titel, inhalt::text FROM seitenversion WHERE id = ?").param(versionId)
                .query((rs, i) -> Map.of("seiteId", rs.getString(1), "titel", rs.getString(2), "inhalt", rs.getString(3)))
                .optional();
    }

    public List<UUID> kinder(UUID parentId) {
        return db.sql("SELECT id FROM seite WHERE parent_id = ? ORDER BY position").param(parentId).query(UUID.class).list();
    }

    public List<Map<String, Object>> suche(UUID kundeId, String q, boolean mitIntern) {
        return db.sql("SELECT id, titel FROM seite WHERE kunde_id = ? " + (mitIntern ? "" : "AND intern = false ")
                        + "AND (titel ILIKE ? OR inhalt::text ILIKE ?) ORDER BY geaendert DESC LIMIT 30")
                .params(kundeId, "%" + q + "%", "%" + q + "%")
                .query((rs, i) -> Map.<String, Object>of("id", rs.getObject("id", UUID.class), "titel", rs.getString("titel")))
                .list();
    }

    public void touch(UUID id) { db.sql("UPDATE seite SET geaendert = ? WHERE id = ?").params(new Timestamp(System.currentTimeMillis()), id).update(); }
}
