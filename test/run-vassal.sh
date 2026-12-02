#!/usr/bin/env bash
# Lance Vassal (Player) sur le module de test, sous un écran virtuel, avec un HOME isolé
cd "$(dirname "$0")"
V=/home/claude/vassal/VASSAL-3.8.4
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
exec java -Duser.home="$PWD/home" -Duser.language=${LANG_VASSAL:-fr} -Djava.awt.headless=false -cp "$V/lib/*" VASSAL.launch.Player --load "$PWD/${1:-test.vmod}"
