package com.api.controller;

import com.api.dto.ApiResponse;
import com.api.dto.UserDto;
import com.api.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * ============================================================
 *  CONTRÔLEUR UTILISATEUR — Endpoints REST de gestion des utilisateurs
 * ============================================================
 *
 * Ce contrôleur gère le cycle de vie des comptes utilisateurs.
 * Il illustre deux niveaux de contrôle d'accès combinés :
 *
 *   1. Contrôle par rôle (ADMIN/EXPLOITANT) :
 *      Via @PreAuthorize ou les règles de SecurityConfig.
 *      "Seul ADMIN peut créer un compte."
 *
 *   2. Contrôle par propriété (ownership) :
 *      Via UserService.checkOwnership().
 *      "Seul le propriétaire peut modifier son propre profil."
 *
 * --- @AuthenticationPrincipal ---
 * Annotation Spring Security qui injecte directement l'utilisateur
 * authentifié dans les paramètres de la méthode.
 *
 * À chaque requête authentifiée, Spring Security stocke l'utilisateur
 * dans le SecurityContextHolder (fait par JwtAuthenticationFilter).
 * @AuthenticationPrincipal extrait cet utilisateur et l'injecte
 * sans qu'on ait à appeler SecurityContextHolder.getContext() manuellement.
 *
 * On reçoit un UserDetails (interface) dont on utilise getUsername()
 * pour obtenir l'email de l'utilisateur connecté.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * POST /api/users — Création d'un compte utilisateur.
     *
     * Réservé à l'ADMIN. Le compte créé est INACTIF par défaut :
     * l'ADMIN doit ensuite l'activer via PATCH /users/{id}/activate.
     *
     * Retourne 201 Created avec le profil du compte créé.
     * Le mot de passe N'EST PAS inclus dans la réponse.
     *
     * @param request données du nouveau compte (nom, prénom, email, mot de passe, rôle)
     * @return 201 Created + profil de l'utilisateur créé
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto.Response>> createUser(
            @Valid @RequestBody UserDto.CreateRequest request) {

        UserDto.Response response = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Utilisateur créé avec succès", response));
    }

    /**
     * PATCH /api/users/{id}/activate — Activation d'un compte.
     *
     * PATCH (et non PUT) car on ne modifie qu'un seul champ : "actif".
     * PUT serait utilisé pour remplacer la ressource entière.
     *
     * Après activation, l'utilisateur peut se connecter via POST /auth/login.
     * Avant activation, toute tentative de connexion retourne une 401
     * avec le message "Compte inactif".
     *
     * @param id UUID du compte à activer (depuis l'URL)
     * @return 200 OK + profil mis à jour avec actif = true
     */
    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto.Response>> activateUser(@PathVariable UUID id) {
        UserDto.Response response = userService.activateUser(id);
        return ResponseEntity.ok(ApiResponse.success("Compte activé avec succès", response));
    }

    /**
     * PUT /api/users/{id}/profile — Mise à jour du profil (nom, prénom).
     *
     * Accessible à tout utilisateur authentifié, MAIS uniquement sur son
     * propre compte. Le contrôle de propriété est fait dans UserService.
     *
     * --- Pourquoi pas @PreAuthorize ici ? ---
     * La vérification "est-ce son propre compte ?" ne se fait pas sur le rôle
     * mais sur l'identité. @PreAuthorize gère les rôles.
     * La logique de propriété (id cible = id utilisateur connecté) doit
     * vivre dans le service car elle nécessite d'accéder aux données.
     *
     * --- @AuthenticationPrincipal UserDetails currentUser ---
     * Spring injecte automatiquement l'utilisateur connecté depuis le SecurityContext.
     * On passe son email au service pour le contrôle de propriété.
     *
     * Flux complet :
     *   JwtAuthenticationFilter → stocke l'utilisateur dans SecurityContextHolder
     *   @AuthenticationPrincipal → extrait cet utilisateur et l'injecte ici
     *   currentUser.getUsername() → retourne l'email (notre "username")
     *   userService.updateProfile() → vérifie que l'email correspond à l'id cible
     *
     * @param id          UUID du compte à modifier (depuis l'URL)
     * @param request     nouveaux nom et prénom
     * @param currentUser l'utilisateur actuellement connecté (injecté par Spring)
     * @return 200 OK + profil mis à jour
     */
    @PutMapping("/{id}/profile")
    public ResponseEntity<ApiResponse<UserDto.Response>> updateProfile(
            @PathVariable UUID id,
            @Valid @RequestBody UserDto.UpdateProfileRequest request,
            @AuthenticationPrincipal UserDetails currentUser) {

        // currentUser.getUsername() retourne l'email (implémenté dans User.getUsername())
        UserDto.Response response = userService.updateProfile(id, request, currentUser.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Profil mis à jour", response));
    }

    /**
     * PATCH /api/users/{id}/password — Changement de mot de passe.
     *
     * Accessible à tout utilisateur authentifié, uniquement sur son propre compte.
     * Exige la saisie de l'ancien mot de passe (sécurité renforcée).
     *
     * Retourne ApiResponse<Void> car il n'y a pas de données à retourner :
     * on ne renvoie pas le nouveau mot de passe (hashé ou non), juste une confirmation.
     *
     * Si l'opération réussit → 200 OK + message.
     * Si l'ancien mot de passe est incorrect → 400 Bad Request (BusinessException).
     * Si ce n'est pas son compte → 403 Forbidden (AccessDeniedException).
     *
     * @param id          UUID du compte (depuis l'URL)
     * @param request     ancien et nouveau mot de passe
     * @param currentUser l'utilisateur connecté (pour le contrôle de propriété)
     * @return 200 OK + message de confirmation
     */
    @PatchMapping("/{id}/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @PathVariable UUID id,
            @Valid @RequestBody UserDto.ChangePasswordRequest request,
            @AuthenticationPrincipal UserDetails currentUser) {

        userService.changePassword(id, request, currentUser.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Mot de passe modifié avec succès"));
    }
}
