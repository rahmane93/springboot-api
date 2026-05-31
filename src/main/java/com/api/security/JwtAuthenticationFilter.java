package com.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * ============================================================
 *  FILTRE D'AUTHENTIFICATION JWT
 * ============================================================
 *
 * Ce filtre est le gardien de toutes les requêtes entrantes.
 * Il s'intercale dans la chaîne de filtres HTTP de Spring Security
 * et vérifie la présence et la validité d'un token JWT.
 *
 * --- OncePerRequestFilter ---
 * Spring garantit que ce filtre n'est exécuté qu'UNE SEULE FOIS
 * par requête HTTP, même si la requête traverse plusieurs dispatchers
 * internes (ex: forward, include). C'est la base recommandée pour
 * les filtres de sécurité.
 *
 * --- Flux d'une requête typique ---
 *
 *  Client                     Filtre JWT                  Spring Security
 *    │                            │                              │
 *    │── GET /api/products ──────▶│                              │
 *    │   Authorization: Bearer X  │                              │
 *    │                            │ 1. Extrait le token "X"      │
 *    │                            │ 2. Extrait l'email du token  │
 *    │                            │ 3. Charge l'utilisateur      │
 *    │                            │ 4. Valide token + user       │
 *    │                            │ 5. Authentifie dans le contexte
 *    │                            │──────────────────────────────▶
 *    │                            │                    6. Vérifie les droits
 *    │◀──────────────────────────────────────────────────────────│
 *    │   200 OK + données         │                              │
 *
 * Si l'étape 4 échoue (token invalide ou expiré), on laisse
 * passer sans authentifier → Spring Security rejettera la requête
 * avec une 401 Unauthorized à l'étape 6.
 *
 * --- SecurityContextHolder ---
 * C'est le registre thread-local de Spring Security.
 * Stocker l'Authentication ici rend l'utilisateur "connu" de Spring
 * pour toute la durée de traitement de la requête (dans le même thread).
 * Il est automatiquement vidé après la réponse.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Service qui sait lire, parser et valider les tokens JWT */
    private final JwtService jwtService;

    /** Service qui charge un utilisateur depuis la base de données par son email */
    private final UserDetailsService userDetailsService;

    /**
     * Logique principale du filtre, exécutée pour chaque requête HTTP.
     *
     * @param request     la requête HTTP entrante
     * @param response    la réponse HTTP (modifiable si besoin)
     * @param filterChain la suite de la chaîne de filtres à appeler
     *
     * @NonNull indique à Spring (et aux outils d'analyse) que ces paramètres
     * ne seront jamais null, évitant des avertissements de null-safety.
     */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // ── Étape 1 : Lire le header Authorization ──────────────────────────
        // Standard HTTP : Authorization: Bearer <token>
        final String authHeader = request.getHeader("Authorization");

        /*
         * Si le header est absent ou ne commence pas par "Bearer ",
         * ce n'est pas une requête avec JWT (peut-être une route publique).
         * On transmet simplement la requête au filtre suivant sans toucher
         * au contexte de sécurité. Spring Security rejettera si nécessaire.
         */
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return; // IMPORTANT : return pour ne pas exécuter le reste du filtre
        }

        // ── Étape 2 : Extraire le token JWT ─────────────────────────────────
        // On coupe la chaîne après "Bearer " (7 caractères)
        // "Bearer eyJhbGci..." → "eyJhbGci..."
        final String jwt = authHeader.substring(7);

        try {
            // ── Étape 3 : Extraire l'email du token ─────────────────────────
            // jwtService parse le token et lit le claim "sub" (subject = email)
            final String userEmail = jwtService.extractUsername(jwt);

            /*
             * Double condition avant de charger l'utilisateur :
             *
             * 1. userEmail != null → le token contient bien un email
             *
             * 2. getAuthentication() == null → l'utilisateur n'est pas encore
             *    authentifié dans ce thread (évite de recharger inutilement
             *    depuis la base si déjà traité par un filtre précédent)
             */
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                // ── Étape 4 : Charger l'utilisateur depuis la base de données ──
                // Cela vérifie aussi que le compte existe toujours et est actif
                UserDetails userDetails = this.userDetailsService.loadUserByUsername(userEmail);

                // ── Étape 5 : Valider le token contre l'utilisateur chargé ───
                // Vérifie : email cohérent + token non expiré
                if (jwtService.isTokenValid(jwt, userDetails)) {

                    /*
                     * ── Étape 6 : Créer et enregistrer l'authentification ───
                     *
                     * UsernamePasswordAuthenticationToken représente un utilisateur
                     * authentifié dans Spring Security. Ses 3 paramètres :
                     *   1. principal    → l'objet UserDetails (qui est-il ?)
                     *   2. credentials  → null (le mot de passe, inutile après auth)
                     *   3. authorities  → ses rôles/droits (ROLE_ADMIN, etc.)
                     */
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,                         // credentials null après authentification
                                    userDetails.getAuthorities()  // ses droits extraits de l'entité User
                            );

                    /*
                     * Enrichit l'authentification avec les détails de la requête
                     * (adresse IP, session ID...). Utile pour les logs de sécurité
                     * et l'audit, même si on ne les utilise pas directement ici.
                     */
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    /*
                     * Stocke l'authentification dans le SecurityContext du thread courant.
                     * À partir de ce moment, Spring Security "connaît" l'utilisateur
                     * pour toute la durée de traitement de cette requête.
                     *
                     * Les annotations @PreAuthorize et les règles de SecurityConfig
                     * consulteront ce contexte pour autoriser ou bloquer l'accès.
                     */
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }

        } catch (Exception e) {
            /*
             * En cas d'erreur (token malformé, signature invalide, expiré...),
             * on log un avertissement MAIS on ne bloque pas la requête ici.
             * On laisse Spring Security la rejeter avec une 401 proprement.
             *
             * On ne log pas en ERROR car c'est un comportement attendu
             * (token expiré, tentative avec un faux token...).
             */
            log.warn("JWT invalide ou expiré : {}", e.getMessage());
        }

        /*
         * Transmission au filtre suivant dans la chaîne, qu'il y ait eu
         * authentification ou non. Spring Security gérera le reste.
         *
         * Si aucune authentification n'a été établie et que la route
         * requiert une authentification → Spring répondra 401 automatiquement.
         */
        filterChain.doFilter(request, response);
    }
}
