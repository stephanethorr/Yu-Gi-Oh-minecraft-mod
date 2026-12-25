#!/bin/bash
# Chemin du Gson le plus récent (celui de Gradle, 2.10, ne compile pas RarityDataTest) ; télécharge 2.13.1 si ~/.m2 n'en a pas.
[ -n "$YGO_GSON" ] && { echo "$YGO_GSON"; exit; }
M=~/.m2/repository/com/google/code/gson/gson; GV=2.13.1; GJ=$M/$GV/gson-$GV.jar
ls $M/*/gson-2*[0-9].jar >/dev/null 2>&1 || { mkdir -p "${GJ%/*}" && curl -sfo "$GJ" https://repo1.maven.org/maven2/com/google/code/gson/gson/$GV/gson-$GV.jar || rm -f "$GJ"; }
ls /opt/gradle-*/lib/gson-*.jar /opt/apache-maven-*/lib/gson-2*.jar $M/*/gson-2*[0-9].jar 2>/dev/null | awk -F/ '{print $NF, $0}' | sort -V | tail -1 | cut -d" " -f2
