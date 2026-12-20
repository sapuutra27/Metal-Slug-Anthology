import sys
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
OUT = sys.argv[1] if len(sys.argv) > 1 else "overlay"
FONT = sys.argv[2] if len(sys.argv) > 2 else None

dpad = [
    ("up", 0.14, 0.595, 0.040, 0.075, "▲"),
    ("down", 0.14, 0.845, 0.040, 0.075, "▼"),
    ("left", 0.055, 0.72, 0.040, 0.080, "◀"),
    ("right", 0.225, 0.72, 0.040, 0.080, "▶"),
]
round_btn = [
    ("b", 0.86, 0.83, 0.050, 0.089, "FIRE"),
    ("a", 0.93, 0.69, 0.050, 0.089, "JUMP"),
    ("y", 0.79, 0.69, 0.050, 0.089, "BOMB"),
    ("x", 0.86, 0.55, 0.050, 0.089, "SP"),
]
small = [
    ("select", 0.42, 0.08, 0.050, 0.075, "COIN"),
    ("start", 0.58, 0.08, 0.050, 0.075, "START"),
    ("save_state", 0.07, 0.08, 0.045, 0.075, "SAVE"),
    ("load_state", 0.16, 0.08, 0.045, 0.075, "LOAD"),
    ("menu_toggle", 0.93, 0.08, 0.045, 0.075, "MENU"),
]

img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(FONT, 22) if FONT else ImageFont.load_default()
except Exception:
    font = ImageFont.load_default()

def label(cx, cy, text):
    box = d.textbbox((0, 0), text, font=font)
    d.text((cx - (box[2] - box[0]) / 2 - box[0], cy - (box[3] - box[1]) / 2 - box[1]), text, fill=(255, 255, 255, 235), font=font)

def rect(x, y, hw, hh, text):
    l, t, r, b = (x - hw) * W, (y - hh) * H, (x + hw) * W, (y + hh) * H
    d.rounded_rectangle((l, t, r, b), 18, fill=(255, 255, 255, 60), outline=(255, 255, 255, 170), width=3)
    label(x * W, y * H, text)

def circle(x, y, rx, ry, text):
    l, t, r, b = (x - rx) * W, (y - ry) * H, (x + rx) * W, (y + ry) * H
    d.ellipse((l, t, r, b), fill=(255, 255, 255, 60), outline=(255, 255, 255, 170), width=3)
    label(x * W, y * H, text)

descs = []
for k, x, y, hw, hh, t in dpad:
    rect(x, y, hw, hh, t)
    descs.append(f'"{k},{x},{y},rect,{hw},{hh}"')
for k, x, y, rx, ry, t in round_btn:
    circle(x, y, rx, ry, t)
    descs.append(f'"{k},{x},{y},radial,{rx},{ry}"')
for k, x, y, hw, hh, t in small:
    rect(x, y, hw, hh, t)
    descs.append(f'"{k},{x},{y},rect,{hw},{hh}"')

img.save(f"{OUT}/msa_landscape.png")
lines = [
    "overlays = 1",
    "overlay0_overlay = msa_landscape.png",
    "overlay0_full_screen = true",
    "overlay0_normalized = true",
    "overlay0_range_mod = 1.5",
    "overlay0_alpha_mod = 2.0",
    f"overlay0_descs = {len(descs)}",
]
for i, s in enumerate(descs):
    lines.append(f"overlay0_desc{i} = {s}")
open(f"{OUT}/msa.cfg", "w").write("\n".join(lines) + "\n")
print(len(descs), "descs")
