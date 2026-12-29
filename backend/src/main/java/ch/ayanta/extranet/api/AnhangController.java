package ch.ayanta.extranet.api;

import ch.ayanta.extranet.auth.Sitzung;
import ch.ayanta.extranet.domain.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** Dateianhaenge einer Seite. Gespeichert in PostgreSQL (bis 20 MB je Datei), damit Backup und Rechte gleich bleiben. */
@RestController
@RequestMapping("/api")
public class AnhangController {
    /** Nur diese Bildtypen werden im Browser direkt angezeigt; alles andere wird als Download ausgeliefert. */
    static final Set<String> BILDER = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");
    static final Set<String> VERBOTEN = Set.of("exe", "bat", "cmd", "com", "msi", "scr", "js", "vbs", "ps1", "sh", "jar", "html", "htm", "svg");

    private final JdbcClient db;
    private final SeiteRepo seiten;
    private final Zugriff zugriff;
    private final Protokoll protokoll;

    public AnhangController(JdbcClient db, SeiteRepo seiten, Zugriff zugriff, Protokoll protokoll) {
        this.db = db;
        this.seiten = seiten;
        this.zugriff = zugriff;
        this.protokoll = protokoll;
    }

    @GetMapping("/seiten/{id}/anhaenge")
    public List<Map<String, Object>> liste(@PathVariable UUID id, HttpServletRequest req) {
        pruefe(Sitzung.benutzer(req), id, false);
        return db.sql("""
                SELECT a.id, a.name, a.typ, a.groesse, a.erstellt, COALESCE(b.name, '') AS von
                FROM anhang a LEFT JOIN benutzer b ON b.id = a.hochgeladen_von WHERE a.seite_id = ? ORDER BY a.erstellt""")
                .param(id).query((rs, i) -> Map.<String, Object>of("id", rs.getObject("id", UUID.class), "name", rs.getString("name"),
                        "typ", rs.getString("typ"), "groesse", rs.getInt("groesse"),
                        "erstellt", rs.getTimestamp("erstellt").toInstant().toString(), "von", rs.getString("von"),
                        "bild", BILDER.contains(rs.getString("typ")))).list();
    }

    @PostMapping(value = "/seiten/{id}/anhaenge", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> hochladen(@PathVariable UUID id, @RequestParam("datei") MultipartFile datei, HttpServletRequest req) throws Exception {
        Benutzer u = Sitzung.benutzer(req);
        var s = pruefe(u, id, true);
        if (datei.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leere Datei.");
        String name = sauber(datei.getOriginalFilename());
        String endung = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (VERBOTEN.contains(endung)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dieser Dateityp ist nicht erlaubt.");
        byte[] daten = datei.getBytes();
        String typ = typ(endung, daten);
        long gesamt = db.sql("SELECT COALESCE(sum(groesse), 0) FROM anhang a JOIN seite s ON s.id = a.seite_id WHERE s.kunde_id = ?")
                .param(s.kundeId()).query(Long.class).single();
        if (gesamt + daten.length > 2L * 1024 * 1024 * 1024)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Speicherplatz für dieses Projekt ist aufgebraucht (2 GB).");
        UUID aid = UUID.randomUUID();
        db.sql("INSERT INTO anhang(id, seite_id, name, typ, groesse, daten, hochgeladen_von) VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(aid, id, name, typ, daten.length, daten, u.id()).update();
        protokoll.log(u.id(), s.kundeId(), "Anhang hochgeladen", name + " auf " + s.titel());
        return Map.of("id", aid, "name", name, "typ", typ, "groesse", daten.length, "bild", BILDER.contains(typ),
                "url", "/api/anhaenge/" + aid);
    }

    @GetMapping("/anhaenge/{aid}")
    public ResponseEntity<byte[]> laden(@PathVariable UUID aid, @RequestParam(defaultValue = "false") boolean download, HttpServletRequest req) {
        var a = db.sql("SELECT seite_id, name, typ, daten FROM anhang WHERE id = ?").param(aid)
                .query((rs, i) -> new Object[]{rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getBytes(4)})
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        pruefe(Sitzung.benutzer(req), (UUID) a[0], false);
        String typ = (String) a[2];
        boolean inline = !download && BILDER.contains(typ);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(typ))
                .header(HttpHeaders.CONTENT_DISPOSITION, (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                        .filename((String) a[1], StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=" + Duration.ofHours(1).toSeconds())
                .body((byte[]) a[3]);
    }

    @DeleteMapping("/anhaenge/{aid}")
    public Map<String, Object> loeschen(@PathVariable UUID aid, HttpServletRequest req) {
        Benutzer u = Sitzung.benutzer(req);
        var a = db.sql("SELECT seite_id, name FROM anhang WHERE id = ?").param(aid)
                .query((rs, i) -> new Object[]{rs.getObject(1, UUID.class), rs.getString(2)})
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var s = pruefe(u, (UUID) a[0], true);
        db.sql("DELETE FROM anhang WHERE id = ?").param(aid).update();
        protokoll.log(u.id(), s.kundeId(), "Anhang gelöscht", a[1] + " auf " + s.titel());
        return Map.of("ok", true);
    }

    private SeiteRepo.Seite pruefe(Benutzer u, UUID seiteId, boolean schreiben) {
        var s = seiten.byId(seiteId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (schreiben) zugriff.schreiben(u, s.kundeId()); else zugriff.lesen(u, s.kundeId());
        if (!zugriff.siehtIntern(u) && seiten.imInternenZweig(seiteId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return s;
    }

    static String sauber(String name) {
        String n = name == null ? "datei" : name.replaceAll(".*[/\\\\]", "").replaceAll("[\\p{Cntrl}\"<>|:*?]", "_").trim();
        if (n.isEmpty()) n = "datei";
        return n.length() > 180 ? n.substring(n.length() - 180) : n;
    }

    /** Typ aus der Endung, Bilder zusaetzlich am Dateianfang geprueft (kein Vertrauen auf den Browser-Typ). */
    static String typ(String endung, byte[] d) {
        if (d.length > 8 && (d[0] & 0xff) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d.length > 3 && (d[0] & 0xff) == 0xFF && (d[1] & 0xff) == 0xD8 && (d[2] & 0xff) == 0xFF) return "image/jpeg";
        if (d.length > 6 && d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8') return "image/gif";
        if (d.length > 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F' && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return switch (endung) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "doc" -> "application/msword";
            case "xls" -> "application/vnd.ms-excel";
            case "csv" -> "text/csv";
            case "txt" -> "text/plain";
            case "zip" -> "application/zip";
            case "msg" -> "application/vnd.ms-outlook";
            case "eml" -> "message/rfc822";
            default -> "application/octet-stream";
        };
    }
}
