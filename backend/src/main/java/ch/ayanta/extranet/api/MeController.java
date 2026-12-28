package ch.ayanta.extranet.api;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class MeController {
    private final Zugriff zugriff;
    private final BenutzerRepo benutzer;

    public MeController(Zugriff zugriff, BenutzerRepo benutzer) {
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
}
