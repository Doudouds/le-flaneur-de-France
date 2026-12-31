# Partage du code Android et iOS

Le module Gradle `:app` conserve son nom, son identifiant Android et son catalogue.
Il dépend de la variante Android de `:shared`. Room 2.8.4 et KSP génèrent les DAO
pour Android, les tests JVM, les simulateurs iOS et les iPhone. Le schéma versionné
se trouve dans [shared/schemas](../shared/schemas/).

- [commonMain](../shared/src/commonMain/kotlin/fr/pierresdefrance/) contient le code portable.
- [commonTest](../shared/src/commonTest/kotlin/fr/pierresdefrance/) contient les tests exécutables sur JVM et sur simulateur iOS.

## Répartition des responsabilités

| Fonction | Code commun | Intégration par plateforme |
|---|---|---|
| Catalogue | Base Room, DAO, requêtes de liste, fiches, carte et proximité | Copie et ouverture du fichier SQLite |
| Recherche | Normalisation, préfixes FTS, ordre de pertinence, pages de 50 | Décomposition Unicode NFKD par Java sur JVM et Foundation sur iOS |
| Proximité | Distances, rayon adaptatif, tri par distance puis identifiant, 200 résultats maximum et cache monotone | Position fournie par la plateforme |
| Découverte | Filtrage par région et exclusion du tirage précédent | Android charge les sélections et les textes |
| Adresses | Requêtes IGN, lecture du JSON, priorité aux communes et dédoublonnage | L’écran temporise la saisie |
| Wikipédia | Sélection de l’article, introduction, attribution et repli hors ligne | Cache local des textes |
| Commons | Recherche par référence, vérification des droits, miniature Coil et crédit | Cache local des métadonnées et moteur réseau |

## Logique de présentation

[DiscoveryPresenter](../shared/src/commonMain/kotlin/fr/pierresdefrance/ui/DiscoveryPresenter.kt)
expose un `StateFlow<DiscoveryState>` en lecture seule. Il pilote le chargement,
les recherches et leur pagination, les changements de zone, les sélections,
les fiches, les tirages et la recherche autour d’une adresse ou de la position GPS.
La fermeture d’une fiche annule les tâches qui chargent sa photo et son texte.

Conserver une instance par session d’exploration, y compris lors des changements
d’onglet. Appeler ses méthodes sur le fil principal. L’hôte fournit les dépendances suivantes.

- Un `CoroutineScope` lié au cycle de vie, à annuler avant de fermer les services et la base.
- Un `MonumentSource` fourni par `MonumentRepository` et un `DiscoveryDraws` pour la sélection régionale.
- La recherche d’adresses et les fonctions de résolution des photos et des textes de `HeritageServices`.
- Deux fonctions suspendues pour obtenir une position et retrouver le code de sa région.

Android utilise `viewModelScope`, son horloge monotone et le catalogue de tirage dans les assets.
Les permissions et les actions système restent dans l’application. Sur iPhone, la sélection régionale utilise le JSON embarqué. La carte intégrée et le GPS restent à intégrer.
Les [tests communs](../shared/src/commonTest/kotlin/fr/pierresdefrance/ui/DiscoveryPresenterTest.kt)
utilisent une horloge virtuelle pour vérifier les délais et l’annulation sans GPS ni réseau.

## Interface Compose Multiplatform

Les [composants communs](../shared/src/commonMain/kotlin/fr/pierresdefrance/ui/)
reçoivent les données de `DiscoveryState` et les actions à exécuter. Ils ne dépendent
pas de `DiscoveryViewModel`. La barre de navigation indique l’onglet choisi à son hôte.
Le thème `HeritageTheme` sélectionne les couleurs selon le mode clair ou sombre du système.

- `MonumentList` affiche le catalogue et reçoit les actions de recherche, de sélection et de pagination.
- `MonumentSheets` affiche les choix à une même position et la fiche détaillée.
  `DrawScreen` réutilise la même fiche `MonumentSheet` pour le tirage par région.
- `AddressSearchBox` reçoit les actions de saisie, de recherche et de sélection d’adresse.
- L’hôte Android gère les permissions, le retour système, la carte, les liens des fiches
  et le sélecteur d’itinéraire. Coil utilise OkHttp sur Android et Ktor sur iOS.

## Services réseau

Créer une instance de [HeritageServices](../shared/src/commonMain/kotlin/fr/pierresdefrance/data/HeritageServices.kt)
avec `androidServices(context)` ou `iosServices()`. Les trois services partagent
un client Ktor avec un délai maximal de 12 secondes par requête. Android utilise
OkHttp et iOS utilise Darwin. Annuler les tâches à la fermeture de l’écran
et appeler `close()` quand le propriétaire de l’instance est détruit.

Les réponses IGN ne sont pas enregistrées. Android réutilise les préférences
`commons-metadata-v1` et `wikipedia-descriptions-v1`. Sur iOS, les clés de
`NSUserDefaults` sont préfixées par ces mêmes noms. Après sept jours, une
introduction Wikipédia est rafraîchie. Si le réseau échoue, le dernier texte
reste disponible et une nouvelle tentative est possible cinq minutes plus tard.
Les résultats Commons sont conservés sept jours, les erreurs une heure.

Les [tests réseau communs](../shared/src/commonTest/kotlin/fr/pierresdefrance/data/HeritageServicesTest.kt)
simulent les réponses avec le moteur de test Ktor. Ils vérifient les paramètres,
les droits, les délais de cache et les pannes sans dépendre des serveurs publics.

## Catalogue embarqué

La tâche `:shared:generateCatalogueName` contrôle l’en-tête SQLite du fichier
`app/src/main/assets/monuments.db` et génère le nom de la copie locale à partir
des huit premiers octets de son SHA-256. Les deux plateformes utilisent cette
même révision. Après un changement de catalogue, reconstruire le framework et
embarquer le fichier correspondant.

- Android conserve `createFromAsset`, le pilote système et le nettoyage des anciennes
  révisions après ouverture. Le nom sur disque reste compatible avec la version 0.3.3.
- Sur iOS, la phase **Copy Bundle Resources** référence directement
  `monuments.db` et `discovery_selection.json` dans les assets Android. Le contrôleur
  Compose appelle `openIosCatalogue()` et ferme la base à la fin de la session.
  Une copie temporaire est renommée dans le cache de l’application. Le catalogue est
  reproductible si iOS purge le cache. L’ouverture vérifie le comptage et la recherche
  FTS4 avant de retirer les anciennes révisions.
- Le [test JVM](../shared/src/jvmTest/kotlin/fr/pierresdefrance/data/CatalogueTest.kt)
  utilise une copie temporaire du catalogue et le pilote SQLite embarqué, comme iOS.
  Il vérifie notamment les projections des tables dérivées que Room ne gère pas.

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

Le projet [Flaneur.xcodeproj](../iosApp/Flaneur.xcodeproj/) cible les iPhone sous
iOS 16 ou plus récent. La cible SwiftUI présente le contrôleur Compose du module
`FlaneurShared`. La phase de compilation Xcode lance Gradle avant Swift selon
[l’intégration directe de Kotlin](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html).
Les scripts utilisent le wrapper fourni. Le projet n’exige pas CocoaPods.

Installer Git LFS, un JDK 17 ou 21 et Xcode avec un simulateur iPhone.
Ouvrir Xcode une première fois pour terminer son installation. Le module partagé
comporte aussi une cible Android. Prévoir le SDK Android 36 dans
`~/Library/Android/sdk` ou définir `ANDROID_HOME`.
Le [tableau Kotlin](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)
associe Kotlin 2.2.20 à Xcode 16.4. Vérifier la compatibilité avec la version de
macOS présente sur le Mac avant de choisir Xcode. La compilation native reste à confirmer.

Dans un clone à jour, depuis la racine du dépôt, lancer dans Terminal :

```sh
git lfs pull --include="app/src/main/assets/monuments.db"
sh iosApp/check-mac.sh
open iosApp/Flaneur.xcodeproj
```

Le script sélectionne les tests Kotlin du simulateur Apple Silicon ou Intel,
compile la cible Debug sans signature puis compare les deux fichiers embarqués
à ceux du dépôt. Sur Apple Silicon, utiliser Terminal sans Rosetta.
Dans Xcode, sélectionner le schéma **Flaneur**, un simulateur iPhone installé,
puis **Run** (⌘R). Pour un iPhone physique, choisir une équipe de signature et
adapter l’identifiant provisoire `fr.pierresdefrance.flaneur` si nécessaire.

## Validation sur iPhone

1. Au premier lancement hors ligne, rechercher `PA00088801` et ouvrir la tour Eiffel.
   Contrôler les scores, les sources et la fermeture de la fiche.
2. Dans **Découvrir**, sélectionner Mayotte, toucher **Flâner**, puis changer
   d’onglet et revenir. La fiche doit rester sélectionnée.
3. Vérifier les liens externes et l’ouverture de Plans avec **Voir sur la carte**
   puis **Itinéraire**. Vérifier les photos et les crédits avec le réseau rétabli.
4. Redémarrer hors ligne. Vérifier aussi le remplacement lors d’un changement
   de révision du catalogue.

Ce premier parcours ne demande pas la localisation. La carte MapLibre et le
tirage autour de la position actuelle restent propres à Android à ce stade.
