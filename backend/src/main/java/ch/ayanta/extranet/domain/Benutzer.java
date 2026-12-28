package ch.ayanta.extranet.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record Benutzer(
        UUID id, String email, String name, String typ, UUID kundeId, String rolle, String anmeldung,
        String passwortHash, String totpSecret, boolean totpAktiv, String einladungToken, Instant einladungBis,
        LocalDate zugangBis, boolean gesperrt, String entraOid, Instant letzteAnmeldung) {

    public boolean istAyanta() { return "AYANTA".equals(typ); }
    public boolean istAdmin() { return istAyanta() && "ADMIN".equals(rolle); }
    public boolean zugangAbgelaufen() { return zugangBis != null && zugangBis.isBefore(LocalDate.now()); }
}
