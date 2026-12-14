#!/bin/bash
set -eu
cd "$(dirname "$0")"
D="${FSD_DEPS:-../deps}"
mkdir -p "$D/compiler"
M=https://repo.maven.apache.org/maven2
fetch(){
  curl -fsSL --retry 2 -o "$D/$1" "$2"
}
fetch r8.jar https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.5.35/r8-8.5.35.jar
fetch android28.jar https://raw.githubusercontent.com/Sable/android-platforms/master/android-28/android.jar
fetch json.jar "$M/org/json/json/20240303/json-20240303.jar"
fetch kotlin.jar "$M/org/jetbrains/kotlin/kotlin-stdlib/2.3.0/kotlin-stdlib-2.3.0.jar"
fetch compiler/compiler.jar "$M/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.3.0/kotlin-compiler-embeddable-2.3.0.jar"
fetch compiler/reflect.jar "$M/org/jetbrains/kotlin/kotlin-reflect/1.6.10/kotlin-reflect-1.6.10.jar"
fetch compiler/script.jar "$M/org/jetbrains/kotlin/kotlin-script-runtime/2.3.0/kotlin-script-runtime-2.3.0.jar"
fetch compiler/daemon.jar "$M/org/jetbrains/kotlin/kotlin-daemon-embeddable/2.3.0/kotlin-daemon-embeddable-2.3.0.jar"
fetch compiler/annotations.jar "$M/org/jetbrains/annotations/13.0/annotations-13.0.jar"
fetch compiler/coroutines.jar "$M/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar"
mkdir -p "$D/media3"
for m in common datasource exoplayer extractor; do
  fetch "media3/$m.aar" "https://dl.google.com/dl/android/maven2/androidx/media3/media3-$m/1.8.0/media3-$m-1.8.0.aar"
done
(cd "$D" && sha256sum -c -) < dependencies.sha256
