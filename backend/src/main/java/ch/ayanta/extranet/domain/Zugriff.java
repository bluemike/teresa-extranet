package ch.ayanta.extranet.domain;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/** Entscheidet, wer welchen Kundenbereich sehen und bearbeiten darf. */
@Service
public class Zugriff {
    private final BenutzerRepo benutzer;
    private final KundeRepo kunden;

    public Zugriff(BenutzerRepo benutzer, KundeRepo kunden) {
        this.benutzer = benutzer;
        this.kunden = kunden;
    }

    /** Rolle im Kundenbereich, oder null ohne Zugang. */
    public String rolle(Benutzer u, UUID kundeId) {
        if (u == null || u.gesperrt() || u.zugangAbgelaufen()) return null;
        if (u.istAdmin()) return "ADMIN";
        if (u.istAyanta()) return benutzer.zuteilungRolle(u.id(), kundeId).orElse(null);
        return kundeId.equals(u.kundeId()) ? u.rolle() : null;
    }

    public boolean siehtIntern(Benutzer u) { return u.istAyanta(); }

    public String lesen(Benutzer u, UUID kundeId) {
        String r = rolle(u, kundeId);
        if (r == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return r;
    }

    public void schreiben(Benutzer u, UUID kundeId) {
        String r = lesen(u, kundeId);
        if ("LESER".equals(r)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Nur Leserechte");
    }

    public void admin(Benutzer u) {
        if (!u.istAdmin()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public List<Kunde> sichtbareKunden(Benutzer u) {
        return kunden.alle().stream().filter(k -> rolle(u, k.id()) != null).toList();
    }
}
