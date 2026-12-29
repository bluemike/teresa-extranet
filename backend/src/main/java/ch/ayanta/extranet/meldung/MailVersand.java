package ch.ayanta.extranet.meldung;

import ch.ayanta.extranet.config.Einstellungen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Versand ueber Microsoft Graph (sendMail) aus einem Ayanta-Postfach, mit der Entra-App des Extranets
 * (Anwendungsberechtigung Mail.Send, auf das Absender-Postfach beschraenkt). Ohne Absender nur Log.
 */
@Service
public class MailVersand {
    private static final Logger log = LoggerFactory.getLogger(MailVersand.class);
    private final Einstellungen cfg;
    private final String secret;
    private final String ordner;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private String token;
    private Instant tokenBis = Instant.EPOCH;

    public MailVersand(Einstellungen cfg, Environment env) {
        this.cfg = cfg;
        this.secret = env.getProperty("EXTRANET_ENTRA_CLIENT_SECRET", "");
        this.ordner = env.getProperty("EXTRANET_MAIL_ORDNER", ""); // nur Entwicklung: Mails als Dateien ablegen
    }

    public boolean aktiv() { return cfg.mailAktiv(); }

    /** Sendet eine HTML-Mail. Liefert true, wenn Microsoft sie angenommen hat. */
    public boolean senden(String an, String betreff, String html) {
        if (!aktiv() && !ordner.isBlank()) {
            try {
                java.nio.file.Path d = java.nio.file.Path.of(ordner);
                java.nio.file.Files.createDirectories(d);
                java.nio.file.Files.writeString(d.resolve(System.currentTimeMillis() + "-" + an.replaceAll("[^a-zA-Z0-9.@-]", "_") + ".html"),
                        "<!-- An: " + esc(an) + " | Betreff: " + esc(betreff) + " -->\n" + html);
            } catch (Exception e) {
                log.warn("Mail-Datei nicht geschrieben: {}", e.toString());
            }
        }
        if (!aktiv()) {
            log.info("Mail (nicht versendet, kein Absender konfiguriert) an {}: {}", an, betreff);
            return false;
        }
        try {
            Map<String, Object> body = Map.of("message", Map.of(
                    "subject", betreff,
                    "body", Map.of("contentType", "HTML", "content", html),
                    "toRecipients", List.of(Map.of("emailAddress", Map.of("address", an)))),
                    "saveToSentItems", false);
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://graph.microsoft.com/v1.0/users/"
                            + URLEncoder.encode(cfg.mailAbsender(), StandardCharsets.UTF_8) + "/sendMail"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + token())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 202) return true;
            log.warn("Mail an {} abgelehnt: {} {}", an, res.statusCode(), res.body().length() > 300 ? res.body().substring(0, 300) : res.body());
        } catch (Exception e) {
            log.warn("Mail an {} fehlgeschlagen: {}", an, e.toString());
        }
        return false;
    }

    private synchronized String token() throws Exception {
        if (token != null && Instant.now().isBefore(tokenBis)) return token;
        String form = "client_id=" + enc(cfg.entraClientId()) + "&client_secret=" + enc(secret)
                + "&scope=" + enc("https://graph.microsoft.com/.default") + "&grant_type=client_credentials";
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://login.microsoftonline.com/" + cfg.ayantaTenantId() + "/oauth2/v2.0/token"))
                .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("Token: " + res.statusCode());
        JsonNode j = json.readTree(res.body());
        token = j.get("access_token").asString();
        tokenBis = Instant.now().plusSeconds(Math.max(60, j.get("expires_in").asLong() - 120));
        return token;
    }

    private static String enc(String s) { return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8); }

    /** Einheitlicher Rahmen fuer alle Mails (TERESA-Olive, ohne externe Bilder). */
    public static String rahmen(String titel, String inhaltHtml, String fusszeile) {
        return """
                <!doctype html><html lang="de"><body style="margin:0;background:#F4F6F0;font-family:Segoe UI,Arial,sans-serif;color:#1F2419">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"><tr><td align="center" style="padding:24px 12px">
                <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="max-width:600px;background:#fff;border:1px solid #DDE3D5;border-radius:12px">
                <tr><td style="background:#3D4F2F;color:#fff;padding:16px 24px;border-radius:12px 12px 0 0;font-weight:700;letter-spacing:.08em">TERESA <span style="font-weight:400;letter-spacing:.02em">Extranet</span></td></tr>
                <tr><td style="padding:24px"><h1 style="font-size:20px;margin:0 0 16px">%s</h1>%s</td></tr>
                <tr><td style="padding:16px 24px;border-top:1px solid #EEF1EA;font-size:12px;color:#5B6352">%s</td></tr>
                </table></td></tr></table></body></html>""".formatted(esc(titel), inhaltHtml, fusszeile);
    }

    public static String knopf(String text, String url) {
        return "<p style=\"margin:20px 0\"><a href=\"" + esc(url) + "\" style=\"background:#3D4F2F;color:#fff;text-decoration:none;padding:10px 18px;border-radius:8px;font-weight:600;display:inline-block\">" + esc(text) + "</a></p>";
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
