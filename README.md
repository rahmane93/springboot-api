# API REST — Gestion Utilisateurs & Produits

**Spring Boot 3.2 · Java 17 · JWT · postgres · Spring Security**

---

## 🚀 Démarrage rapide

```bash
mvn spring-boot:run
```

L'application démarre sur `http://localhost:8080`.

**Comptes créés automatiquement :**

| Email                | Mot de passe   | Rôle       |
| -------------------- | -------------- | ---------- |
| `admin@api.com`      | `Admin1234!`   | ADMIN      |
| `exploitant@api.com` | `Exploit1234!` | EXPLOITANT |

Console H2 : `http://localhost:8080/h2-console`

- JDBC URL : `jdbc:h2:mem:gestiondb`
- Username : `sa` / Password : _(vide)_

---

## 🔐 Authentification

### Login

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "admin@api.com",
  "motDePasse": "Admin1234!"
}
```

**Réponse :**

```json
{
  "success": true,
  "message": "Connexion réussie",
  "data": {
    "token": "eyJ...",
    "type": "Bearer",
    "email": "admin@api.com",
    "role": "ADMIN"
  }
}
```

Toutes les requêtes suivantes nécessitent le header :

```
Authorization: Bearer <token>
```

---

## 📦 API Produits

| Méthode  | Endpoint                     | Rôle              | Description                       |
| -------- | ---------------------------- | ----------------- | --------------------------------- |
| `GET`    | `/api/products`              | ADMIN, EXPLOITANT | Liste tous les produits actifs    |
| `GET`    | `/api/products/{id}`         | ADMIN, EXPLOITANT | Récupère un produit par id        |
| `GET`    | `/api/products/search?q=xxx` | ADMIN, EXPLOITANT | Recherche par libellé             |
| `POST`   | `/api/products`              | ADMIN             | Crée un produit                   |
| `PUT`    | `/api/products/{id}`         | ADMIN             | Met à jour un produit             |
| `DELETE` | `/api/products/{id}`         | ADMIN             | Suppression logique (soft delete) |

### Créer un produit

```http
POST /api/products
Authorization: Bearer <token_admin>
Content-Type: application/json

{
  "libelle": "Ordinateur portable",
  "prix": 999.99
}
```

### Rechercher un produit

```http
GET /api/products/search?q=ordi
Authorization: Bearer <token>
```

---

## 👤 API Utilisateurs

| Méthode | Endpoint                   | Rôle         | Description                   |
| ------- | -------------------------- | ------------ | ----------------------------- |
| `POST`  | `/api/users`               | ADMIN        | Crée un utilisateur (inactif) |
| `PATCH` | `/api/users/{id}/activate` | ADMIN        | Active le compte              |
| `PUT`   | `/api/users/{id}/profile`  | Propriétaire | Met à jour nom/prénom         |
| `PATCH` | `/api/users/{id}/password` | Propriétaire | Change le mot de passe        |

### Créer un utilisateur

```http
POST /api/users
Authorization: Bearer <token_admin>
Content-Type: application/json

{
  "nom": "Martin",
  "prenom": "Sophie",
  "email": "sophie.martin@example.com",
  "motDePasse": "MotDePasse1!",
  "role": "EXPLOITANT"
}
```

### Activer un compte

```http
PATCH /api/users/{id}/activate
Authorization: Bearer <token_admin>
```

### Modifier son profil

```http
PUT /api/users/{id}/profile
Authorization: Bearer <token_utilisateur>
Content-Type: application/json

{
  "nom": "Martin",
  "prenom": "Sophie-Marie"
}
```

### Changer son mot de passe

```http
PATCH /api/users/{id}/password
Authorization: Bearer <token_utilisateur>
Content-Type: application/json

{
  "ancienMotDePasse": "MotDePasse1!",
  "nouveauMotDePasse": "NouveauMDP2!"
}
```

---

## 🏗️ Architecture

```
src/main/java/com/api/
├── config/
│   ├── SecurityConfig.java       # Config Spring Security + JWT
│   └── DataInitializer.java      # Données initiales (admin + exploitant)
├── controller/
│   ├── AuthController.java       # POST /api/auth/login
│   ├── UserController.java       # CRUD utilisateurs
│   └── ProductController.java    # CRUD produits
├── dto/
│   ├── ApiResponse.java          # Enveloppe de réponse unifiée
│   ├── AuthDto.java
│   ├── UserDto.java
│   └── ProductDto.java
├── entity/
│   ├── User.java                 # Implémente UserDetails
│   └── Product.java              # Avec champ deletedAt (soft delete)
├── enums/
│   └── Role.java                 # ADMIN, EXPLOITANT
├── exception/
│   ├── BusinessException.java
│   ├── ResourceNotFoundException.java
│   └── GlobalExceptionHandler.java
├── repository/
│   ├── UserRepository.java
│   └── ProductRepository.java
├── security/
│   ├── JwtService.java           # Génération / validation JWT
│   └── JwtAuthenticationFilter.java
└── service/
    ├── AuthService.java
    ├── UserService.java
    └── ProductService.java
```

---

## 🔒 Règles de sécurité

| Opération                               | EXPLOITANT | ADMIN |
| --------------------------------------- | :--------: | :---: |
| Se connecter                            |     ✅     |  ✅   |
| Lister / chercher les produits          |     ✅     |  ✅   |
| Créer / modifier / supprimer un produit |     ❌     |  ✅   |
| Créer un utilisateur                    |     ❌     |  ✅   |
| Activer un compte                       |     ❌     |  ✅   |
| Modifier son propre profil              |     ✅     |  ✅   |
| Changer son propre mot de passe         |     ✅     |  ✅   |

---

## ⚙️ Configuration JWT (`application.properties`)

```properties
app.jwt.secret=<clé Base64 256-bit>
app.jwt.expiration=86400000   # 24h en millisecondes
```
