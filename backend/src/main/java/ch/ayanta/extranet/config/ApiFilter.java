package ch.ayanta.extranet.config;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.domain.Benutzer;
import ch.ayanta.extranet.domain.BenutzerRepo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Schutz der API: Sitzung pruefen, Person laden, gesperrte Konten abmelden.
 * Aendernde Aufrufe brauchen den Header X-Extranet (Browser setzen ihn bei fremden Seiten nicht: CSRF-Schutz).
 */
@Component
public class ApiFilter extends OncePerRequestFilter {
    private final BenutzerRepo benutzer;

    public ApiFilter(BenutzerRepo benutzer) { this.benutzer = benutzer; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !req.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        boolean aendernd = !("GET".equals(req.getMethod()) || "HEAD".equals(req.getMethod()) || "OPTIONS".equals(req.getMethod()));
        if (aendernd && !"1".equals(req.getHeader("X-Extranet"))) {
            res.sendError(403, "Header fehlt");
            return;
        }
        if (req.getRequestURI().startsWith("/api/auth/")) {
            chain.doFilter(req, res);
            return;
        }
        HttpSession s = req.getSession(false);
        UUID id = s == null ? null : (UUID) s.getAttribute(Sitzung.UID);
        Benutzer b = id == null ? null : benutzer.byId(id).orElse(null);
        if (b == null || b.gesperrt() || b.zugangAbgelaufen()) {
            if (s != null && b != null) s.invalidate();
            res.sendError(401);
            return;
        }
        req.setAttribute(Sitzung.BENUTZER_ATTR, b);
        chain.doFilter(req, res);
    }
}
