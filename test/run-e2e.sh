#!/usr/bin/env bash
# Bout en bout : fausse appli Stream Deck → vrai plugin → vrai Vassal (+ extension installée par le plugin)
cd "$(dirname "$0")"
pkill -f VASSAL.launch.Player; pkill -f fake-streamdeck.mjs; pkill -f "bin/plugin.js"; sleep 1
rm -rf out-e2e START_VASSAL home/.VASSAL/errorLog* home/.VASSAL/plugins/*
mkdir -p home/.VASSAL/plugins home/.VASSAL/prefs
printf 'vassalDeckPairCode=ABCDE-FGHJK\nwelcomeWizard=false\n' > home/.VASSAL/prefs/V_Global
pgrep -f "Xvfb :99" >/dev/null || (Xvfb :99 -screen 0 1600x1000x24 >/dev/null 2>&1 &)
node fake-streamdeck.mjs out-e2e > e2e.log 2>&1 &
PID=$!
for i in $(seq 1 60); do [ -f START_VASSAL ] && break; sleep 0.5; done
ls -la home/.VASSAL/plugins/ >> e2e.log
DISPLAY=:99 ./run-vassal.sh > vassal.log 2>&1 &
wait $PID
DISPLAY=:99 import -window root shot-e2e.png
pkill -f VASSAL.launch.Player
