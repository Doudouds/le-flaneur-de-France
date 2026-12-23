# Partage du code Android et iOS

Le module Gradle `:app` conserve son nom, son identifiant Android et son catalogue.
Il dépend de la variante JVM de `:shared`. Les sources communes utilisent les
annotations multiplateformes de Room, sans dépendre du SDK Android ni de Java.

- [commonMain](../shared/src/commonMain/kotlin/fr/pierresdefrance/domain/) contient le code portable.
- [commonTest](../shared/src/commonTest/kotlin/fr/pierresdefrance/domain/) contient les tests exécutables sur JVM et sur simulateur iOS.

## Répartition des responsabilités

| Fonction | Code commun | Intégration par plateforme |
|---|---|---|
| Catalogue | Fiche Room, lignes de liste, choix sur carte, images et descriptions | Android ouvre la base et exécute les requêtes |
| Recherche | Normalisation, préfixes FTS, ordre de pertinence, pages de 50 | Décomposition Unicode NFKD par Java sur JVM et Foundation sur iOS |
| Proximité | Distances, rayon adaptatif, tri par distance puis identifiant, 200 résultats maximum | Android lit les coordonnées et horodate le cache |
| Découverte | Filtrage par région et exclusion du tirage précédent | Android charge les sélections et les textes |
| Adresses | Contrat de recherche, seuil de saisie, priorité aux communes et dédoublonnage | Android interroge le service IGN et lit le JSON |

Pour réutiliser `Search.catalogue` sur iOS, exécuter la requête SQLite avec
ses paramètres liés dans l’ordre fourni. Vérifier la disponibilité du moteur
FTS utilisé par le catalogue avant de comparer les résultats sur les deux plateformes.

## Vérifier sous Windows

Après la synchronisation initiale des dépendances, lancer depuis la racine du dépôt
avec le SDK Android 36 et un JDK 17 ou 21.

```powershell
.\gradlew.bat :shared:compileCommonMainKotlinMetadata :shared:jvmTest :app:testDebugUnitTest :app:assembleDebug
```

Le test JVM ne valide pas les binaires Apple. Pour les tests sur un téléphone Android
connecté, lancer aussi `.\gradlew.bat :app:connectedDebugAndroidTest`.
Sur le Pixel 10 virtuel sous Windows, utiliser au moins 4 Go de RAM et le GPU
matériel (`-memory 4096 -gpu host`). Le rendu logiciel SwiftShader masque
les chiffres des compteurs MapLibre dans le test de la carte nationale.

## Compiler sur Mac

Installer Xcode avec le simulateur iOS, ouvrir Xcode une première fois et installer
un JDK 17 ou 21. Le projet conserve les versions Android existantes.
Le [tableau de compatibilité Kotlin](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)
associe Kotlin 2.2.20 à Xcode 16.4 et indique AGP 8.11.1 comme maximum testé.
Le projet utilise déjà AGP 8.12.2. Pour Xcode 26.0, évaluer Kotlin 2.3.0
avec les tests Android avant de changer de version.

Configurer le SDK Android 36 et installer Git LFS. Depuis la racine du dépôt,
récupérer la base requise par la configuration Gradle de `:app`.

```sh
git lfs pull --include="app/src/main/assets/monuments.db"
xcodebuild -version
uname -m
```

Sur Apple Silicon (`arm64`), utiliser un terminal natif.

```sh
sh gradlew :shared:iosSimulatorArm64Test :shared:linkDebugFrameworkIosSimulatorArm64
```

Sur Intel (`x86_64`), utiliser le simulateur x64.

```sh
sh gradlew :shared:iosX64Test :shared:linkDebugFrameworkIosX64
```

Pour un iPhone physique, compiler le framework ARM64.

```sh
sh gradlew :shared:linkDebugFrameworkIosArm64
```

Le résultat se trouve dans `shared/build/bin/iosArm64/debugFramework/FlaneurShared.framework`.
Il s’agit d’une bibliothèque statique. Elle ne contient ni écran ni application installable.

## Étape suivante

Valider les tests sur le Mac avant de créer le projet Xcode. Pour le premier écran,
comparer la recherche et la lecture d’une fiche sur les deux plateformes avec le même
`monuments.db`. Prévoir une copie initiale et une mise à jour de la base sur iOS,
car le chargement Room par `createFromAsset` est propre à Android.
