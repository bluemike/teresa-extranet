package ch.ayanta.extranet.domain;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Hilfen fuer den Seiteninhalt im Tiptap-JSON-Format. */
public final class Inhalt {
    static final ObjectMapper JSON = JsonMapper.builder().build();
    public static final String LEER = "{\"type\":\"doc\",\"content\":[]}";

    private Inhalt() {}

    public record Aufgabe(String text, String person, LocalDate faellig, boolean erledigt) {}

    public static JsonNode lesen(String json) {
        JsonNode n = JSON.readTree(json == null || json.isBlank() ? LEER : json);
        if (!n.isObject() || !"doc".equals(text(n, "type"))) throw new IllegalArgumentException("Kein Tiptap-Dokument");
        return n;
    }

    public static String schreiben(JsonNode n) { return JSON.writeValueAsString(n); }

    /** Alle Eintraege aus Aufgabenlisten, mit erster erwaehnter Person und erstem Datum. */
    public static List<Aufgabe> aufgaben(JsonNode doc) {
        List<Aufgabe> out = new ArrayList<>();
        sammle(doc, out);
        return out;
    }

    private static void sammle(JsonNode n, List<Aufgabe> out) {
        if ("taskItem".equals(text(n, "type"))) {
            StringBuilder sb = new StringBuilder();
            String[] person = {null};
            LocalDate[] datum = {null};
            // nur der erste Absatz ist der Aufgabentext; verschachtelte Listen zaehlen separat
            JsonNode inhalt = n.get("content");
            if (inhalt != null && inhalt.isArray()) {
                for (JsonNode c : inhalt) {
                    if ("taskList".equals(text(c, "type"))) sammle(c, out);
                    else text(c, sb, person, datum);
                }
            }
            boolean erledigt = n.has("attrs") && n.get("attrs").has("checked") && n.get("attrs").get("checked").asBoolean();
            String t = sb.toString().replaceAll("\\s+", " ").trim();
            if (!t.isEmpty()) out.add(new Aufgabe(t, person[0], datum[0], erledigt));
            return;
        }
        JsonNode inhalt = n.get("content");
        if (inhalt != null && inhalt.isArray()) for (JsonNode c : inhalt) sammle(c, out);
    }

    private static void text(JsonNode n, StringBuilder sb, String[] person, LocalDate[] datum) {
        String typ = text(n, "type");
        if ("text".equals(typ)) sb.append(text(n, "text"));
        else if ("mention".equals(typ)) {
            String label = attr(n, "label");
            if (person[0] == null) person[0] = label;
            sb.append('@').append(label == null ? "" : label);
        } else if ("datum".equals(typ)) {
            String d = attr(n, "datum");
            try {
                if (datum[0] == null && d != null) datum[0] = LocalDate.parse(d);
            } catch (Exception ignored) {
            }
            sb.append(' ');
        } else if ("hardBreak".equals(typ)) sb.append(' ');
        JsonNode inhalt = n.get("content");
        if (inhalt != null && inhalt.isArray()) for (JsonNode c : inhalt) text(c, sb, person, datum);
    }

    /** Fuer Kopien: Aufgaben zuruecksetzen und/oder Erwaehnungen durch reinen Text ersetzen. */
    public static JsonNode bereinigen(JsonNode doc, boolean aufgabenZuruecksetzen, boolean erwaehnungenEntfernen) {
        JsonNode kopie = doc.deepCopy();
        bereinige(kopie, aufgabenZuruecksetzen, erwaehnungenEntfernen);
        return kopie;
    }

    private static void bereinige(JsonNode n, boolean aufgaben, boolean erwaehnungen) {
        if (aufgaben && "taskItem".equals(text(n, "type")) && n.get("attrs") instanceof ObjectNode a) {
            a.put("checked", false);
        }
        JsonNode inhalt = n.get("content");
        if (inhalt instanceof ArrayNode arr) {
            for (int i = 0; i < arr.size(); i++) {
                JsonNode c = arr.get(i);
                if (erwaehnungen && "mention".equals(text(c, "type"))) {
                    ObjectNode t = JSON.createObjectNode();
                    t.put("type", "text");
                    t.put("text", "[Person]");
                    arr.set(i, t);
                } else if (aufgaben && "datum".equals(text(c, "type"))) {
                    ObjectNode t = JSON.createObjectNode();
                    t.put("type", "text");
                    t.put("text", "[Datum]");
                    arr.set(i, t);
                } else {
                    bereinige(c, aufgaben, erwaehnungen);
                }
            }
        }
    }

    private static String text(JsonNode n, String feld) {
        JsonNode v = n == null ? null : n.get(feld);
        return v instanceof StringNode s ? s.stringValue() : null;
    }

    private static String attr(JsonNode n, String feld) {
        JsonNode a = n.get("attrs");
        return a == null ? null : text(a, feld);
    }
}
