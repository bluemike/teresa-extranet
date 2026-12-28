package ch.ayanta.extranet.config;

import ch.ayanta.extranet.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

/** Beim allerersten Start: Admin-Person mit Einladungslink anlegen, optional Beispieldaten. */
@Component
public class Startdaten implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(Startdaten.class);
    private final BenutzerRepo benutzer;
    private final KundeRepo kunden;
    private final SeiteRepo seiten;
    private final AufgabeRepo aufgaben;
    private final Einstellungen cfg;

    public Startdaten(BenutzerRepo benutzer, KundeRepo kunden, SeiteRepo seiten, AufgabeRepo aufgaben, Einstellungen cfg) {
        this.benutzer = benutzer;
        this.kunden = kunden;
        this.seiten = seiten;
        this.aufgaben = aufgaben;
        this.cfg = cfg;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (benutzer.count() > 0) return;
        String email = cfg.adminEmail();
        if (email == null || email.isBlank()) {
            log.warn("Keine Personen vorhanden und EXTRANET_ADMIN_EMAIL nicht gesetzt: niemand kann sich anmelden.");
            return;
        }
        UUID admin;
        if (cfg.entraAktiv() && cfg.ayantaDomainListe().contains(email.substring(email.indexOf('@') + 1).toLowerCase())) {
            admin = benutzer.anlegen(email, name(), "AYANTA", null, "ADMIN", "ENTRA", null, null, null);
            log.info("Admin {} angelegt: Anmeldung ueber Entra ID von Ayanta.", email);
        } else {
            byte[] b = new byte[24];
            new SecureRandom().nextBytes(b);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            admin = benutzer.anlegen(email, name(), "AYANTA", null, "ADMIN", "LOKAL", token, Instant.now().plus(7, ChronoUnit.DAYS), null);
            log.info("Admin {} angelegt. Einladungslink (7 Tage gueltig): {}/einladung/{}", email, cfg.basisUrl() == null ? "" : cfg.basisUrl(), token);
        }
        if (cfg.demoDaten()) demo(admin);
    }

    private String name() { return cfg.adminName() == null || cfg.adminName().isBlank() ? "Admin" : cfg.adminName(); }

    private void demo(UUID admin) throws Exception {
        String sitzung = new ClassPathResource("demo/sitzung.json").getContentAsString(StandardCharsets.UTF_8);
        String vorlage = new ClassPathResource("demo/vorlage-sitzung.json").getContentAsString(StandardCharsets.UTF_8);
        UUID lups = kunden.anlegen("Luzerner Psychiatrie (LUPS)", "LUPS", null, "lups.ch", true);
        kunden.anlegen("CERENEO", "CERENEO", null, "", true);
        UUID haupt = seite(lups, null, "TERESA-Einführung 2027", absatz("Projekt-Hauptseite der TERESA-Einführung bei LUPS. Go-live am 1. April 2027, Friends & Family ab 1. März 2027."), admin);
        seite(lups, haupt, "Projektübersicht und Meilensteine", Inhalt.LEER, admin);
        UUID sitzungen = seite(lups, haupt, "Sitzungen", absatz("Protokolle der Projektsitzungen."), admin);
        seite(lups, sitzungen, "12.01.2027 Projektsitzung", sitzung, admin);
        UUID vorl = seite(lups, sitzungen, "Vorlage: Sitzungsprotokoll", vorlage, admin);
        seiten.eigenschaften(vorl, false, true);
        UUID tests = seite(lups, haupt, "Tests und Normen", absatz("Prio-2-Tests bis Q2/2027: BoSU, CTT, 5-Punkte, Corsi, VLMT, HVLT-R, WMS-R LG, SLP."), admin);
        seite(lups, tests, "VLMT: Abnahme", Inhalt.LEER, admin);
        seite(lups, haupt, "FileMaker-Migration", Inhalt.LEER, admin);
        seite(lups, haupt, "Technik und ICT", Inhalt.LEER, admin);
        seite(lups, haupt, "Entscheidprotokoll", Inhalt.LEER, admin);
        UUID intern = seite(lups, null, "Intern: Kalkulation", absatz("Nur für Ayanta sichtbar."), admin);
        seiten.eigenschaften(intern, true, false);
        log.info("Beispieldaten angelegt (LUPS, CERENEO).");
    }

    private UUID seite(UUID kunde, UUID parent, String titel, String inhalt, UUID von) {
        UUID id = seiten.anlegen(kunde, parent, titel, inhalt, false, false, von);
        aufgaben.ersetzen(id, kunde, Inhalt.aufgaben(Inhalt.lesen(inhalt)));
        seiten.version(id, titel, inhalt, von);
        return id;
    }

    private static String absatz(String t) {
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\""
                + t.replace("\"", "\\\"") + "\"}]}]}";
    }
}
