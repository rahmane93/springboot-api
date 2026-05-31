package com.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ============================================================
 *  POINT D'ENTRÉE DE L'APPLICATION
 * ============================================================
 *
 * C'est ici que Spring Boot démarre. Cette classe contient la
 * méthode main() qui lance toute l'application.
 *
 * @SpringBootApplication est un raccourci qui active trois
 * annotations en une seule :
 *
 *   1. @Configuration      → cette classe peut déclarer des beans Spring
 *   2. @EnableAutoConfiguration → Spring Boot détecte et configure
 *                                  automatiquement les dépendances présentes
 *                                  dans le classpath (ex: H2, JPA, Security...)
 *   3. @ComponentScan      → Spring scanne tous les sous-packages de
 *                            "com.api" pour trouver les composants
 *                            (@Service, @Repository, @Controller, etc.)
 *
 * Au démarrage, Spring Boot :
 *   - Crée le contexte applicatif (le conteneur de beans)
 *   - Configure la base de données H2 en mémoire
 *   - Applique le schéma JPA (création des tables)
 *   - Lance le serveur Tomcat embarqué sur le port 8080
 *   - Exécute les CommandLineRunner (ex: DataInitializer)
 */
@SpringBootApplication
public class GestionApiApplication {

    public static void main(String[] args) {
        // SpringApplication.run() démarre le contexte Spring et le serveur web.
        // On lui passe la classe courante pour qu'il sache d'où partir pour
        // le scan des composants.
        SpringApplication.run(GestionApiApplication.class, args);
    }
}
