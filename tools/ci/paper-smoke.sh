#!/usr/bin/env bash
# Starts a real Paper server with the built plugins and checks the commands.
# Requires: java 25 on PATH, curl, python3, PAPER_VERSION and PLUGIN_DIR.
set -euo pipefail

PAPER_VERSION=${PAPER_VERSION:?set PAPER_VERSION, e.g. 26.3}
REPO_ROOT=$(pwd)
PLUGIN_DIR=${PLUGIN_DIR:?set PLUGIN_DIR with the plugin jars}
SERVER_DIR=${SERVER_DIR:-build/ci-paper-smoke}
PORT=${PORT:-25599}
JAVA_BIN=${JAVA_BIN:-java}

mkdir -p "$SERVER_DIR/plugins"
rm -rf "${SERVER_DIR:?}/world" "${SERVER_DIR:?}/logs" "${SERVER_DIR:?}/plugins"/*
cp "$PLUGIN_DIR"/*.jar "$SERVER_DIR/plugins/"
mkdir -p "$SERVER_DIR/plugins/FionaFauna"
cat > "$SERVER_DIR/plugins/FionaFauna/config.yml" <<'CFG'
k: 0
day-seconds: 20
death.enabled: false
breeding.requires-fat: true
breeding.min-vigor: 0.5
breeding.cost-vigor: 0.3
CFG

builds=$(curl -fsSL "https://fill.papermc.io/v3/projects/paper/versions/${PAPER_VERSION}/builds")
url=$(printf '%s' "$builds" | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["downloads"]["server:default"]["url"])')
curl -fsSL "$url" -o "$SERVER_DIR/paper.jar"

cat > "$SERVER_DIR/eula.txt" <<'EULA'
eula=true
EULA
cat > "$SERVER_DIR/spigot.yml" <<SPIGOT
world-settings:
  default:
    entity-activation-range:
      animals: 0
SPIGOT
cat > "$SERVER_DIR/server.properties" <<PROPS
online-mode=false
server-port=$PORT
max-players=4
view-distance=4
simulation-distance=4
spawn-protection=0
allow-flight=true
difficulty=peaceful
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}
PROPS

cd "$SERVER_DIR"
mkfifo console.fifo
"$JAVA_BIN" -Xms512M -Xmx1G -jar paper.jar --nogui < console.fifo > server.log 2>&1 &
server_pid=$!
exec 3>console.fifo
cleanup() {
  if [ "${server_pid:-0}" -gt 0 ] && kill -0 "$server_pid" 2>/dev/null; then
    echo "stop" >&3 || true
    sleep 2
    kill "$server_pid" 2>/dev/null || true
  fi
  exec 3>&- || true
}
trap cleanup EXIT

ready=0
for _ in $(seq 1 120); do
  sleep 1
  if grep -aq 'Done (' server.log; then ready=1; break; fi
done
if [ "$ready" -ne 1 ]; then
  echo "server did not start" >&2
  tr '>' '\n' < server.log | tail -30 >&2
  exit 1
fi

if [ "${BREED_SMOKE:-0}" = "1" ]; then
  # The fixture needs FionaFlora for food 1.0 and deterministic aptitude.
  SERVER_DIR="$PWD" "$REPO_ROOT/tools/fauna/breedtest.sh"
fi

printf '%s\n' \
  "forceload add 0 0" \
  "summon minecraft:cow 0 -59 0" \
  "summon minecraft:pig 1 -59 0" \
  "summon minecraft:chicken 2 -59 0" \
  "fauna vigor 1" \
  "fauna fastforward 1" \
  "fill 10 -60 0 14 -60 0 minecraft:oak_planks" \
  "decay import 10 -60 0 14 -60 0" \
  "decay simulate 2" \
  "decay status" \
  "fiona status" \
  "seasons" \
  "flora stats" \
  "sprout" \
  "fauna status" \
  "decay status" >&3
sleep 3
echo "stop" >&3
for _ in $(seq 1 30); do
  sleep 1
  kill -0 "$server_pid" 2>/dev/null || break
done
wait "$server_pid" 2>/dev/null || true
server_pid=0

for marker in "Fiona:" "FionaCore" "FionaFauna" "FionaFlora" "FionaSprout" "FionaDecay" "FionaSeasons"; do
  if ! grep -aq "$marker" server.log; then
    echo "missing marker: $marker" >&2
    tr '>' '\n' < server.log | tail -50 >&2
    exit 1
  fi
done
if ! grep -aq 'registered=5' server.log; then
  echo "decay import did not register the five planks" >&2
  tr '>' '\n' < server.log | tail -60 >&2
  exit 1
fi
if ! grep -aq 'season=SPRING' server.log; then
  echo "seasons did not override the no-op service" >&2
  tr '>' '\n' < server.log | tail -60 >&2
  exit 1
fi
if grep -aqE "Could not load|NoClassDefFoundError|NoSuchMethodError|UnsupportedClassVersionError|generated an exception" server.log; then
  echo "runtime failure" >&2
  tr '>' '\n' < server.log | tail -60 >&2
  exit 1
fi
echo "paper $PAPER_VERSION smoke: OK"
