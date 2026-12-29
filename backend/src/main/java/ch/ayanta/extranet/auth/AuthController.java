package ch.ayanta.extranet.auth;

import ch.ayanta.extranet.config.Einstellungen;
import ch.ayanta.extranet.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final BenutzerRepo benutzer;
    private final KundeRepo kunden;
    private final Einstellungen cfg;
    private final PasswordEncoder encoder;
    private final AnmeldeSperre sperre;
    private final Protokoll protokoll;

    public AuthController(BenutzerRepo benutzer, KundeRepo kunden, Einstellungen cfg, PasswordEncoder encoder,
                          AnmeldeSperre sperre, Protokoll protokoll) {
        this.benutzer = benutzer;
        this.kunden = kunden;
        this.cfg = cfg;
        this.encoder = encoder;
        this.sperre = sperre;
        this.protokoll = protokoll;
    }

    public record Start(String email) {}
    public record Passwort(String email, String passwort) {}
    public record Code(String code) {}
    public record NeuesPasswort(String passwort) {}

    /** Schritt 1: Die E-Mail-Domain entscheidet ueber den Anmeldeweg. */
    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody Start in) {
        String email = in.email() == null ? "" : in.email().trim().toLowerCase();
        String domain = email.contains("@") ? email.substring(email.indexOf('@') + 1) : "";
        // Ayanta-Adressen gehen bei aktivem Entra immer ueber Microsoft (auch ein frueheres lokales Konto)
        if (cfg.entraAktiv() && cfg.ayantaDomainListe().contains(domain)) return entra(email, "Ayanta AG");
        var lokal = benutzer.byEmail(email).filter(b -> "LOKAL".equals(b.anmeldung()));
        if (lokal.isEmpty() && cfg.entraAktiv()) {
            var k = kunden.byDomain(domain);
            if (k.isPresent()) return entra(email, k.get().name());
        }
        // Keine Auskunft, ob das Konto existiert: immer Passwort-Schritt
        return Map.of("weg", "LOKAL");
    }

    private Map<String, Object> entra(String email, String organisation) {
        return Map.of("weg", "ENTRA", "organisation", organisation,
                "url", "/oauth2/authorization/entra?login_hint=" + URLEncoder.encode(email, StandardCharsets.UTF_8));
    }

    /** Schritt 2 (lokal): Passwort pruefen, danach Code verlangen oder Authenticator einrichten. */
    @PostMapping("/passwort")
    public Map<String, Object> passwort(@RequestBody Passwort in, HttpServletRequest req) {
        String email = in.email() == null ? "" : in.email().trim();
        sperre.pruefen(email);
        Benutzer b = benutzer.byEmail(email).orElse(null);
        if (b == null || !"LOKAL".equals(b.anmeldung()) || b.passwortHash() == null
                || !encoder.matches(in.passwort() == null ? "" : in.passwort(), b.passwortHash())) {
            sperre.fehler(email);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-Mail oder Passwort falsch.");
        }
        pruefeZugang(b);
        HttpSession s = req.getSession(true);
        s.setAttribute(Sitzung.OFFEN, b.id());
        if (b.totpAktiv()) return Map.of("weiter", "CODE");
        return totpEinrichten(s, b);
    }

    private Map<String, Object> totpEinrichten(HttpSession s, Benutzer b) {
        String secret = Totp.neuesGeheimnis();
        s.setAttribute(Sitzung.NEUES_GEHEIMNIS, secret);
        return Map.of("weiter", "CODE_EINRICHTEN", "geheimnis", secret, "uri", Totp.uri(secret, b.email()));
    }

    /** Schritt 3 (lokal): Einmalcode pruefen und anmelden. */
    @PostMapping("/code")
    public Map<String, Object> code(@RequestBody Code in, HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        UUID id = s == null ? null : (UUID) s.getAttribute(Sitzung.OFFEN);
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bitte neu anmelden.");
        Benutzer b = benutzer.byId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        sperre.pruefen(b.email());
        String neu = (String) s.getAttribute(Sitzung.NEUES_GEHEIMNIS);
        String secret = neu != null ? neu : b.totpSecret();
        if (!Totp.pruefen(secret, in.code())) {
            sperre.fehler(b.email());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Code ungueltig.");
        }
        sperre.erfolg(b.email());
        if (neu != null) {
            benutzer.setzeTotp(b.id(), neu, true);
            benutzer.einladungErledigt(b.id());
        }
        Sitzung.anmelden(req, b.id());
        benutzer.angemeldet(b.id());
        protokoll.log(b.id(), b.kundeId(), "Anmeldung", "Extranet-Konto mit Authenticator-App");
        return Map.of("ok", true);
    }

    /** Einladung ansehen (Link aus der E-Mail). */
    @GetMapping("/einladung/{token}")
    public Map<String, Object> einladung(@PathVariable String token) {
        Benutzer b = benutzer.byToken(token).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Einladung ungueltig oder abgelaufen."));
        String kunde = b.kundeId() == null ? "Ayanta" : kunden.byId(b.kundeId()).map(Kunde::name).orElse("");
        return Map.of("email", b.email(), "name", b.name(), "kunde", kunde);
    }

    /** Einladung annehmen: Passwort setzen, danach Authenticator einrichten. */
    @PostMapping("/einladung/{token}")
    public Map<String, Object> einladungAnnehmen(@PathVariable String token, @RequestBody NeuesPasswort in, HttpServletRequest req) {
        Benutzer b = benutzer.byToken(token).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Einladung ungueltig oder abgelaufen."));
        String pw = in.passwort() == null ? "" : in.passwort();
        if (pw.length() < 12) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Das Passwort braucht mindestens 12 Zeichen.");
        benutzer.setzePasswort(b.id(), encoder.encode(pw));
        HttpSession s = req.getSession(true);
        s.setAttribute(Sitzung.OFFEN, b.id());
        return totpEinrichten(s, b);
    }

    @PostMapping("/abmelden")
    public Map<String, Object> abmelden(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();
        return Map.of("ok", true);
    }

    @GetMapping("/info")
    public Map<String, Object> info() {
        return Map.of("entra", cfg.entraAktiv());
    }

    private void pruefeZugang(Benutzer b) {
        if (b.gesperrt()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Konto gesperrt.");
        if (b.zugangAbgelaufen()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Zugang abgelaufen.");
    }
}
