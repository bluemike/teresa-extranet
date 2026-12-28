#!/bin/sh
# Baut Frontend und Backend zu einem einzigen JAR (backend/build/libs/teresa-extranet-0.1.0.jar)
set -e
cd "$(dirname "$0")/frontend" && npm ci --silent && npm run build
rm -rf ../backend/src/main/resources/static && mkdir -p ../backend/src/main/resources/static && cp -r dist/* ../backend/src/main/resources/static/
cd ../backend && gradle bootJar -q
