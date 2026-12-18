
package org.example.creditservice.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        return http
                .csrf(csrf -> csrf.disable())

                .authorizeHttpRequests(auth -> auth

                        // Endpoints de santé accessibles sans authentification
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()

                        // Dashboard réservé au conseiller
                        .requestMatchers("/credit-requests/dashboard")
                        .hasRole("CONSEILLER")

                        // Consultation détaillée côté conseiller
                        .requestMatchers("/credit-requests/advisor/**")
                        .hasRole("CONSEILLER")

                        // Consultation de toutes les demandes réservée au conseiller
                        .requestMatchers(HttpMethod.GET, "/credit-requests")
                        .hasRole("CONSEILLER")

                        // Décision sur une demande réservée au conseiller
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/credit-requests/*/decision"
                        ).hasRole("CONSEILLER")

                        // Création d'une demande par un client
                        .requestMatchers(HttpMethod.POST, "/credit-requests")
                        .hasRole("CLIENT")

                        // Autres opérations accessibles aux clients et conseillers
                        .requestMatchers("/credit-requests/**")
                        .hasAnyRole("CLIENT", "CONSEILLER")

                        // Toute autre route nécessite une authentification
                        .anyRequest().authenticated()
                )

                // Authentification OAuth2 avec les JWT de Keycloak
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(
                                        jwtAuthenticationConverter()
                                )
                        )
                )

                .build();
    }

    /**
     * Convertit les rôles présents dans le JWT Keycloak
     * en autorités Spring Security.
     *
     * Exemple :
     * CLIENT     -> ROLE_CLIENT
     * CONSEILLER -> ROLE_CONSEILLER
     */
    @Bean
    Converter<Jwt, ? extends AbstractAuthenticationToken>
    jwtAuthenticationConverter() {

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            Object realm = jwt.getClaim("realm_access");

            if (realm instanceof Map<?, ?> map
                    && map.get("roles") instanceof Collection<?> roles) {

                return roles.stream()
                        .map(Object::toString)
                        .map(role -> (GrantedAuthority)
                                new SimpleGrantedAuthority("ROLE_" + role))
                        .toList();
            }

            return List.<GrantedAuthority>of();
        });

        return converter;
    }
}
