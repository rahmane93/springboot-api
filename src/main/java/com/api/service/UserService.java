package com.api.service;

import com.api.dto.UserDto;
import com.api.entity.User;
import com.api.exception.BusinessException;
import com.api.exception.ResourceNotFoundException;
import com.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * ============================================================
 *  SERVICE UTILISATEUR — Logique métier des utilisateurs
 * ============================================================
 *
 * Ce service gère le cycle de vie des comptes utilisateurs :
 *   - Création (ADMIN)
 *   - Activation (ADMIN)
 *   - Modification du profil (propriétaire)
 *   - Changement de mot de passe (propriétaire)
 *
 * --- Contrôle de propriété (ownership) ---
 * Certaines opérations sont réservées au propriétaire du compte.
 * Spring Security vérifie "est-il authentifié ?" dans SecurityConfig.
 * Ce service vérifie "est-ce son propre compte ?" via checkOwnership().
 * Les deux niveaux de vérification sont complémentaires.
 *
 * --- @Transactional (classe) ---
 * Toutes les méthodes publiques sont transactionnelles par défaut.
 * Un rollback automatique est déclenché si une RuntimeException est levée.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;

    /**
     * PasswordEncoder (BCrypt) pour hasher les mots de passe.
     * Injecté depuis ApplicationConfig.
     * Deux usages ici :
     *   - encode()  → hasher un nouveau mot de passe
     *   - matches() → vérifier un mot de passe contre son hash
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * Crée un nouveau compte utilisateur (opération ADMIN uniquement).
     *
     * Règles métier appliquées :
     *   1. L'email doit être unique (pas de doublon)
     *   2. Le mot de passe est hashé avant stockage
     *   3. Le compte est créé INACTIF : l'ADMIN doit l'activer explicitement
     *      via PATCH /users/{id}/activate
     *
     * Ce flux "création puis activation séparée" est une bonne pratique :
     * il permet à l'ADMIN de créer plusieurs comptes en avance et de les
     * activer au bon moment (ex: arrivée d'un nouveau collaborateur).
     *
     * @param request données du nouvel utilisateur (validées par @Valid dans le contrôleur)
     * @return le profil du compte créé (sans mot de passe)
     * @throws BusinessException si l'email est déjà utilisé
     */
    public UserDto.Response createUser(UserDto.CreateRequest request) {
        // Vérification de l'unicité de l'email AVANT de créer l'utilisateur.
        // existsByEmail() est plus efficace que findByEmail().isPresent()
        // car il génère un SELECT COUNT(*) au lieu d'un SELECT *.
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(
                    "Un utilisateur avec l'email " + request.getEmail() + " existe déjà");
        }

        User user = User.builder()
                .nom(request.getNom())
                .prenom(request.getPrenom())
                .email(request.getEmail())
                // OBLIGATOIRE : ne jamais stocker un mot de passe en clair
                // encode() applique BCrypt avec sel aléatoire
                .motDePasse(passwordEncoder.encode(request.getMotDePasse()))
                .role(request.getRole())
                .actif(false) // compte inactif jusqu'à activation explicite
                .build();

        return toResponse(userRepository.save(user));
    }

    /**
     * Active un compte utilisateur (opération ADMIN uniquement).
     *
     * Un compte inactif ne peut pas se connecter (Spring Security
     * lève DisabledException si isEnabled() retourne false).
     *
     * On vérifie d'abord que le compte n'est pas déjà actif
     * pour éviter une opération inutile et retourner un message clair.
     *
     * @param id UUID de l'utilisateur à activer
     * @return le profil mis à jour avec actif = true
     * @throws ResourceNotFoundException si l'utilisateur n'existe pas
     * @throws BusinessException si le compte est déjà actif
     */
    public UserDto.Response activateUser(UUID id) {
        User user = findUserById(id);

        // Vérification idempotente : évite une activation en double
        if (user.isActif()) {
            throw new BusinessException("Le compte est déjà actif");
        }

        user.setActif(true);
        return toResponse(userRepository.save(user));
    }

    /**
     * Met à jour le profil d'un utilisateur (nom et prénom).
     *
     * Double contrôle de sécurité :
     *   1. SecurityConfig vérifie que la requête est authentifiée
     *   2. checkOwnership() vérifie que c'est bien son propre compte
     *
     * On ne permet de modifier que nom et prénom (pas l'email, pas le rôle).
     * L'email est un identifiant métier → sa modification nécessiterait
     * une vérification d'unicité et potentiellement une reconfirmation.
     * Le rôle est une donnée sensible → seul l'ADMIN devrait le modifier.
     *
     * @param id               UUID du compte à modifier
     * @param request          nouveaux nom et prénom
     * @param currentUserEmail email de l'utilisateur connecté (extrait du JWT)
     * @return le profil mis à jour
     * @throws ResourceNotFoundException si l'utilisateur n'existe pas
     * @throws AccessDeniedException     si ce n'est pas son propre compte
     */
    public UserDto.Response updateProfile(UUID id, UserDto.UpdateProfileRequest request,
                                          String currentUserEmail) {
        User user = findUserById(id);

        // Vérifie que l'utilisateur connecté modifie bien SON propre compte
        checkOwnership(user, currentUserEmail);

        user.setNom(request.getNom());
        user.setPrenom(request.getPrenom());
        // updatedAt est mis à jour automatiquement par @PreUpdate dans l'entité User
        return toResponse(userRepository.save(user));
    }

    /**
     * Change le mot de passe d'un utilisateur.
     *
     * Sécurité renforcée : on exige l'ancien mot de passe avant d'accepter
     * le nouveau. Cela protège contre :
     *   - Un token JWT volé : l'attaquant ne connaît pas l'ancien mot de passe
     *   - Un oubli du mot de passe actuel (doit passer par une procédure de reset)
     *
     * Le nouveau mot de passe est hashé avant stockage, comme lors de la création.
     *
     * @param id               UUID du compte dont on change le mot de passe
     * @param request          ancien et nouveau mot de passe
     * @param currentUserEmail email de l'utilisateur connecté
     * @throws AccessDeniedException si ce n'est pas son propre compte
     * @throws BusinessException     si l'ancien mot de passe est incorrect
     */
    public void changePassword(UUID id, UserDto.ChangePasswordRequest request,
                               String currentUserEmail) {
        User user = findUserById(id);
        checkOwnership(user, currentUserEmail);

        /*
         * passwordEncoder.matches(plainText, hashedPassword) compare
         * le mot de passe saisi (en clair) avec le hash stocké en base.
         * BCrypt gère automatiquement le sel intégré dans le hash.
         *
         * On NE hash PAS l'ancien mot de passe pour comparer :
         * BCrypt est intentionnellement non-déterministe (sel aléatoire),
         * donc two hashs du même mot de passe sont toujours différents.
         * Seul matches() peut faire cette comparaison correctement.
         */
        if (!passwordEncoder.matches(request.getAncienMotDePasse(), user.getMotDePasse())) {
            throw new BusinessException("L'ancien mot de passe est incorrect");
        }

        // Hashage du nouveau mot de passe avant stockage
        user.setMotDePasse(passwordEncoder.encode(request.getNouveauMotDePasse()));
        userRepository.save(user);
        // Pas de retour : l'opération est un succès si aucune exception n'est levée
    }

    // ================================================================
    //  MÉTHODES PRIVÉES (usage interne uniquement)
    // ================================================================

    /**
     * Charge un utilisateur par son UUID ou lève une exception métier.
     *
     * Méthode utilitaire partagée par toutes les opérations qui nécessitent
     * de trouver un utilisateur. Centralise la gestion du "non trouvé".
     *
     * @param id UUID de l'utilisateur à charger
     * @return l'entité User
     * @throws ResourceNotFoundException si aucun utilisateur avec cet id
     */
    private User findUserById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Utilisateur introuvable avec l'id : " + id));
    }

    /**
     * Vérifie que l'utilisateur connecté est bien le propriétaire du compte ciblé.
     *
     * Comparaison par email : l'email de l'entité chargée depuis la base
     * doit correspondre à l'email extrait du JWT (passé par le contrôleur
     * via @AuthenticationPrincipal).
     *
     * Pourquoi comparer les emails et non les ids ?
     * L'email est ce que Spring Security stocke dans le token et charge via
     * UserDetailsService. C'est la clé naturelle d'identification dans notre app.
     *
     * @param user             l'utilisateur dont on vérifie la propriété
     * @param currentUserEmail email de l'utilisateur actuellement connecté
     * @throws AccessDeniedException si les emails ne correspondent pas
     */
    private void checkOwnership(User user, String currentUserEmail) {
        if (!user.getEmail().equals(currentUserEmail)) {
            // AccessDeniedException est interceptée par GlobalExceptionHandler → 403
            throw new AccessDeniedException("Vous ne pouvez modifier que votre propre compte");
        }
    }

    /**
     * Convertit une entité User en DTO de réponse UserDto.Response.
     *
     * Champs délibérément EXCLUS de la réponse :
     *   - motDePasse : ne jamais exposer, même hashé
     *
     * Champs inclus : tout ce qui est utile au client pour afficher
     * ou gérer le compte (id, coordonnées, rôle, statut, dates).
     *
     * @param user l'entité à convertir
     * @return le DTO prêt à être sérialisé en JSON
     */
    private UserDto.Response toResponse(User user) {
        UserDto.Response response = new UserDto.Response();
        response.setId(user.getId());
        response.setNom(user.getNom());
        response.setPrenom(user.getPrenom());
        response.setEmail(user.getEmail());
        // .name() retourne la représentation String de l'enum : "ADMIN" ou "EXPLOITANT"
        response.setRole(user.getRole().name());
        response.setActif(user.isActif());
        response.setCreatedAt(user.getCreatedAt());
        response.setUpdatedAt(user.getUpdatedAt()); // null si jamais modifié
        return response;
    }
}
