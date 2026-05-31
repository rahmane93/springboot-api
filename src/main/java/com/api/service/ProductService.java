package com.api.service;

import com.api.dto.ProductDto;
import com.api.entity.Product;
import com.api.exception.ResourceNotFoundException;
import com.api.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * ============================================================
 *  SERVICE PRODUIT — Logique métier des produits
 * ============================================================
 *
 * Ce service implémente toutes les opérations métier sur les produits.
 * Il est le seul à avoir accès au repository et à manipuler les entités.
 *
 * Les contrôleurs ne font que recevoir les requêtes HTTP et déléguer ici.
 * Les repositories ne font qu'exécuter des requêtes SQL.
 * La logique métier (validation, transformation, orchestration) vit ici.
 *
 * --- @Transactional (au niveau de la classe) ---
 * Toutes les méthodes publiques de ce service sont enveloppées dans
 * une transaction de base de données par défaut.
 *
 * Une transaction garantit le principe ACID :
 *   - Atomicité  : tout réussit ou tout est annulé (rollback)
 *   - Cohérence  : la base reste dans un état valide
 *   - Isolation  : les transactions parallèles ne s'interfèrent pas
 *   - Durabilité : une fois validé (commit), c'est permanent
 *
 * En pratique : si une exception RuntimeException est levée pendant
 * une méthode, Hibernate annule automatiquement toutes les opérations
 * SQL effectuées depuis le début de la méthode.
 *
 * Les méthodes de lecture utilisent @Transactional(readOnly = true)
 * pour des optimisations de performance (Hibernate désactive le dirty
 * checking et peut optimiser les requêtes SELECT).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ProductService {

    private final ProductRepository productRepository;

    /**
     * Crée et persiste un nouveau produit en base.
     *
     * Flux :
     *   1. Convertit le DTO en entité Product (via builder)
     *   2. Persiste l'entité (Hibernate génère l'UUID et exécute l'INSERT)
     *   3. Convertit l'entité persistée en DTO de réponse
     *
     * Le builder (pattern Builder) permet une construction lisible et
     * sécurisée : on nomme explicitement chaque champ initialisé.
     *
     * @param request les données du nouveau produit (validées en amont par @Valid)
     * @return le produit créé avec son UUID et ses timestamps
     */
    public ProductDto.Response createProduct(ProductDto.CreateRequest request) {
        Product product = Product.builder()
                .libelle(request.getLibelle())
                .prix(request.getPrix())
                // createdAt et deletedAt ont des valeurs par défaut dans l'entité
                .build();

        // save() fait un INSERT (id absent) ou un UPDATE (id présent)
        // Ici c'est un INSERT car l'entité est neuve (pas d'id encore)
        return toResponse(productRepository.save(product));
    }

    /**
     * Met à jour le libellé et le prix d'un produit existant.
     *
     * Flux :
     *   1. Charge le produit (lève une exception si absent ou soft-deleté)
     *   2. Modifie les champs (l'entité est "managed" par Hibernate)
     *   3. Sauvegarde → Hibernate détecte les changements et fait un UPDATE
     *
     * Note sur Hibernate et les entités "managed" :
     * Une entité chargée via repository.findById() est "managée" par Hibernate.
     * Techniquement, save() n'est pas obligatoire dans une transaction active
     * (Hibernate détecte les modifications via "dirty checking" et fait l'UPDATE
     * automatiquement au commit). On l'appelle quand même par clarté et bonnes pratiques.
     *
     * @param id      UUID du produit à modifier
     * @param request nouvelles valeurs (libellé, prix)
     * @return le produit mis à jour
     */
    public ProductDto.Response updateProduct(UUID id, ProductDto.UpdateRequest request) {
        Product product = findActiveProduct(id); // lève ResourceNotFoundException si absent
        product.setLibelle(request.getLibelle());
        product.setPrix(request.getPrix());
        // updatedAt sera mis à jour automatiquement par @PreUpdate dans Product
        return toResponse(productRepository.save(product));
    }

    /**
     * Supprime logiquement un produit (Soft Delete).
     *
     * Au lieu de DELETE FROM products WHERE id = ?,
     * on fait : UPDATE products SET deleted_at = NOW() WHERE id = ?
     *
     * Le produit reste en base mais est "invisible" aux requêtes de lecture
     * qui filtrent sur deletedAt IS NULL.
     *
     * Avantages du soft delete :
     *   - Historique conservé (traçabilité)
     *   - Possibilité de restaurer un produit supprimé par erreur
     *   - Les références à ce produit dans d'autres tables restent valides
     *
     * @param id UUID du produit à supprimer logiquement
     */
    public void deleteProduct(UUID id) {
        Product product = findActiveProduct(id);
        // On date la suppression plutôt que de supprimer la ligne
        product.setDeletedAt(LocalDateTime.now());
        productRepository.save(product);
    }

    /**
     * Retourne la liste de tous les produits actifs (non soft-deletés).
     *
     * @Transactional(readOnly = true) optimise la lecture :
     *   - Hibernate ne fait pas de dirty checking (pas besoin, on ne modifie rien)
     *   - Certaines bases de données peuvent router vers un replica read-only
     *   - Légèrement plus performant pour les opérations de lecture
     *
     * Stream + map + collect : style fonctionnel Java pour transformer
     * une List<Product> en List<ProductDto.Response> sans boucle for explicite.
     *
     * @return liste des produits visibles, vide si aucun produit
     */
    @Transactional(readOnly = true)
    public List<ProductDto.Response> getAllProducts() {
        return productRepository.findByDeletedAtIsNull()
                .stream()                  // convertit la liste en flux de données
                .map(this::toResponse)     // applique toResponse() à chaque élément
                .collect(Collectors.toList()); // collecte les résultats dans une liste
    }

    /**
     * Recherche des produits dont le libellé contient le terme donné.
     *
     * La recherche est :
     *   - Partielle : "ordi" trouve "Ordinateur portable"
     *   - Insensible à la casse : "ORDI" = "Ordi" = "ordi"
     *   - Limitée aux produits non supprimés
     *
     * Si query est vide (""), la requête LIKE '%%' retourne tous les produits,
     * ce qui revient à getAllProducts() avec un filtre vide.
     *
     * @param query terme de recherche partiel (peut être vide)
     * @return liste des produits dont le libellé contient le terme
     */
    @Transactional(readOnly = true)
    public List<ProductDto.Response> searchProducts(String query) {
        return productRepository.searchByLibelle(query)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Récupère un produit spécifique par son UUID.
     *
     * Retourne une exception si le produit n'existe pas OU a été soft-deleté
     * (un produit supprimé est considéré comme inexistant pour le client).
     *
     * @param id UUID du produit recherché
     * @return les données du produit
     */
    @Transactional(readOnly = true)
    public ProductDto.Response getProductById(UUID id) {
        return toResponse(findActiveProduct(id));
    }

    // ================================================================
    //  MÉTHODES PRIVÉES (usage interne uniquement)
    // ================================================================

    /**
     * Charge un produit actif depuis la base ou lève une exception métier.
     *
     * Cette méthode est utilisée par toutes les opérations qui nécessitent
     * qu'un produit existe et ne soit pas supprimé (update, delete, getById).
     *
     * orElseThrow() : si l'Optional est vide, on lève l'exception fournie.
     * C'est une alternative fonctionnelle à :
     *   Optional<Product> opt = productRepository.findByIdAndDeletedAtIsNull(id);
     *   if (opt.isEmpty()) throw new ResourceNotFoundException("...");
     *   return opt.get();
     *
     * @param id UUID du produit à charger
     * @return le produit actif
     * @throws ResourceNotFoundException si le produit est absent ou supprimé
     */
    private Product findActiveProduct(UUID id) {
        return productRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Produit introuvable avec l'id : " + id));
    }

    /**
     * Convertit une entité Product en DTO de réponse ProductDto.Response.
     *
     * Cette séparation entité / DTO est fondamentale :
     *   - L'entité contient deletedAt (gestion interne) → non exposé au client
     *   - Le DTO ne contient que ce que le client doit voir
     *
     * Cette méthode est la seule responsable de ce mapping, ce qui
     * facilite les évolutions (ajouter un champ = modifier uniquement ici).
     *
     * Alternative plus avancée : utiliser une librairie de mapping comme
     * MapStruct qui génère ce code automatiquement à la compilation.
     *
     * @param product l'entité à convertir
     * @return le DTO prêt à être sérialisé en JSON
     */
    private ProductDto.Response toResponse(Product product) {
        ProductDto.Response response = new ProductDto.Response();
        response.setId(product.getId());
        response.setLibelle(product.getLibelle());
        response.setPrix(product.getPrix());
        response.setCreatedAt(product.getCreatedAt());
        response.setUpdatedAt(product.getUpdatedAt()); // null si jamais modifié
        return response;
    }
}
