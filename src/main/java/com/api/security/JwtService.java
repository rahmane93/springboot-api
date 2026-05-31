package com.api.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * ============================================================
 *  SERVICE JWT — Génération et validation des tokens
 * ============================================================
 *
 * JWT = JSON Web Token. C'est un standard (RFC 7519) pour transmettre
 * des informations de façon sécurisée entre deux parties sous forme de token.
 *
 * --- Structure d'un JWT ---
 * Un JWT est composé de 3 parties séparées par des points :
 *
 *   eyJhbGciOiJIUzI1NiJ9        ← HEADER  (algorithme de signature)
 *   .eyJzdWIiOiJ1c2VyQGFwaS5j  ← PAYLOAD (données : email, rôle, dates)
 *   .SflKxwRJSMeKKF2QT4fwpMeJf  ← SIGNATURE (garantit l'intégrité)
 *
 * Chaque partie est encodée en Base64URL (lisible, mais non chiffré !).
 * La signature, elle, est calculée avec une clé secrète connue seulement
 * du serveur → personne ne peut falsifier le token sans cette clé.
 *
 * --- Contenu du PAYLOAD (Claims) ---
 * Notre token contient :
 *   - sub (subject)  : l'email de l'utilisateur
 *   - role           : le rôle (ROLE_ADMIN ou ROLE_EXPLOITANT)
 *   - iat (issued at): date de création du token
 *   - exp (expiration): date d'expiration (24h par défaut)
 *
 * --- Sécurité ---
 * Le token est SIGNÉ mais pas CHIFFRÉ : son contenu est lisible par n'importe qui.
 * Ne jamais y mettre de données sensibles (mot de passe, données personnelles...).
 * Ce qui est sécurisé, c'est l'impossibilité de le MODIFIER sans invalider la signature.
 *
 * --- @Value ---
 * Injecte les valeurs depuis application.properties :
 *   app.jwt.secret     → clé secrète en Base64
 *   app.jwt.expiration → durée de validité en millisecondes
 */
@Service
@Slf4j
public class JwtService {

    /**
     * Clé secrète HMAC-SHA256 en Base64 (depuis application.properties).
     * IMPORTANT : cette clé ne doit jamais être committée dans un dépôt public.
     * En production, elle doit venir d'une variable d'environnement ou d'un vault.
     */
    @Value("${app.jwt.secret}")
    private String secretKey;

    /**
     * Durée de validité du token en millisecondes (86400000 = 24 heures).
     * Après expiration, le client doit se reconnecter pour obtenir un nouveau token.
     */
    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    /**
     * Génère un token JWT pour un utilisateur authentifié.
     *
     * On ajoute le rôle dans les claims pour que le client puisse
     * adapter son interface sans avoir à refaire un appel API.
     *
     * @param userDetails l'utilisateur pour lequel créer le token
     * @return le token JWT signé sous forme de chaîne compacte
     */
    public String generateToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        // On ajoute le rôle comme claim personnalisé (ex: "ROLE_ADMIN")
        claims.put("role", userDetails.getAuthorities().iterator().next().getAuthority());
        return buildToken(claims, userDetails.getUsername(), jwtExpiration);
    }

    /**
     * Construit le token JWT avec tous ses composants.
     *
     * Jwts.builder() est l'API fluide de la librairie jjwt.
     * Chaque méthode enchaînée configure une partie du token :
     *
     * @param claims   les données personnalisées à embarquer (rôle ici)
     * @param subject  l'identifiant principal (email de l'utilisateur)
     * @param expiration durée de validité en millisecondes
     * @return le token JWT sérialisé (3 parties séparées par des points)
     */
    private String buildToken(Map<String, Object> claims, String subject, long expiration) {
        return Jwts.builder()
                .claims(claims)                                         // payload personnalisé
                .subject(subject)                                       // claim standard "sub" = email
                .issuedAt(new Date())                                   // claim standard "iat" = maintenant
                .expiration(new Date(System.currentTimeMillis() + expiration)) // claim "exp"
                .signWith(getSigningKey())                              // signe avec HMAC-SHA256
                .compact();                                             // sérialise en "header.payload.signature"
    }

    /**
     * Extrait l'email (username) depuis un token JWT.
     * C'est le claim "sub" (subject) du payload.
     *
     * Utilisé par JwtAuthenticationFilter pour identifier l'utilisateur
     * à chaque requête entrante.
     *
     * @param token le token JWT à analyser
     * @return l'email de l'utilisateur contenu dans le token
     */
    public String extractUsername(String token) {
        // Claims::getSubject est une référence de méthode équivalente à : claims -> claims.getSubject()
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Vérifie qu'un token est valide pour un utilisateur donné.
     *
     * Deux conditions doivent être remplies simultanément :
     *   1. L'email dans le token correspond à l'utilisateur chargé depuis la base
     *      (protection contre la réutilisation d'un token d'un autre utilisateur)
     *   2. Le token n'est pas expiré
     *
     * @param token       le token JWT à valider
     * @param userDetails l'utilisateur chargé depuis la base de données
     * @return true si le token est valide pour cet utilisateur
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    /**
     * Vérifie si la date d'expiration du token est passée.
     *
     * @param token le token à vérifier
     * @return true si le token a expiré
     */
    private boolean isTokenExpired(String token) {
        // before(new Date()) : la date d'expiration est-elle avant maintenant ?
        return extractExpiration(token).before(new Date());
    }

    /**
     * Extrait la date d'expiration du token.
     * Claims::getExpiration → récupère le claim standard "exp".
     */
    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Méthode générique pour extraire n'importe quel claim du token.
     *
     * Le paramètre Function<Claims, T> est un pattern fonctionnel :
     * on passe une fonction qui sait extraire le claim voulu.
     *
     * Exemples d'utilisation :
     *   extractClaim(token, Claims::getSubject)    → extrait l'email
     *   extractClaim(token, Claims::getExpiration) → extrait la date d'expiration
     *   extractClaim(token, c -> c.get("role"))    → extrait le rôle personnalisé
     *
     * Ce pattern évite de dupliquer le code de parsing pour chaque claim.
     *
     * @param token          le token à parser
     * @param claimsResolver fonction qui extrait le claim souhaité
     * @param <T>            type de retour du claim (String, Date, etc.)
     * @return la valeur du claim extrait
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Parse et valide le token JWT, puis retourne tous ses claims.
     *
     * La librairie jjwt vérifie automatiquement :
     *   - La signature HMAC (le token n'a pas été falsifié)
     *   - La date d'expiration (le token n'est pas périmé)
     *
     * Si l'une de ces vérifications échoue, une JwtException est levée
     * et interceptée dans JwtAuthenticationFilter.
     *
     * @param token le token JWT à parser
     * @return l'ensemble des claims (payload décodé)
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())  // configure la clé de vérification
                .build()
                .parseSignedClaims(token)     // parse ET vérifie la signature
                .getPayload();                // retourne uniquement le payload (claims)
    }

    /**
     * Reconstitue la clé secrète cryptographique depuis la configuration.
     *
     * La clé dans application.properties est une chaîne Base64.
     * On la décode en tableau de bytes, puis on la convertit en SecretKey
     * compatible avec l'algorithme HMAC-SHA256.
     *
     * HMAC-SHA256 = Hash-based Message Authentication Code with SHA-256.
     * C'est l'algorithme standard pour les JWT (désigné par "HS256").
     *
     * @return la clé secrète prête à l'emploi pour signer/vérifier
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
