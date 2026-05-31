package com.api.dto;

import com.api.enums.Role;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ============================================================
 *  DTOs UTILISATEUR — Entrées et sorties de l'API utilisateurs
 * ============================================================
 *
 * Quatre DTOs couvrent les différentes opérations sur les utilisateurs :
 *
 *   Flux entrant (Client → Serveur) :
 *     - CreateRequest        → création par l'ADMIN
 *     - UpdateProfileRequest → modification du profil par le propriétaire
 *     - ChangePasswordRequest → changement de mot de passe
 *
 *   Flux sortant (Serveur → Client) :
 *     - Response             → données de l'utilisateur (sans mot de passe)
 *
 * Le principe clé : le mot de passe n'est JAMAIS inclus dans les réponses.
 */
public class UserDto {

    /**
     * Données pour créer un utilisateur (opération ADMIN uniquement).
     *
     * Corps JSON attendu :
     * {
     *   "nom": "Martin",
     *   "prenom": "Sophie",
     *   "email": "sophie.martin@example.com",
     *   "motDePasse": "MotDePasse1!",
     *   "role": "EXPLOITANT"
     * }
     *
     * Le compte créé sera INACTIF. L'ADMIN doit ensuite l'activer
     * via PATCH /users/{id}/activate.
     */
    @Data
    public static class CreateRequest {

        @NotBlank(message = "Le nom est obligatoire")
        private String nom;

        @NotBlank(message = "Le prénom est obligatoire")
        private String prenom;

        /**
         * @Email vérifie le format de l'adresse email.
         * @NotBlank vérifie qu'il n'est pas vide.
         * Les deux annotations peuvent être combinées sur le même champ.
         */
        @NotBlank
        @Email(message = "Email invalide")
        private String email;

        /**
         * @Size(min = 8) impose une longueur minimale de 8 caractères.
         * Ce mot de passe sera hashé (BCrypt) avant d'être stocké en base.
         * Il ne sera donc jamais stocké en clair, même en base de données.
         */
        @NotBlank
        @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
        private String motDePasse;

        /**
         * @NotNull vérifie que le rôle est bien fourni.
         * Le rôle doit être exactement "ADMIN" ou "EXPLOITANT"
         * (les valeurs de l'enum Role). Jackson lèvera une erreur
         * si une autre valeur est envoyée.
         */
        @NotNull(message = "Le rôle est obligatoire")
        private Role role;
    }

    /**
     * Données pour mettre à jour le profil (nom et prénom uniquement).
     *
     * Seul le propriétaire du compte peut modifier son profil.
     * On ne permet pas de modifier l'email ou le rôle ici,
     * car cela nécessiterait des vérifications supplémentaires
     * (unicité de l'email, autorisation de changement de rôle...).
     *
     * Corps JSON attendu :
     * {
     *   "nom": "Martin",
     *   "prenom": "Sophie-Marie"
     * }
     */
    @Data
    public static class UpdateProfileRequest {

        @NotBlank(message = "Le nom est obligatoire")
        private String nom;

        @NotBlank(message = "Le prénom est obligatoire")
        private String prenom;
    }

    /**
     * Données pour changer le mot de passe.
     *
     * On demande l'ancien mot de passe pour deux raisons :
     *   1. Sécurité : si quelqu'un vole le token JWT, il ne peut pas
     *      changer le mot de passe sans connaître l'ancien.
     *   2. Traçabilité : confirme que c'est bien le propriétaire du compte.
     *
     * Corps JSON attendu :
     * {
     *   "ancienMotDePasse": "MotDePasse1!",
     *   "nouveauMotDePasse": "NouveauMDP2!"
     * }
     */
    @Data
    public static class ChangePasswordRequest {

        /** L'ancien mot de passe est vérifié dans UserService avant le changement */
        @NotBlank
        private String ancienMotDePasse;

        @NotBlank
        @Size(min = 8, message = "Le nouveau mot de passe doit contenir au moins 8 caractères")
        private String nouveauMotDePasse;
    }

    /**
     * Représentation d'un utilisateur dans les réponses API.
     *
     * Points importants :
     *   - Pas de "motDePasse" → jamais exposé, même hashé
     *   - "role" est une String (pas l'enum) pour plus de flexibilité JSON
     *   - "actif" informe le client de l'état du compte
     *
     * JSON retourné :
     * {
     *   "id": "550e8400-...",
     *   "nom": "Martin",
     *   "prenom": "Sophie",
     *   "email": "sophie.martin@example.com",
     *   "role": "EXPLOITANT",
     *   "actif": true,
     *   "createdAt": "2024-01-15T10:30:00",
     *   "updatedAt": null
     * }
     */
    @Data
    public static class Response {
        private UUID id;
        private String nom;
        private String prenom;
        private String email;
        private String role;
        private boolean actif;
        private LocalDateTime createdAt;
        /** null si le profil n'a jamais été modifié */
        private LocalDateTime updatedAt;
    }
}
