package ch.ayanta.extranet.meldung;

import ch.ayanta.extranet.config.Einstellungen;
import ch.ayanta.extranet.domain.Benutzer;
import ch.ayanta.extranet.domain.BenutzerRepo;
import ch.ayanta.extranet.domain.Inhalt;
import ch.ayanta.extranet.domain.KundeRepo;
import ch.ayanta.extranet.domain.SeiteRepo;
import ch.ayanta.extranet.domain.Zugriff;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Sammelt Aenderungen und Erwaehnungen und verschickt sie gebuendelt per E-Mail. */
@Service
public class Meldungen {
    private static final Logger log = LoggerFactory.getLogger(Meldungen.class);
    private final MeldungRepo repo;
    private final BenutzerRepo benutzer;
    private final SeiteRepo seiten;
    private final KundeRepo kunden;
    private final Zugriff zugriff;
    private final MailVersand mail;
    private final Einstellungen cfg;

    public Meldungen(MeldungRepo repo, BenutzerRepo benutzer, SeiteRepo seiten, KundeRepo kunden, Zugriff zugriff,
                     MailVersand mail, Einstellungen cfg) {
        this.repo = repo;
        this.benutzer = benutzer;
        this.seiten = seiten;
        this.kunden = kunden;
        this.zugriff = zugriff;
        this.mail = mail;
        this.cfg = cfg;
    }

    /** Nach dem Speichern oder Anlegen einer Seite: Beobachtende und neu Erwaehnte vormerken. */
    public void nachAenderung(Benutzer von, UUID seiteId, String altInhalt, String neuInhalt, boolean neu) {
        for (UUID b : repo.beobachter(seiteId)) {
            if (!b.equals(von.id())) repo.melden(b, seiteId, neu ? "NEU" : "GEAENDERT", von.name(), null);
        }
        Map<String, String> vorher = erwaehnungen(Inhalt.lesen(altInhalt));
        erwaehnungen(Inhalt.lesen(neuInhalt)).forEach((id, ausschnitt) -> {
            if (vorher.containsKey(id)) return;
            try {
                UUID ziel = UUID.fromString(id);
                if (!ziel.equals(von.id())) repo.melden(ziel, seiteId, "ERWAEHNT", von.name(), ausschnitt);
            } catch (IllegalArgumentException ignored) {
                // Erwaehnung ohne Konto (z.B. aus einer Kopie): nichts zu melden
            }
        });
    }

    /** Personen-ID der Erwaehnung -> Text des Absatzes oder der Aufgabe, in dem sie steht. */
    static Map<String, String> erwaehnungen(JsonNode doc) {
        Map<String, String> out = new LinkedHashMap<>();
        sammle(doc, out);
        return out;
    }

    private static void sammle(JsonNode n, Map<String, String> out) {
        String typ = n.has("type") ? n.get("type").asString() : "";
        if ("paragraph".equals(typ) || "heading".equals(typ) || "taskItem".equals(typ)) {
            List<String> ids = new ArrayList<>();
            StringBuilder sb = new StringBuilder();
            text(n, sb, ids, "taskItem".equals(typ));
            String t = sb.toString().replaceAll("\\s+", " ").trim();
            if (t.length() > 240) t = t.substring(0, 237) + " ...";
            for (String id : ids) out.putIfAbsent(id, ("taskItem".equals(typ) ? "Aufgabe: " : "") + t);
            if (!"taskItem".equals(typ)) return;
        }
        if (n.has("content")) for (JsonNode c : n.get("content")) sammle(c, out);
    }

    private static void text(JsonNode n, StringBuilder sb, List<String> ids, boolean aufgabe) {
        String typ = n.has("type") ? n.get("type").asString() : "";
        if (aufgabe && "taskList".equals(typ)) return; // verschachtelte Aufgaben zaehlen separat
        if ("text".equals(typ)) sb.append(n.get("text").asString());
        else if ("mention".equals(typ)) {
            JsonNode a = n.get("attrs");
            String id = a != null && a.has("id") ? a.get("id").asString() : "";
            if (!id.isBlank()) ids.add(id);
            sb.append('@').append(a != null && a.has("label") ? a.get("label").asString() : "");
        } else if ("datum".equals(typ)) {
            JsonNode a = n.get("attrs");
            String d = a != null && a.has("datum") ? a.get("datum").asString() : "";
            if (d.length() == 10) sb.append(' ').append(d.substring(8)).append('.').append(d, 5, 7).append('.').append(d, 0, 4).append(' ');
        } else if ("hardBreak".equals(typ)) sb.append(' ');
        if (n.has("content")) for (JsonNode c : n.get("content")) text(c, sb, ids, aufgabe);
    }

    /** Jede Minute: faellige Meldungen pro Person zu einer Mail buendeln. */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    public void versenden() {
        for (UUID id : repo.faelligeEmpfaenger(Math.max(0, cfg.mailVerzoegerungMinuten()))) {
            try {
                versendenAn(id);
            } catch (Exception e) {
                log.warn("Meldungen fuer {} nicht verschickt: {}", id, e.toString());
            }
        }
    }

    void versendenAn(UUID id) {
        List<MeldungRepo.Offen> offen = repo.offen(id);
        if (offen.isEmpty()) return;
        Instant bis = offen.stream().map(MeldungRepo.Offen::letzte).max(Instant::compareTo).orElse(Instant.now());
        Benutzer b = benutzer.byId(id).orElse(null);
        if (b == null || b.gesperrt() || b.zugangAbgelaufen() || repo.mailAus(id)) {
            repo.erledigt(id, bis);
            return;
        }
        String basis = cfg.basisUrl() == null ? "" : cfg.basisUrl().replaceAll("/$", "");
        StringBuilder erw = new StringBuilder(), aend = new StringBuilder();
        int anzahl = 0;
        for (MeldungRepo.Offen m : offen) {
            var s = seiten.byId(m.seiteId()).orElse(null);
            if (s == null || zugriff.rolle(b, s.kundeId()) == null) continue;
            if (!zugriff.siehtIntern(b) && seiten.imInternenZweig(s.id())) continue;
            String projekt = kunden.byId(s.kundeId()).map(k -> k.name()).orElse("");
            String link = basis + "/k/" + s.kundeId() + "/s/" + s.id();
            String seite = "<a href=\"" + MailVersand.esc(link) + "\" style=\"color:#3D4F2F;font-weight:600\">" + MailVersand.esc(s.titel()) + "</a>"
                    + " <span style=\"color:#5B6352\">(" + MailVersand.esc(projekt) + ")</span>";
            anzahl++;
            switch (m.art()) {
                case "ERWAEHNT" -> erw.append("<li style=\"margin:0 0 12px\">").append(MailVersand.esc(m.von())).append(" hat Sie erwähnt auf ").append(seite)
                        .append(m.detail() == null ? "" : "<br><span style=\"color:#5B6352\">«" + MailVersand.esc(m.detail()) + "»</span>").append("</li>");
                case "NEU" -> aend.append("<li style=\"margin:0 0 8px\">Neue Seite ").append(seite).append(" von ").append(MailVersand.esc(m.von())).append("</li>");
                default -> aend.append("<li style=\"margin:0 0 8px\">").append(seite).append(" geändert von ").append(MailVersand.esc(m.von())).append("</li>");
            }
        }
        if (anzahl == 0) {
            repo.erledigt(id, bis);
            return;
        }
        StringBuilder html = new StringBuilder("<p style=\"margin:0 0 16px\">Guten Tag ").append(MailVersand.esc(b.name())).append("</p>");
        if (!erw.isEmpty()) html.append("<h2 style=\"font-size:15px;margin:16px 0 8px\">Erwähnungen</h2><ul style=\"padding-left:18px;margin:0\">").append(erw).append("</ul>");
        if (!aend.isEmpty()) html.append("<h2 style=\"font-size:15px;margin:16px 0 8px\">Beobachtete Seiten</h2><ul style=\"padding-left:18px;margin:0\">").append(aend).append("</ul>");
        html.append(MailVersand.knopf("Extranet öffnen", basis + "/"));
        String fuss = "Sie erhalten diese Mail, weil Sie Seiten beobachten oder erwähnt wurden. "
                + "<a href=\"" + MailVersand.esc(basis + "/einstellungen") + "\" style=\"color:#3D4F2F\">Benachrichtigungen verwalten</a>";
        String betreff = !erw.isEmpty() ? "Sie wurden im TERESA-Extranet erwähnt" : "Änderungen im TERESA-Extranet";
        boolean ok = mail.senden(b.email(), betreff, MailVersand.rahmen(betreff, html.toString(), fuss));
        if (ok || !mail.aktiv()) repo.erledigt(id, bis);
    }
}
