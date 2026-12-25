#!/usr/bin/env bash
# Makes a fresh Linux cloud container able to build everything and to run the client game test (docs/testing.md).
# Safe to run again. Needs root for apt. Afterwards: tools/cloud/gametest.sh
set -euo pipefail

# Java 25, software OpenGL with EGL, and a display that is not there.
missing=()
for package in openjdk-25-jdk-headless openjdk-25-jre libgl1-mesa-dri libegl-mesa0 libegl1 libgl1 libgles2 xvfb; do
    dpkg -s "$package" >/dev/null 2>&1 || missing+=("$package")
done
if ((${#missing[@]})); then
    apt-get update -qq
    DEBIAN_FRONTEND=noninteractive apt-get install -y -qq "${missing[@]}" >/dev/null
fi

# The recipe viewers' own Maven hosts are often not reachable from a container; Modrinth has the same jars.
# They are only compiled against. The versions are the ones in platform/build.gradle.
maven="$HOME/.sbu-maven"
place() { # group path, artifact, version, then the command that writes the jar to its output
    local file="$maven/$1/$2/$3/$2-$3" group="${1//\//.}" artifact="$2" version="$3"
    shift 3
    [[ -s $file.jar && -s $file.pom ]] && return
    mkdir -p "$(dirname "$file")"
    "$@" >"$file.part"
    mv "$file.part" "$file.jar"
    printf '<project><modelVersion>4.0.0</modelVersion><groupId>%s</groupId><artifactId>%s</artifactId><version>%s</version></project>\n' \
        "$group" "$artifact" "$version" >"$file.pom"
}
modrinth() { # project, version number
    curl -fsS --retry 4 "https://api.modrinth.com/v2/project/$1/version/$2" \
        | python3 -c 'import json,sys; f=json.load(sys.stdin)["files"]; print(next((x for x in f if x["primary"]), f[0])["url"])' \
        | xargs curl -fsS --retry 4
}
fetch() { # group path, artifact, version, Modrinth project, Modrinth version number
    place "$1" "$2" "$3" modrinth "$4" "$5"
}
gradle="$(dirname "$0")/../../platform/build.gradle"
version() { grep -oP "'$1:\K[^']+" "$gradle"; }
fetch me/shedaniel RoughlyEnoughItems-api-fabric "$(version me.shedaniel:RoughlyEnoughItems-api-fabric)" rei \
    "$(version me.shedaniel:RoughlyEnoughItems-api-fabric)+fabric"
fetch dev/architectury architectury-fabric "$(version dev.architectury:architectury-fabric)" architectury-api \
    "$(version dev.architectury:architectury-fabric)+fabric"
# basic-math is a jar inside Cloth Config.
math="$(version me.shedaniel.cloth:basic-math)"
fetch me/shedaniel/cloth cloth-config 26.4.173 cloth-config 26.4.173+fabric
place me/shedaniel/cloth basic-math "$math" unzip -p "$maven/me/shedaniel/cloth/cloth-config/26.4.173/cloth-config-26.4.173.jar" \
    "META-INF/jars/basic-math-$math.jar"

mkdir -p "$HOME/.gradle/init.d"
cat >"$HOME/.gradle/init.d/sbu-cloud.gradle" <<'GRADLE'
// Written by tools/cloud/setup.sh: hosts a container cannot reach come from ~/.sbu-maven, and Maven Central from
// Google's copy, because Central answers 429 to busy cloud addresses.
def local = new File(System.getProperty('user.home'), '.sbu-maven').toURI()
def central = uri('https://maven-central.storage-download.googleapis.com/maven2/')
def redirect = { handler ->
    handler.withType(MavenArtifactRepository).configureEach { repository ->
        def host = repository.url.host
        if (host in ['maven.shedaniel.me', 'maven.architectury.dev']) {
            repository.url = local
        } else if (host in ['repo.maven.apache.org', 'repo1.maven.org']) {
            repository.url = central
        }
    }
}
settingsEvaluated { settings ->
    redirect(settings.pluginManagement.repositories)
    redirect(settings.dependencyResolutionManagement.repositories)
}
allprojects { redirect(buildscript.repositories); redirect(repositories) }
GRADLE
echo "Ready. Build: JAVA_HOME=$(dirname "$(dirname "$(readlink -f /usr/lib/jvm/java-25-openjdk-*/bin/java)")") ./gradlew build"
echo "Game test: tools/cloud/gametest.sh"
