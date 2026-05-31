package com.api.repository;

import com.api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * ============================================================
 *  REPOSITORY USER — Accès aux données de la table "users"
 * ============================================================
 *
 * Un Repository est la couche qui communique avec la base de données.
 * Il suit le pattern "Repository" (aussi appelé DAO — Data Access Object).
 *
 * --- Pourquoi étendre JpaRepository ? ---
 *
 * JpaRepository<User, UUID> fournit gratuitement, sans écrire une seule
 * ligne de SQL, les opérations CRUD standard :
 *
 *   save(user)           → INSERT ou UPDATE selon que l'entité a un id
 *   findById(id)         → SELECT WHERE id = ?
 *   findAll()            → SELECT * FROM users
 *   delete(user)         → DELETE WHERE id = ?
 *   existsById(id)       → SELECT COUNT(*) > 0
 *   count()              → SELECT COUNT(*)
 *   ... et bien d'autres.
 *
 * --- Spring Data Query Methods (méthodes dérivées) ---
 *
 * Spring Data JPA analyse le NOM des méthodes pour générer
 * automatiquement la requête SQL correspondante.
 *
 * Règle de nommage :
 *   findBy<Champ><Condition>
 *
 * Exemples :
 *   findByEmail(email)         → SELECT * FROM users WHERE email = ?
 *   existsByEmail(email)       → SELECT COUNT(*) > 0 WHERE email = ?
 *   findByNomAndPrenom(n, p)   → WHERE nom = ? AND prenom = ?
 *   findByActifTrue()          → WHERE actif = true
 *
 * Pas besoin d'écrire du SQL ! Spring génère tout au démarrage.
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Recherche un utilisateur par son adresse email.
     *
     * Retourne un Optional<User> (et non User directement) car l'utilisateur
     * peut ne pas exister. Optional force l'appelant à gérer explicitement
     * le cas "non trouvé", évitant les NullPointerException silencieuses.
     *
     * Utilisé dans :
     *   - ApplicationConfig.userDetailsService() → chargement lors du login
     *   - UserService.createUser()               → vérification de doublon
     *
     * SQL généré : SELECT * FROM users WHERE email = ? LIMIT 1
     *
     * @param email l'adresse email à rechercher
     * @return un Optional contenant l'utilisateur, ou vide si non trouvé
     */
    Optional<User> findByEmail(String email);

    /**
     * Vérifie qu'un email est déjà utilisé, sans charger l'entité entière.
     * Plus efficace que findByEmail() suivi d'un isPresent() car
     * Spring génère un SELECT COUNT(*) plutôt qu'un SELECT *.
     *
     * Utilisé dans UserService.createUser() pour éviter les doublons.
     *
     * SQL généré : SELECT COUNT(*) > 0 FROM users WHERE email = ?
     *
     * @param email l'email à vérifier
     * @return true si un utilisateur avec cet email existe déjà
     */
    boolean existsByEmail(String email);
}
