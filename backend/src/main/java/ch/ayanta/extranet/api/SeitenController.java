package ch.ayanta.extranet.api;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.domain.*;
import ch.ayanta.extranet.meldung.MeldungRepo;
import ch.ayanta.extranet.meldung.Meldungen;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.util.*;

@RestController
@RequestMapping("/api")
public class SeitenController {
    private final SeiteRepo seiten;
    private final AufgabeRepo aufgaben;
    private final Zugriff zugriff;
    private final Protokoll protokoll;
    private final Meldungen meldungen;
    private final MeldungRepo beobachtung;

    public SeitenController(SeiteRepo seiten, AufgabeRepo aufgaben, Zugriff zugriff, Protokoll protokoll,
                            Meldungen meldungen, MeldungRepo beobachtung) {
        this.meldungen = meldungen;
        this.beobachtung = beobachtung;
        this.seiten = seiten;
        this.aufgaben = aufgaben;
        this.zugriff = zugriff;
        this.protokoll = protokoll;
    }

    public record Neu(UUID parentId, String titel, UUID vorlageId, Boolean intern) {}
    public record Speichern(String titel, JsonNode inhalt) {}
    public record Eigenschaften(boolean intern, boolean vorlage) {}
    public record Verschieben(UUID parentId, int position) {}
    public record Kopieren(UUID zielKundeId, UUID zielParentId, boolean unterseiten, boolean aufgabenZuruecksetzen,
                           boolean internWeglassen, String titel) {}

    @GetMapping("/kunden/{kundeId}/baum")
    public Map<String, Object> baum(@PathVariable UUID kundeId, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        String rolle = zugriff.lesen(u, kundeId);
        return Map.of("rolle", rolle, "seiten", seiten.baum(kundeId, zugriff.siehtIntern(u)));
    }

    @GetMapping("/kunden/{kundeId}/suche")
    public List<Map<String, Object>> suche(@PathVariable UUID kundeId, @RequestParam String q, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        zugriff.lesen(u, kundeId);
        Set<UUID> sichtbar = sichtbar(u, kundeId);
        return seiten.suche(kundeId, q, true).stream().filter(m -> sichtbar.contains((UUID) m.get("id"))).toList();
    }

    @GetMapping("/kunden/{kundeId}/aufgaben")
    public List<Map<String, Object>> aufgaben(@PathVariable UUID kundeId, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        zugriff.lesen(u, kundeId);
        Set<UUID> sichtbar = sichtbar(u, kundeId);
        return aufgaben.fuerKunde(kundeId, true).stream().filter(m -> sichtbar.contains((UUID) m.get("seiteId"))).toList();
    }

    private Set<UUID> sichtbar(Benutzer u, UUID kundeId) {
        Set<UUID> s = new HashSet<>();
        for (var k : seiten.baum(kundeId, zugriff.siehtIntern(u))) s.add(k.id());
        return s;
    }

    @PostMapping("/kunden/{kundeId}/seiten")
    @Transactional
    public Map<String, Object> anlegen(@PathVariable UUID kundeId, @RequestBody Neu in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        zugriff.schreiben(u, kundeId);
        if (in.parentId() != null) pruefeSeite(u, in.parentId(), kundeId);
        String inhalt = Inhalt.LEER;
        if (in.vorlageId() != null) {
            var v = seiten.byId(in.vorlageId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            zugriff.lesen(u, v.kundeId());
            if (!zugriff.siehtIntern(u) && seiten.imInternenZweig(v.id())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            boolean fremd = !v.kundeId().equals(kundeId);
            inhalt = Inhalt.schreiben(Inhalt.bereinigen(Inhalt.lesen(v.inhalt()), true, fremd));
        }
        boolean intern = Boolean.TRUE.equals(in.intern()) && zugriff.siehtIntern(u);
        String titel = in.titel() == null || in.titel().isBlank() ? "Neue Seite" : in.titel().trim();
        UUID id = seiten.anlegen(kundeId, in.parentId(), titel, inhalt, intern, false, u.id());
        aufgaben.ersetzen(id, kundeId, Inhalt.aufgaben(Inhalt.lesen(inhalt)));
        seiten.version(id, titel, inhalt, u.id());
        beobachtung.beobachten(u.id(), id, false); // eigene Seiten automatisch beobachten
        meldungen.nachAenderung(u, id, Inhalt.LEER, inhalt, true);
        return Map.of("id", id);
    }

    @GetMapping("/seiten/{id}")
    public Map<String, Object> lesen(@PathVariable UUID id, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var s = seiten.byId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String rolle = zugriff.lesen(u, s.kundeId());
        if (!zugriff.siehtIntern(u) && seiten.imInternenZweig(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id());
        m.put("kundeId", s.kundeId());
        m.put("parentId", s.parentId());
        m.put("titel", s.titel());
        m.put("inhalt", Inhalt.lesen(s.inhalt()));
        m.put("intern", s.intern());
        m.put("vorlage", s.vorlage());
        m.put("geaendert", s.geaendert());
        m.put("geaendertVon", s.geaendertVon() == null ? "" : s.geaendertVon());
        m.put("bearbeitbar", !"LESER".equals(rolle));
        return m;
    }

    @PutMapping("/seiten/{id}")
    @Transactional
    public Map<String, Object> speichern(@PathVariable UUID id, @RequestBody Speichern in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var s = pruefeSeite(u, id, null);
        zugriff.schreiben(u, s.kundeId());
        String titel = in.titel() == null || in.titel().isBlank() ? s.titel() : in.titel().trim();
        if (titel.length() > 200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Titel zu lang");
        String inhalt;
        try {
            inhalt = Inhalt.schreiben(Inhalt.lesen(in.inhalt() == null ? null : Inhalt.schreiben(in.inhalt())));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inhalt ungueltig");
        }
        if (inhalt.length() > 2_000_000) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        seiten.speichern(id, titel, inhalt, u.id());
        aufgaben.ersetzen(id, s.kundeId(), Inhalt.aufgaben(Inhalt.lesen(inhalt)));
        // Autosave: innerhalb von 10 Minuten wird die eigene letzte Version nachgefuehrt statt eine neue angelegt
        seiten.frischeVersion(id, u.id()).ifPresentOrElse(
                v -> seiten.versionAktualisieren(v, titel, inhalt),
                () -> seiten.version(id, titel, inhalt, u.id()));
        meldungen.nachAenderung(u, id, s.inhalt(), inhalt, false);
        return Map.of("ok", true);
    }

    @PutMapping("/seiten/{id}/eigenschaften")
    public Map<String, Object> eigenschaften(@PathVariable UUID id, @RequestBody Eigenschaften in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var s = pruefeSeite(u, id, null);
        zugriff.schreiben(u, s.kundeId());
        if (!u.istAyanta()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        seiten.eigenschaften(id, in.intern(), in.vorlage());
        return Map.of("ok", true);
    }

    @PutMapping("/seiten/{id}/position")
    @Transactional
    public Map<String, Object> verschieben(@PathVariable UUID id, @RequestBody Verschieben in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var s = pruefeSeite(u, id, null);
        zugriff.schreiben(u, s.kundeId());
        if (in.parentId() != null) {
            pruefeSeite(u, in.parentId(), s.kundeId());
            if (seiten.istNachfahre(in.parentId(), id)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Eine Seite kann nicht unter sich selbst liegen.");
        }
        seiten.verschieben(id, in.parentId(), Math.max(0, in.position()));
        return Map.of("ok", true);
    }

    @DeleteMapping("/seiten/{id}")
    public Map<String, Object> loeschen(@PathVariable UUID id, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var s = pruefeSeite(u, id, null);
        zugriff.schreiben(u, s.kundeId());
        seiten.loeschen(id);
        protokoll.log(u.id(), s.kundeId(), "Seite geloescht", s.titel());
        return Map.of("ok", true);
    }

    @PostMapping("/seiten/{id}/kopieren")
    @Transactional
    public Map<String, Object> kopieren(@PathVariable UUID id, @RequestBody Kopieren in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var quelle = pruefeSeite(u, id, null);
        UUID ziel = in.zielKundeId() == null ? quelle.kundeId() : in.zielKundeId();
        zugriff.schreiben(u, ziel);
        if (in.zielParentId() != null) pruefeSeite(u, in.zielParentId(), ziel);
        boolean fremd = !ziel.equals(quelle.kundeId());
        UUID neu = kopiere(u, id, ziel, in.zielParentId(), in, fremd, true);
        protokoll.log(u.id(), ziel, "Seite kopiert", quelle.titel());
        beobachtung.beobachten(u.id(), neu, false);
        meldungen.nachAenderung(u, neu, Inhalt.LEER, seiten.byId(neu).orElseThrow().inhalt(), true);
        return Map.of("id", neu);
    }

    private UUID kopiere(Benutzer u, UUID id, UUID ziel, UUID parent, Kopieren opt, boolean fremd, boolean wurzel) {
        var s = seiten.byId(id).orElseThrow();
        String titel = wurzel && opt.titel() != null && !opt.titel().isBlank() ? opt.titel().trim()
                : (wurzel && !fremd && parent == s.parentId() ? s.titel() + " (Kopie)" : s.titel());
        String inhalt = Inhalt.schreiben(Inhalt.bereinigen(Inhalt.lesen(s.inhalt()), opt.aufgabenZuruecksetzen(), fremd));
        UUID neu = seiten.anlegen(ziel, parent, titel, inhalt, s.intern(), s.vorlage(), u.id());
        aufgaben.ersetzen(neu, ziel, Inhalt.aufgaben(Inhalt.lesen(inhalt)));
        seiten.version(neu, titel, inhalt, u.id());
        if (opt.unterseiten()) {
            for (UUID kind : seiten.kinder(id)) {
                var k = seiten.byId(kind).orElseThrow();
                if (k.intern() && (opt.internWeglassen() || !zugriff.siehtIntern(u))) continue;
                kopiere(u, kind, ziel, neu, opt, fremd, false);
            }
        }
        return neu;
    }

    @GetMapping("/seiten/{id}/versionen")
    public List<Map<String, Object>> versionen(@PathVariable UUID id, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        pruefeSeite(u, id, null);
        return seiten.versionen(id);
    }

    @GetMapping("/versionen/{vid}")
    public Map<String, Object> version(@PathVariable UUID vid, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var v = seiten.version(vid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        pruefeSeite(u, UUID.fromString(v.get("seiteId")), null);
        return Map.of("titel", v.get("titel"), "inhalt", Inhalt.lesen(v.get("inhalt")));
    }

    @PostMapping("/versionen/{vid}/wiederherstellen")
    @Transactional
    public Map<String, Object> wiederherstellen(@PathVariable UUID vid, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var v = seiten.version(vid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        UUID sid = UUID.fromString(v.get("seiteId"));
        var s = pruefeSeite(u, sid, null);
        zugriff.schreiben(u, s.kundeId());
        seiten.speichern(sid, v.get("titel"), v.get("inhalt"), u.id());
        aufgaben.ersetzen(sid, s.kundeId(), Inhalt.aufgaben(Inhalt.lesen(v.get("inhalt"))));
        seiten.version(sid, v.get("titel"), v.get("inhalt"), u.id());
        meldungen.nachAenderung(u, sid, s.inhalt(), v.get("inhalt"), false);
        return Map.of("ok", true);
    }

    /** Seite laden und Lesezugriff pruefen (inkl. interner Zweige); optional muss sie zum Kunden gehoeren. */
    public record Beobachten(boolean mitUnterseiten) {}

    @GetMapping("/seiten/{id}/beobachten")
    public Map<String, Object> beobachtung(@PathVariable UUID id, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        pruefeSeite(u, id, null);
        return beobachtung.status(u.id(), id);
    }

    @PutMapping("/seiten/{id}/beobachten")
    public Map<String, Object> beobachten(@PathVariable UUID id, @RequestBody Beobachten in, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        pruefeSeite(u, id, null);
        beobachtung.beobachten(u.id(), id, in.mitUnterseiten());
        return beobachtung.status(u.id(), id);
    }

    @DeleteMapping("/seiten/{id}/beobachten")
    public Map<String, Object> nichtBeobachten(@PathVariable UUID id, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        beobachtung.nichtMehrBeobachten(u.id(), id);
        return beobachtung.status(u.id(), id);
    }

    private SeiteRepo.Seite pruefeSeite(Benutzer u, UUID id, UUID kundeId) {
        var s = seiten.byId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        zugriff.lesen(u, s.kundeId());
        if (kundeId != null && !kundeId.equals(s.kundeId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        if (!zugriff.siehtIntern(u) && seiten.imInternenZweig(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return s;
    }
}
