#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"

use_ilmu=false
if [ -r config.txt ]; then
    use_ilmu=true
fi
case "${1-}" in
    --offline)
        use_ilmu=false
        shift
        ;;
    --ilmu)
        shift
        if [ "$use_ilmu" = false ]; then
            printf '%s\n' 'Copy config.example.txt to config.txt and enter the backend ILMU settings.' >&2
            exit 1
        fi
        ;;
esac
refinement=true
gemini=false
trace=false
while [ "$#" -gt 0 ]; do
    case "$1" in
        --no-refinement) refinement=false ;;
        --approved-gemini-demo) gemini=true ;;
        --trace) trace=true ;;
        *) break ;;
    esac
    shift
done
if [ "$#" -gt 1 ]; then
    printf '%s\n' 'Usage: ./run-v1.sh [--offline | --ilmu] [--no-refinement] [--approved-gemini-demo] [--trace] [port]' >&2
    exit 2
fi

unset PORT
mkdir -p out/v1
find src -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d out/v1
cp src/mywords/hybrid/phrases.psv out/v1/mywords/hybrid/
exec java -Dmywords.v1=true -Dmywords.hybrid.online="$use_ilmu" -Dmywords.refinement.enabled="$refinement" \
    -Dmywords.gemini.demo.approved="$gemini" -Dmywords.v1.trace="$trace" \
    -cp out/v1 mywords.web.BrowserMain --no-open "${1:-18120}"
