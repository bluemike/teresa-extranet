package ch.ayanta.extranet.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

/**
 * extranet.* Einstellungen (Umgebungsvariablen EXTRANET_...).
 *
 * @param entraClientId    App-Registrierung (mandantenfaehig) im Ayanta-Tenant; leer = Entra-Anmeldung aus
 * @param ayantaTenantId   Tenant-ID von Ayanta: Personen daraus werden als Ayanta-Mitarbeitende angelegt
 * @param ayantaDomains    E-Mail-Domains von Ayanta, z.B. "ayanta.ch"
 * @param adminEmail       erste Admin-Person, wird beim ersten Start angelegt
 * @param demoDaten        Beispieldaten (LUPS, CERENEO) beim ersten Start anlegen
 * @param mailAbsender     Postfach fuer den Versand ueber Microsoft Graph (z.B. extranet@ayanta.ch); leer = kein Versand
 * @param mailVerzoegerungMinuten so lange nach der letzten Aenderung warten, bevor gemeldet wird (Autosave buendeln)
 */
@ConfigurationProperties(prefix = "extranet")
public record Einstellungen(String entraClientId, String ayantaTenantId, String ayantaDomains,
                            String adminEmail, String adminName, boolean demoDaten, String basisUrl,
                            String mailAbsender, int mailVerzoegerungMinuten) {

    public boolean entraAktiv() { return entraClientId != null && !entraClientId.isBlank(); }

    public boolean mailAktiv() { return entraAktiv() && mailAbsender != null && !mailAbsender.isBlank(); }

    public List<String> ayantaDomainListe() {
        return ayantaDomains == null ? List.of()
                : Arrays.stream(ayantaDomains.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
