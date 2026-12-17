#!/usr/bin/env bash
set -euo pipefail
mkdir -p GOTOWE-DO-WGRANIA-JAR
(cd CraftSkrzynie && mvn -q package)
(cd CraftUstawienia && mvn -q package)
cp CraftSkrzynie/target/CraftSkrzynie-1.0.0.jar GOTOWE-DO-WGRANIA-JAR/
cp CraftUstawienia/target/CraftUstawienia-1.0.0.jar GOTOWE-DO-WGRANIA-JAR/
echo "Gotowe! Pliki .jar sa w folderze GOTOWE-DO-WGRANIA-JAR/"
