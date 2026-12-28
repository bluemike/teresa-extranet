package ch.ayanta.extranet.domain;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class KundeRepo {
    private final JdbcClient db;

    public KundeRepo(JdbcClient db) { this.db = db; }

    static final RowMapper<Kunde> MAP = (rs, i) -> new Kunde(rs.getObject("id", UUID.class), rs.getString("name"),
            rs.getString("kurz"), rs.getString("entra_tenant_id"), rs.getString("entra_domains"),
            rs.getBoolean("lokale_konten_erlaubt"));

    public List<Kunde> alle() { return db.sql("SELECT * FROM kunde ORDER BY name").query(MAP).list(); }

    public Optional<Kunde> byId(UUID id) { return db.sql("SELECT * FROM kunde WHERE id = ?").param(id).query(MAP).optional(); }

    public Optional<Kunde> byTenant(String tid) {
        return db.sql("SELECT * FROM kunde WHERE entra_tenant_id = ?").param(tid).query(MAP).optional();
    }

    public Optional<Kunde> byDomain(String domain) {
        return alle().stream().filter(k -> k.entraTenantId() != null && k.hatDomain(domain)).findFirst();
    }

    public UUID anlegen(String name, String kurz, String tenant, String domains, boolean lokal) {
        UUID id = UUID.randomUUID();
        db.sql("INSERT INTO kunde (id, name, kurz, entra_tenant_id, entra_domains, lokale_konten_erlaubt) VALUES (?,?,?,?,?,?)")
                .params(id, name, kurz, blank(tenant), domains == null ? "" : domains, lokal).update();
        return id;
    }

    public void aendern(UUID id, String name, String tenant, String domains, boolean lokal) {
        db.sql("UPDATE kunde SET name = ?, entra_tenant_id = ?, entra_domains = ?, lokale_konten_erlaubt = ? WHERE id = ?")
                .params(name, blank(tenant), domains == null ? "" : domains, lokal, id).update();
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
