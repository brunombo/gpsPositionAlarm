# Publier « Alarme de proximité » sur Google Play

Guide pas à pas. État des exigences vérifié le 2026-12-14 sur les pages officielles Google (liens en fin de document).
Les points marqués **[À VÉRIFIER]** n'ont pas pu être confirmés ; la Play Console fait foi.

Ce que Claude a préparé dans ce dépôt : le projet (API 36, AAB signé par GitHub Actions), les textes de la fiche, les déclarations, la politique de confidentialité, le script vidéo, l'icône 512 px et l'image de présentation. Ce que **vous** devez faire : tout ce qui se passe dans la Play Console, la création de la clé, les captures d'écran réelles, la vidéo et les tests.

## Vue d'ensemble

| Étape | Qui | Durée indicative |
|---|---|---|
| 1. Compte développeur (25 USD) | Vous | 1 jour, selon la vérification d'identité |
| 2. Clé de signature + secrets GitHub | Vous | 15 min |
| 3. Générer l'AAB signé (GitHub Actions) | Vous (clic) | 2 min |
| 4. Héberger la politique de confidentialité (GitHub Pages) | Vous | 10 min |
| 5. Créer l'application dans la Play Console | Vous | 15 min |
| 6. Fiche de présentation (textes + visuels + captures) | Vous | 1 h |
| 7. Contenu de l'application (déclarations) | Vous | 1 h + vidéo |
| 8. Test fermé : 12 testeurs, 14 jours consécutifs | Vous + testeurs | au moins 14 jours |
| 9. Demande d'accès à la production, puis publication | Vous | délai de revue non publié par Google |

**Chemin critique :** l'étape 8 impose au moins 14 jours. Commencez par elle dès que l'AAB est prêt.

## Avant de commencer : trois points de risque

1. **Alarme de localisation et intention plein écran.** La permission `USE_FULL_SCREEN_INTENT` exige une déclaration. Android 14+ ne l'accorde automatiquement qu'aux applications dont la fonction principale est l'alarme ou l'appel. Une « alarme de proximité » peut être jugée hors catégorie ; l'application teste `canUseFullScreenIntent()` et propose alors d'ouvrir le réglage. Si la déclaration est refusée, retirez la permission : l'alarme sonne quand même, via notification (voir `declarations.md`, section 4).
2. **Service de premier plan « location ».** Déclaration obligatoire avec une vidéo (section 3 de `declarations.md`, script dans `script-video.md`).
3. **Tuiles OpenStreetMap.** Le service public n'a pas de garantie de disponibilité, son accès peut être retiré sans préavis et il impose attribution visible et User-Agent identifiable (déjà faits dans la version 1.1). Pour une diffusion large, prévoyez un fournisseur de tuiles dédié.

## Étape 1 : compte développeur

1. Ouvrez la Play Console (play.google.com/console) avec le compte Google que vous voulez associer durablement à l'application.
2. Frais d'inscription unique : **25 USD**. Il faut une pièce d'identité officielle et une carte de crédit au nom légal ; les cartes prépayées sont refusées.
3. Compte **personnel** : vous devez aussi valider un appareil Android avec l'application mobile Play Console.
4. Choisissez « personnel » ou « organisation ». Pour un compte personnel créé après le 13 novembre 2023, le test fermé de l'étape 8 est obligatoire. Pour un compte d'organisation, la page de Google ne précise pas l'exigence : **[À VÉRIFIER]** dans la console.

## Étape 2 : clé de signature et secrets GitHub

Deux clés existent. Avec **Play App Signing** (proposé à la première version), Google conserve la clé de signature finale ; la vôtre sert de **clé d'importation** pour prouver que l'AAB vient de vous. Vous pouvez aussi fournir votre propre clé de signature.

Créez la clé d'importation (Windows 11, PowerShell, JDK installé ; le mot de passe de clé doit être identique à celui du magasin pour un PKCS12) :

```powershell
keytool -genkeypair -v -keystore alarme.jks -storetype PKCS12 -alias alarme -keyalg RSA -keysize 2048 -validity 10000
```

Conservez `alarme.jks` et son mot de passe dans un gestionnaire de mots de passe, **hors du dépôt** (`.gitignore` exclut déjà `*.jks`). Sans elle, vous ne pourrez plus publier de mises à jour sans passer par une réinitialisation de clé auprès de Google.

Encodez le fichier :

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\alarme.jks))) | Set-Clipboard
```

Dans GitHub : *Settings → Secrets and variables → Actions → New repository secret*, quatre secrets :

| Nom | Contenu |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | le contenu base64 copié ci-dessus |
| `ANDROID_KEYSTORE_PASSWORD` | mot de passe du magasin |
| `ANDROID_KEY_ALIAS` | `alarme` |
| `ANDROID_KEY_PASSWORD` | même mot de passe |

Ne collez jamais ces valeurs dans un chat ni dans un fichier du dépôt.

## Étape 3 : générer l'AAB

1. *Actions → Construire l'APK et l'AAB → Run workflow* (branche `main`).
2. Quand les secrets existent, le workflow produit un APK signé (`alarme-proximite-apk`) **et** un AAB signé (`alarme-proximite-aab`). Sans secrets, il ne produit qu'un APK de débogage.
3. Téléchargez l'artefact `alarme-proximite-aab` et décompressez-le : vous obtenez `app-release.aab`.

Remarque d'état : le build de débogage passe en CI (API 36, aucun avertissement). L'étape de signature et de génération de l'AAB n'a **pas** pu être exécutée ici, faute de secrets ; son premier passage est à surveiller.

Chaque mise à jour future exige un `versionCode` supérieur (`app/build.gradle.kts`, actuellement 2).

## Étape 4 : politique de confidentialité en ligne

La console exige un lien public, même si aucune donnée n'est collectée.

1. Ouvrez `docs/index.html` et remplacez `[NOM DU DÉVELOPPEUR]` et `[ADRESSE E-MAIL DE CONTACT]` (Claude ne connaît pas ces valeurs et n'en a pas inventé).
2. GitHub : *Settings → Pages → Source : Deploy from a branch → `main` / dossier `/docs`*.
3. L'adresse sera de la forme `https://<compte>.github.io/gpsPositionAlarm/` ; **[À VÉRIFIER]** en l'ouvrant dans un navigateur avant de la saisir dans la console.

La politique décrit fidèlement ce que fait l'application (voir « Données » ci-dessous). Si vous modifiez le code, mettez-la à jour.

## Étape 5 : créer l'application

Dans la console : *Créer une application*. Ordre des champs : nom (30 caractères max), langue par défaut, application ou jeu, gratuite ou payante, e-mail de contact, puis les déclarations (règles du programme développeur, lois américaines sur l'exportation, conditions Play App Signing). Nom de package attendu : `fr.brunomenon.alarmeproximite` (définitif une fois publié).

## Étape 6 : fiche de présentation

Textes : `docs/play-store/fiche-store.md` (titre, description courte 80 caractères, description complète 4 000 caractères maximum).

Visuels (`docs/play-store/graphiques/`) :

| Élément | Exigence Google | Fichier fourni |
|---|---|---|
| Icône | PNG 32 bits avec alpha, 512 × 512 px, 1 024 Ko max | `icone-512.png` |
| Image de présentation | JPEG ou PNG 24 bits sans alpha, 1 024 × 500 px | `image-presentation-1024x500.png` |
| Captures d'écran téléphone | 2 à 8, PNG ou JPEG, 8 Mo max, côtés entre 320 et 3 840 px, rapport max 2,3 | **à faire par vous** |

Captures : elles doivent montrer l'expérience réelle, prises sur l'appareil. Proposition : (1) carte avec destination et cercle de rayon, (2) service actif avec notification, (3) écran d'alarme plein écran. Ni main ni doigt à l'écran, texte d'accroche limité à 20 % de l'image, aucune mention de classement ni de prix. Pour être éligible aux formats mis en avant, Google recommande au moins 4 captures d'au moins 1 080 px de large. Je n'ai pas fabriqué de fausses captures.

## Étape 7 : contenu de l'application

Toutes les réponses préparées sont dans `docs/play-store/declarations.md` : politique de confidentialité, publicité, accès à l'application, public cible, classification du contenu, sécurité des données, service de premier plan (location), intention plein écran. Recopiez-les, relisez chaque case : le questionnaire peut avoir évolué.

## Étape 8 : test fermé (12 testeurs, 14 jours)

1. *Tests → Test fermé → Créer une piste* ; ajoutez une liste d'e-mails (comptes Google) ou un groupe.
2. Téléversez l'AAB, ajoutez les notes de version (`fiche-store.md`), publiez la version de test.
3. Recrutez au moins **12 testeurs**, qui doivent accepter l'invitation et rester inscrits **14 jours consécutifs** sans interruption. Une désinscription pendant la période peut compter contre vous : prévoyez une marge de testeurs.
4. Faites-leur tester sur un vrai téléphone, écran verrouillé, avec un rayon d'au moins 100 m (le GPS en intérieur est imprécis).
5. Au terme des 14 jours, la console propose la demande d'accès à la production : répondez au questionnaire sur le test (retours reçus, corrections apportées).

## Étape 9 : production

*Production → Créer une version* : sélectionnez l'AAB (ou promouvez celui du test), notes de version, envoi en revue. Le délai de revue n'est pas indiqué sur la page officielle consultée ; **[À VÉRIFIER]**. Choisissez les pays, puis la publication gérée ou automatique.

## Données : ce que l'application envoie réellement

- **Position GPS de l'appareil** : lue et comparée à la destination sur l'appareil, jamais transmise. Le bouton « Ma position » ne fait que centrer la carte.
- **Destination** : texte d'adresse saisi et coordonnées du point touché sur la carte, envoyés au service de géocodage de l'IGN (`data.geopf.fr`) ; l'adresse IP de l'appareil est visible par ce service.
- **Tuiles de carte** : requêtes vers `tile.openstreetmap.org`, qui voit l'adresse IP, le User-Agent et la zone consultée.
- Destination et rayon sont enregistrés localement (SharedPreferences), supprimés à la désinstallation. Aucun compte, aucune publicité, aucune statistique.

Au sens de Google, « collecter » signifie transmettre des données hors de l'appareil ; les données traitées uniquement sur l'appareil n'ont pas à être déclarées. Les envois vers l'IGN et OSM sont donc déclarés dans `declarations.md`, par prudence et par honnêteté.

## Plus tard : vérification des développeurs Android

Google annonce une vérification des développeurs : protections effectives le 30 septembre 2026 dans quelques pays (Brésil, Indonésie, Singapour, Thaïlande), extension mondiale prévue en 2027. Pour les applications déjà sur Google Play, la page officielle indique que Play enregistre automatiquement 99 % des applications et ne demande pas d'action particulière. Pour l'APK personnel installé hors Play, suivez cette évolution.

## Sources

- Google, « Target API level requirements for Google Play apps » : https://developer.android.com/google/play/requirements/target-sdk (vérifiée le 2026-12-14)
- Google, « Create and set up your app » : https://support.google.com/googleplay/android-developer/answer/9859152 (extrait, 2026-12-13)
- Google, « Create and set up your Play Console developer account » : https://support.google.com/googleplay/android-developer/answer/6112435 (vérifiée le 2026-12-14)
- Google, « Add preview assets to showcase your app » : https://support.google.com/googleplay/android-developer/answer/9866151 (extrait, 2026-12-12)
- Android Developers, « Android developer verification » : https://developer.android.com/developer-verification (extrait, 2026-12-14)
- Foreground service types et déclarations Play, intention plein écran, sécurité des données, politique d'usage des tuiles OSM : pages ouvertes lors de la recherche de la session précédente ; les liens exacts sont à rouvrir dans la console au moment de remplir les formulaires.
