package ch.ayanta.extranet.domain;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class Protokoll {
    private final JdbcClient db;

    public Protokoll(JdbcClient db) { this.db = db; }

    public void log(UUID benutzerId, UUID kundeId, String aktion, String detail) {
        db.sql("INSERT INTO protokoll (benutzer_id, kunde_id, aktion, detail) VALUES (?,?,?,?)")
                .params(benutzerId, kundeId, aktion, detail).update();
    }

    public List<Map<String, Object>> fuerKunde(UUID kundeId) {
        return db.sql("""
                SELECT p.zeit, COALESCE(b.name, 'System') AS person, p.aktion, p.detail
                FROM protokoll p LEFT JOIN benutzer b ON b.id = p.benutzer_id
                WHERE p.kunde_id = ? OR (p.kunde_id IS NULL AND b.kunde_id = ?)
                ORDER BY p.zeit DESC LIMIT 200""").params(kundeId, kundeId)
                .query((rs, i) -> Map.<String, Object>of("zeit", rs.getObject("zeit", OffsetDateTime.class).toString(),
                        "person", rs.getString("person"), "aktion", rs.getString("aktion"),
                        "detail", rs.getString("detail") == null ? "" : rs.getString("detail"))).list();
    }
}
