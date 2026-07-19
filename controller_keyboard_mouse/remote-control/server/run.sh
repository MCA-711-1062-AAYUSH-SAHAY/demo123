#!/bin/sh
# Runs the server. Builds first if needed.
set -e
cd "$(dirname "$0")"
if [ ! -d out ]; then
  ./build.sh
fi
exec java -cp out com.remote.server.Server
