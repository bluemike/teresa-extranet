package ch.ayanta.extranet.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Einfache Bremse gegen Passwort- und Code-Raten: 5 Fehlversuche, dann 15 Minuten Pause pro Konto. */
@Component
public class AnmeldeSperre {
    private record Stand(int fehler, Instant bis) {}
    private final ConcurrentHashMap<String, Stand> staende = new ConcurrentHashMap<>();

    public void pruefen(String konto) {
        Stand s = staende.get(konto.toLowerCase());
        if (s != null && s.bis() != null && s.bis().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Zu viele Versuche. Bitte in 15 Minuten erneut.");
        }
    }

    public void fehler(String konto) {
        staende.compute(konto.toLowerCase(), (k, s) -> {
            int n = (s == null || (s.bis() != null && s.bis().isBefore(Instant.now()))) ? 1 : s.fehler() + 1;
            return new Stand(n, n >= 5 ? Instant.now().plusSeconds(900) : null);
        });
    }

    public void erfolg(String konto) { staende.remove(konto.toLowerCase()); }
}
