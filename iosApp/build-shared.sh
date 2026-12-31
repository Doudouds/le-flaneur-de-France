#!/bin/sh
set -eu
cd "$SRCROOT/.."
. ./iosApp/environment.sh
sh gradlew :shared:embedAndSignAppleFrameworkForXcode
