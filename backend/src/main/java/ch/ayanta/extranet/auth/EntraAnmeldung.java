package ch.ayanta.extranet.auth;

import ch.ayanta.extranet.config.Einstellungen;
import ch.ayanta.extranet.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Nach der Anmeldung bei Microsoft: Tenant dem Kunden zuordnen, Rolle aus den App-Rollen lesen,
 * Konto bei der ersten Anmeldung anlegen. Ohne App-Rolle kein Zugang.
 */
@Component
public class EntraAnmeldung implements AuthenticationSuccessHandler, AuthenticationFailureHandler {
    private static final Logger log = LoggerFactory.getLogger(EntraAnmeldung.class);
    public static final String ROLLE_EDITOR = "Extranet.Editor";
    public static final String ROLLE_LESER = "Extranet.Leser";

    private final BenutzerRepo benutzer;
    private final KundeRepo kunden;
    private final Einstellungen cfg;
    private final Protokoll protokoll;

    public EntraAnmeldung(BenutzerRepo benutzer, KundeRepo kunden, Einstellungen cfg, Protokoll protokoll) {
        this.benutzer = benutzer;
        this.kunden = kunden;
        this.cfg = cfg;
        this.protokoll = protokoll;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth) throws IOException {
        SecurityContextHolder.clearContext();
        if (!(auth.getPrincipal() instanceof OidcUser u)) {
            fehler(req, res, "Unerwartete Antwort von Microsoft.");
            return;
        }
        String tid = u.getClaimAsString("tid");
        String iss = u.getIssuer() == null ? "" : u.getIssuer().toString();
        if (tid == null || !iss.equals("https://login.microsoftonline.com/" + tid + "/v2.0")) {
            fehler(req, res, "Ungueltiger Aussteller.");
            return;
        }
        String oid = u.getClaimAsString("oid");
        String email = u.getEmail() != null ? u.getEmail() : u.getClaimAsString("preferred_username");
        String name = u.getFullName() != null ? u.getFullName() : email;
        if (email == null) {
            fehler(req, res, "Microsoft hat keine E-Mail-Adresse geliefert.");
            return;
        }
        List<String> rollen = u.getClaimAsStringList("roles");
        String rolle = rollen == null ? null : rollen.contains(ROLLE_EDITOR) ? "EDITOR" : rollen.contains(ROLLE_LESER) ? "LESER" : null;

        Benutzer b;
        if (tid.equals(cfg.ayantaTenantId())) {
            b = benutzer.byEmail(email).orElseGet(() -> benutzer.byId(
                    benutzer.anlegen(email, name, "AYANTA", null, "EDITOR", "ENTRA", null, null, null)).orElseThrow());
            if (!b.istAyanta()) {
                fehler(req, res, "Dieses Konto ist kein Ayanta-Konto.");
                return;
            }
            if (b.gesperrt()) {
                fehler(req, res, "Dieses Konto ist gesperrt.");
                return;
            }
            // Frueheres lokales Konto: auf Entra umstellen, Passwort und Authenticator entfernen
            if ("LOKAL".equals(b.anmeldung())) {
                benutzer.aufEntraUmstellen(b.id());
                protokoll.log(b.id(), null, "Auf Entra umgestellt", email);
            }
            benutzer.entraDaten(b.id(), oid, name, null);
        } else {
            Kunde k = kunden.byTenant(tid).orElse(null);
            if (k == null) {
                fehler(req, res, "Ihre Organisation ist fuer das Extranet nicht freigeschaltet.");
                return;
            }
            var vorhanden = benutzer.byEmail(email);
            if (rolle == null) {
                vorhanden.ifPresent(v -> benutzer.sperren(v.id(), true));
                protokoll.log(vorhanden.map(Benutzer::id).orElse(null), k.id(), "Anmeldung abgelehnt", email + ": keine App-Rolle");
                fehler(req, res, "Sie haben keine Berechtigung fuer das Extranet. Bitte wenden Sie sich an Ihre ICT.");
                return;
            }
            if (vorhanden.isPresent() && !k.id().equals(vorhanden.get().kundeId())) {
                fehler(req, res, "Dieses Konto gehoert zu einem anderen Kunden.");
                return;
            }
            UUID id = vorhanden.map(Benutzer::id)
                    .orElseGet(() -> benutzer.anlegen(email, name, "KUNDE", k.id(), rolle, "ENTRA", null, null, null));
            benutzer.entraDaten(id, oid, name, rolle);
            b = benutzer.byId(id).orElseThrow();
        }
        if (b.zugangAbgelaufen()) {
            fehler(req, res, "Zugang abgelaufen.");
            return;
        }
        Sitzung.anmelden(req, b.id());
        benutzer.angemeldet(b.id());
        protokoll.log(b.id(), b.kundeId(), "Anmeldung", "Microsoft Entra ID");
        res.sendRedirect("/");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest req, HttpServletResponse res, AuthenticationException e) throws IOException {
        log.warn("Entra-Anmeldung fehlgeschlagen: {}", e.getMessage());
        fehler(req, res, "Anmeldung bei Microsoft fehlgeschlagen.");
    }

    private void fehler(HttpServletRequest req, HttpServletResponse res, String text) throws IOException {
        var s = req.getSession(false);
        if (s != null) s.invalidate();
        res.sendRedirect("/login?fehler=" + URLEncoder.encode(text, StandardCharsets.UTF_8));
    }
}
