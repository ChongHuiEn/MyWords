#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"
online=false
if [ "${1-}" = "--ilmu" ]; then
    online=true
    shift
    if [ ! -r config.txt ]; then
        printf '%s\n' 'For ILMU, copy config.example.txt to config.txt and set the local API key.' >&2
        exit 1
    fi
fi
if [ "$#" -gt 1 ]; then
    printf '%s\n' 'Usage: ./run-demo.sh [--ilmu] [port]' >&2
    exit 2
fi

mkdir -p out
find src -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d out
cp src/mywords/hybrid/phrases.psv out/mywords/hybrid/
exec java -Dmywords.hybrid=true -Dmywords.hybrid.online="$online" -cp out mywords.web.BrowserMain --no-open "${1:-18119}"
