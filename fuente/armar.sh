#!/bin/bash
# Arma Alexia.apk. Necesita aapt, dalvik-exchange, zipalign, apksigner y android.jar (API 34).
set -e; cd "$(dirname "$0")"; J=${ANDROID_JAR:-/tmp/r/android-platforms/android-34/android.jar}; B=$(mktemp -d); mkdir -p $B/gen $B/cls llave; [ -f llave/clave.txt ] || head -c 18 /dev/urandom | base64 > llave/clave.txt; CLAVE=$(cat llave/clave.txt)
aapt package -f -m -J $B/gen -M AndroidManifest.xml -S res -I $J
mkdir -p $B/gen/com/axel/alexia; for x in Orbe Lienzo Tinta Muneco Ritmo Aurora Simbolo Noche Quitar; do sed "s/^package com.axel.alexia.estereo;/package com.axel.alexia;/" estereo/src/com/axel/alexia/estereo/$x.java > $B/gen/com/axel/alexia/$x.java; done # mismo dibujo que el estereo
javac -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $J -d $B/cls $B/gen/com/axel/alexia/*.java src/com/axel/alexia/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=$B/classes.dex $B/cls
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J -F $B/a.apk
(cd $B && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 $B/a.apk $B/b.apk
[ -f llave/alexia.jks ] || keytool -genkeypair -keystore llave/alexia.jks -alias alexia -storepass $CLAVE -keypass $CLAVE -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=Alexia" 
apksigner sign --ks llave/alexia.jks --ks-pass pass:$CLAVE --min-sdk-version 26 --out Alexia.apk $B/b.apk
apksigner verify -v --min-sdk-version 26 Alexia.apk | head -5; aapt dump badging Alexia.apk | head -20; ls -la Alexia.apk
