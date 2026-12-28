package ch.ayanta.extranet.domain;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class AufgabeRepo {
    private final JdbcClient db;

    public AufgabeRepo(JdbcClient db) { this.db = db; }

    public void ersetzen(UUID seiteId, UUID kundeId, List<Inhalt.Aufgabe> aufgaben) {
        db.sql("DELETE FROM aufgabe WHERE seite_id = ?").param(seiteId).update();
        int i = 0;
        for (Inhalt.Aufgabe a : aufgaben) {
            db.sql("INSERT INTO aufgabe (id, seite_id, kunde_id, text, person, faellig, erledigt, reihenfolge) VALUES (?,?,?,?,?,?,?,?)")
                    .params(UUID.randomUUID(), seiteId, kundeId, a.text(), a.person(), a.faellig(), a.erledigt(), i++).update();
        }
    }

    public List<Map<String, Object>> fuerKunde(UUID kundeId, boolean mitIntern) {
        return db.sql("""
                SELECT a.text, a.person, a.faellig, a.erledigt, s.id AS seite_id, s.titel AS seite
                FROM aufgabe a JOIN seite s ON s.id = a.seite_id
                WHERE a.kunde_id = ? AND s.vorlage = false""" + (mitIntern ? "" : " AND s.intern = false")
                + " ORDER BY a.erledigt, a.faellig NULLS LAST, s.titel, a.reihenfolge")
                .param(kundeId)
                .query((rs, i) -> {
                    LocalDate f = rs.getObject("faellig", LocalDate.class);
                    return Map.<String, Object>of("text", rs.getString("text"),
                            "person", rs.getString("person") == null ? "" : rs.getString("person"),
                            "faellig", f == null ? "" : f.toString(), "erledigt", rs.getBoolean("erledigt"),
                            "seiteId", rs.getObject("seite_id", UUID.class), "seite", rs.getString("seite"));
                }).list();
    }
}
