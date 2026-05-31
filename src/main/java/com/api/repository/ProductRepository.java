package com.api.repository;

import com.api.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * ============================================================
 *  REPOSITORY PRODUCT — Accès aux données de la table "products"
 * ============================================================
 *
 * Comme UserRepository, cette interface hérite de JpaRepository
 * pour bénéficier des opérations CRUD gratuites.
 *
 * La particularité ici est la gestion du Soft Delete :
 * toutes les requêtes de lecture doivent filtrer les produits
 * dont deletedAt IS NULL (= non supprimés).
 *
 * On utilise deux approches selon la complexité de la requête :
 *
 *   1. Méthodes dérivées (nom de méthode) → requêtes simples
 *   2. @Query avec JPQL                   → requêtes plus complexes
 *
 * --- JPQL vs SQL ---
 * JPQL (Java Persistence Query Language) ressemble à SQL mais
 * travaille avec les ENTITÉS Java (Product) et leurs CHAMPS (libelle)
 * plutôt qu'avec les tables et colonnes SQL (products, libelle).
 * Hibernate traduit ensuite le JPQL en SQL natif.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     * Liste tous les produits non supprimés (deletedAt IS NULL).
     *
     * Méthode dérivée : Spring analyse le nom et génère la requête.
     *   findBy         → SELECT * FROM products WHERE ...
     *   DeletedAt      → ... deleted_at ...
     *   IsNull         → ... IS NULL
     *
     * SQL généré : SELECT * FROM products WHERE deleted_at IS NULL
     *
     * @return liste des produits actifs, peut être vide mais jamais null
     */
    List<Product> findByDeletedAtIsNull();

    /**
     * Recherche des produits par libellé avec :
     *   - Filtre soft delete (deletedAt IS NULL)
     *   - Recherche partielle : "ordi" trouve "Ordinateur portable"
     *   - Insensible à la casse : "ORDI" = "ordi" = "Ordi"
     *
     * On utilise @Query car la combinaison de ces trois critères
     * ne peut pas s'exprimer simplement avec un nom de méthode.
     *
     * Explication du JPQL :
     *   SELECT p FROM Product p   → récupère des objets Product (alias p)
     *   WHERE p.deletedAt IS NULL → seulement les produits actifs
     *   AND LOWER(p.libelle)      → met le libellé en minuscules
     *   LIKE LOWER(CONCAT('%', :q, '%'))
     *     → contient le paramètre :q (aussi en minuscules)
     *     → '%' est le joker SQL : "avant et après"
     *
     * @Param("q") lie le paramètre de méthode "q" au :q dans la requête.
     *
     * Exemple : searchByLibelle("ordi")
     *   SQL : WHERE deleted_at IS NULL AND LOWER(libelle) LIKE '%ordi%'
     *   Résultats : "Ordinateur portable", "Ordi gamer", etc.
     *
     * @param q le terme de recherche (partiel, insensible à la casse)
     * @return liste des produits correspondants
     */
    @Query("SELECT p FROM Product p WHERE p.deletedAt IS NULL AND LOWER(p.libelle) LIKE LOWER(CONCAT('%', :q, '%'))")
    List<Product> searchByLibelle(@Param("q") String q);

    /**
     * Récupère un produit par son id, uniquement s'il n'est pas supprimé.
     *
     * Méthode dérivée combinée :
     *   findBy + Id + And + DeletedAt + IsNull
     *
     * SQL généré : SELECT * FROM products WHERE id = ? AND deleted_at IS NULL
     *
     * Retourne Optional<Product> pour forcer la gestion du cas "non trouvé"
     * (produit inexistant OU produit soft-deleté = même résultat pour l'appelant).
     *
     * @param id l'identifiant UUID du produit
     * @return Optional contenant le produit actif, ou vide
     */
    Optional<Product> findByIdAndDeletedAtIsNull(UUID id);
}
