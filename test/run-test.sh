#!/usr/bin/env bash
# Test de bout en bout : faux plugin Stream Deck + vrai Vassal (écran virtuel :99)
cd "$(dirname "$0")"
pkill -f VASSAL.launch.Player; pkill -f mock-plugin.mjs; sleep 1
rm -rf out home/.VASSAL/errorLog*
mkdir -p home/.VASSAL/plugins home/.VASSAL/prefs
cp ../extension/dist/VassalDeck.vmdx home/.VASSAL/plugins/
printf 'vassalDeckPairCode=ABCDE-FGHJK\nRealName=Paul\nSecretName=test\nwelcomeWizard=false\n' > home/.VASSAL/prefs/V_Global
pgrep -f "Xvfb :99" >/dev/null || (Xvfb :99 -screen 0 1600x1000x24 >/dev/null 2>&1 &)
sleep 1
node ${MOCK:-mock-plugin.mjs} out > mock.log 2>&1 &
MOCKPID=$!
sleep 1
DISPLAY=:99 ./run-vassal.sh > vassal.log 2>&1 &
wait $MOCKPID
DISPLAY=:99 import -window root shot.png
