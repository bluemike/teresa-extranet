package ch.ayanta.extranet.api;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.config.Einstellungen;
import ch.ayanta.extranet.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Verwaltung durch Ayanta-Admins: Kunden, Personen, Einladungen, Zuteilungen. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final KundeRepo kunden;
    private final BenutzerRepo benutzer;
    private final Zugriff zugriff;
    private final Protokoll protokoll;
    private final Einstellungen cfg;
    private final ch.ayanta.extranet.meldung.MailVersand mail;
    private static final SecureRandom RNG = new SecureRandom();

    public AdminController(KundeRepo kunden, BenutzerRepo benutzer, Zugriff zugriff, Protokoll protokoll, Einstellungen cfg,
                           ch.ayanta.extranet.meldung.MailVersand mail) {
        this.mail = mail;
        this.kunden = kunden;
        this.benutzer = benutzer;
        this.zugriff = zugriff;
        this.protokoll = protokoll;
        this.cfg = cfg;
    }

    public record KundeIn(String name, String kurz, String entraTenantId, String entraDomains, boolean lokaleKontenErlaubt) {}
    public record Einladung(String email, String name, String typ, UUID kundeId, String rolle, LocalDate zugangBis) {}
    public record Aenderung(String rolle, LocalDate zugangBis, Boolean gesperrt) {}
    public record ZuteilungIn(UUID kundeId, String rolle) {}

    private Benutzer admin(HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        zugriff.admin(u);
        return u;
    }

    @GetMapping("/kunden")
    public List<Map<String, Object>> kunden(HttpServletRequest req) {
        admin(req);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Kunde k : kunden.alle()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", k.id());
            m.put("name", k.name());
            m.put("kurz", k.kurz());
            m.put("entraTenantId", k.entraTenantId() == null ? "" : k.entraTenantId());
            m.put("entraDomains", k.entraDomains());
            m.put("lokaleKontenErlaubt", k.lokaleKontenErlaubt());
            m.put("personen", benutzer.fuerKunde(k.id()).stream().filter(b -> !b.istAyanta()).count());
            out.add(m);
        }
        return out;
    }

    @PostMapping("/kunden")
    public Map<String, Object> kundeAnlegen(@RequestBody KundeIn in, HttpServletRequest req) {
        Benutzer u = admin(req);
        if (in.name() == null || in.name().isBlank() || in.kurz() == null || !in.kurz().matches("[A-Za-z0-9-]{2,20}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name und Kurzzeichen (2 bis 20 Zeichen) noetig.");
        UUID id = kunden.anlegen(in.name().trim(), in.kurz().toUpperCase(), in.entraTenantId(), in.entraDomains(), in.lokaleKontenErlaubt());
        protokoll.log(u.id(), id, "Kunde angelegt", in.name());
        return Map.of("id", id);
    }

    @PutMapping("/kunden/{id}")
    public Map<String, Object> kundeAendern(@PathVariable UUID id, @RequestBody KundeIn in, HttpServletRequest req) {
        Benutzer u = admin(req);
        kunden.aendern(id, in.name(), in.entraTenantId(), in.entraDomains(), in.lokaleKontenErlaubt());
        protokoll.log(u.id(), id, "Anmeldung geaendert", "Tenant " + (in.entraTenantId() == null ? "-" : in.entraTenantId()));
        return Map.of("ok", true);
    }

    @GetMapping("/kunden/{id}/personen")
    public List<Map<String, Object>> personen(@PathVariable UUID id, HttpServletRequest req) {
        admin(req);
        return benutzer.fuerKunde(id).stream().map(b -> person(b, id)).toList();
    }

    @GetMapping("/ayanta")
    public List<Map<String, Object>> ayanta(HttpServletRequest req) {
        admin(req);
        return benutzer.ayanta().stream().map(b -> {
            Map<String, Object> m = person(b, null);
            m.put("zuteilungen", benutzer.zuteilungen(b.id()).stream().map(z -> Map.of("kundeId", z[0], "rolle", z[1])).toList());
            return m;
        }).toList();
    }

    private Map<String, Object> person(Benutzer b, UUID kundeId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.id());
        m.put("name", b.name());
        m.put("email", b.email());
        m.put("typ", b.typ());
        m.put("rolle", b.istAyanta() && kundeId != null && !b.istAdmin()
                ? benutzer.zuteilungRolle(b.id(), kundeId).orElse("") : b.rolle());
        m.put("anmeldung", b.anmeldung());
        m.put("status", b.gesperrt() ? "GESPERRT" : b.zugangAbgelaufen() ? "ABGELAUFEN"
                : b.einladungToken() != null ? "EINGELADEN" : b.zugangBis() != null ? "BEFRISTET" : "AKTIV");
        m.put("zugangBis", b.zugangBis() == null ? "" : b.zugangBis().toString());
        m.put("letzteAnmeldung", b.letzteAnmeldung() == null ? "" : b.letzteAnmeldung().toString());
        return m;
    }

    /** Einladung fuer ein Extranet-Konto. Kundenpersonen mit Entra ID brauchen keine Einladung. */
    @PostMapping("/einladungen")
    public Map<String, Object> einladen(@RequestBody Einladung in, HttpServletRequest req) {
        Benutzer u = admin(req);
        String email = in.email() == null ? "" : in.email().trim().toLowerCase();
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "E-Mail ungueltig.");
        if (benutzer.byEmail(email).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Diese E-Mail ist schon erfasst.");
        String typ = in.typ() == null ? "KUNDE" : in.typ();
        if (!Set.of("AYANTA", "KUNDE", "DRITTE").contains(typ)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String rolle = in.rolle() == null ? "LESER" : in.rolle();
        if (!Set.of("ADMIN", "EDITOR", "LESER").contains(rolle) || ("ADMIN".equals(rolle) && !"AYANTA".equals(typ)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rolle ungueltig.");
        UUID kundeId = "AYANTA".equals(typ) ? null : in.kundeId();
        if (!"AYANTA".equals(typ)) {
            Kunde k = kunden.byId(kundeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kunde fehlt."));
            String domain = email.substring(email.indexOf('@') + 1);
            if (cfg.entraAktiv() && k.hatDomain(domain) && k.entraTenantId() != null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Personen mit " + domain + " melden sich ueber Entra ID an; den Zugang steuert der Kunde ueber App-Rollen.");
        }
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        String name = in.name() == null || in.name().isBlank() ? email : in.name().trim();
        UUID id = benutzer.anlegen(email, name, typ, kundeId, rolle, "LOKAL", token, Instant.now().plus(7, ChronoUnit.DAYS),
                "DRITTE".equals(typ) ? in.zugangBis() : null);
        protokoll.log(u.id(), kundeId, "Eingeladen", name + " (" + rolle + ")");
        String basis = cfg.basisUrl() == null ? "" : cfg.basisUrl().replaceAll("/$", "");
        String link = basis + "/einladung/" + token;
        String bereich = "AYANTA".equals(typ) ? "Ayanta" : kunden.byId(kundeId).map(Kunde::name).orElse("");
        String html = "<p style=\"margin:0 0 12px\">Guten Tag " + ch.ayanta.extranet.meldung.MailVersand.esc(name) + "</p>"
                + "<p style=\"margin:0 0 12px\">" + ch.ayanta.extranet.meldung.MailVersand.esc(u.name())
                + " hat Sie ins TERESA-Extranet eingeladen" + (bereich.isEmpty() ? "" : " (Bereich " + ch.ayanta.extranet.meldung.MailVersand.esc(bereich) + ")")
                + ". Dort arbeiten Kunden und Ayanta gemeinsam an Sitzungen, Pendenzen und Dokumentation.</p>"
                + "<p style=\"margin:0 0 12px\">Sie richten Ihr Konto in zwei Schritten ein: Passwort festlegen und eine Authenticator-App verbinden (z.B. Microsoft Authenticator).</p>"
                + ch.ayanta.extranet.meldung.MailVersand.knopf("Konto einrichten", link)
                + "<p style=\"margin:0;color:#5B6352;font-size:13px\">Der Link gilt 7 Tage und nur für Sie.</p>";
        boolean versendet = mail.senden(email, "Einladung ins TERESA-Extranet",
                ch.ayanta.extranet.meldung.MailVersand.rahmen("Einladung ins TERESA-Extranet", html,
                        "Diese Einladung wurde über das TERESA-Extranet der Ayanta AG verschickt."));
        if (versendet) protokoll.log(u.id(), kundeId, "Einladung verschickt", email);
        return Map.of("id", id, "link", link, "mailVersendet", versendet);
    }

    @PutMapping("/personen/{id}")
    public Map<String, Object> aendern(@PathVariable UUID id, @RequestBody Aenderung in, HttpServletRequest req) {
        Benutzer u = admin(req);
        Benutzer b = benutzer.byId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (b.id().equals(u.id()) && Boolean.TRUE.equals(in.gesperrt())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sich selbst sperren geht nicht.");
        if (in.rolle() != null) {
            if (!Set.of("ADMIN", "EDITOR", "LESER").contains(in.rolle()) || ("ADMIN".equals(in.rolle()) && !b.istAyanta()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            benutzer.aendern(id, in.rolle(), in.zugangBis() != null ? in.zugangBis() : b.zugangBis());
        }
        if (in.gesperrt() != null) benutzer.sperren(id, in.gesperrt());
        protokoll.log(u.id(), b.kundeId(), Boolean.TRUE.equals(in.gesperrt()) ? "Gesperrt" : "Geaendert", b.name());
        return Map.of("ok", true);
    }

    @PutMapping("/personen/{id}/zuteilung")
    public Map<String, Object> zuteilen(@PathVariable UUID id, @RequestBody ZuteilungIn in, HttpServletRequest req) {
        Benutzer u = admin(req);
        Benutzer b = benutzer.byId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!b.istAyanta()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nur Ayanta-Personen werden zugeteilt.");
        String rolle = in.rolle() == null || in.rolle().isBlank() ? null : in.rolle();
        if (rolle != null && !Set.of("ADMIN", "EDITOR", "LESER").contains(rolle)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        benutzer.zuteilen(id, in.kundeId(), rolle);
        protokoll.log(u.id(), in.kundeId(), "Zuteilung", b.name() + ": " + (rolle == null ? "entfernt" : rolle));
        return Map.of("ok", true);
    }

    @GetMapping("/kunden/{id}/protokoll")
    public List<Map<String, Object>> protokoll(@PathVariable UUID id, HttpServletRequest req) {
        admin(req);
        return protokoll.fuerKunde(id);
    }
}
