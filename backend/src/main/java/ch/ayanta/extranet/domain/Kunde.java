package ch.ayanta.extranet.domain;

import java.util.UUID;

public record Kunde(UUID id, String name, String kurz, String entraTenantId, String entraDomains, boolean lokaleKontenErlaubt) {
    public boolean hatDomain(String domain) {
        if (entraDomains == null || domain == null) return false;
        for (String d : entraDomains.split(",")) if (d.trim().equalsIgnoreCase(domain)) return true;
        return false;
    }
}
