#!/bin/sh
# Builds config.txt from the hosting service's secret variables (never committed), then starts MyWords.
if [ -n "$AI_API_KEY" ]; then
  {
    echo "AI_API_KEY=$AI_API_KEY"
    echo "AI_ENDPOINT=$AI_ENDPOINT"
    echo "AI_MODEL=$AI_MODEL"
    echo "CONNECT_TIMEOUT_MS=${CONNECT_TIMEOUT_MS:-5000}"
    echo "READ_TIMEOUT_MS=${READ_TIMEOUT_MS:-15000}"
    echo "MAX_RESPONSE_BYTES=${MAX_RESPONSE_BYTES:-65536}"
  } > config.txt
fi
mkdir -p data
# MYWORDS_UI=classic brings back the old MyWords.html page; default is the v1 interface.
# AI suggestions stay off online unless the host sets MYWORDS_AI_ONLINE=true (privacy note: "AI off until turned on").
v1=true
[ "$MYWORDS_UI" = "classic" ] && v1=false
exec java -Dmywords.v1="$v1" -Dmywords.hybrid.online="${MYWORDS_AI_ONLINE:-false}" \
    -cp out mywords.web.BrowserMain --no-open
