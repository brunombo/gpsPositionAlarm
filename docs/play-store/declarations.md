# Déclarations « Contenu de l'application » : réponses préparées

Réponses fondées sur le comportement réel du code (version 1.1). Relisez chaque question dans la console : les formulaires évoluent. Les rubriques non vérifiées sont marquées **[À VÉRIFIER]**.

## 1. Questions générales

| Rubrique | Réponse |
|---|---|
| Politique de confidentialité | URL GitHub Pages (guide, étape 4) |
| Publicités | Non, l'application ne contient pas de publicité |
| Accès à l'application | Aucune connexion, tout est accessible |
| Public cible | 13 ans et plus, ou 18 ans et plus ; ne pas cibler les enfants. **[À VÉRIFIER]** les tranches proposées dans la console |
| Application d'actualités, santé, finance, gouvernement | Non |
| ID de publicité | Non utilisé |

## 2. Classification du contenu (questionnaire IARC)

Réponses à donner : pas de violence, pas de contenu sexuel, pas de langage grossier, pas de substances, pas de jeu d'argent, pas de contenu généré par les utilisateurs, pas d'achats, pas de partage de la localisation avec d'autres utilisateurs. La catégorie d'application est « utilitaire ». Le niveau est attribué par IARC à l'issue du questionnaire : ne pas annoncer de classement avant son résultat.

## 3. Service de premier plan, type « location »

Permissions : `FOREGROUND_SERVICE_LOCATION` et permission de localisation à l'exécution (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`), déjà dans le manifeste. Service : `ProximityService` (`foregroundServiceType="location"`).

Champs demandés par Google pour chaque type ; textes à copier :

**Fonction concernée (description)**

L'utilisateur choisit une destination et un rayon, puis touche « Démarrer ». Un service de premier plan avec notification permanente lit la position GPS pendant que l'écran est éteint ou qu'une autre application est ouverte, la compare à la destination sur l'appareil et déclenche une alarme à l'entrée dans la zone. La position n'est jamais transmise.

**Impact sur l'utilisateur si le service est différé ou interrompu**

L'alarme n'est pas déclenchée à l'arrivée : l'utilisateur, souvent endormi ou distrait en transport, rate sa destination. Le système ne peut pas différer ce travail sans retarder ou supprimer l'alerte, qui dépend de la position en temps réel.

**Cas d'usage à sélectionner**

Choisir dans la liste de la console le cas le plus proche de la **géorepérage / alertes de zone** (déclenchement d'une action à l'entrée dans un périmètre). **[À VÉRIFIER]** le libellé exact proposé.

**Vidéo de démonstration**

Lien (YouTube, non répertoriée) vers la vidéo décrite dans `script-video.md`. Elle doit montrer l'utilisateur effectuant les étapes dans l'application : choix du lieu, rayon, démarrage, notification, alarme.

## 4. Intention plein écran (`USE_FULL_SCREEN_INTENT`)

Android 14+ n'accorde automatiquement la permission qu'aux applications dont la fonction principale est l'alarme ou l'appel. L'application teste `canUseFullScreenIntent()` et, si besoin, propose d'ouvrir le réglage système.

**Justification à saisir**

L'alarme de proximité réveille l'utilisateur à l'approche de sa destination. L'écran d'alarme s'affiche par-dessus l'écran verrouillé et comporte un seul bouton pour couper la sonnerie, comme un réveil. Sans lui, l'utilisateur doit déverrouiller le téléphone dans un moment où il dort ou est distrait.

**Plan B si la demande est refusée**

Retirer `USE_FULL_SCREEN_INTENT` du manifeste. L'alarme continue de sonner (flux alarme, vibration) et la notification reste visible ; seul l'affichage automatique par-dessus l'écran verrouillé disparaît.

## 5. Autres permissions du manifeste

| Permission | Usage |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | recherche d'adresse (IGN), tuiles de carte (OpenStreetMap) |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | position pour l'alarme et pour afficher « Ma position » |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | surveillance écran éteint |
| `POST_NOTIFICATIONS` | notification de surveillance et d'alarme |
| `VIBRATE` | vibration de l'alarme |
| `WAKE_LOCK` | maintenir la surveillance, limitée à 12 h |
| `USE_FULL_SCREEN_INTENT` | voir section 4 |

La permission `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` a été **retirée** : risquée sur Google Play (autorisée seulement quand l'optimisation casse la fonction principale). Un bouton ouvre à la place la liste des réglages de batterie, sans permission.

Pas de localisation en arrière-plan (`ACCESS_BACKGROUND_LOCATION` absente) : le service de premier plan suffit, ce qui évite la déclaration associée.

## 6. Sécurité des données (Data safety)

Principe Google : « collecter » = transmettre hors de l'appareil. Les données traitées seulement sur l'appareil n'ont pas à être déclarées.

**Collecte et partage de données : Oui**, car deux services tiers reçoivent des données.

| Donnée | Collectée | Partagée | Finalité | Facultative | Chiffrée en transit |
|---|---|---|---|---|---|
| Localisation approximative ou précise : coordonnées du **point touché sur la carte** (pas la position de l'appareil) | Oui | Oui (IGN) | Fonctionnalité de l'application (libellé d'adresse) | Non requise : on peut ne pas toucher la carte | Oui (HTTPS) |
| Texte d'adresse saisi (catégorie « Autres », ou recherche) | Oui | Oui (IGN) | Fonctionnalité de l'application | Oui | Oui (HTTPS) |
| Adresse IP (par les tuiles OSM et l'IGN) | Selon la lecture de Google, la localisation déduite de l'IP est à déclarer | Oui | Fonctionnalité de l'application | Non | Oui |

À cocher : les données ne sont pas vendues ; pas utilisées pour la publicité ; l'utilisateur peut demander la suppression : **aucune donnée n'est conservée côté développeur** (pas de serveur). **[À VÉRIFIER]** si la console considère l'IGN et OSM comme des « fournisseurs de services » (non-partage) ou des tiers (partage) : en cas de doute, déclarer le partage.

La position GPS de l'appareil n'est pas collectée.

## 7. Autres déclarations à cocher

- Conformité aux règles de l'API de la politique de familles : non applicable (public non enfant).
- Fonctions financières, santé, VPN, accessibilité : non.
- Application de messagerie ou SMS : non.
- Pays de distribution : à votre convenance ; la fiche et la politique sont en français et anglais.
- Lois américaines sur l'exportation : l'application n'utilise pas de chiffrement propriétaire ; **[À VÉRIFIER]** la case dans la console.
