# Installation locale de PostgreSQL — Radar System

## Prérequis

- Windows 10 ou Windows 11
- PostgreSQL 18
- pgAdmin 4
- Accès au dépôt GitHub du projet

## 1. Créer la base de données

Dans pgAdmin 4 :

1. Développer `Servers`.
2. Développer `PostgreSQL 18`.
3. Faire un clic droit sur `Databases`.
4. Choisir `Create` → `Database`.
5. Saisir `radar_db` comme nom.
6. Choisir `postgres` comme propriétaire.
7. Cliquer sur `Save`.

## 2. Créer les rôles applicatifs

1. Se connecter à la base `postgres`.
2. Ouvrir `Tools` → `Query Tool`.
3. Ouvrir le fichier `roles.sql` depuis le dossier `Server/Database`.
4. Exécuter le script.

Les rôles suivants seront créés :
- `c_server`
- `spring_server`

Dans `Login/Group Roles`, ouvrir les propriétés de chaque rôle et définir un mot de passe personnel dans l'onglet `Definition`.

Ne jamais publier ces mots de passe sur GitHub.

## 3. Créer les tables

1. Sélectionner la base `radar_db`.
2. Ouvrir `Tools` → `Query Tool`.
3. Ouvrir le fichier `schema.sql`.
4. Exécuter le script.

Les quatre tables seront créées :
- `users`
- `radars`
- `radar_settings`
- `radar_last_scan`

## 4. Attribuer les permissions

En restant connecté à `radar_db` :

1. Ouvrir le fichier `permissions.sql`.
2. Exécuter le script.

Les permissions nécessaires seront attribuées aux deux rôles applicatifs.

## 5. Vérifier l'installation

Dans pgAdmin, développer :

`radar_db` → `Schemas` → `public` → `Tables`

Vérifier la présence des quatre tables.

Dans `Login/Group Roles`, vérifier la présence des deux rôles.

## Important

- Chaque développeur utilise sa propre base locale `radar_db`.
- Les mots de passe restent personnels et ne sont pas partagés sur GitHub.
- Ne pas exécuter `schema.sql` une deuxième fois sur une base déjà initialisée.
- Les structures JSONB des paramètres et des résultats de scan doivent être coordonnées avec les développeurs C et Spring Boot.
