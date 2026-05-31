package com.api.controller;

import com.api.dto.ApiResponse;
import com.api.dto.ProductDto;
import com.api.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * ============================================================
 *  CONTRÔLEUR PRODUIT — Endpoints REST de gestion des produits
 * ============================================================
 *
 * Ce contrôleur expose 5 endpoints REST pour les produits.
 * La sécurité est assurée à deux niveaux complémentaires :
 *
 *   Niveau 1 — SecurityConfig (URL-based) :
 *     Définit les règles d'accès par méthode HTTP et pattern d'URL.
 *     Ex: .requestMatchers(POST, "/api/products").hasRole("ADMIN")
 *
 *   Niveau 2 — @PreAuthorize (méthode) :
 *     Vérifie les droits JUSTE AVANT l'exécution de la méthode du service.
 *     Redondant avec SecurityConfig mais c'est une bonne pratique :
 *     si SecurityConfig change, @PreAuthorize reste comme filet de sécurité.
 *
 * --- @RequestMapping("/api/products") ---
 * Toutes les routes de ce contrôleur commencent par /api/products.
 * Les méthodes @GetMapping, @PostMapping... complètent ce préfixe.
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * POST /api/products — Création d'un nouveau produit.
     *
     * Réponse HTTP 201 Created (et non 200 OK) car une ressource a été créée.
     * C'est la sémantique HTTP correcte pour les créations.
     *
     * La ressource créée est retournée dans la réponse : le client reçoit
     * immédiatement l'UUID généré et les timestamps sans faire de GET supplémentaire.
     *
     * @PreAuthorize("hasRole('ADMIN')") → accès ADMIN uniquement.
     * hasRole() ajoute automatiquement le préfixe "ROLE_" pour la comparaison.
     *
     * @param request données du produit (libellé, prix) — validées par @Valid
     * @return 201 Created + le produit créé avec son UUID
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ProductDto.Response>> createProduct(
            @Valid @RequestBody ProductDto.CreateRequest request) {

        ProductDto.Response response = productService.createProduct(request);

        // .status(CREATED) fixe le code HTTP à 201
        // .body() sérialise l'ApiResponse en JSON
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Produit créé avec succès", response));
    }

    /**
     * PUT /api/products/{id} — Mise à jour complète d'un produit.
     *
     * PUT (et non PATCH) car on remplace la ressource entière.
     * PATCH serait utilisé pour une mise à jour partielle (seuls certains champs).
     *
     * --- @PathVariable UUID id ---
     * Spring extrait l'UUID depuis l'URL et le convertit automatiquement.
     * Ex: PUT /api/products/550e8400-e29b-41d4-a716-446655440000
     *     → id = UUID.fromString("550e8400-e29b-41d4-a716-446655440000")
     *
     * Si l'UUID est mal formé, Spring retourne automatiquement une 400 Bad Request.
     * Si le produit n'existe pas, ProductService lève ResourceNotFoundException → 404.
     *
     * @param id      UUID du produit à modifier (depuis l'URL)
     * @param request nouvelles valeurs (libellé, prix)
     * @return 200 OK + le produit mis à jour
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ProductDto.Response>> updateProduct(
            @PathVariable UUID id,
            @Valid @RequestBody ProductDto.UpdateRequest request) {

        ProductDto.Response response = productService.updateProduct(id, request);
        return ResponseEntity.ok(ApiResponse.success("Produit mis à jour", response));
    }

    /**
     * DELETE /api/products/{id} — Suppression logique d'un produit (soft delete).
     *
     * Malgré le verbe DELETE, aucune ligne n'est supprimée en base.
     * Le service positionne deletedAt = NOW() sur le produit.
     * Le produit disparaît des listings mais reste en base pour l'historique.
     *
     * La réponse ne contient pas de données (Void) car le produit est supprimé :
     * retourner ses données serait ambigu (existe-t-il encore ?).
     *
     * @param id UUID du produit à supprimer (depuis l'URL)
     * @return 200 OK + message de confirmation (sans données)
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable UUID id) {
        productService.deleteProduct(id);
        // Pas de données dans la réponse → ApiResponse<Void> avec juste un message
        return ResponseEntity.ok(ApiResponse.success("Produit supprimé avec succès"));
    }

    /**
     * GET /api/products — Liste de tous les produits actifs.
     *
     * hasAnyRole() accepte plusieurs rôles (logique OR) :
     * ADMIN ou EXPLOITANT peuvent accéder à cet endpoint.
     *
     * La liste peut être vide mais n'est jamais null.
     * Retourner une liste vide [] est plus propre qu'une erreur 404.
     *
     * @return 200 OK + liste de produits (vide si aucun)
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EXPLOITANT')")
    public ResponseEntity<ApiResponse<List<ProductDto.Response>>> getAllProducts() {
        List<ProductDto.Response> products = productService.getAllProducts();
        // Pas de message particulier pour les GET de liste, juste les données
        return ResponseEntity.ok(ApiResponse.success(products));
    }

    /**
     * GET /api/products/search?q=terme — Recherche par libellé.
     *
     * --- @RequestParam ---
     * Extrait le paramètre de requête depuis l'URL :
     *   GET /api/products/search?q=ordi → query = "ordi"
     *   GET /api/products/search        → query = "" (defaultValue)
     *
     * defaultValue = "" évite une NullPointerException si ?q n'est pas fourni.
     * Avec une chaîne vide, la recherche retourne tous les produits.
     *
     * IMPORTANT : cet endpoint doit être déclaré AVANT /{id} dans les fichiers
     * car "/search" pourrait être confondu avec un UUID par Spring.
     * Ici ce n'est pas un problème car Spring distingue les paramètres de requête
     * (?q=) des PathVariables (/{id}).
     *
     * @param query le terme de recherche (partiel, insensible à la casse)
     * @return 200 OK + liste des produits correspondants
     */
    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXPLOITANT')")
    public ResponseEntity<ApiResponse<List<ProductDto.Response>>> searchProducts(
            @RequestParam(name = "q", defaultValue = "") String query) {

        List<ProductDto.Response> products = productService.searchProducts(query);
        return ResponseEntity.ok(ApiResponse.success(products));
    }

    /**
     * GET /api/products/{id} — Récupération d'un produit par son UUID.
     *
     * Retourne 404 si le produit n'existe pas ou a été soft-deleté.
     * ResourceNotFoundException est gérée par GlobalExceptionHandler.
     *
     * @param id UUID du produit (depuis l'URL)
     * @return 200 OK + le produit, ou 404 s'il n'existe pas
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXPLOITANT')")
    public ResponseEntity<ApiResponse<ProductDto.Response>> getProductById(
            @PathVariable UUID id) {

        ProductDto.Response response = productService.getProductById(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
