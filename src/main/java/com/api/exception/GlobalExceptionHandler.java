package com.api.exception;

import com.api.dto.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * ============================================================
 *  GESTIONNAIRE GLOBAL DES EXCEPTIONS
 * ============================================================
 *
 * Sans ce composant, si une exception n'est pas attrapée dans un service
 * ou un contrôleur, Spring retourne une réponse HTML d'erreur générique
 * peu exploitable par un client API.
 *
 * Ce gestionnaire centralise la gestion de toutes les exceptions et
 * garantit que TOUTES les erreurs sont retournées au format ApiResponse.
 *
 * --- @RestControllerAdvice ---
 * Combinaison de @ControllerAdvice + @ResponseBody.
 *   - @ControllerAdvice : intercepte les exceptions de TOUS les contrôleurs
 *   - @ResponseBody     : sérialise automatiquement la réponse en JSON
 *
 * Quand une exception est levée n'importe où dans l'application :
 *   1. Spring remonte la pile d'appels
 *   2. Cherche une méthode @ExceptionHandler compatible dans cette classe
 *   3. L'exécute pour construire la réponse HTTP finale
 *
 * --- @ExceptionHandler(Type.class) ---
 * Déclare quelle(s) exception(s) une méthode sait gérer.
 * Spring choisit le handler le plus spécifique (sous-classe prioritaire).
 * Le handler générique Exception.class est un filet de sécurité final.
 *
 * --- @Slf4j ---
 * Lombok génère automatiquement un Logger :
 *   private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
 * On peut utiliser log.error(), log.warn(), log.info()...
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Gère les ressources introuvables (User ou Product inexistant / soft-deleté).
     *
     * Exemples déclencheurs :
     *   GET /products/id-inexistant
     *   PATCH /users/id-inexistant/activate
     *
     * Retourne : HTTP 404 + { success: false, message: "Produit introuvable..." }
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Gère les violations de règles métier.
     *
     * Exemples déclencheurs :
     *   POST /users avec un email déjà utilisé
     *   PATCH /users/{id}/activate sur un compte déjà actif
     *   PATCH /users/{id}/password avec un mauvais ancien mot de passe
     *
     * Retourne : HTTP 400 + { success: false, message: "..." }
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Gère les accès non autorisés (droits insuffisants).
     *
     * Spring Security lève cette exception quand :
     *   - Un EXPLOITANT tente POST /products (ADMIN uniquement)
     *   - Un utilisateur tente de modifier le profil d'un autre
     *
     * On retourne un message générique (et non le détail de la règle violée)
     * pour ne pas aider un potentiel attaquant à comprendre la structure.
     *
     * Retourne : HTTP 403 Forbidden
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error("Accès refusé : vous n'avez pas les droits nécessaires"));
    }

    /**
     * Gère les erreurs de credentials lors du login.
     * Spring Security lève BadCredentialsException quand email ou mot de passe est incorrect.
     *
     * IMPORTANT : on retourne volontairement un message vague ("email ou mot de passe incorrect")
     * et NON "email inconnu" ou "mauvais mot de passe" séparément.
     * Cela évite l'énumération d'utilisateurs (user enumeration attack) :
     * un attaquant ne peut pas déduire si l'email existe ou non.
     *
     * Retourne : HTTP 401 Unauthorized
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Email ou mot de passe incorrect"));
    }

    /**
     * Gère les tentatives de connexion sur un compte inactif.
     * Spring Security lève DisabledException quand isEnabled() ou isAccountNonLocked() retourne false.
     *
     * Retourne : HTTP 401 avec un message invitant à contacter l'administrateur.
     */
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ApiResponse<Void>> handleDisabled(DisabledException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Compte inactif. Veuillez contacter un administrateur"));
    }

    /**
     * Gère les erreurs de validation des DTOs (annotations @Valid dans les contrôleurs).
     *
     * Quand @Valid détecte une contrainte violée (@NotBlank, @Email, @Size...),
     * Spring lève MethodArgumentNotValidException avec le détail de chaque champ invalide.
     *
     * On construit une Map { "champ" → "message d'erreur" } pour chaque erreur :
     * {
     *   "success": false,
     *   "message": "Erreur de validation",
     *   "data": {
     *     "email":     "Email invalide",
     *     "motDePasse": "Le mot de passe doit contenir au moins 8 caractères"
     *   }
     * }
     *
     * Retourne : HTTP 400 avec le détail de toutes les erreurs de validation.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();

        // getAllErrors() retourne toutes les erreurs (pas seulement la première).
        // On les itère pour construire la map { champ → message }.
        ex.getBindingResult().getAllErrors().forEach(error -> {
            // On caste en FieldError pour accéder au nom du champ concerné
            String field = ((FieldError) error).getField();
            String message = error.getDefaultMessage();
            errors.put(field, message);
        });

        // On crée d'abord la réponse erreur, puis on y attache les données de validation
        // grâce à la méthode withData() d'ApiResponse.
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.<Map<String, String>>error("Erreur de validation").withData(errors));
    }

    /**
     * Filet de sécurité : intercepte toutes les exceptions non gérées par les handlers précédents.
     *
     * On log l'exception complète (avec stacktrace) pour faciliter le débogage,
     * mais on retourne un message générique au client pour ne pas exposer
     * des détails techniques internes (noms de classes, chemins, etc.).
     *
     * Retourne : HTTP 500 Internal Server Error
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {
        // log.error avec l'exception en second paramètre → affiche la stacktrace complète dans les logs
        log.error("Erreur inattendue", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Une erreur interne est survenue"));
    }
}
