# Alarme de proximité (Android)

Application personnelle : choisir une destination sur une carte, fixer un rayon, et faire sonner
une alarme à l'arrivée, **y compris écran éteint ou dans une autre application**.

## Fonctionnement

- **Destination** : recherche d'adresse (API de géocodage de l'IGN, Base Adresse Nationale)
  ou appui sur la carte (OpenStreetMap, via osmdroid).
- **Rayon** : de 20 à 5000 m (curseur jusqu'à 2000 m, saisie au-delà).
- **Surveillance** : un service au premier plan suit le GPS (toutes les 2 s) avec une
  notification permanente. Il ne demande que la localisation « pendant l'utilisation de l'appli ».
- **Alarme** : à l'entrée dans la zone, la sonnerie d'alarme du téléphone retentit sur le flux
  « Alarme », avec vibration et écran plein « Couper l'alarme ». Arrêt automatique après 3 min.
- **Fiabilité** :
  - l'alarme sonne à l'entrée dans la zone, pas si vous y êtes déjà au démarrage ;
  - après une sortie, elle ne se réarme qu'au-delà du rayon plus une marge de 20 % (20 m
    minimum), précision comprise, pour éviter les déclenchements répétés en bordure ;
  - les positions moins précises que ± 100 m, ou que la moitié du rayon si elle est plus grande,
    sont ignorées.
- **Arrêter** coupe aussi une sonnerie en cours.

## 1. Produire l'APK avec GitHub Actions

1. Le projet est déjà dans ce dépôt (`brunombo/gpsPositionAlarm`).
2. Le flux de compilation se trouve dans `.github/workflows/build.yml`.
3. Onglet **Actions** : le flux « Construire l'APK » démarre seul à chaque envoi sur `main`
   (ou via *Run workflow*). Comptez quelques minutes.
4. En bas de l'exécution terminée, téléchargez l'artefact `alarme-proximite-apk` : c'est un
   `.zip` qui contient l'APK.

## 2. Installer sur le téléphone

1. Copiez l'APK sur le téléphone et ouvrez-le.
2. Autorisez l'installation depuis cette source quand Android le demande.
3. Au premier démarrage de la surveillance, acceptez :
   - la localisation **précise**, « pendant l'utilisation de l'appli » ;
   - les **notifications**.
4. Touchez les boutons de réglage qui apparaissent sous l'état :
   - « Ne pas restreindre la batterie » ;
   - « Autoriser l'écran d'alarme plein écran » (Android 14 et plus).
5. Sur Samsung, ajoutez aussi l'application dans *Paramètres › Batterie › Limites d'utilisation
   en arrière-plan › Applications jamais en veille*.
6. Touchez « Tester la sonnerie » et réglez le volume **Alarme** du téléphone.

## 3. Signature stable (facultatif, recommandé)

Sans clé, GitHub produit un APK de débogage signé avec une clé **différente à chaque
compilation** : pour installer une nouvelle version, il faut d'abord désinstaller l'ancienne.
Pour des mises à jour sans désinstallation, créez une clé une fois pour toutes.

Sur votre PC (Windows, PowerShell ; `keytool` est fourni avec un JDK, par exemple Temurin 17) :

```powershell
keytool -genkeypair -v -keystore alarme.jks -alias alarme -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path alarme.jks))) | Set-Clipboard
```

`keytool` demande les mots de passe de façon interactive : ils n'apparaissent pas dans
l'historique. Puis, dans le dépôt : *Settings › Secrets and variables › Actions › New repository secret* :

| Secret | Valeur |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | le texte copié par la seconde commande |
| `ANDROID_KEYSTORE_PASSWORD` | mot de passe du magasin de clés |
| `ANDROID_KEY_ALIAS` | `alarme` |
| `ANDROID_KEY_PASSWORD` | le même mot de passe (format PKCS12 par défaut de `keytool`) |

Conservez `alarme.jks` et ses mots de passe hors du dépôt : sans eux, plus de mise à jour possible.
Le flux produit alors un APK « release » signé.

## Limites connues

- Le GPS en continu consomme de la batterie : arrêtez la surveillance une fois arrivé.
- Certains constructeurs (dont Samsung) peuvent tout de même suspendre les services : d'où les
  réglages de batterie ci-dessus. Faites un essai réel avant de compter dessus.
- Si Android tue le processus, il ne peut pas relancer seul le suivi GPS en arrière-plan : une
  notification « Surveillance interrompue » vous invite alors à rouvrir l'application.
- La carte et la recherche d'adresse nécessitent une connexion ; la surveillance GPS, non.
- Vérification des développeurs Android : en vigueur depuis le 30 septembre 2026 au Brésil, en
  Indonésie, à Singapour et en Thaïlande, extension mondiale annoncée pour 2027. Les comptes de
  « distribution limitée » (usage personnel) et un parcours avancé d'installation d'applications
  non vérifiées existent déjà. À surveiller avant 2027.

## Versions

Android Gradle Plugin 9.5.3, Gradle 9.9.4, Kotlin intégré à AGP (2.2.10), JDK 17, compileSdk / targetSdk 36,
minSdk 26 (Android 8), osmdroid 6.1.20. Aucun service Google Play ni clé d'API.

## Publication sur Google Play

Voir [docs/PUBLICATION_PLAY_STORE.md](docs/PUBLICATION_PLAY_STORE.md) : guide pas à pas, textes de la fiche, déclarations, script vidéo, icône et image de présentation (`docs/play-store/`), politique de confidentialité (`docs/index.html`, à publier avec GitHub Pages).
