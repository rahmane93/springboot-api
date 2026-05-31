package com.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * ============================================================
 *  EXCEPTION : RESSOURCE NON TROUVÉE (404 Not Found)
 * ============================================================
 *
 * Cette exception est levée quand on cherche une entité par son id
 * et qu'elle n'existe pas (ou a été soft-deletée).
 *
 * Exemples d'utilisation :
 *   throw new ResourceNotFoundException("Produit introuvable avec l'id : " + id);
 *   throw new ResourceNotFoundException("Utilisateur introuvable avec l'id : " + id);
 *
 * --- @ResponseStatus ---
 * Cette annotation indique à Spring le code HTTP à retourner
 * quand cette exception est levée. Ici : 404 Not Found.
 *
 * MAIS dans notre application, c'est GlobalExceptionHandler qui
 * intercepte cette exception en premier et construit une réponse
 * ApiResponse formatée. @ResponseStatus sert de documentation
 * et de fallback si l'exception échappe au handler.
 *
 * --- extends RuntimeException ---
 * On étend RuntimeException (et non Exception) pour deux raisons :
 *   1. Pas besoin de déclarer "throws ResourceNotFoundException" partout
 *   2. Spring intercepte les RuntimeException dans les transactions
 *      et déclenche un rollback automatique
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    /**
     * @param message description précise de ce qui est introuvable.
     *                Ce message sera transmis au client dans la réponse JSON.
     *                Exemple : "Produit introuvable avec l'id : 550e8400-..."
     */
    public ResourceNotFoundException(String message) {
        // super() transmet le message à RuntimeException qui le stocke.
        // On le récupère ensuite via ex.getMessage() dans GlobalExceptionHandler.
        super(message);
    }
}
