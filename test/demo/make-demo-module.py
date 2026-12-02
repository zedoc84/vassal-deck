#!/usr/bin/env python3
"""Module Vassal de démonstration « Battle of the Ford » : carte, pions et icônes dessinés ici (aucune image tierce),
pour les captures de la fiche Elgato Marketplace. Produit demo.vmod (avec le banc d'essai AutoStart)."""
import math, os, random, shutil, subprocess, zipfile
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "build")
F = "/usr/share/fonts/truetype/google-fonts/ofl"
ANTON = f"{F}/anton/Anton-Regular.ttf"
INTER_B = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
INTER = "/usr/share/fonts/opentype/inter/Inter-Medium.otf"
random.seed(7)

W, H = 1800, 1250
HEX = 46  # rayon des hexagones


def hex_center(c, r):
    x = 60 + c * HEX * 1.5
    y = 60 + r * HEX * math.sqrt(3) + (HEX * math.sqrt(3) / 2 if c % 2 else 0)
    return x, y


def hex_pts(x, y, r=HEX):
    return [(x + r * math.cos(math.pi / 3 * i), y + r * math.sin(math.pi / 3 * i)) for i in range(6)]


def make_map(path):
    img = Image.new("RGB", (W, H), (176, 186, 128))
    d = ImageDraw.Draw(img, "RGBA")
    # texture de prairie
    for _ in range(9000):
        x, y = random.randrange(W), random.randrange(H)
        d.point((x, y), fill=(150 + random.randrange(30), 165 + random.randrange(25), 105 + random.randrange(20), 160))
    # collines (courbes de niveau)
    for (cx, cy, rx, ry) in [(1350, 300, 230, 160), (420, 980, 200, 130)]:
        for k in range(5):
            f = 1 - k * 0.18
            d.ellipse([cx - rx * f, cy - ry * f, cx + rx * f, cy + ry * f], fill=(160 - k * 8, 140 - k * 9, 92 - k * 6, 255),
                      outline=(110, 90, 60, 200), width=3)
    # forêts
    for (cx, cy, n) in [(330, 330, 60), (1500, 900, 70), (900, 1080, 40)]:
        for _ in range(n):
            x = cx + random.gauss(0, 95)
            y = cy + random.gauss(0, 70)
            rr = random.randint(16, 26)
            d.ellipse([x - rr, y - rr, x + rr, y + rr], fill=(58 + random.randrange(20), 98 + random.randrange(25), 52, 255))
            d.ellipse([x - rr * 0.5, y - rr * 0.7, x + rr * 0.3, y - rr * 0.1], fill=(95, 135, 72, 180))
    # rivière
    pts = [(x, 560 + 150 * math.sin(x / 260) + 40 * math.sin(x / 90)) for x in range(-20, W + 40, 20)]
    d.line(pts, fill=(70, 120, 170), width=58, joint="curve")
    d.line(pts, fill=(98, 152, 198), width=34, joint="curve")
    # gué
    fx = 860
    fy = 560 + 150 * math.sin(fx / 260) + 40 * math.sin(fx / 90)
    d.ellipse([fx - 60, fy - 32, fx + 60, fy + 32], fill=(196, 190, 150, 230))
    # route
    road = [(fx, -10), (fx - 40, 220), (fx + 10, fy - 20), (fx, fy + 30), (fx + 80, 820), (fx + 30, H + 10)]
    d.line(road, fill=(120, 96, 62), width=22, joint="curve")
    d.line(road, fill=(214, 190, 140), width=14, joint="curve")
    # village
    for (x, y, rot) in [(1000, 800, 0), (1060, 760, 1), (1030, 860, 0), (1110, 830, 1), (950, 870, 1)]:
        w, h = (42, 30) if rot else (30, 42)
        d.rectangle([x, y, x + w, y + h], fill=(160, 70, 52), outline=(70, 40, 30), width=3)
        d.line([(x, y + h / 2), (x + w, y + h / 2)] if rot else [(x + w / 2, y), (x + w / 2, y + h)], fill=(110, 45, 35), width=3)
    # grille hexagonale
    cols = int((W - 60) / (HEX * 1.5)) + 1
    rows = int((H - 60) / (HEX * math.sqrt(3))) + 1
    fnum = ImageFont.truetype(INTER, 11)
    for c in range(cols):
        for r in range(rows):
            x, y = hex_center(c, r)
            d.polygon(hex_pts(x, y), outline=(40, 40, 30, 90))
            d.text((x, y - HEX * 0.72), f"{c + 1:02d}{r + 1:02d}", font=fnum, fill=(40, 40, 30, 150), anchor="mm")
    # pions
    def counter(c, r, side, stats, sym):
        x, y = hex_center(c, r)
        s = 62
        col = (96, 132, 196) if side == "blue" else (196, 92, 76)
        d.rounded_rectangle([x - s / 2 + 4, y - s / 2 + 5, x + s / 2 + 4, y + s / 2 + 5], 6, fill=(0, 0, 0, 90))
        d.rounded_rectangle([x - s / 2, y - s / 2, x + s / 2, y + s / 2], 6, fill=col, outline=(30, 30, 30), width=2)
        bx0, by0, bx1, by1 = x - 18, y - 22, x + 18, y - 2
        d.rectangle([bx0, by0, bx1, by1], fill=(240, 236, 220), outline=(20, 20, 20), width=2)
        if sym in ("inf", "mech"):
            d.line([(bx0, by0), (bx1, by1)], fill=(20, 20, 20), width=2)
            d.line([(bx0, by1), (bx1, by0)], fill=(20, 20, 20), width=2)
        if sym in ("cav", "mech"):
            d.line([(bx0, by1), (bx1, by0)] if sym == "cav" else [(bx0 + 4, by0 + 10), (bx1 - 4, by0 + 10)], fill=(20, 20, 20), width=2)
        if sym == "art":
            d.ellipse([x - 4, by0 + 6, x + 4, by0 + 14], fill=(20, 20, 20))
        d.text((x, y + 15), stats, font=ImageFont.truetype(INTER_B, 15), fill=(20, 20, 20), anchor="mm")
    for (c, r, side, st, sym) in [
        (8, 3, "blue", "4-4-6", "inf"), (9, 3, "blue", "5-3-4", "inf"), (10, 2, "blue", "3-2-8", "cav"), (7, 2, "blue", "6-1-3", "art"),
        (9, 8, "red", "4-4-6", "inf"), (10, 9, "red", "5-4-5", "mech"), (8, 9, "red", "3-3-8", "cav"), (11, 8, "red", "4-4-6", "inf"),
        (12, 5, "red", "2-2-6", "inf")]:
        counter(c, r, side, st, sym)
    # cartouche
    d.rounded_rectangle([W - 470, H - 150, W - 30, H - 30], 12, fill=(240, 232, 205, 235), outline=(60, 50, 40), width=3)
    d.text((W - 250, H - 105), "BATTLE OF THE FORD", font=ImageFont.truetype(ANTON, 40), fill=(60, 45, 30), anchor="mm")
    d.text((W - 250, H - 58), "Vassal Deck demo map — original artwork", font=ImageFont.truetype(INTER, 17), fill=(80, 65, 50), anchor="mm")
    img.save(path)


def icon(path, kind, size=48):
    U = 4 * size
    im = Image.new("RGBA", (U, U), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    pal = {"flag": (70, 120, 200), "swords": (180, 60, 50), "shield": (60, 130, 90), "cloud": (110, 150, 200), "table": (150, 110, 50), "hourglass": (200, 150, 40),
           "die": (200, 70, 60)}
    c = pal[kind] + (255,)
    W2 = (255, 255, 255, 255)
    d.rounded_rectangle([4, 4, U - 4, U - 4], int(U * 0.2), fill=c)
    s = U / 100
    if kind == "flag":
        d.rectangle([28 * s, 18 * s, 34 * s, 84 * s], fill=W2)
        d.polygon([(34 * s, 20 * s), (76 * s, 30 * s), (34 * s, 50 * s)], fill=W2)
    elif kind == "swords":
        d.line([(24 * s, 24 * s), (76 * s, 76 * s)], fill=W2, width=int(9 * s))
        d.line([(76 * s, 24 * s), (24 * s, 76 * s)], fill=W2, width=int(9 * s))
        d.line([(60 * s, 72 * s), (72 * s, 60 * s)], fill=W2, width=int(8 * s))
        d.line([(28 * s, 60 * s), (40 * s, 72 * s)], fill=W2, width=int(8 * s))
    elif kind == "shield":
        d.polygon([(50 * s, 16 * s), (80 * s, 28 * s), (76 * s, 60 * s), (50 * s, 84 * s), (24 * s, 60 * s), (20 * s, 28 * s)], fill=W2)
        d.polygon([(50 * s, 28 * s), (68 * s, 35 * s), (65 * s, 56 * s), (50 * s, 72 * s)], fill=c)
    elif kind == "cloud":
        for (x, y, r) in [(38, 54, 16), (54, 44, 20), (68, 56, 14)]:
            d.ellipse([(x - r) * s, (y - r) * s, (x + r) * s, (y + r) * s], fill=W2)
        d.rectangle([30 * s, 54 * s, 72 * s, 70 * s], fill=W2)
        for x in (36, 50, 64):
            d.line([(x * s, 76 * s), ((x - 4) * s, 86 * s)], fill=W2, width=int(5 * s))
    elif kind == "table":
        d.rectangle([20 * s, 24 * s, 80 * s, 78 * s], outline=W2, width=int(6 * s))
        for y in (40, 56):
            d.line([(20 * s, y * s), (80 * s, y * s)], fill=W2, width=int(4 * s))
        for x in (40, 60):
            d.line([(x * s, 24 * s), (x * s, 78 * s)], fill=W2, width=int(4 * s))
        d.rectangle([20 * s, 24 * s, 80 * s, 40 * s], fill=W2)
    elif kind == "hourglass":
        d.polygon([(30 * s, 20 * s), (70 * s, 20 * s), (50 * s, 50 * s)], fill=W2)
        d.polygon([(30 * s, 80 * s), (70 * s, 80 * s), (50 * s, 50 * s)], outline=W2, width=int(5 * s))
        d.polygon([(40 * s, 78 * s), (60 * s, 78 * s), (50 * s, 66 * s)], fill=W2)
    elif kind == "die":
        d.rounded_rectangle([22 * s, 22 * s, 78 * s, 78 * s], int(10 * s), fill=W2)
        for (x, y) in [(36, 36), (64, 36), (50, 50), (36, 64), (64, 64)]:
            d.ellipse([(x - 5) * s, (y - 5) * s, (x + 5) * s, (y + 5) * s], fill=c)
    im.resize((size, size), Image.LANCZOS).save(path)


def crt(path):
    img = Image.new("RGB", (760, 330), (246, 240, 222))
    d = ImageDraw.Draw(img)
    fb = ImageFont.truetype(INTER_B, 20)
    f = ImageFont.truetype(INTER, 19)
    d.text((380, 26), "COMBAT RESULTS TABLE", font=ImageFont.truetype(ANTON, 30), fill=(60, 45, 30), anchor="mm")
    cols = ["1-2", "1-1", "2-1", "3-1", "4-1", "5-1"]
    rows = [["AE", "AR", "AR", "EX", "DR", "DE"], ["AE", "AR", "EX", "DR", "DR", "DE"], ["AR", "EX", "DR", "DR", "DE", "DE"],
            ["AR", "DR", "DR", "DE", "DE", "DE"], ["EX", "DR", "DE", "DE", "DE", "DE"], ["DR", "DE", "DE", "DE", "DE", "DE"]]
    x0, y0, cw, rh = 40, 56, 112, 42
    d.text((x0 + 30, y0 + 20), "2d6", font=fb, fill=(40, 30, 20), anchor="mm")
    for i, c in enumerate(cols):
        d.rectangle([x0 + 60 + i * 110, y0, x0 + 60 + (i + 1) * 110, y0 + 40], fill=(120, 96, 62))
        d.text((x0 + 115 + i * 110, y0 + 20), c, font=fb, fill=(255, 255, 255), anchor="mm")
    for r, row in enumerate(rows):
        y = y0 + 40 + r * 38
        d.text((x0 + 30, y + 19), f"{r * 2 + 2}-{r * 2 + 3}" if r < 5 else "12", font=fb, fill=(40, 30, 20), anchor="mm")
        for i, v in enumerate(row):
            bg = (232, 222, 196) if (r + i) % 2 else (240, 232, 210)
            d.rectangle([x0 + 60 + i * 110, y, x0 + 60 + (i + 1) * 110, y + 38], fill=bg, outline=(190, 175, 140))
            d.text((x0 + 115 + i * 110, y + 19), v, font=f, fill=(40, 30, 20), anchor="mm")
    img.save(path)


BUILD = '''<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<VASSAL.launch.BasicModule VassalVersion="3.7.24" description="Vassal Deck demo module" name="Battle of the Ford" nextPieceSlotId="10" version="1.0">
    <VASSAL.build.module.BasicCommandEncoder/>
    <VASSAL.build.module.Documentation/>
    <VASSAL.build.module.PlayerRoster buttonKeyStroke="" buttonText="Sides" buttonToolTip="Switch sides">
        <entry>Blue</entry>
        <entry>Red</entry>
    </VASSAL.build.module.PlayerRoster>
    <VASSAL.build.module.GlobalOptions autoReport="Always" centerOnMove="Use Preferences Setting" chatterHTMLSupport="Always" hotKeysOnClosedWindows="Always" inventoryForAll="Always" nonOwnerUnmaskable="Always" playerIdFormat="$PlayerName$" promptString="Opponents can unmask pieces" sendToLocationMoveTrails="Always" storeLeadingZeroIntegersAsStrings="false"/>
    <VASSAL.build.module.Chatter/>
    <VASSAL.build.module.KeyNamer/>
    <VASSAL.build.module.turn.TurnTracker buttonText="Turn" hotkey="" icon="hourglass.png" length="-1" lengthStyle="Maximum" name="Turn" nexthotkey="" prevhotkey="" reportFormat="* Turn: $newTurn$" turnFormat="Turn $level1$ · $level2$ $level3$" tooltip="Turn track">
        <VASSAL.build.module.turn.CounterTurnLevel incr="1" loop="false" loopLimit="-1" name="Turn" property="Turn" start="1" turnFormat="$value$">
            <VASSAL.build.module.turn.ListTurnLevel configFirst="false" configList="false" list="Blue,Red" name="Side" property="Side" prompt="" turnFormat="$value$">
                <VASSAL.build.module.turn.ListTurnLevel configFirst="false" configList="false" list="Movement,Fire,Melee,Rally" name="Phase" property="Phase" prompt="" turnFormat="$value$"/>
            </VASSAL.build.module.turn.ListTurnLevel>
        </VASSAL.build.module.turn.CounterTurnLevel>
    </VASSAL.build.module.turn.TurnTracker>
    <VASSAL.build.module.DiceButton addToTotal="0" hotkey="" icon="swords.png" keepCount="1" keepDice="1" keepOption="&gt;" lockAdd="false" lockDice="false" lockPlus="false" lockSides="false" nDice="2" nSides="6" name="Combat" plus="0" prompt="false" reportFormat="** Combat 2d6 = $result$ ($numericalTotal$)" reportTotal="false" sortDice="false" text="Combat" tooltip="Roll 2d6 on the CRT"/>
    <VASSAL.build.module.DiceButton addToTotal="0" hotkey="" icon="shield.png" keepCount="1" keepDice="1" keepOption="&gt;" lockAdd="false" lockDice="false" lockPlus="false" lockSides="false" nDice="1" nSides="6" name="Morale" plus="0" prompt="false" reportFormat="** Morale check = $result$" reportTotal="false" sortDice="false" text="Morale" tooltip="Morale check (1d6)"/>
    <VASSAL.build.module.DiceButton addToTotal="0" hotkey="" icon="die.png" keepCount="1" keepDice="1" keepOption="&gt;" lockAdd="false" lockDice="false" lockPlus="false" lockSides="false" nDice="1" nSides="10" name="d10" plus="0" prompt="false" reportFormat="** d10 = $result$" reportTotal="false" sortDice="false" text="d10" tooltip="Roll 1d10"/>
    <VASSAL.build.module.RandomTextButton addToTotal="0" faces="Clear,Clear,Rain,Fog,Storm,Clear" hotkey="" icon="cloud.png" keepCount="1" keepDice="1" keepOption="&gt;" lockAdd="false" lockDice="false" lockPlus="false" lockSides="false" nDice="1" nSides="6" name="Weather" numeric="false" plus="0" prompt="false" reportFormat="** Weather: $result$" reportTotal="false" sortDice="false" text="Weather" tooltip="Weather table"/>
    <VASSAL.build.module.GlobalKeyCommand buttonHotkey="" buttonText="Reinforce" filter="" hotkey="" icon="flag.png" name="Reinforcements" reportFormat="* Reinforcements arrive" reportSingle="false" tooltip="Bring on reinforcements"/>
    <VASSAL.build.module.ChartWindow hotkey="" icon="table.png" name="Charts" text="CRT" tooltip="Combat Results Table">
        <VASSAL.build.widget.Chart chartName="CRT" description="" fileName="crt.png"/>
    </VASSAL.build.module.ChartWindow>
    <VASSAL.build.module.properties.GlobalProperties>
        <VASSAL.build.module.properties.GlobalProperty description="Blue victory points" initialValue="3" isNumeric="true" max="30" min="0" name="VP Blue" wrap="false"/>
        <VASSAL.build.module.properties.GlobalProperty description="Red victory points" initialValue="5" isNumeric="true" max="30" min="0" name="VP Red" wrap="false"/>
        <VASSAL.build.module.properties.GlobalProperty description="Current weather" initialValue="Clear" isNumeric="false" max="" min="" name="Weather" wrap="false"/>
    </VASSAL.build.module.properties.GlobalProperties>
    <VASSAL.build.module.Map allowMultiple="false" backgroundcolor="255,255,255" buttonName="" changeFormat="$message$" color="255,0,0" createFormat="$pieceName$ created" edgeHeight="0" edgeWidth="0" hideKey="" hotkey="" icon="" launch="false" mapName="Main Map" markMoved="Never" markUnmovedHotkey="" markUnmovedIcon="" markUnmovedReport="" markUnmovedText="" markUnmovedTooltip="" moveKey="" moveToFormat="$pieceName$ moves to $location$" moveWithinFormat="$pieceName$ moves to $location$" showKey="" thickness="3">
        <VASSAL.build.module.map.BoardPicker addColumnText="" addRowText="" boardPrompt="Board" slotHeight="125" slotScale="0.2" slotWidth="350" title="Boards">
            <VASSAL.build.module.map.boardPicker.Board color="" height="1250" image="ford_map.png" name="Ford" reversible="false" width="1800"/>
        </VASSAL.build.module.map.BoardPicker>
        <VASSAL.build.module.map.StackMetrics bottom="-1" disabled="false" downKey="" exSepX="6" exSepY="18" top="1" unexSepX="8" unexSepY="16" upKey=""/>
        <VASSAL.build.module.map.Zoomer inButtonText="" inIconName="/images/zoomIn.gif" inTooltip="Zoom in" outButtonText="" outIconName="/images/zoomOut.gif" outTooltip="Zoom out" pickButtonText="" pickIconName="/images/zoom.png" pickTooltip="Zoom level" zoomInKey="" zoomLevels="0.4,0.55,0.75,1.0,1.5" zoomOutKey="" zoomPickKey="" zoomStart="2"/>
        <VASSAL.build.module.map.ForwardToChatter/>
        <VASSAL.build.module.map.MenuDisplayer/>
        <VASSAL.build.module.map.MapCenterer/>
        <VASSAL.build.module.map.StackExpander/>
        <VASSAL.build.module.map.PieceMover/>
        <VASSAL.build.module.map.KeyBufferer/>
        <VASSAL.build.module.map.SelectionHighlighters/>
        <VASSAL.build.module.map.HighlightLastMoved/>
        <VASSAL.build.module.map.CounterDetailViewer/>
    </VASSAL.build.module.Map>
    <VASSAL.build.module.PrototypesContainer/>
    <testharness.AutoStart/>
</VASSAL.launch.BasicModule>
'''


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    os.makedirs(f"{OUT}/images")
    make_map(f"{OUT}/images/ford_map.png")
    for k in ("flag", "swords", "shield", "cloud", "table", "hourglass", "die"):
        icon(f"{OUT}/images/{k if k != 'swords' else 'swords'}.png", k)
    crt(f"{OUT}/images/crt.png")
    open(f"{OUT}/buildFile.xml", "w").write(BUILD)
    open(f"{OUT}/moduledata", "w").write('<?xml version="1.0" encoding="UTF-8" standalone="no"?>\n<data version="1"><version>1.0</version><VassalVersion>3.7.24</VassalVersion><dateSaved>1796100000000</dateSaved><name>Battle of the Ford</name><description>Vassal Deck demo module</description></data>\n')
    harness = os.path.join(HERE, "..", "module", "testharness")
    shutil.copytree(harness, f"{OUT}/testharness")
    path = os.path.join(HERE, "demo.vmod")
    if os.path.exists(path):
        os.remove(path)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        for root, _, files in os.walk(OUT):
            for fn in files:
                full = os.path.join(root, fn)
                z.write(full, os.path.relpath(full, OUT))
    print("demo.vmod", os.path.getsize(path))


if __name__ == "__main__":
    main()
