package ch.ayanta.extranet.config;

import ch.ayanta.extranet.auth.EntraAnmeldung;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.SecurityFilterChain;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableConfigurationProperties(Einstellungen.class)
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    /**
     * Mandantenfaehige Entra-Anmeldung ("organizations"): Personen aus jedem Tenant koennen sich anmelden,
     * EntraAnmeldung prueft danach Tenant, Aussteller und App-Rolle. Nur aktiv mit EXTRANET_ENTRA_CLIENT_ID.
     */
    @Bean
    ClientRegistrationRepository clientRegistrationRepository(Einstellungen cfg, Environment env) {
        if (!cfg.entraAktiv()) {
            return id -> null;
        }
        ClientRegistration entra = ClientRegistration.withRegistrationId("entra")
                .clientId(cfg.entraClientId())
                .clientSecret(env.getProperty("EXTRANET_ENTRA_CLIENT_SECRET", ""))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "profile", "email")
                .authorizationUri("https://login.microsoftonline.com/organizations/oauth2/v2.0/authorize")
                .tokenUri("https://login.microsoftonline.com/organizations/oauth2/v2.0/token")
                .jwkSetUri("https://login.microsoftonline.com/common/discovery/v2.0/keys")
                .userNameAttributeName("oid")
                .clientName("Microsoft Entra ID")
                .build();
        return new InMemoryClientRegistrationRepository(entra);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, Einstellungen cfg, ClientRegistrationRepository repo,
                                    ObjectProvider<EntraAnmeldung> entra) throws Exception {
        http
                // Die API schuetzt sich ueber ApiFilter (Sitzung + Pflicht-Header gegen CSRF)
                .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives(
                                "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; "
                                        + "font-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; form-action 'self' https://login.microsoftonline.com"))
                        .referrerPolicy(r -> r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
                .formLogin(f -> f.disable())
                .httpBasic(b -> b.disable())
                .logout(l -> l.disable());
        if (cfg.entraAktiv()) {
            EntraAnmeldung handler = entra.getObject();
            // Eigene Anmeldeseite (React unter /login), sonst erzeugt Spring eine Standardseite
            http.oauth2Login(o -> o
                    .loginPage("/login")
                    .authorizationEndpoint(e -> e.authorizationRequestResolver(mitLoginHint(repo)))
                    .successHandler(handler)
                    .failureHandler(handler));
        }
        return http.build();
    }

    /** Reicht login_hint aus der Start-Seite an Microsoft weiter, damit die E-Mail nicht nochmals eingegeben werden muss. */
    private OAuth2AuthorizationRequestResolver mitLoginHint(ClientRegistrationRepository repo) {
        DefaultOAuth2AuthorizationRequestResolver r = new DefaultOAuth2AuthorizationRequestResolver(repo, "/oauth2/authorization");
        r.setAuthorizationRequestCustomizer(c -> {
            HttpServletRequest req = currentRequest();
            String hint = req == null ? null : req.getParameter("login_hint");
            if (hint != null && hint.matches("[^\\s<>\"]{3,200}")) {
                Map<String, Object> p = new HashMap<>();
                p.put("login_hint", hint);
                p.put("prompt", "select_account");
                c.additionalParameters(p);
            }
        });
        return r;
    }

    private static HttpServletRequest currentRequest() {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        return attrs instanceof org.springframework.web.context.request.ServletRequestAttributes s ? s.getRequest() : null;
    }
}
