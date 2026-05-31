# 📚 Guide d'utilisation de la Collection Postman

## 📋 Vue d'ensemble

Cette collection Postman contient tous les endpoints de l'API de gestion Spring Boot organisés en 3 groupes principaux :

- **Authentication** : Authentification et obtention du token JWT
- **Products** : Gestion des produits (CRUD)
- **Users** : Gestion des utilisateurs

## 🚀 Installation

### 1. Importer la collection

1. Ouvrez Postman
2. Cliquez sur **Import**
3. Sélectionnez le fichier `API-Gestion.postman_collection.json`

### 2. Importer l'environnement

1. Cliquez sur **Import**
2. Sélectionnez le fichier `Postman-Environment-Local.postman_environment.json`
3. Sélectionnez cet environnement dans la liste déroulante en haut à droite

## 🔐 Authentification

### Première connexion

1. **Allez sur** : `Authentication → Login`
2. **Utilisateur par défaut** :
   - Email: `admin@api.com`
   - Mot de passe: `Admin1234!`
3. **Cliquez** sur **Send**

### Token JWT automatique

Le token JWT est **automatiquement sauvegardé** dans la variable `token` après une connexion réussie.

- Tous les autres endpoints l'utilisent automatiquement dans l'en-tête `Authorization: Bearer {token}`
- Le token expire après 24h (configurable dans `application.properties`)

**Pour changer d'utilisateur** :

1. Modifiez les valeurs `email` et `motDePasse` dans le body du login
2. Cliquez **Send**
3. Le nouveau token remplacera l'ancien

## 📊 Endpoints disponibles

### 🔑 Authentication

```
POST /api/auth/login
```

- **Accès** : Public (aucune authentification requise)
- **Description** : Authentification et obtention du token JWT
- **Exemple** : [Login](##-réponse-exemple)

### 📦 Products

#### Créer un produit

```
POST /api/products
```

- **Accès** : ADMIN uniquement
- **Retour** : 201 Created
- **Exemple body** :

```json
{
  "libelle": "Ordinateur Portable",
  "prix": 1299.99
}
```

#### Récupérer tous les produits

```
GET /api/products
```

- **Accès** : ADMIN ou EXPLOITANT
- **Retour** : 200 OK (liste vide si aucun)

#### Rechercher des produits

```
GET /api/products/search?q=terme
```

- **Accès** : ADMIN ou EXPLOITANT
- **Paramètre** : `q` = terme de recherche
- **Exemple** : `/api/products/search?q=ordinateur`

#### Mettre à jour un produit

```
PUT /api/products/{id}
```

- **Accès** : ADMIN uniquement
- **Paramètre URL** : `id` = UUID du produit
- **Retour** : 200 OK
- **Exemple body** :

```json
{
  "libelle": "Ordinateur Portable Pro",
  "prix": 1599.99
}
```

#### Supprimer un produit

```
DELETE /api/products/{id}
```

- **Accès** : ADMIN uniquement
- **Paramètre URL** : `id` = UUID du produit
- **Retour** : 200 OK (suppression logique - soft delete)

### 👥 Users

#### Créer un utilisateur

```
POST /api/users
```

- **Accès** : ADMIN uniquement
- **Retour** : 201 Created
- **Important** : Le compte créé est INACTIF par défaut
- **Exemple body** :

```json
{
  "nom": "Dupont",
  "prenom": "Jean",
  "email": "jean.dupont@example.com",
  "motDePasse": "SecurePassword123!",
  "role": "EXPLOITANT"
}
```

- **Rôles disponibles** : `ADMIN`, `EXPLOITANT`

#### Activer un utilisateur

```
PATCH /api/users/{id}/activate
```

- **Accès** : ADMIN uniquement
- **Paramètre URL** : `id` = UUID de l'utilisateur
- **Retour** : 200 OK
- **Note** : Nécessaire pour que l'utilisateur puisse se connecter

#### Mettre à jour le profil

```
PUT /api/users/{id}/profile
```

- **Accès** : Utilisateur authentifié (peut modifier son propre profil seulement)
- **Paramètre URL** : `id` = UUID de l'utilisateur
- **Retour** : 200 OK
- **Exemple body** :

```json
{
  "nom": "Dupont",
  "prenom": "Jean-Pierre"
}
```

#### Changer le mot de passe

```
PATCH /api/users/{id}/password
```

- **Accès** : Utilisateur authentifié (peut changer son propre mot de passe seulement)
- **Paramètre URL** : `id` = UUID de l'utilisateur
- **Retour** : 200 OK
- **Sécurité** : L'ancien mot de passe doit être fourni
- **Exemple body** :

```json
{
  "ancienMotDePasse": "SecurePassword123!",
  "nouveauMotDePasse": "NewSecurePassword456!"
}
```

## 💾 Réponses attendues

### ✅ Format de réponse réussie (200 OK)

```json
{
  "success": true,
  "message": "Connexion réussie",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "type": "Bearer",
    "email": "admin@api.com",
    "role": "ADMIN"
  },
  "timestamp": "2024-01-15T10:30:00"
}
```

### ❌ Erreur d'authentification (401 Unauthorized)

```json
{
  "success": false,
  "message": "Email ou mot de passe incorrect",
  "data": null,
  "timestamp": "2024-01-15T10:30:00"
}
```

### ❌ Erreur de validation (400 Bad Request)

```json
{
  "success": false,
  "message": "Erreur de validation",
  "errors": {
    "email": "Email invalide",
    "motDePasse": "Le mot de passe doit contenir au moins 8 caractères"
  },
  "timestamp": "2024-01-15T10:30:00"
}
```

### ❌ Ressource non trouvée (404 Not Found)

```json
{
  "success": false,
  "message": "Produit non trouvé",
  "data": null,
  "timestamp": "2024-01-15T10:30:00"
}
```

## 🎯 Scénarios de test typiques

### Scénario 1 : Créer et lister des produits

1. **Login** : Utilisez le compte ADMIN
2. **Create Product** : Créez un nouveau produit
3. **Get All Products** : Visualisez la liste (devrait contenir le produit créé)
4. **Search Products** : Recherchez par libellé
5. **Update Product** : Modifiez le produit créé
6. **Delete Product** : Supprimez le produit

### Scénario 2 : Gérer les utilisateurs

1. **Login** : Utilisez le compte ADMIN
2. **Create User** : Créez un nouvel utilisateur
3. **Activate User** : Activez le compte (copiez l'ID de la réponse précédente)
4. **Login** : Authentifiez-vous avec le nouvel utilisateur
5. **Update Profile** : Modifiez votre profil
6. **Change Password** : Changez votre mot de passe

## 🔧 Configuration avancée

### Variables d'environnement disponibles

- `baseUrl` : URL de base de l'API (par défaut: `http://localhost:8080`)
- `token` : Token JWT (défini automatiquement après login)
- `userRole` : Rôle de l'utilisateur connecté
- `userEmail` : Email de l'utilisateur connecté
- `adminEmail` : Email de l'administrateur
- `adminPassword` : Mot de passe de l'administrateur

### Créer un nouvel environnement

1. Cliquez sur **Environments** (gauche)
2. **+** → **Create new environment**
3. Copiez les variables du fichier `Postman-Environment-Local.postman_environment.json`
4. Modifiez les valeurs selon votre environnement
5. Cliquez **Save**

### Utiliser des variables dans les requêtes

```
{{baseUrl}}/api/products                    # Utiliser baseUrl
{id: {{productId}}}                         # Utiliser productId
Authorization: Bearer {{token}}             # Utiliser token
```

## 📝 Notes importantes

### Sécurité

- ✅ Le token JWT expire après 24h
- ✅ Les mots de passe sont hashés en BCrypt
- ✅ Les mots de passe ne sont JAMAIS retournés dans les réponses API
- ✅ Les suppressions de produits sont logiques (soft delete)

### Contrôle d'accès

- 🔐 **ADMIN** : Accès complet (CRUD produits, gestion utilisateurs)
- 🔐 **EXPLOITANT** : Lecture seule (lister et rechercher produits)
- 🔐 **Utilisateur authentifié** : Peut modifier son propre profil/mot de passe

### Validation

- 📋 Email doit être valide (format)
- 📋 Email doit être unique
- 📋 Mot de passe min 8 caractères
- 📋 Prix produit doit être > 0
- 📋 Libellé produit obligatoire

## 🆘 Dépannage

### Erreur: "Unauthorized" au login

- Vérifiez l'email et le mot de passe
- Vérifiez que le compte existe et est actif
- Vérifiez l'URL de base (`baseUrl`)

### Erreur: "Forbidden" (403)

- Vous n'avez pas les permissions requises
- Vérifiez votre rôle (ADMIN/EXPLOITANT)
- Vérifiez que vous êtes authentifié

### Erreur: "Token expired"

- Reconnectez-vous via le endpoint **Login**
- Le nouveau token remplacera l'ancien automatiquement

### Erreur: "Connection refused"

- L'API n'est pas en cours d'exécution
- Vérifiez que le serveur Spring Boot est lancé
- Vérifiez la `baseUrl` dans l'environnement

## 📚 Ressources supplémentaires

- [Documentation Postman](https://learning.postman.com/)
- [JWT (JSON Web Tokens)](https://jwt.io/)
- [REST API Best Practices](https://restfulapi.net/)

---

**Dernière mise à jour** : 2024-01-15
**Version API** : 1.0
