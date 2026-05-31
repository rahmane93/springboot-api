package com.api.controller;

import com.api.dto.ApiResponse;
import com.api.dto.AuthDto;
import com.api.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * ============================================================
 *  CONTRÔLEUR D'AUTHENTIFICATION
 * ============================================================
 *
 * Un contrôleur est la "porte d'entrée" HTTP de l'application.
 * Son rôle est limité à :
 *   1. Recevoir la requête HTTP
 *   2. Valider le format des données d'entrée (@Valid)
 *   3. Déléguer au service (la vraie logique)
 *   4. Retourner la réponse HTTP avec le bon code de statut
 *
 * Un contrôleur ne doit PAS contenir de logique métier.
 * Toute décision (ex: vérifier si l'email existe) appartient au service.
 *
 * --- @RestController ---
 * Combinaison de @Controller + @ResponseBody.
 *   - @Controller     → déclare ce bean comme contrôleur Spring MVC
 *   - @ResponseBody   → sérialise automatiquement les retours en JSON
 *                       (grâce à Jackson configuré par Spring Boot)
 *
 * --- @RequestMapping("/api/auth") ---
 * Préfixe commun à tous les endpoints de ce contrôleur.
 * Chaque méthode n'a qu'à déclarer le suffixe de son chemin.
 *
 * --- @RequiredArgsConstructor ---
 * Injection du service par constructeur (recommandé pour la testabilité).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * POST /api/auth/login — Authentification et obtention d'un token JWT.
     *
     * Cet endpoint est public (configuré dans SecurityConfig avec .permitAll()).
     * C'est le seul point d'entrée sans authentification préalable.
     *
     * --- @PostMapping("/login") ---
     * Mappe les requêtes HTTP POST sur "/api/auth/login" vers cette méthode.
     *
     * --- ResponseEntity<ApiResponse<AuthDto.LoginResponse>> ---
     * Double enveloppe du type de retour :
     *   - ResponseEntity : permet de contrôler le code HTTP (200, 201, 400...)
     *   - ApiResponse    : notre wrapper unifié { success, message, data, timestamp }
     *   - LoginResponse  : les données concrètes (token, email, role)
     *
     * --- @Valid ---
     * Déclenche la validation des contraintes Jakarta sur le DTO :
     *   @NotBlank, @Email... dans AuthDto.LoginRequest.
     * Si une contrainte est violée, Spring lève MethodArgumentNotValidException
     * AVANT d'entrer dans cette méthode → GlobalExceptionHandler renvoie un 400.
     *
     * --- @RequestBody ---
     * Indique à Spring de désérialiser le corps JSON de la requête
     * en objet AuthDto.LoginRequest (Jackson s'en charge).
     *
     * Exemple de requête :
     *   POST /api/auth/login
     *   Content-Type: application/json
     *   { "email": "admin@api.com", "motDePasse": "Admin1234!" }
     *
     * Exemple de réponse (200 OK) :
     *   {
     *     "success": true,
     *     "message": "Connexion réussie",
     *     "data": {
     *       "token": "eyJ...",
     *       "type": "Bearer",
     *       "email": "admin@api.com",
     *       "role": "ADMIN"
     *     },
     *     "timestamp": "2024-01-15T10:30:00"
     *   }
     *
     * @param request les credentials (email + mot de passe)
     * @return 200 OK avec le token JWT si les credentials sont valides
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthDto.LoginResponse>> login(
            @Valid @RequestBody AuthDto.LoginRequest request) {

        // Délégation totale au service. Le contrôleur ne vérifie rien lui-même.
        AuthDto.LoginResponse loginResponse = authService.login(request);

        // ResponseEntity.ok() → code HTTP 200, corps = ApiResponse avec token
        return ResponseEntity.ok(ApiResponse.success("Connexion réussie", loginResponse));
    }
}
