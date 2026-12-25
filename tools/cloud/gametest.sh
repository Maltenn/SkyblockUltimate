#!/usr/bin/env bash
# The client game test without Gradle's one-at-a-time rule: several games at once, each in a folder of its own.
#   tools/cloud/gametest.sh                     the full run in two games
#   tools/cloud/gametest.sh -j 3                the same in three (each wants 4 GB of memory and two cores)
#   tools/cloud/gametest.sh -p 2/5              one part of five (what .github/workflows/gametest.yml does)
#   tools/cloud/gametest.sh more                the short tests beside the full run: notes, HUD editor, setup tour, far terrain
#   tools/cloud/gametest.sh chat,menus          only these sections of the full run
#   tools/cloud/gametest.sh -Dsbu.gametest.slots=true     any other test, by the properties in platform/build.gradle
# Pictures, logs and sbu-gametest.txt: platform/build/run/gametest/<part>. Do not build in this checkout meanwhile:
# the games read its classes. The first time in a new container: tools/cloud/setup.sh
set -uo pipefail
cd "$(dirname "$0")/../.."
root=$PWD
games=2
part=
if [[ ${1-} == -p ]]; then
    part=$2
    shift 2
elif [[ ${1-} == -j ]]; then
    games=$2
    shift 2
fi
# Java 25: the one in use, or the one tools/cloud/setup.sh installed.
if ! "${JAVA_HOME:-/none}/bin/java" -version 2>&1 | grep -q 'version "25'; then
    JAVA_HOME=$(dirname "$(dirname "$(readlink -f /usr/lib/jvm/java-25-openjdk-*/bin/java | head -1)")")
    export JAVA_HOME
fi
java=$JAVA_HOME/bin/java
./gradlew -q :platform:writeGameTestLaunch || exit 1

runs=() # name, then its properties
if [[ -n $part ]]; then
    runs=("part-${part%/*} -Dsbu.gametest.part=$part $*")
elif (($# == 0)); then
    for ((i = 1; i <= games; i++)); do runs+=("part-$i -Dsbu.gametest.part=$i/$games"); done
elif [[ $1 == more ]]; then
    for test in notes editor setup terrain; do runs+=("$test -Dsbu.gametest.$test=true"); done
elif [[ $1 == -* ]]; then
    runs=("custom $*")
else
    runs=("only -Dsbu.gametest.only=$1 ${*:2}")
fi
export LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1 ALSOFT_DRIVERS=null

play() { # name, properties
    local folder="$root/platform/build/run/gametest/$1"
    shift
    rm -rf "$folder"
    mkdir -p "$folder"
    cd "$folder" || return 1
    echo 'eula=true' >eula.txt
    # Every game unpacks its native libraries here. Shared, one rewrites a file the other has loaded, and Java dies (SIGBUS).
    local unpack
    unpack=$(mktemp -d)
    timeout "${SBU_GAMETEST_LIMIT:-3600}" xvfb-run -a -s '-screen 0 1920x1080x24 +extension GLX' \
        "$java" -Xmx3g "-Djava.io.tmpdir=$unpack" "$@" "@$root/platform/build/gametest-launch.args" >out.log 2>&1
}
jobs=()
for run in "${runs[@]}"; do
    while (($(jobs -rp | wc -l) >= games)); do sleep 1; done
    read -ra words <<<"$run"
    play "${words[@]}" &
    jobs+=($!)
    sleep 2 # two xvfb-run at the same moment can pick the same display
done
failed=0
for i in "${!runs[@]}"; do
    name=${runs[$i]%% *}
    result="$root/platform/build/run/gametest/$name/sbu-gametest.txt"
    if wait "${jobs[$i]}"; then
        echo "$name: $(head -1 "$result") ($(grep -c '^PASS ' "$result") checks)"
    else
        failed=1
        echo "$name: FAILED, see ${result%/*}/out.log"
        # A game that crashed or was stopped has no result file; its log says how far it came.
        if [[ -s $result ]]; then
            grep '^FAIL \|^in ' "$result"
        else
            grep 'SECTION\|FAIL' "${result%/*}/out.log" | tail -5
            tail -25 "${result%/*}/out.log"
        fi
    fi
done
exit $failed
