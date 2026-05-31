package com.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * ============================================================
 *  EXCEPTION : RÈGLE MÉTIER VIOLÉE (400 Bad Request)
 * ============================================================
 *
 * Cette exception représente une violation d'une règle métier :
 * la requête est syntaxiquement correcte (les champs sont valides)
 * mais son contenu contredit une règle de l'application.
 *
 * Exemples d'utilisation :
 *   throw new BusinessException("Un utilisateur avec cet email existe déjà");
 *   throw new BusinessException("Le compte est déjà actif");
 *   throw new BusinessException("L'ancien mot de passe est incorrect");
 *
 * --- Différence avec les erreurs de validation (@Valid) ---
 *
 *   Erreur de validation (400) : le format est incorrect.
 *     Ex: email = "pas-un-email", prix = -5
 *     → Détectée automatiquement par Spring AVANT d'entrer dans le service.
 *
 *   BusinessException (400) : le format est correct mais la logique est violée.
 *     Ex: email correct mais déjà utilisé, compte déjà activé.
 *     → Détectée DANS le service après vérification en base.
 *
 * Les deux retournent un 400, mais pour des raisons différentes.
 * Séparer les exceptions permet à GlobalExceptionHandler de construire
 * des messages d'erreur adaptés à chaque cas.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class BusinessException extends RuntimeException {

    /**
     * @param message explication claire de la règle métier violée.
     *                Ce message est directement renvoyé au client.
     */
    public BusinessException(String message) {
        super(message);
    }
}
