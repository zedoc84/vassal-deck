#!/usr/bin/env bash
# Reproduction : fenêtre modale de VASSAL ouverte + fenêtre Vassal Deck → le robot tape-t-il dans le champ du code ?
cd "$(dirname "$0")"
V=/home/claude/vassal/VASSAL-3.8.4
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
rm -rf build home && mkdir -p build/mod home/.VASSAL/plugins home/.VASSAL/prefs
javac --release 11 -cp "$V/lib/*" -d build/mod src/testharness/ModalTest.java || exit 1
cp ../module/moduledata build/mod/
sed 's#<testharness.AutoStart/>#<testharness.ModalTest/>#' ../module/buildFile.xml > build/mod/buildFile.xml
(cd build/mod && zip -qr ../modal.vmod .)
cp ../../extension/dist/VassalDeck.vmdx home/.VASSAL/plugins/
printf 'RealName=Paul\nSecretName=test\nwelcomeWizard=false\n' > home/.VASSAL/prefs/V_Global
pgrep -f "Xvfb :97" >/dev/null || (Xvfb :97 -screen 0 1600x1000x24 >/dev/null 2>&1 &)
sleep 1
pgrep -f "twm -display :97" >/dev/null || (twm -display :97 -f "$PWD/twmrc" >/dev/null 2>&1 &)
sleep 1
(sleep 11; DISPLAY=:97 import -window root shot-$$.png) &
DISPLAY=:97 timeout 90 java -Duser.home="$PWD/home" -Duser.language=fr -Djava.awt.headless=false --add-opens java.desktop/java.awt=ALL-UNNAMED $JOPTS -cp "$V/lib/*" VASSAL.launch.Player --load "$PWD/build/modal.vmod" > run.log 2>&1; grep -E "TESTHARNESS|Exception" home/.VASSAL/errorLog-3.8.4 | sed 's/.*TESTHARNESS/TESTHARNESS/' 
