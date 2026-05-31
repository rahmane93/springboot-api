package com.api.config;

import com.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * ============================================================
 *  CONFIGURATION APPLICATIVE — Beans de sécurité partagés
 * ============================================================
 *
 * Cette classe déclare les beans nécessaires à l'authentification
 * Spring Security. Elle est SÉPARÉE de SecurityConfig intentionnellement
 * pour éviter une dépendance circulaire.
 *
 * --- Pourquoi cette classe existe-t-elle ? ---
 *
 * Le problème de dépendance circulaire était :
 *
 *   JwtAuthenticationFilter
 *     └── dépend de → UserDetailsService
 *                         (déclaré dans SecurityConfig)
 *   SecurityConfig
 *     └── dépend de → JwtAuthenticationFilter
 *
 * Spring ne peut pas créer JwtAuthenticationFilter sans SecurityConfig,
 * et ne peut pas créer SecurityConfig sans JwtAuthenticationFilter → DEADLOCK.
 *
 * Solution : UserDetailsService (et ses dépendances) est extrait ici,
 * dans une classe qui ne dépend d'aucun des deux :
 *
 *   ApplicationConfig ──→ UserRepository (repository simple, pas de cycle)
 *   JwtAuthenticationFilter ──→ UserDetailsService (vient d'ApplicationConfig ✅)
 *   SecurityConfig ──→ JwtAuthenticationFilter ✅
 *                  ──→ AuthenticationProvider (vient d'ApplicationConfig ✅)
 *
 * --- @Configuration ---
 * Indique à Spring que cette classe contient des définitions de beans (@Bean).
 * Spring instancie cette classe et enregistre les méthodes @Bean dans son contexte.
 *
 * --- @RequiredArgsConstructor (Lombok) ---
 * Génère un constructeur avec les champs final comme paramètres.
 * Spring injecte UserRepository automatiquement via ce constructeur.
 */
@Configuration
@RequiredArgsConstructor
public class ApplicationConfig {

    /**
     * UserRepository est injecté par Spring (injection par constructeur).
     * final garantit que ce champ est toujours initialisé et non modifiable.
     */
    private final UserRepository userRepository;

    /**
     * Définit comment Spring Security charge un utilisateur à partir de son identifiant.
     *
     * UserDetailsService est une interface fonctionnelle avec une seule méthode :
     *   UserDetails loadUserByUsername(String username) throws UsernameNotFoundException
     *
     * Ici "username" = email (notre choix d'identifiant de connexion).
     *
     * Ce bean est appelé par Spring Security à chaque requête authentifiée
     * pour vérifier que l'utilisateur du token JWT existe toujours en base.
     *
     * L'expression lambda est une implémentation inline de l'interface :
     *   username -> { cherche dans la base, lève une exception si absent }
     *
     * @return l'implémentation de UserDetailsService (lambda)
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> userRepository.findByEmail(username)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur non trouvé : " + username));
    }

    /**
     * Définit l'algorithme de hashage des mots de passe.
     *
     * BCrypt est l'algorithme recommandé pour les mots de passe car :
     *   - Il intègre un "sel" aléatoire → deux fois le même mot de passe
     *     donnent deux hashs différents (protection contre rainbow tables)
     *   - Il est intentionnellement lent (coût configurable) →
     *     rend les attaques par force brute très coûteuses
     *   - Il n'est pas réversible (one-way hash)
     *
     * Utilisé pour :
     *   - Hasher le mot de passe à la création (UserService)
     *   - Vérifier le mot de passe lors du login (AuthenticationProvider)
     *   - Vérifier l'ancien mot de passe avant modification (UserService)
     *
     * @return une instance BCryptPasswordEncoder avec le facteur de coût par défaut (10)
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Définit le mécanisme d'authentification utilisé par Spring Security.
     *
     * DaoAuthenticationProvider est le provider standard pour une
     * authentification par email/mot de passe avec accès à une base de données.
     *
     * Son fonctionnement lors d'un login :
     *   1. Appelle userDetailsService.loadUserByUsername(email) → charge l'utilisateur
     *   2. Appelle passwordEncoder.matches(mdpSaisi, mdpHashé) → vérifie le mot de passe
     *   3. Vérifie isEnabled(), isAccountNonLocked(), etc.
     *   4. Si tout est OK → retourne un Authentication valide
     *   5. Sinon → lève BadCredentialsException ou DisabledException
     *
     * @return un AuthenticationProvider configuré avec notre UserDetailsService et PasswordEncoder
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService());
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * Expose l'AuthenticationManager de Spring Security comme bean injectable.
     *
     * L'AuthenticationManager orchestre l'authentification : il reçoit un
     * UsernamePasswordAuthenticationToken et le délègue au(x) AuthenticationProvider(s).
     *
     * Il est utilisé dans AuthService.login() :
     *   authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, mdp))
     *
     * Spring gère lui-même l'AuthenticationManager via AuthenticationConfiguration,
     * on l'expose juste comme bean pour pouvoir l'injecter ailleurs.
     *
     * @param config fourni automatiquement par Spring (injection de paramètre @Bean)
     * @return l'AuthenticationManager configuré par Spring Security
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
