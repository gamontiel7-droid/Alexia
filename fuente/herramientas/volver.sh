#!/bin/bash
# Regresa a una base que ya funcionaba. uso: volver.sh telefono|estereo base-telefono-2.34
# Android no acepta instalar un numero menor: el codigo viejo sale con numero nuevo. Lo de ahorita se guarda aparte.
set -e; P=${PROY:-/home/claude/alexia}; G=/home/claude/gh-alexia; T=$(mktemp -d); cd $G; git archive "$2" fuente | tar x -C $T; F=$T/fuente
cd $P; R=respaldo/$(date +%Y%m%d-%H%M%S); mkdir -p $R
if [ "$1" = estereo ]; then D=estereo; L="src res AndroidManifest.xml"; else D=.; L="src res assets AndroidManifest.xml"; fi
C=$(grep -o 'versionCode="[^"]*"' $D/AndroidManifest.xml | cut -d'"' -f2); V=$(grep -o 'versionName="[^"]*"' $D/AndroidManifest.xml | cut -d'"' -f2); N=${V%.*}.$((${V##*.}+1))
for x in $L; do cp -r $D/$x $R/; rm -rf $D/$x; cp -r $F/$D/$x $D/; done
sed -i "s/versionCode=\"[^\"]*\"/versionCode=\"$((C+1))\"/;s/versionName=\"[^\"]*\"/versionName=\"$N\"/" $D/AndroidManifest.xml
$D/armar.sh >/dev/null; echo "Listo: codigo de $2 armado como $N ($((C+1))). Falta publicar.sh. Respaldo en $R"
