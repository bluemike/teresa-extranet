package ch.ayanta.extranet.domain;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class BenutzerRepo {
    private final JdbcClient db;

    public BenutzerRepo(JdbcClient db) { this.db = db; }

    static final RowMapper<Benutzer> MAP = (rs, i) -> new Benutzer(
            rs.getObject("id", UUID.class), rs.getString("email"), rs.getString("name"), rs.getString("typ"),
            rs.getObject("kunde_id", UUID.class), rs.getString("rolle"), rs.getString("anmeldung"),
            rs.getString("passwort_hash"), rs.getString("totp_secret"), rs.getBoolean("totp_aktiv"),
            rs.getString("einladung_token"), inst(rs.getTimestamp("einladung_bis")),
            rs.getObject("zugang_bis", LocalDate.class), rs.getBoolean("gesperrt"), rs.getString("entra_oid"),
            inst(rs.getTimestamp("letzte_anmeldung")));

    private static Instant inst(Timestamp t) { return t == null ? null : t.toInstant(); }

    public Optional<Benutzer> byId(UUID id) {
        return db.sql("SELECT * FROM benutzer WHERE id = ?").param(id).query(MAP).optional();
    }

    public Optional<Benutzer> byEmail(String email) {
        return db.sql("SELECT * FROM benutzer WHERE lower(email) = lower(?)").param(email).query(MAP).optional();
    }

    public Optional<Benutzer> byToken(String token) {
        return db.sql("SELECT * FROM benutzer WHERE einladung_token = ? AND einladung_bis > now()").param(token).query(MAP).optional();
    }

    public long count() { return db.sql("SELECT count(*) FROM benutzer").query(Long.class).single(); }

    public List<Benutzer> fuerKunde(UUID kundeId) {
        return db.sql("""
                SELECT b.* FROM benutzer b WHERE b.kunde_id = ?
                UNION SELECT b.* FROM benutzer b JOIN zuteilung z ON z.benutzer_id = b.id WHERE z.kunde_id = ?
                UNION SELECT b.* FROM benutzer b WHERE b.typ = 'AYANTA' AND b.rolle = 'ADMIN'
                ORDER BY name""").params(kundeId, kundeId).query(MAP).list();
    }

    public List<Benutzer> ayanta() {
        return db.sql("SELECT * FROM benutzer WHERE typ = 'AYANTA' ORDER BY name").query(MAP).list();
    }

    public UUID anlegen(String email, String name, String typ, UUID kundeId, String rolle, String anmeldung,
                        String token, Instant tokenBis, LocalDate zugangBis) {
        UUID id = UUID.randomUUID();
        db.sql("""
                INSERT INTO benutzer (id, email, name, typ, kunde_id, rolle, anmeldung, einladung_token, einladung_bis, zugang_bis)
                VALUES (?,?,?,?,?,?,?,?,?,?)""")
                .params(id, email.trim().toLowerCase(), name, typ, kundeId, rolle, anmeldung, token,
                        tokenBis == null ? null : Timestamp.from(tokenBis), zugangBis)
                .update();
        return id;
    }

    public void setzePasswort(UUID id, String hash) {
        db.sql("UPDATE benutzer SET passwort_hash = ? WHERE id = ?").params(hash, id).update();
    }

    public void setzeTotp(UUID id, String secret, boolean aktiv) {
        db.sql("UPDATE benutzer SET totp_secret = ?, totp_aktiv = ? WHERE id = ?").params(secret, aktiv, id).update();
    }

    public void einladungErledigt(UUID id) {
        db.sql("UPDATE benutzer SET einladung_token = NULL, einladung_bis = NULL WHERE id = ?").param(id).update();
    }

    public void angemeldet(UUID id) {
        db.sql("UPDATE benutzer SET letzte_anmeldung = now() WHERE id = ?").param(id).update();
    }

    public void entraDaten(UUID id, String oid, String name, String rolle) {
        db.sql("UPDATE benutzer SET entra_oid = ?, name = ?, rolle = COALESCE(?, rolle), gesperrt = false WHERE id = ?")
                .params(oid, name, rolle, id).update();
    }

    public void aufEntraUmstellen(UUID id) {
        db.sql("UPDATE benutzer SET anmeldung = 'ENTRA', passwort_hash = NULL, totp_secret = NULL, totp_aktiv = false, "
                + "einladung_token = NULL, einladung_bis = NULL WHERE id = ?").param(id).update();
    }

    public void sperren(UUID id, boolean gesperrt) {
        db.sql("UPDATE benutzer SET gesperrt = ? WHERE id = ?").params(gesperrt, id).update();
    }

    public void aendern(UUID id, String rolle, LocalDate zugangBis) {
        db.sql("UPDATE benutzer SET rolle = ?, zugang_bis = ? WHERE id = ?").params(rolle, zugangBis, id).update();
    }

    public List<String[]> zuteilungen(UUID benutzerId) {
        return db.sql("SELECT kunde_id::text, rolle FROM zuteilung WHERE benutzer_id = ?").param(benutzerId)
                .query((rs, i) -> new String[]{rs.getString(1), rs.getString(2)}).list();
    }

    public Optional<String> zuteilungRolle(UUID benutzerId, UUID kundeId) {
        return db.sql("SELECT rolle FROM zuteilung WHERE benutzer_id = ? AND kunde_id = ?").params(benutzerId, kundeId)
                .query(String.class).optional();
    }

    public void zuteilen(UUID benutzerId, UUID kundeId, String rolle) {
        if (rolle == null) {
            db.sql("DELETE FROM zuteilung WHERE benutzer_id = ? AND kunde_id = ?").params(benutzerId, kundeId).update();
        } else {
            db.sql("""
                    INSERT INTO zuteilung (benutzer_id, kunde_id, rolle) VALUES (?,?,?)
                    ON CONFLICT (benutzer_id, kunde_id) DO UPDATE SET rolle = EXCLUDED.rolle""")
                    .params(benutzerId, kundeId, rolle).update();
        }
    }
}
