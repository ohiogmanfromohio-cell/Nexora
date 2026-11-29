#!/bin/sh
# Tests the shared core. The core is compiled for Java 8 (required by Minecraft 1.8.9).
# Needs JDK 21 and a Gson jar.
set -e
cd "$(dirname "$0")/.."
GSON="${GSON_JAR:?set GSON_JAR to a gson jar}"
OUT="$(mktemp -d)"
javac --release 8 -Xlint:-options -encoding UTF-8 -d "$OUT" -cp "$GSON" $(find core/src/main/java -name '*.java')
javac -nowarn -encoding UTF-8 -d "$OUT" -cp "$OUT:$GSON" $(find core/src/test/java tools/preview -name '*.java')
java -cp "$OUT:$GSON" dev.nexora.CoreTest
java -Djava.awt.headless=true -cp "$OUT:$GSON" Preview
python3 -I tools/check_gson.py "$OUT/dev/nexora/core"
python3 -I tools/check_assets.py platforms/fabric-1.21.11/src/main/resources
# 1.8.9 loads the same font file itself.
cmp platforms/fabric-1.21.11/src/main/resources/assets/nexora/font/inter.ttf platforms/forge-1.8.9/src/main/resources/assets/nexora/font/inter.ttf
