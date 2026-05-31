package com.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * ============================================================
 *  ENVELOPPE DE RÉPONSE UNIFIÉE — ApiResponse<T>
 * ============================================================
 *
 * Toutes les réponses de l'API ont la même structure JSON :
 *
 * {
 *   "success"   : true/false,
 *   "message"   : "texte optionnel",
 *   "data"      : { ... },         ← null si pas de données
 *   "timestamp" : "2024-01-15T10:30:00"
 * }
 *
 * --- Pourquoi un wrapper de réponse ? ---
 *
 * Sans wrapper, chaque endpoint retourne un format différent,
 * ce qui rend le code client imprévisible.
 * Avec ApiResponse, le client sait TOUJOURS :
 *   - si la requête a réussi (success)
 *   - un message explicatif (message)
 *   - les données retournées (data)
 *   - quand la réponse a été générée (timestamp)
 *
 * --- Généricité <T> ---
 *
 * Le paramètre de type <T> permet à cette classe de transporter
 * n'importe quel type de données :
 *   ApiResponse<ProductDto.Response>        → un produit
 *   ApiResponse<List<ProductDto.Response>>  → une liste de produits
 *   ApiResponse<Void>                       → pas de données (ex: suppression)
 *   ApiResponse<Map<String, String>>        → erreurs de validation
 *
 * @JsonInclude(NON_NULL) → Jackson n'inclut pas les champs null dans le JSON.
 * Ainsi, si "message" est null, il n'apparaît pas dans la réponse JSON
 * (réponse plus propre).
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    /** Indique si la requête s'est bien déroulée */
    private final boolean success;

    /** Message lisible (description du résultat ou de l'erreur). Peut être null. */
    private final String message;

    /** Les données retournées. Null si aucune donnée à retourner. */
    private final T data;

    /** Horodatage de la réponse, généré automatiquement à la création. */
    private final LocalDateTime timestamp;

    /**
     * Constructeur privé : on ne peut pas instancier cette classe directement.
     * On passe obligatoirement par les méthodes factory statiques ci-dessous.
     * C'est le pattern "Static Factory Method" qui rend le code appelant plus lisible.
     */
    private ApiResponse(boolean success, String message, T data) {
        this.success = success;
        this.message = message;
        this.data = data;
        this.timestamp = LocalDateTime.now(); // horodatage automatique
    }

    // ================================================================
    //  MÉTHODES FACTORY STATIQUES (succès)
    // ================================================================
    //
    // Ces méthodes remplacent "new ApiResponse(...)" par des appels
    // expressifs qui décrivent l'intention :
    //   ApiResponse.success(data)          → "ça a marché, voici les données"
    //   ApiResponse.success("msg", data)   → "ça a marché, message + données"
    //   ApiResponse.success("msg")         → "ça a marché, juste un message"

    /**
     * Réponse de succès avec données uniquement (sans message textuel).
     * Utilisé pour les GET qui retournent des données.
     * Exemple : GET /products → ApiResponse.success(listeProduits)
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, null, data);
    }

    /**
     * Réponse de succès avec message ET données.
     * Utilisé après une création ou modification.
     * Exemple : POST /products → ApiResponse.success("Produit créé", produit)
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    /**
     * Réponse de succès avec message uniquement (sans données).
     * Utilisé pour les opérations sans retour (ex: suppression, changement de mdp).
     * Exemple : DELETE /products/{id} → ApiResponse.success("Produit supprimé")
     */
    public static <T> ApiResponse<T> success(String message) {
        return new ApiResponse<>(true, message, null);
    }

    // ================================================================
    //  MÉTHODES FACTORY STATIQUES (erreur)
    // ================================================================

    /**
     * Réponse d'erreur avec un message explicatif.
     * Utilisé par GlobalExceptionHandler pour les erreurs métier ou techniques.
     * Exemple : ApiResponse.error("Email déjà utilisé")
     */
    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null);
    }

    /**
     * Permet d'ajouter des données à une réponse existante (chaînage).
     * Principalement utilisé pour les erreurs de validation où on veut
     * joindre le détail des erreurs par champ :
     *
     *   ApiResponse.error("Erreur de validation").withData(mapErreurs)
     *
     * @SuppressWarnings("unchecked") supprime l'avertissement de cast générique,
     * car on sait que le type est cohérent dans ce contexte.
     */
    @SuppressWarnings("unchecked")
    public <R> ApiResponse<R> withData(R newData) {
        return new ApiResponse<>(this.success, this.message, newData);
    }
}
