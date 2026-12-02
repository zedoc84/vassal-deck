#!/usr/bin/env bash
# Captures pour la fiche Marketplace : Vassal (écran virtuel 1920×1080) + faux plugin, module « Battle of the Ford »
cd "$(dirname "$0")"
pkill -f VASSAL.launch.Player; sleep 1
rm -rf out home && mkdir -p out home/.VASSAL/plugins home/.VASSAL/prefs
cp ../../extension/dist/VassalDeck.vmdx home/.VASSAL/plugins/
printf 'vassalDeckPairCode=ABCDE-FGHJK\nwelcomeWizard=false\n' > home/.VASSAL/prefs/V_Global
printf 'RealName=Paul\nSecretName=demo\nPromptNewLogAtStart=false\nPromptNewLogEnd=false\nturnDocked=true\nsingleWindow=true\nChatFont=SansSerif,14\n' > "home/.VASSAL/prefs/Battle_20_of_20_the_20_Ford"
pgrep -f "Xvfb :98" >/dev/null || (Xvfb :98 -screen 0 1920x1080x24 >/dev/null 2>&1 &)
sleep 1
HOLD=17000 node mock-demo.mjs out > mock.log 2>&1 &
MOCK=$!
sleep 1
V=/home/claude/vassal/VASSAL-3.8.4
( unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; DISPLAY=:98 java -Duser.home="$PWD/home" -Duser.language=en -Dawt.useSystemAAFontSettings=on -Dswing.aatext=true -cp "$V/lib/*" VASSAL.launch.Player --load "$PWD/demo.vmod" > vassal.log 2>&1 & )
# capture quand le scénario est prêt
for i in $(seq 1 90); do grep -q READY mock.log && break; sleep 1; done
DISPLAY=:98 import -window root vassal-shot.png
wait $MOCK
