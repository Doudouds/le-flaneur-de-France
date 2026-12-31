#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
if [ "$(uname -s)" != Darwin ]; then
    echo "Ce contrôle nécessite macOS et Xcode." >&2
    exit 1
fi
. ./iosApp/environment.sh
case "$(uname -m)" in
    arm64) testTask=iosSimulatorArm64Test ;;
    x86_64) testTask=iosX64Test ;;
    *) echo "Architecture Mac non prise en charge." >&2; exit 1 ;;
esac
xcodebuild -version
xcrun --sdk iphonesimulator --show-sdk-version
"$JAVA_HOME/bin/java" -version
if [ "$(head -c 15 app/src/main/assets/monuments.db)" != "SQLite format 3" ]; then
    echo "Récupérer monuments.db avec git lfs pull avant de compiler." >&2
    exit 1
fi
sh gradlew ":shared:$testTask"
derived="$PWD/iosApp/build/DerivedData"
xcodebuild -project iosApp/Flaneur.xcodeproj -scheme Flaneur -configuration Debug \
    -destination 'generic/platform=iOS Simulator' -derivedDataPath "$derived" \
    ARCHS="$(uname -m)" ONLY_ACTIVE_ARCH=YES CODE_SIGNING_ALLOWED=NO build
app="$derived/Build/Products/Debug-iphonesimulator/Flaneur.app"
for file in monuments.db discovery_selection.json; do
    cmp "app/src/main/assets/$file" "$app/$file"
done
echo "Compilation et ressources vérifiées. Ouvrir iosApp/Flaneur.xcodeproj pour lancer Flaneur."
