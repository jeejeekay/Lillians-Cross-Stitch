"""Draws the placeholder 16x16 item pictures. Run from the repo root:
    python3 tools/gen_item_textures.py
Jake hand-edits the PNGs afterwards; only re-run this for items that have no hand-made picture yet."""
import math, os, sys
from PIL import Image

OUT = 'neoforge/src/main/resources/assets/lillianscrossstitch/textures/item'
WOOD_D, WOOD_M, WOOD_L = (107, 74, 43, 255), (138, 98, 56, 255), (176, 138, 82, 255)
CLOTH, WEAVE = (242, 237, 224, 255), (224, 217, 200, 255)
RED_L, RED, RED_D = (249, 51, 88, 255), (227, 29, 66, 255), (190, 20, 50, 255)
SCREW = (150, 150, 158, 255)
HEART = ["0110110", "1111111", "1111111", "0111110", "0011100", "0001000"]

def cloth_px(x, y):
    return WEAVE if (x + y) % 2 == 0 else CLOTH

def heart(img, ox, oy, inside=lambda x, y: True):
    for y, row in enumerate(HEART):
        for x, c in enumerate(row):
            if c == '1' and inside(ox + x, oy + y):
                img.putpixel((ox + x, oy + y), RED_L if (x + y) % 3 == 0 else (RED_D if (x - y) % 3 == 0 else RED))

def square(frame=True, cloth=True, design=True, border=2):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    lo, hi = (0, 15) if frame else (1, 14)
    for y in range(16):
        for x in range(16):
            edge = min(x - lo, y - lo, hi - x, hi - y)
            if edge < 0: continue
            if frame and edge < border:
                lit = (x - lo == edge and y - lo >= edge) or (y - lo == edge and x - lo >= edge)
                img.putpixel((x, y), (WOOD_L if lit else WOOD_D) if edge == 0 else WOOD_M)
            elif cloth:
                img.putpixel((x, y), cloth_px(x, y))
    if cloth and design: heart(img, 5, 5)
    return img

def circle(frame=True, cloth=True, design=True, screw=False):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    def dist(x, y): return math.hypot(x + 0.5 - 8, y + 0.5 - 8)
    for y in range(16):
        for x in range(16):
            d = dist(x, y)
            if frame and 5.6 <= d < 7.9:
                img.putpixel((x, y), WOOD_L if d >= 6.9 and x + y < 15 else (WOOD_D if d >= 6.9 else WOOD_M))
            elif cloth and d < (5.6 if frame else 7.0):
                img.putpixel((x, y), cloth_px(x, y))
    if cloth and design: heart(img, 5, 5, lambda x, y: dist(x, y) < 5.6)
    if screw:
        for p in [(7, 0), (8, 0)]: img.putpixel(p, SCREW)
    return img

def loose():
    """A finished piece off the hoop: a slightly curled sheet."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(2, 15):
        for x in range(1, 15):
            if (x, y) in [(1, 2), (14, 14), (14, 2)]: continue
            img.putpixel((x, y), cloth_px(x, y))
    for x in range(1, 15): img.putpixel((x, 14), WEAVE)
    for y in range(3, 15): img.putpixel((14, y), (205, 197, 178, 255))
    heart(img, 4, 5)
    return img

os.makedirs(OUT, exist_ok=True)
pictures = {
    'hoop': square(design=False, border=3),
    'classic_hoop': circle(design=False, screw=True),
    'cross_stitch': loose(),
    'square_frame': square(cloth=False),
    'round_frame': circle(cloth=False),
    'square_framed_cross_stitch': square(),
    'round_framed_cross_stitch': circle(),
}
only = sys.argv[1:]
for name, img in pictures.items():
    if only and name not in only: continue
    img.save(f'{OUT}/{name}.png')
    print('wrote', name)
