package com.api.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ============================================================
 *  ENTITÉ PRODUCT — Table "products" en base de données
 * ============================================================
 *
 * Représente un produit du catalogue. Cette entité illustre
 * le pattern du "Soft Delete" (suppression logique).
 *
 * --- Soft Delete vs Hard Delete ---
 *
 * Hard Delete (suppression physique) :
 *   DELETE FROM products WHERE id = ?
 *   → La ligne disparaît définitivement de la base.
 *   → Problème : perte d'historique, rupture de références.
 *
 * Soft Delete (suppression logique) :
 *   UPDATE products SET deleted_at = NOW() WHERE id = ?
 *   → La ligne reste en base mais est marquée comme supprimée.
 *   → Avantages : traçabilité, possibilité de restauration,
 *     intégrité des données historiques.
 *
 * Toutes les requêtes de lecture filtrent sur "deletedAt IS NULL"
 * pour n'afficher que les produits encore actifs.
 */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    /**
     * UUID généré automatiquement par Hibernate.
     * Préféré à l'auto-incrément pour éviter de révéler
     * le nombre total de produits créés.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Nom du produit. Obligatoire en base (NOT NULL). */
    @Column(nullable = false)
    private String libelle;

    /**
     * Prix du produit.
     * BigDecimal est utilisé plutôt que double/float pour les prix
     * car il évite les erreurs d'arrondi flottant
     * (ex: 0.1 + 0.2 = 0.30000000000000004 avec double).
     *
     * precision = 10 → 10 chiffres significatifs au total
     * scale = 2      → dont 2 après la virgule (ex: 99999999.99)
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prix;

    /**
     * Date de création du produit.
     * updatable = false → Hibernate ne touche plus à ce champ après le premier INSERT.
     * @Builder.Default initialise la valeur même lors d'une construction par builder.
     */
    @Column(updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Date de dernière modification.
     * Reste null tant que le produit n'a jamais été modifié.
     * Mise à jour automatiquement par le callback @PreUpdate.
     */
    private LocalDateTime updatedAt;

    /**
     * Champ clé du Soft Delete.
     *
     * - null     → produit actif, visible dans les listes
     * - non-null → produit "supprimé", invisible mais conservé en base
     *
     * Lors d'une suppression, on fait :
     *   product.setDeletedAt(LocalDateTime.now())
     * au lieu de supprimer la ligne.
     */
    private LocalDateTime deletedAt;

    /**
     * Callback JPA exécuté automatiquement par Hibernate avant chaque UPDATE.
     * Permet de tracer la date de dernière modification sans code répétitif.
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Méthode utilitaire pour vérifier l'état de suppression.
     * Utilisable dans le code métier pour un test lisible :
     *   if (product.isDeleted()) { ... }
     *
     * @return true si le produit a été soft-deleté
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }
}
