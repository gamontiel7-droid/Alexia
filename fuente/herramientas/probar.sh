#!/bin/bash
# Corre todas las pruebas. Si una falla, regresa error y publicar.sh no publica.
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
J=/tmp/r/android-platforms/android-34/android.jar; JS=/usr/share/maven-repo/com/android/json/android-10.0.0/json-android-10.0.0.jar; O=$(mktemp -d); mkdir $O/g $O/c $O/t
aapt package -f -m -J $O/g -M AndroidManifest.xml -S res -I $J; aapt package -f -m -J $O/g -M estereo/AndroidManifest.xml -S estereo/res -I $J
mkdir -p $O/x; for x in Orbe Lienzo Tinta Muneco Ritmo Aurora Simbolo Noche Quitar; do sed "s/^package com.axel.alexia.estereo;/package com.axel.alexia;/" estereo/src/com/axel/alexia/estereo/$x.java > $O/x/$x.java; done
javac -encoding UTF-8 -nowarn -cp $J -d $O/c $(find $O/g -name '*.java') $O/x/*.java src/com/axel/alexia/*.java estereo/src/com/axel/alexia/estereo/*.java 2>$O/err || { cat $O/err; exit 1; }
LISTA=""; for n in Alarma Analista Animo Anotar Apoyo Buscar Buzon Categorias Cercano Cita Fechas NombreOido Comandos Corrido Muneco Imagen Pedir Deposito Destino Dividir Escrito Firme Gratis Bienestar Sos Orienta Hilo Libro Locutor Peticion ListaSpotify Lugar Mapa Mapas Melodia Noche Numeros Orden Parar Pedido Permiso Pin Platica Rapida Salida Solo Telefono Traje Trato Velocidad Vigia; do LISTA="$LISTA prueba/Prueba$n.java"; done
MAL=0
mkdir -p $O/t/z/android/util; printf 'package android.util; public class B { public static int len(String s) throws Exception { return s.getBytes("UTF-8").length; } }' > $O/t/z/android/util/B.java
javac -nowarn -d $O/t $O/t/z/android/util/B.java
for f in ${1:-$LISTA}; do n=$(basename $f .java); javac -encoding UTF-8 -nowarn -cp $O/t:$O/c:$JS:$J -d $O/t $f 2>$O/err || { echo "NO COMPILA $n: $(grep -A2 error $O/err | head -3)"; MAL=1; continue; }
p=$(grep -m1 "^package" $f | sed 's/package //;s/;//' | tr -d '\r'); s=$(timeout 90 java -Dfile.encoding=UTF-8 -cp $O/t:$O/c:$JS:$J ${p:+$p.}$n 2>&1); k=$?; echo "[$k] $n: $(echo "$s" | tail -1 | cut -c1-110)"; echo "$s" | grep -E "^(MAL|FALL)" | head -14; if [ $k != 0 ] || echo "$s" | grep -qE "^(MAL|FALLA)"; then MAL=1; fi; done
# Descarga de actualizaciones con internet malo, contra un servidor de mentira.
D=$O/baja; mkdir -p $D/com/axel/alexia $D/o; sed 's#https://raw.githubusercontent.com/gamontiel7-droid/Alexia/main/#http://127.0.0.1:8991/#;s/new Handler(Looper.getMainLooper())/null/;s/v > 4 ? "Alexia.apk" : archivo/archivo/' src/com/axel/alexia/Actualizador.java > $D/com/axel/alexia/Actualizador.java
cp src/com/axel/alexia/Paquete.java $D/com/axel/alexia/; sed "s#/tmp/ta#$D#g" prueba/bajar/T.java > $D/com/axel/alexia/T.java; echo 'package com.axel.alexia; class Datos{static android.content.SharedPreferences p(android.content.Context c){return null;}}' > $D/com/axel/alexia/Datos.java
echo 'package com.axel.alexia; class Pantalla{static boolean visible;}' > $D/com/axel/alexia/Pantalla.java
javac -encoding UTF-8 -nowarn -cp $J -d $D/o $D/com/axel/alexia/*.java 2>/dev/null; s=$(timeout 90 java -Dfile.encoding=UTF-8 -cp $D/o:$JS:$J com.axel.alexia.T 2>&1); echo "Actualizar: $(echo "$s" | grep -c ^bien) de 9"; [ "$(echo "$s" | grep -c ^bien)" = 9 ] || { echo "$s"; MAL=1; }
[ $MAL = 0 ] && echo "TODO BIEN" || echo "HAY FALLAS: no se publica"
exit $MAL
