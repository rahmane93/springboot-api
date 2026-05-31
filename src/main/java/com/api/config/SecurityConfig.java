package com.api.config;

import com.api.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * ============================================================
 *  CONFIGURATION DE LA SÉCURITÉ HTTP
 * ============================================================
 *
 * Cette classe configure le comportement de Spring Security pour
 * toutes les requêtes HTTP entrantes. Elle répond à deux questions :
 *   1. Qui peut accéder à quoi ? (autorisations par endpoint)
 *   2. Comment l'identité est-elle vérifiée ? (filtre JWT)
 *
 * --- @Configuration ---
 * Indique à Spring que cette classe déclare des beans via @Bean.
 *
 * --- @EnableWebSecurity ---
 * Active la configuration de sécurité web de Spring Security.
 * Sans cette annotation, Spring Security ne s'applique pas.
 *
 * --- @EnableMethodSecurity ---
 * Active les annotations de sécurité au niveau des méthodes :
 *   @PreAuthorize("hasRole('ADMIN')")  → vérifié AVANT l'exécution
 *   @PostAuthorize(...)                → vérifié APRÈS l'exécution
 * Complémentaire aux règles définies dans la SecurityFilterChain.
 *
 * --- @RequiredArgsConstructor (Lombok) ---
 * Injection par constructeur des deux dépendances (pratique recommandée).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * Notre filtre JWT custom (défini dans security/JwtAuthenticationFilter.java).
     * Il sera ajouté dans la chaîne de filtres HTTP.
     */
    private final JwtAuthenticationFilter jwtAuthFilter;

    /**
     * Le provider d'authentification (défini dans ApplicationConfig).
     * Séparé ici pour éviter la dépendance circulaire (voir ApplicationConfig).
     */
    private final AuthenticationProvider authenticationProvider;

    /**
     * Configure la chaîne de filtres de sécurité HTTP.
     *
     * Spring Security fonctionne comme une chaîne de filtres (Filter Chain) :
     * chaque requête HTTP passe successivement par chaque filtre avant
     * d'atteindre le contrôleur. Chaque filtre peut laisser passer,
     * bloquer ou modifier la requête.
     *
     * On configure ici :
     *   - CSRF          → désactivé (on utilise JWT, pas les sessions)
     *   - Autorisations → qui peut accéder à quel endpoint
     *   - Sessions      → STATELESS (pas de session serveur, JWT suffit)
     *   - Filtres       → ajout de notre filtre JWT
     *
     * --- Ordre des requestMatchers ---
     * IMPORTANT : Spring évalue les règles dans l'ordre déclaré.
     * Toujours mettre les règles les plus spécifiques AVANT les génériques.
     * Ex: "/api/products/search" avant "/api/products/**"
     *
     * @param http le builder fourni par Spring pour configurer la sécurité
     * @return la SecurityFilterChain construite
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            /*
             * Désactivation de la protection CSRF (Cross-Site Request Forgery).
             *
             * CSRF est une attaque où un site malveillant envoie des requêtes
             * à votre API en utilisant la session d'un utilisateur authentifié.
             *
             * La protection CSRF repose sur un token de session → inutile
             * avec JWT car chaque requête porte son propre token d'authentification
             * dans le header Authorization, et non dans un cookie de session.
             *
             * AbstractHttpConfigurer::disable est une référence de méthode
             * équivalente à : csrf -> csrf.disable()
             */
            .csrf(AbstractHttpConfigurer::disable)

            /*
             * Définition des règles d'autorisation par endpoint.
             *
             * Principe du moindre privilège : on commence par les accès libres,
             * puis on restreint progressivement, et on verrouille tout le reste.
             */
            .authorizeHttpRequests(auth -> auth

                // ── Endpoints publics (aucune authentification requise) ──

                // Login : forcément public, c'est le point d'entrée
                .requestMatchers("/api/auth/**").permitAll()
                // Console H2 pour le développement (à retirer en production !)
                .requestMatchers("/h2-console/**").permitAll()
                // Health checks, métriques (utile pour les outils de monitoring)
                .requestMatchers("/actuator/**").permitAll()

                // ── Produits : CRUD réservé à ADMIN ──

                // POST = création → ADMIN seulement
                .requestMatchers(HttpMethod.POST, "/api/products").hasRole("ADMIN")
                // PUT = modification → ADMIN seulement
                .requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole("ADMIN")
                // DELETE = suppression (soft) → ADMIN seulement
                .requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole("ADMIN")

                // ── Produits : lecture accessible à tous les rôles ──

                // GET = lecture (liste, recherche, détail) → ADMIN ou EXPLOITANT
                // hasAnyRole() accepte plusieurs rôles (OR logique)
                .requestMatchers(HttpMethod.GET, "/api/products/**").hasAnyRole("ADMIN", "EXPLOITANT")

                // ── Utilisateurs : gestion des comptes réservée à ADMIN ──

                // POST = création d'un utilisateur → ADMIN seulement
                .requestMatchers(HttpMethod.POST, "/api/users").hasRole("ADMIN")
                // PATCH /activate = activation du compte → ADMIN seulement
                // Le '*' est un joker pour l'UUID dans le chemin
                .requestMatchers(HttpMethod.PATCH, "/api/users/*/activate").hasRole("ADMIN")

                // ── Utilisateurs : opérations sur son propre compte ──
                // L'autorisation par "propriétaire" est gérée dans UserService
                // (on vérifie que l'id dans l'URL correspond à l'utilisateur connecté)

                // PUT /profile = modification du profil → tout utilisateur authentifié
                .requestMatchers(HttpMethod.PUT, "/api/users/*/profile").authenticated()
                // PATCH /password = changement de mot de passe → tout utilisateur authentifié
                .requestMatchers(HttpMethod.PATCH, "/api/users/*/password").authenticated()

                // ── Règle de fermeture ──
                // Toute requête non couverte ci-dessus doit être authentifiée.
                // C'est un filet de sécurité pour les futurs endpoints non configurés.
                .anyRequest().authenticated()
            )

            /*
             * Politique de gestion des sessions : STATELESS.
             *
             * En mode STATELESS, Spring Security ne crée JAMAIS de session HTTP.
             * Chaque requête est autonome et doit porter son token JWT.
             *
             * Avantages :
             *   - Scalabilité horizontale (plusieurs serveurs sans partage de session)
             *   - Pas de gestion de session côté serveur
             *   - Plus simple à déployer derrière un load balancer
             */
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            /*
             * Enregistrement de notre AuthenticationProvider.
             * Spring Security l'utilisera pour valider les credentials lors du login.
             */
            .authenticationProvider(authenticationProvider)

            /*
             * Insertion de notre filtre JWT dans la chaîne.
             *
             * addFilterBefore(A, B) : exécuter le filtre A AVANT le filtre B.
             *
             * On place JwtAuthenticationFilter avant UsernamePasswordAuthenticationFilter
             * (le filtre standard de login par formulaire) pour que notre JWT soit
             * traité en premier et établisse l'authentification dans le contexte.
             *
             * Flux d'une requête authentifiée :
             *   Requête → JwtAuthenticationFilter (lit le token, authentifie)
             *           → UsernamePasswordAuthenticationFilter (ignoré si déjà authentifié)
             *           → Contrôleur
             */
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)

            /*
             * Autorise la console H2 à s'afficher dans une iframe du même domaine.
             *
             * Par défaut, Spring Security bloque les iframes (protection clickjacking).
             * H2 console utilise des frames → on assouplit la règle pour le même domaine.
             * À désactiver en production où H2 n'est pas utilisé.
             */
            .headers(h -> h.frameOptions(f -> f.sameOrigin()));

        return http.build();
    }
}
