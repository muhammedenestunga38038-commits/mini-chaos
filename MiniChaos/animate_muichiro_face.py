from PIL import Image, ImageDraw
from pathlib import Path
import json
p=Path('src/main/resources/assets/mini_chaos/textures/block/muichiro_plush/face_front.png')
base=Image.open(p).convert('RGBA')
assert base.size==(64,64), base.size
# Keep the original hand-painted open-eye frame intact.
closed=base.copy(); d=ImageDraw.Draw(closed)
# Cover the eye artwork with sampled soft skin tones, keeping the pixel-art shading.
# Eye windows are deliberately tight so cheek blush and face outline remain visible.
for box, color in [((13,29,28,47),(247,190,194,255)),((35,29,50,47),(247,190,194,255))]:
    d.rounded_rectangle(box, radius=4, fill=color)
# Subtle eyelid crease and outer lashes, in the original dark plum palette.
for x0,x1 in [(14,27),(36,49)]:
    d.line([(x0,39),(x0+2,38),(x0+5,40),(x0+8,41),(x0+11,40),(x1,38)], fill=(43,28,48,255), width=2)
    d.point((x0-1,38), fill=(43,28,48,255))
    d.point((x1+1,37), fill=(43,28,48,255))
# A gentle closed-eye smile.
smile=base.copy(); ds=ImageDraw.Draw(smile)
# Clear the tiny neutral mouth, then draw a small curved smile.
ds.rectangle((28,51,36,57), fill=(247,190,194,255))
ds.arc((28,49,36,57), start=15, end=165, fill=(133,70,91,255), width=2)
ds.point((31,55), fill=(133,70,91,255)); ds.point((33,55), fill=(133,70,91,255))
# Compose vertical strip: open, closed blink, smiling open, closed blink.
frames=[base,closed,smile,closed]
strip=Image.new('RGBA',(64,64*len(frames)))
for i,im in enumerate(frames): strip.paste(im,(0,i*64))
strip.save(p,optimize=True)
meta={"animation":{"frametime":1,"interpolate":False,"frames":[{"index":0,"time":100},{"index":1,"time":4},{"index":0,"time":35},{"index":2,"time":65},{"index":0,"time":90},{"index":3,"time":4}]}}
p.with_name(p.name+'.mcmeta').write_text(json.dumps(meta,indent=2)+'\n')
# Add accurate documentation.
Path('MUICHIRO_PLUSH_DECORATION.md').write_text('''# Muichiro Plush Decoration\n\nA placeable seated plush decoration with a custom multi-part block model and animated face texture. The face texture cycles through open eyes, a short blink, a soft smile, and open eyes again using Minecraft's native animated texture metadata.\n\nThe animation is client-side texture animation; it does not add a block entity or per-tick Java renderer. This keeps the decoration lightweight and compatible with the existing block registration.\n''')
print('animated texture:',strip.size,'frames:',len(frames),'meta:',meta)
