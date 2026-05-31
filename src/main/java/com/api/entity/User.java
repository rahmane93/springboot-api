package com.api.entity;

import com.api.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * ============================================================
 *  ENTITÉ USER — Table "users" en base de données
 * ============================================================
 *
 * Cette classe remplit deux rôles distincts :
 *
 *   1. ENTITÉ JPA : elle est mappée vers la table "users" en base.
 *      Chaque champ devient une colonne SQL.
 *
 *   2. USERDETAILS : elle implémente l'interface UserDetails de
 *      Spring Security, ce qui permet à Spring Security de l'utiliser
 *      directement sans couche de conversion intermédiaire.
 *      Spring Security appelle ces méthodes pour vérifier si un
 *      utilisateur peut se connecter et quels sont ses droits.
 *
 * --- Annotations Lombok ---
 * @Getter / @Setter    → génère automatiquement les getters et setters
 * @NoArgsConstructor   → constructeur vide requis par JPA
 * @AllArgsConstructor  → constructeur avec tous les champs (utilisé par @Builder)
 * @Builder             → permet la construction fluide : User.builder().nom("...").build()
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User implements UserDetails {

    /**
     * Identifiant unique de type UUID.
     * UUID (Universally Unique Identifier) est préféré à un simple entier auto-incrémenté
     * car il évite d'exposer des informations sur le volume de données
     * (ex: id=1 révèle que c'est le premier utilisateur créé).
     * GenerationType.UUID délègue la génération à Hibernate.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Nom de famille. nullable = false → la colonne SQL aura une contrainte NOT NULL. */
    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    /**
     * L'email sert d'identifiant de connexion (username dans Spring Security).
     * unique = true → contrainte UNIQUE en base, empêche deux comptes avec le même email.
     */
    @Column(nullable = false, unique = true)
    private String email;

    /**
     * Le mot de passe est TOUJOURS stocké hashé (jamais en clair).
     * Le hashage est effectué dans UserService avant la sauvegarde,
     * via BCryptPasswordEncoder.
     */
    @Column(nullable = false)
    private String motDePasse;

    /**
     * @Enumerated(EnumType.STRING) stocke la valeur textuelle ("ADMIN", "EXPLOITANT")
     * plutôt que l'index numérique (0, 1). C'est plus lisible en base de données
     * et plus robuste si l'ordre de l'enum change un jour.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /**
     * Un compte créé par l'ADMIN est inactif par défaut (actif = false).
     * L'ADMIN doit l'activer explicitement via PATCH /users/{id}/activate.
     * @Builder.Default force la valeur initiale lors de la construction avec le builder.
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean actif = false;

    /**
     * Date de création, initialisée automatiquement à l'instanciation.
     * updatable = false → Hibernate ne modifiera jamais cette colonne après l'INSERT initial.
     */
    @Column(updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Date de dernière modification. Null si jamais modifié.
     * Mise à jour automatiquement par @PreUpdate.
     */
    private LocalDateTime updatedAt;

    /**
     * Callback JPA appelé automatiquement par Hibernate AVANT chaque UPDATE en base.
     * Permet de toujours avoir une date de modification à jour sans y penser.
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // ================================================================
    //  IMPLÉMENTATION DE UserDetails (contrat Spring Security)
    // ================================================================
    //
    // Spring Security appelle ces méthodes lors de l'authentification
    // et à chaque vérification des droits. On doit toutes les implémenter.

    /**
     * Retourne les autorisations (droits) de l'utilisateur.
     * Spring Security attend des chaînes préfixées par "ROLE_".
     * Exemple : si role = ADMIN, on retourne "ROLE_ADMIN".
     * C'est ce préfixe qui permet d'utiliser .hasRole("ADMIN")
     * dans SecurityConfig (Spring ajoute "ROLE_" automatiquement à la comparaison).
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /**
     * Spring Security appelle getPassword() pour comparer avec le mot de passe
     * saisi lors du login. Il faut pointer vers notre champ "motDePasse".
     */
    @Override
    public String getPassword() {
        return motDePasse;
    }

    /**
     * Le "username" dans Spring Security est l'identifiant de connexion.
     * Ici on utilise l'email comme identifiant unique de l'utilisateur.
     */
    @Override
    public String getUsername() {
        return email;
    }

    /**
     * Retourne true si le compte n'est pas expiré.
     * On ne gère pas l'expiration de compte dans cette application → toujours true.
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * Retourne true si le compte n'est pas verrouillé.
     * On utilise le champ "actif" : un compte inactif est considéré comme verrouillé.
     * Spring Security lèvera une DisabledException si actif = false.
     */
    @Override
    public boolean isAccountNonLocked() {
        return actif;
    }

    /**
     * Retourne true si les credentials (mot de passe) ne sont pas expirés.
     * On ne gère pas l'expiration de mot de passe → toujours true.
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * Retourne true si le compte est activé.
     * Spring Security vérifie cela en plus de isAccountNonLocked().
     * Double vérification de l'activation du compte.
     */
    @Override
    public boolean isEnabled() {
        return actif;
    }
}
