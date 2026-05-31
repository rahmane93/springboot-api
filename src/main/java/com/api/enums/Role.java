package com.api.enums;

/**
 * ============================================================
 *  ÉNUMÉRATION DES RÔLES UTILISATEUR
 * ============================================================
 *
 * Un enum garantit que seules des valeurs prédéfinies peuvent
 * être utilisées pour le rôle d'un utilisateur, évitant ainsi
 * les erreurs de saisie (ex: "admin" au lieu de "ADMIN").
 *
 * Ces rôles sont utilisés à deux endroits :
 *
 *   1. Dans SecurityConfig → pour définir les règles d'accès
 *      aux endpoints (ex: .hasRole("ADMIN"))
 *
 *   2. Dans User.getAuthorities() → pour indiquer à Spring
 *      Security les droits de l'utilisateur connecté.
 *      Spring Security attend le préfixe "ROLE_", donc
 *      ADMIN devient "ROLE_ADMIN" automatiquement.
 *
 * Matrice des droits :
 * ┌─────────────────────────────┬───────────┬────────────┐
 * │ Opération                   │ ADMIN     │ EXPLOITANT │
 * ├─────────────────────────────┼───────────┼────────────┤
 * │ CRUD produits               │    ✅     │     ❌     │
 * │ Lire / chercher produits    │    ✅     │     ✅     │
 * │ Créer / activer utilisateur │    ✅     │     ❌     │
 * │ Modifier son propre profil  │    ✅     │     ✅     │
 * └─────────────────────────────┴───────────┴────────────┘
 */
public enum Role {

    /** Accès total : gestion des produits et des utilisateurs */
    ADMIN,

    /** Accès limité : consultation des produits uniquement */
    EXPLOITANT
}
