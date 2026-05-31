package com.api.service;

import com.api.dto.AuthDto;
import com.api.entity.User;
import com.api.repository.UserRepository;
import com.api.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * ============================================================
 *  SERVICE D'AUTHENTIFICATION — Gestion du login
 * ============================================================
 *
 * Ce service orchestre le processus de connexion d'un utilisateur.
 * Il fait le lien entre le contrôleur (HTTP), Spring Security
 * (vérification des credentials) et le JwtService (génération du token).
 *
 * --- Couche Service (rappel architecture) ---
 * Dans l'architecture en couches :
 *   Controller → Service → Repository → Base de données
 *
 * Le Service contient la LOGIQUE MÉTIER. Ici : vérifier les credentials
 * et retourner un token JWT si valides.
 *
 * --- @Service ---
 * Variante sémantique de @Component, indique explicitement que cette classe
 * contient de la logique métier. Spring la détecte et l'instancie.
 *
 * --- @RequiredArgsConstructor ---
 * Lombok génère un constructeur avec les 3 dépendances (final fields).
 * Spring injecte les beans correspondants via ce constructeur.
 * C'est l'injection par constructeur, recommandée pour la testabilité.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    /**
     * Orchestre l'authentification : délègue aux AuthenticationProvider configurés.
     * Ici il utilise DaoAuthenticationProvider (défini dans ApplicationConfig)
     * qui vérifie email + mot de passe BCrypt contre la base de données.
     */
    private final AuthenticationManager authenticationManager;

    /** Génère et valide les tokens JWT */
    private final JwtService jwtService;

    /**
     * Accès direct à la base pour récupérer les informations du User
     * après authentification (rôle, email...) pour construire la réponse.
     */
    private final UserRepository userRepository;

    /**
     * Authentifie un utilisateur et retourne un token JWT.
     *
     * --- Déroulement détaillé ---
     *
     * 1. On crée un UsernamePasswordAuthenticationToken "non authentifié"
     *    (credentials fournis, mais pas encore vérifiés).
     *
     * 2. authenticationManager.authenticate() délègue à DaoAuthenticationProvider :
     *    a. Charge l'utilisateur via userDetailsService.loadUserByUsername(email)
     *    b. Vérifie le mot de passe : passwordEncoder.matches(fourni, hashé)
     *    c. Vérifie isEnabled() et isAccountNonLocked()
     *    d. Si tout est OK → retourne un Authentication "authentifié"
     *       Sinon → lève BadCredentialsException ou DisabledException
     *       (interceptées par GlobalExceptionHandler → 401)
     *
     * 3. On cast le principal (résultat de l'auth) en notre entité User
     *    car c'est ce que retourne notre UserDetailsService.
     *
     * 4. On génère un JWT signé contenant l'email et le rôle.
     *
     * 5. On retourne le DTO de réponse avec le token et les infos de base.
     *
     * @param request contient l'email et le mot de passe saisis par l'utilisateur
     * @return le token JWT + informations utilisateur
     */
    public AuthDto.LoginResponse login(AuthDto.LoginRequest request) {

        /*
         * Tentative d'authentification.
         * Si les credentials sont incorrects, une exception est levée ici
         * et remontée jusqu'à GlobalExceptionHandler → réponse 401.
         *
         * UsernamePasswordAuthenticationToken(email, motDePasse) crée
         * un token d'authentification "en attente de vérification".
         */
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getMotDePasse()
                )
        );

        /*
         * auth.getPrincipal() retourne l'objet UserDetails chargé pendant
         * l'authentification. On le caste en User (notre entité) car c'est
         * ce que notre UserDetailsService retourne.
         *
         * Ce cast est sûr : si l'auth a réussi, le principal est forcément
         * notre User (c'est notre UserDetailsService qui l'a chargé).
         */
        User user = (User) auth.getPrincipal();

        // Génération du token JWT signé pour cet utilisateur
        String token = jwtService.generateToken(user);

        // Construction de la réponse avec le token et les infos publiques
        return new AuthDto.LoginResponse(token, user.getEmail(), user.getRole().name());
    }
}
