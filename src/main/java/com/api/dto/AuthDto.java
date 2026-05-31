package com.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * ============================================================
 *  DTOs D'AUTHENTIFICATION
 * ============================================================
 *
 * DTO = Data Transfer Object
 * Un DTO est un objet dont le seul rôle est de transporter des données
 * entre le client (navigateur/Postman) et le serveur.
 *
 * --- Pourquoi des DTOs et pas directement les entités ? ---
 *
 * Si on exposait l'entité User directement dans l'API :
 *   - Le mot de passe hashé serait visible dans les réponses JSON
 *   - L'API serait couplée au modèle de base de données
 *   - Un changement de structure en base impacterait directement l'API
 *
 * Avec des DTOs :
 *   - On choisit exactement quels champs exposer (pas de motDePasse en sortie)
 *   - On peut valider les données entrantes avec des annotations Jakarta
 *   - Le modèle de base et le contrat API évoluent indépendamment
 *
 * --- Classes statiques imbriquées ---
 *
 * On regroupe les DTOs liés à l'authentification dans une classe parente "AuthDto".
 * Cela évite de créer plusieurs fichiers (LoginRequest.java, LoginResponse.java...)
 * et rend les dépendances évidentes à la lecture.
 */
public class AuthDto {

    /**
     * Corps de la requête POST /api/auth/login.
     *
     * Ce que le client envoie :
     * {
     *   "email": "admin@api.com",
     *   "motDePasse": "Admin1234!"
     * }
     *
     * @Data (Lombok) génère automatiquement :
     *   - les getters et setters
     *   - toString(), equals(), hashCode()
     *
     * Les annotations de validation Jakarta sont vérifiées par Spring
     * grâce à @Valid dans le contrôleur. Si une contrainte est violée,
     * Spring renvoie automatiquement une 400 Bad Request.
     */
    @Data
    public static class LoginRequest {

        /** L'email doit être non vide ET avoir un format valide (xxx@yyy.zzz) */
        @NotBlank
        @Email
        private String email;

        /** Le mot de passe doit être non vide. Pas de contrainte de format ici
         *  car c'est une saisie, pas une création. */
        @NotBlank
        private String motDePasse;
    }

    /**
     * Corps de la réponse après un login réussi.
     *
     * Ce que le serveur renvoie au client :
     * {
     *   "token": "eyJhbGci...",
     *   "type": "Bearer",
     *   "email": "admin@api.com",
     *   "role": "ADMIN"
     * }
     *
     * Le client devra ensuite envoyer ce token dans toutes ses requêtes :
     *   Authorization: Bearer eyJhbGci...
     *
     * Note : on ne renvoie PAS le mot de passe. Jamais.
     */
    @Data
    public static class LoginResponse {

        /** Le token JWT signé, valable 24h (configurable dans application.properties) */
        private String token;

        /**
         * Le type d'authentification : "Bearer" est le standard OAuth2/JWT.
         * Le client concatène type + token dans le header Authorization.
         * Valeur par défaut fixée à "Bearer".
         */
        private String type = "Bearer";

        /** Email de l'utilisateur connecté (pour affichage côté client) */
        private String email;

        /** Rôle de l'utilisateur (pour adapter l'UI selon les droits) */
        private String role;

        /**
         * Constructeur utilisé par AuthService pour construire la réponse.
         * On ne passe pas le type car il a toujours la valeur "Bearer".
         */
        public LoginResponse(String token, String email, String role) {
            this.token = token;
            this.email = email;
            this.role = role;
        }
    }
}
