#!/bin/sh
# Compile le mod Fabric (serveur et client) sans attendre la CI : environ 1 à 3 minutes. À lancer dès qu'on touche mod/
# et avant chaque push sur main (une erreur de compilation n'apparaît sinon qu'après tous les tests de la CI).
set -e
cd "$(dirname "$0")/.."
[ -d /usr/lib/jvm/java-25-openjdk-amd64 ] && export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64   # le JAVA_HOME de la machine est souvent 21
VER=9.9.2                                     # même version que .github/workflows/build.yml
DIR="$HOME/.cache/ygo-gradle"
[ -x "$DIR/gradle-$VER/bin/gradle" ] || { mkdir -p "$DIR"; curl -sSfL -o "$DIR/g.zip" "https://services.gradle.org/distributions/gradle-$VER-bin.zip"; unzip -q -o "$DIR/g.zip" -d "$DIR"; rm "$DIR/g.zip"; }
# Maven Central répond souvent 429 en session cloud : miroir Google
cat > "$DIR/mirror.gradle" <<'G'
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
beforeSettings { it.pluginManagement.repositories { maven { url = mirror }; maven { url = 'https://maven.fabricmc.net/' }; gradlePluginPortal() } }
allprojects {
    def swap = { r -> r.configureEach { if (it.hasProperty('url') && (it.url.toString().contains('repo.maven.apache.org') || it.url.toString().contains('repo1.maven.org'))) it.url = mirror } }
    swap(buildscript.repositories); swap(repositories)
}
G
exec "$DIR/gradle-$VER/bin/gradle" -I "$DIR/mirror.gradle" :mod:compileJava :mod:compileClientJava :mod:compileGametestJava :mod:compileAddonJava --console=plain "$@"
