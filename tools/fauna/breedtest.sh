#!/usr/bin/env bash
# Deterministic shared-breeding check for a running FionaFauna test server.
# No client or bot is required: two pigs are put in love by the server, and the
# vanilla EntityBreedEvent must reach FaunaBreeding exactly once.
set -euo pipefail

SERVER_DIR=${SERVER_DIR:?set SERVER_DIR to the Paper server directory}
X=${X:-300}
Z=${Z:-0}
Y=${Y:--59}
FIFO="$SERVER_DIR/console.fifo"
EVENTS="$SERVER_DIR/plugins/FionaFauna/events.log"

if [ ! -p "$FIFO" ]; then
  echo "missing console FIFO: $FIFO" >&2
  exit 1
fi
if ! compgen -G "$SERVER_DIR/plugins/*[Ff]lora*.jar" >/dev/null; then
  echo "missing FionaFlora.jar; the fixture needs food 1.0 for a deterministic aptitude" >&2
  exit 1
fi

send() {
  printf '%s\n' "$1" > "$FIFO"
  sleep "${SEND_DELAY:-0.8}"
}

count_breeds() {
  if [ -f "$EVENTS" ]; then
    grep -c '"ev":"breed"' "$EVENTS" || true
  else
    echo 0
  fi
}

before=$(count_breeds)
before=${before:-0}

# fastforward must run before summoning; with no players the fresh entities are
# only AI-active for a short window, so keep summon -> love in one burst.
send "fauna fastforward 1"
send "forceload add $X $Z"
sleep 2
# 5x5 mature wheat in the same chunk as the pigs: 25/16 crops within radius 4
# gives food 1.0, so the aptitude roll cannot cancel the breed for lack of food.
send "fill $((X - 2)) $((Y - 1)) $((Z + 2)) $((X + 2)) $((Y - 1)) $((Z + 6)) minecraft:farmland"
send "fill $((X - 2)) $Y $((Z + 2)) $((X + 2)) $Y $((Z + 6)) minecraft:wheat[age=7]"
sleep 2
send "execute if block $X $Y $((Z + 2)) minecraft:wheat[age=7] run say FARM_READY"
farm_ready=0
for _ in $(seq 1 20); do
  sleep 1
  if grep -aq 'FARM_READY' "$SERVER_DIR/server.log" 2>/dev/null; then farm_ready=1; break; fi
done
if [ "$farm_ready" -ne 1 ]; then
  echo "farm not ready at $X $Y $((Z + 2))" >&2
  exit 1
fi
send "summon minecraft:pig $X $Y $Z"
send "summon minecraft:pig $((X + 2)) $Y $Z"
sleep 1
send "execute if entity @e[type=minecraft:pig,x=$X,y=$((Y - 1)),z=$Z,distance=..10] run say PIGS_READY"
pigs_ready=0
for _ in $(seq 1 15); do
  sleep 1
  if grep -aq 'PIGS_READY' "$SERVER_DIR/server.log" 2>/dev/null; then pigs_ready=1; break; fi
done
if [ "$pigs_ready" -ne 1 ]; then
  echo "pigs not ready at $X $Y $Z" >&2
  exit 1
fi
send "fauna vigor 1"
send "execute as @e[type=minecraft:pig,x=$X,y=$((Y - 1)),z=$Z,distance=..10] run data merge entity @s {InLove:600}"
sleep 10

after=$(count_breeds)
after=${after:-0}
breeds=$((after - before))
echo "breed_events=$breeds (before=$before after=$after)"
grep '"ev":"breed"' "$EVENTS" 2>/dev/null | tail -3 || true

if [ "$breeds" -ne 1 ]; then
  echo "expected exactly one breed event" >&2
  exit 1
fi
