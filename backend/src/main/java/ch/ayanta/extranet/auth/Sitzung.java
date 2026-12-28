package ch.ayanta.extranet.auth;

import ch.ayanta.extranet.domain.Benutzer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/** Sitzungsdaten: angemeldete Person und halbfertige Anmeldungen (Passwort ok, Code fehlt). */
public final class Sitzung {
    public static final String UID = "extranet.uid";
    public static final String OFFEN = "extranet.offen";            // Benutzer-ID nach Passwort, vor Code
    public static final String NEUES_GEHEIMNIS = "extranet.totp";   // beim Einrichten der Authenticator-App
    public static final String BENUTZER_ATTR = "extranet.benutzer";

    private Sitzung() {}

    public static void anmelden(HttpServletRequest req, UUID id) {
        // neue Sitzungs-ID gegen Session Fixation
        HttpSession alt = req.getSession(false);
        if (alt != null) alt.invalidate();
        HttpSession s = req.getSession(true);
        s.setAttribute(UID, id);
    }

    public static Benutzer benutzer(HttpServletRequest req) {
        Benutzer b = (Benutzer) req.getAttribute(BENUTZER_ATTR);
        if (b == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return b;
    }
}
