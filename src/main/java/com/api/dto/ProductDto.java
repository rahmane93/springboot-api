package com.api.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ============================================================
 *  DTOs PRODUIT — Entrées et sorties de l'API produits
 * ============================================================
 *
 * Ce fichier regroupe trois DTOs distincts selon le sens du flux :
 *
 *   Client → Serveur (entrée) :
 *     - CreateRequest : données pour créer un produit
 *     - UpdateRequest : données pour modifier un produit
 *
 *   Serveur → Client (sortie) :
 *     - Response : représentation d'un produit retourné au client
 *
 * Pourquoi séparer CreateRequest et UpdateRequest ?
 * Même si leurs champs sont identiques ici, les séparer permet
 * d'évoluer indépendamment (ex: rendre "prix" optionnel à la mise à jour
 * sans impacter la création).
 */
public class ProductDto {

    /**
     * Données attendues du client lors de la CRÉATION d'un produit.
     *
     * Corps JSON attendu :
     * {
     *   "libelle": "Ordinateur portable",
     *   "prix": 999.99
     * }
     */
    @Data
    public static class CreateRequest {

        /**
         * @NotBlank vérifie que le champ n'est pas null, vide ("") ni
         * composé uniquement d'espaces (" ").
         * Le message personnalisé est renvoyé au client en cas d'erreur.
         */
        @NotBlank(message = "Le libellé est obligatoire")
        private String libelle;

        /**
         * @NotNull vérifie que le champ est présent dans le JSON.
         * @DecimalMin("0.0") avec inclusive = false signifie prix > 0
         * (un prix à 0 ou négatif n'est pas autorisé).
         *
         * BigDecimal est obligatoire ici pour éviter les problèmes
         * d'arrondi des nombres flottants sur les prix.
         */
        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être positif")
        private BigDecimal prix;
    }

    /**
     * Données attendues du client lors de la MODIFICATION d'un produit.
     *
     * Identique à CreateRequest intentionnellement : on remplace
     * toutes les valeurs modifiables (pas de PATCH partiel ici).
     * Une modification partielle nécessiterait des champs optionnels
     * et une logique de fusion plus complexe.
     */
    @Data
    public static class UpdateRequest {

        @NotBlank(message = "Le libellé est obligatoire")
        private String libelle;

        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être positif")
        private BigDecimal prix;
    }

    /**
     * Représentation d'un produit dans les réponses de l'API.
     *
     * Ce DTO ne contient PAS le champ "deletedAt" de l'entité Product :
     * un produit supprimé ne devrait jamais apparaître dans les réponses,
     * donc inutile d'exposer ce champ de gestion interne.
     *
     * JSON retourné :
     * {
     *   "id": "550e8400-e29b-41d4-a716-446655440000",
     *   "libelle": "Ordinateur portable",
     *   "prix": 999.99,
     *   "createdAt": "2024-01-15T10:30:00",
     *   "updatedAt": null
     * }
     */
    @Data
    public static class Response {
        private UUID id;
        private String libelle;
        private BigDecimal prix;
        private LocalDateTime createdAt;
        /** null si le produit n'a jamais été modifié depuis sa création */
        private LocalDateTime updatedAt;
    }
}
