package com.api.config;

import com.api.entity.User;
import com.api.enums.Role;
import com.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * ============================================================
 *  INITIALISEUR DE DONNÉES — Données de démarrage
 * ============================================================
 *
 * Ce composant insère des données initiales en base au démarrage
 * de l'application, uniquement si elles n'existent pas déjà.
 *
 * --- CommandLineRunner ---
 * Interface Spring Boot avec une seule méthode : run(String... args).
 * Tout bean implémentant CommandLineRunner voit sa méthode run()
 * appelée automatiquement APRÈS le démarrage complet du contexte Spring
 * (base de données connectée, beans initialisés, tables créées).
 *
 * C'est l'endroit idéal pour insérer des données de référence ou
 * des comptes administrateurs nécessaires au premier lancement.
 *
 * --- Idempotence ---
 * La vérification existsByEmail() avant chaque insertion garantit
 * l'idempotence : relancer l'application ne duplique pas les données.
 * (Idempotent = le même résultat, peu importe le nombre d'exécutions)
 *
 * --- @Component ---
 * Déclare ce bean comme composant Spring → il sera détecté par le
 * scan de composants et instancié automatiquement.
 *
 * --- @Slf4j (Lombok) ---
 * Génère un logger pour tracer les opérations dans la console au démarrage.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;

    /**
     * PasswordEncoder est injecté depuis ApplicationConfig.
     * On l'utilise pour hasher les mots de passe AVANT de les stocker.
     * Même les données initiales ne doivent jamais être stockées en clair.
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * Point d'entrée appelé par Spring Boot après le démarrage complet.
     *
     * @param args arguments de ligne de commande (non utilisés ici)
     */
    @Override
    public void run(String... args) {

        /*
         * Création du compte ADMIN par défaut.
         *
         * existsByEmail() vérifie d'abord si le compte existe déjà
         * pour ne pas créer de doublon lors des redémarrages.
         *
         * Ce compte est actif dès le départ (actif = true) car il faut
         * au moins un ADMIN pour activer les autres comptes.
         */
        if (!userRepository.existsByEmail("admin@api.com")) {
            User admin = User.builder()
                    .nom("Admin")
                    .prenom("Super")
                    .email("admin@api.com")
                    // encode() applique BCrypt : jamais stocker "Admin1234!" directement
                    .motDePasse(passwordEncoder.encode("Admin1234!"))
                    .role(Role.ADMIN)
                    .actif(true) // l'ADMIN initial est actif immédiatement
                    .build();

            userRepository.save(admin);
            // Le log informe l'équipe des credentials de test disponibles
            log.info("=== Compte ADMIN créé : admin@api.com / Admin1234! ===");
        }

        /*
         * Création d'un compte EXPLOITANT de démonstration.
         *
         * Permet de tester immédiatement les différences de droits entre
         * ADMIN et EXPLOITANT sans avoir à créer un utilisateur via l'API.
         *
         * En production, ce compte ne devrait pas exister.
         * On peut conditionner sa création avec un profil Spring :
         *   @Profile("!prod")  → créé seulement hors production
         */
        if (!userRepository.existsByEmail("exploitant@api.com")) {
            User exploitant = User.builder()
                    .nom("Dupont")
                    .prenom("Jean")
                    .email("exploitant@api.com")
                    .motDePasse(passwordEncoder.encode("Exploit1234!"))
                    .role(Role.EXPLOITANT)
                    .actif(true)
                    .build();

            userRepository.save(exploitant);
            log.info("=== Compte EXPLOITANT créé : exploitant@api.com / Exploit1234! ===");
        }
    }
}
