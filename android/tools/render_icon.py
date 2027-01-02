# App-Symbol: Oktopus am Anker.  python3 render_icon.py oktopus.png vordergrund.webp  (braucht pillow)
import math, sys
from PIL import Image, ImageDraw

N = 1024          # sichtbarer Bereich (72 dp); die Ebene selbst ist 108 dp groß
NAVY = (20, 52, 78, 255)
art = Image.new('RGBA', (N, N))
d = ImageDraw.Draw(art)

def dot(x, y, w):
    d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=NAVY)

def line(a, b, w=72):
    d.line([a, b], fill=NAVY, width=w)
    dot(*a, w)
    dot(*b, w)

cx, cy, r = 512, 545, 300
d.ellipse([cx - 88, 95, cx + 88, 271], outline=NAVY, width=56)
line((cx, 260), (cx, cy + r))
line((cx - 190, 345), (cx + 190, 345))
for a in range(100, 1701, 4):                      # Bogen des Ankers
    t = math.radians(a / 10)
    dot(cx + r * math.cos(t), cy + r * math.sin(t), 72)
for s in (1, -1):                                  # Spitzen
    x = cx + s * r * math.cos(math.radians(10))
    y = cy + r * math.sin(math.radians(10))
    d.polygon([(x + s * 70, y - 100), (x + s * 45, y + 55), (x - s * 85, y - 35)], fill=NAVY)

octo = Image.open(sys.argv[1]).convert('RGBA').resize((540, 540), Image.LANCZOS)
art.alpha_composite(octo, (512 - 270, 350))

layer = Image.new('RGBA', (N * 3 // 2, N * 3 // 2))
layer.alpha_composite(art, (N // 4, N // 4))
layer.resize((432, 432), Image.LANCZOS).save(sys.argv[2], quality=95, method=6)
