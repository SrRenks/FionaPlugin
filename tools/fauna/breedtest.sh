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

send() {
  printf '%s\n' "$1" > "$FIFO"
  sleep 0.4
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
send "summon minecraft:pig $X $Y $Z"
send "summon minecraft:pig $((X + 2)) $Y $Z"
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
