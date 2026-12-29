# Deployment auf Azure (Vorschlag)

Ziel: `https://extranet.ayanta.ch`, Region Switzerland North, in einer neuen, neutralen Umgebung `cae-ayanta`
(die alte digTwin-Umgebung wird nicht mehr verwendet; Azure erlaubt kein Umbenennen).

| Baustein | Wahl | Kosten ca. pro Monat |
|---|---|---|
| App | Azure Container App `ca-teresa-extranet` in der Umgebung `cae-ayanta`, 0.5 vCPU / 1 GiB, genau 1 Instanz | CHF 15 bis 25 |
| Datenbank | Azure Database for PostgreSQL Flexible Server, Burstable B1ms, 32 GB, Backup 7 Tage | CHF 15 bis 20 |
| Image | neue Registry `acrayanta` (Basic) | ca. CHF 5 |
| Umgebung | Container Apps Environment `cae-ayanta` (Consumption, ohne Grundgebühr) | 0 |
| Zertifikat | Managed Certificate von Container Apps | 0 |

Total etwa CHF 35 bis 55. Alles bleibt in der Schweiz.

Hinweis: Die Sitzungen liegen im Speicher der App. Darum genau 1 Instanz (min = max = 1). Für mehr Instanzen
später Spring Session JDBC ergänzen.

## 1. Ressourcengruppe, Umgebung, Registry und Datenbank

```sh
az group create -n rg-ayanta-apps -l switzerlandnorth
az containerapp env create -g rg-ayanta-apps -n cae-ayanta -l switzerlandnorth
az acr create -g rg-ayanta-apps -n acrayanta --sku Basic --admin-enabled false

az group create -n rg-teresa-extranet -l switzerlandnorth

az postgres flexible-server create -g rg-teresa-extranet -n psql-teresa-extranet \
  -l switzerlandnorth --tier Burstable --sku-name Standard_B1ms --storage-size 32 \
  --version 16 --admin-user extranetadmin --admin-password '<starkes-passwort>' \
  --public-access 0.0.0.0 --backup-retention 7

az postgres flexible-server db create -g rg-teresa-extranet -s psql-teresa-extranet -d extranet
```

`--public-access 0.0.0.0` erlaubt nur Azure-interne Zugriffe. Später lässt sich das auf ein VNet umstellen.

## 2. Image bauen

```sh
az acr build -r acrayanta -t teresa-extranet:v1 .
```

## 3. Entra-App registrieren (einmal, im Ayanta-Tenant)

1. Entra Admin Center, App-Registrierungen, Neu: Name «TERESA Extranet»,
   Kontotypen «Konten in einem beliebigen Organisationsverzeichnis (mehrinstanzenfähig)».
2. Umleitungs-URI (Web): `https://extranet.ayanta.ch/login/oauth2/code/entra`
3. App-Rollen anlegen (zulässig für Benutzer/Gruppen):
   `Extranet.Editor` (Bearbeiten) und `Extranet.Leser` (Lesen).
4. Unternehmensanwendungen, «TERESA Extranet», Eigenschaften: «Zuweisung erforderlich» = Ja.
   Benutzer und Gruppen: Ayanta-Mitarbeitende mit `Extranet.Editor` zuweisen.
5. Zertifikate und Geheimnisse: neuen geheimen Clientschlüssel anlegen (24 Monate, Ablauf notieren).
6. Notieren: Anwendungs-ID (Client-ID), Verzeichnis-ID (Tenant-ID), Geheimnis.

Für einen Kunden mit Entra (z.B. LUPS): Die Kunden-IT erteilt die Admin-Zustimmung über
`https://login.microsoftonline.com/<tenant-id-kunde>/adminconsent?client_id=<client-id>`,
setzt in ihrer Unternehmensanwendung «Zuweisung erforderlich» und weist Personen oder Gruppen die Rollen zu.
Danach in der Extranet-Verwaltung beim Kunden die Tenant-ID und die E-Mail-Domain eintragen.

## 4. Container App anlegen

```sh
ENV_ID=$(az containerapp env list --query "[?name=='cae-ayanta'].id" -o tsv)

az containerapp create -g rg-teresa-extranet -n ca-teresa-extranet --environment "$ENV_ID" \
  --image acrayanta.azurecr.io/teresa-extranet:v1 --registry-server acrayanta.azurecr.io \
  --target-port 8080 --ingress external --min-replicas 1 --max-replicas 1 --cpu 0.5 --memory 1Gi \
  --secrets db-pass='<starkes-passwort>' entra-secret='<geheimnis>' \
  --env-vars \
    DATABASE_URL='jdbc:postgresql://psql-teresa-extranet.postgres.database.azure.com:5432/extranet?sslmode=require' \
    DATABASE_USER=extranetadmin DATABASE_PASSWORD=secretref:db-pass \
    EXTRANET_BASIS_URL=https://extranet.ayanta.ch \
    EXTRANET_AYANTA_DOMAINS=ayanta.ch \
    EXTRANET_AYANTA_TENANT_ID='<tenant-id-ayanta>' \
    EXTRANET_ENTRA_CLIENT_ID='<client-id>' EXTRANET_ENTRA_CLIENT_SECRET=secretref:entra-secret \
    EXTRANET_ADMIN_EMAIL='<admin@ayanta.ch>' EXTRANET_ADMIN_NAME='<Vorname Nachname>'
```

Health: `https://<fqdn>/actuator/health` muss `UP` liefern. Liveness- und Readiness-Probe können auf
`/actuator/health/liveness` und `/actuator/health/readiness` zeigen.

## 5. Eigene Domain

DNS für ayanta.ch liegt bei Metanet. Dort zwei Einträge ergänzen:

| Typ | Name | Wert |
|---|---|---|
| CNAME | `extranet` | FQDN der Container App (`az containerapp show ... --query properties.configuration.ingress.fqdn`) |
| TXT | `asuid.extranet` | Verifizierungs-ID der neuen Umgebung (`az containerapp env show -n cae-ayanta -g rg-ayanta-apps --query properties.customDomainConfiguration.customDomainVerificationId`) |

```sh
az containerapp hostname add -g rg-teresa-extranet -n ca-teresa-extranet --hostname extranet.ayanta.ch
az containerapp hostname bind -g rg-teresa-extranet -n ca-teresa-extranet --hostname extranet.ayanta.ch \
  --environment "$ENV_ID" --validation-method CNAME
```

Die bestehenden Einträge für teresa, www und asuid bleiben unverändert, solange die Websites noch in cae-digtwin laufen.
Ziehen sie später nach cae-ayanta um, ändern sich die A-Records (neue statische IP) und die asuid-Werte.

## 5b. E-Mail-Versand (Einladungen, Benachrichtigungen)

1. Microsoft 365 Admin Center: freigegebenes Postfach `extranet@ayanta.ch` anlegen (Anzeigename «TERESA Extranet», keine Lizenz nötig).
2. Der Entra-App «TERESA Extranet» das Senden **nur aus diesem Postfach** erlauben, mit RBAC für Anwendungen in Exchange Online
   (keine mandantenweite Graph-Berechtigung Mail.Send erteilen):

```powershell
Connect-ExchangeOnline
New-ServicePrincipal -AppId <client-id> -ObjectId <objekt-id-des-service-principals> -DisplayName "TERESA Extranet"
New-ManagementScope -Name "Extranet-Postfach" -RecipientRestrictionFilter "PrimarySmtpAddress -eq 'extranet@ayanta.ch'"
New-ManagementRoleAssignment -App <client-id> -Role "Application Mail.Send" -CustomResourceScope "Extranet-Postfach"
Test-ServicePrincipalAuthorization -Identity <client-id> -Resource extranet@ayanta.ch
```

3. In der Container App `EXTRANET_MAIL_ABSENDER=extranet@ayanta.ch` setzen. Der Versand nutzt Client-ID und Secret der Entra-App.

## 6. Aktualisieren

```sh
az acr build -r acrayanta -t teresa-extranet:v2 .
az containerapp update -g rg-teresa-extranet -n ca-teresa-extranet --image acrayanta.azurecr.io/teresa-extranet:v2
```

Flyway migriert die Datenbank beim Start. Rollback: vorheriges Image-Tag setzen (Migrationen sind nur additiv).

## Vor dem Echtbetrieb prüfen

* Beispieldaten aus (`EXTRANET_DEMO_DATEN` nicht setzen).
* Ablauf des Entra-Geheimnisses im Kalender.
* Datenschutzhinweis und AVV-Bezug für Kunden (keine Patientendaten im Extranet).
* E-Mail-Versand für Einladungen (z.B. über Microsoft Graph aus einem Ayanta-Postfach), statt Link manuell weiterzugeben.
