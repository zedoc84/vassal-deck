import sys, os
from PIL import Image, ImageDraw
names=sys.argv[2:]; out=sys.argv[1]
cols=8; S=144; pad=10
rows=(len(names)+cols-1)//cols
sheet=Image.new("RGB",(cols*(S+pad)+pad, rows*(S+pad+14)+pad),(40,40,40))
d=ImageDraw.Draw(sheet)
for i,n in enumerate(names):
    p=f"out/{n}.png"
    if not os.path.exists(p): continue
    im=Image.open(p).convert("RGBA")
    x=pad+(i%cols)*(S+pad); y=pad+(i//cols)*(S+pad+14)
    sheet.paste(im,(x,y),im)
    d.text((x,y+S+1),n,fill=(200,200,200))
sheet.save(out)
