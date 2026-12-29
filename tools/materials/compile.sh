#!/bin/sh
# Use matc from the same Filament release as SceneView (currently 1.77.3).
set -eu
cd "$(dirname "$0")"
for name in studio wood; do
    "${MATC:-matc}" -p mobile -a all -o "../../app/src/main/assets/materials/$name.filamat" "$name.mat"
done
