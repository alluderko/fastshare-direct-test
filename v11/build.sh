#!/bin/bash
set -eu
cd "$(dirname "$0")"
D="${FSD_DEPS:-../deps}"
B=build
rm -rf "$B"
mkdir -p "$B"/{abi,classes,dex,test}
M3=()
CP="$D/android28.jar:$D/json.jar:$D/kotlin.jar"
for m in common datasource exoplayer extractor; do
    unzip -p "$D/media3/$m.aar" classes.jar > "$B/$m.jar"
    CP="$CP:$B/$m.jar"
    M3+=(--classpath "$B/$m.jar")
done
java com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -cp "$CP" -d "$B/abi" abi/*.java
python3 -B - <<'PY'
import re,json
from release import version, code, name
open('build/Release.java','w').write(f"""package sk.fsd.v11;
final class Release {{
    static final String VERSION = "V{version}";
    static final String NAME = "{name}";
}}
""")
open('build/release.txt','w').write(f'{name}/{code}')
s=open('src/page.html').read().replace('@VERSION@','V'+version)
s=re.sub(r'{{(\w+)}}',lambda m:'" + '+m[1]+' + "',json.dumps(s,ensure_ascii=False))
open('build/Page.java','w').write('''package sk.fsd.v11;
class Page {
 static String html(String marker,boolean filter,String msg,String query,String results){
 String checked=filter?"checked":"";
 return '''+s+''';
 }
}''')
PY
java com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -cp "$CP:$B/abi" -d "$B/classes" third-party/qr/*.java third-party/codec/*.java src/*.java "$B/Page.java" "$B/Release.java"
java -cp "$D/kotlin.jar:$D/compiler/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 -Xno-param-assertions -Xno-call-assertions -classpath "$CP:$B/abi:$B/classes" -d "$B/classes" src/FastShare.kt
(cd "$B/classes" && zip -q -r ../src.jar . -i '*.class')
java -cp "$D/r8.jar" com.android.tools.r8.D8 --min-api 26 --release --lib "$D/android28.jar" --classpath "$D/kotlin.jar" --classpath "$B/abi" "${M3[@]}" --output "$B/dex" "$B/src.jar"
java com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -cp "$B/classes:$CP" -d "$B/test" tests/*.java
java -cp "$B/test:$B/classes:$D/json.jar" sk.fsd.v11.Test
java -cp "$B/test:$B/classes:$D/json.jar" sk.fsd.v11.Checks
python3 -B pack.py

