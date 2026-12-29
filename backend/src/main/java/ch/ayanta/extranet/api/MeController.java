package ch.ayanta.extranet.api;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.domain.*;
import ch.ayanta.extranet.meldung.MeldungRepo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class MeController {
    private final Zugriff zugriff;
    private final BenutzerRepo benutzer;
    private final MeldungRepo meldungen;
    private final SeiteRepo seiten;

    public MeController(Zugriff zugriff, BenutzerRepo benutzer, MeldungRepo meldungen, SeiteRepo seiten) {
        this.meldungen = meldungen;
        this.seiten = seiten;
        this.zugriff = zugriff;
        this.benutzer = benutzer;
    }

    @GetMapping("/ich")
    public Map<String, Object> ich(HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        List<Map<String, Object>> kunden = new ArrayList<>();
        for (Kunde k : zugriff.sichtbareKunden(u)) {
            kunden.add(Map.of("id", k.id(), "name", k.name(), "kurz", k.kurz(), "rolle", zugriff.rolle(u, k.id())));
        }
        return Map.of("id", u.id(), "name", u.name(), "email", u.email(), "typ", u.typ(),
                "admin", u.istAdmin(), "kunden", kunden);
    }

    /** Personen fuer @-Erwaehnungen im Kundenbereich (nur Namen). */
    @GetMapping("/kunden/{kundeId}/personen")
    public List<Map<String, Object>> personen(@PathVariable UUID kundeId, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        zugriff.lesen(u, kundeId);
        return benutzer.fuerKunde(kundeId).stream().filter(b -> !b.gesperrt())
                .map(b -> Map.<String, Object>of("id", b.id(), "name", b.name())).toList();
    }

    public record EinstellungenIn(boolean mailAus) {}

    @GetMapping("/ich/einstellungen")
    public Map<String, Object> einstellungen(HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        List<Map<String, Object>> liste = meldungen.beobachtungen(u.id()).stream()
                .filter(m -> zugriff.rolle(u, (UUID) m.get("kundeId")) != null)
                .filter(m -> zugriff.siehtIntern(u) || !seiten.imInternenZweig((UUID) m.get("id"))).toList();
        return Map.of("mailAus", meldungen.mailAus(u.id()), "beobachtungen", liste);
    }

    @PutMapping("/ich/einstellungen")
    public Map<String, Object> einstellungenSpeichern(@RequestBody EinstellungenIn in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        meldungen.setzeMailAus(u.id(), in.mailAus());
        return einstellungen(req);
    }
}
