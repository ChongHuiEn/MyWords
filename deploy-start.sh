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
# AI suggestions are on when an AI key is set (each person still has to switch them on in the app);
# set MYWORDS_AI_ONLINE=false to force them off for everyone.
ai_online=false
[ -n "$AI_API_KEY" ] && ai_online=true
[ -n "$MYWORDS_AI_ONLINE" ] && ai_online="$MYWORDS_AI_ONLINE"
v1=true
[ "$MYWORDS_UI" = "classic" ] && v1=false
exec java -Dmywords.v1="$v1" -Dmywords.hybrid.online="$ai_online" \
    -cp out mywords.web.BrowserMain --no-open
