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
exec java -cp out mywords.web.BrowserMain --no-open
