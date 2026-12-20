import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFont, ImageFilter


FONT_DIR = os.path.join(ROOT, "app/src/main/res/font")
FONT = os.path.join(FONT_DIR, "ibm_plex_sans_arabic_%s.ttf")
CREAM = (251, 246, 236)
SURFACE = (255, 255, 255)
BROWN = (43, 33, 24)
TERRA = (217, 115, 59)
TERRA_DARK = (186, 90, 42)
OLIVE = (122, 138, 74)

def ar(text, size, weight="bold"):
    # Pillow is built with Raqm, so it shapes and bidi-orders Arabic itself.
    return ImageFont.truetype(FONT % weight, size), text

def rounded(size, radius, fill, outline=None, width=1):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=fill, outline=outline, width=width)
    return im

# ---------- logo ----------
S = 512
logo = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(logo)
d.rounded_rectangle([0, 0, S - 1, S - 1], radius=112, fill=TERRA)
# soft highlight
hl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ImageDraw.Draw(hl).ellipse([-120, -190, 330, 240], fill=(255, 255, 255, 26))
logo = Image.alpha_composite(logo, hl.filter(ImageFilter.GaussianBlur(18)))
d = ImageDraw.Draw(logo)
f, text = ar("ح", 300, "bold")
bbox = d.textbbox((0, 0), text, font=f)
w, h = bbox[2] - bbox[0], bbox[3] - bbox[1]
d.text(((S - w) / 2 - bbox[0], (S - h) / 2 - bbox[1] - 12), text, font=f, fill=(255, 253, 248))
# spark dot
d.ellipse([S - 148, 96, S - 92, 152], fill=(255, 253, 248))
logo.save(os.path.join(ROOT, "docs/brand/logo.png"))

# ---------- banner ----------
W, H = 1280, 400
banner = Image.new("RGB", (W, H), CREAM)
d = ImageDraw.Draw(banner)
# decorative shapes
shapes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
sd = ImageDraw.Draw(shapes)
sd.ellipse([W - 330, -170, W + 130, 290], fill=(217, 115, 59, 28))
sd.ellipse([W - 210, 210, W + 60, 480], fill=(122, 138, 74, 26))
sd.rounded_rectangle([-120, H - 150, 260, H + 120], radius=90, fill=(217, 115, 59, 16))
banner = Image.alpha_composite(banner.convert("RGBA"), shapes.filter(ImageFilter.GaussianBlur(2))).convert("RGB")
d = ImageDraw.Draw(banner)

# logo tile
tile = logo.resize((148, 148), Image.LANCZOS)
banner.paste(tile, (72, 76), tile)

title_f, title = ar("حاقن برو", 82, "bold")
d.text((250, 74), title, font=title_f, fill=BROWN)
sub_text = "حقن الدايلوك والزر داخل تطبيقات أندرويد، ثم إعادة البناء والتوقيع والتحقق"
sub_size = 31
while sub_size > 20:
    sub_f, sub = ar(sub_text, sub_size, "medium")
    if d.textlength(sub, font=sub_f) <= 930:
        break
    sub_size -= 1
d.text((252, 190), sub, font=sub_f, fill=(92, 74, 56))

en = ImageFont.truetype(FONT % "semibold", 30)
d.text((252, 246), "Injector Pro  ·  on-device APK injection, signing & verification", font=en, fill=(140, 118, 96))

# pills
def pill(x, y, label, bg, fg, weight="semibold", size=24):
    f, t = ar(label, size, weight)
    tw = d.textlength(t, font=f)
    pad = 26
    d.rounded_rectangle([x, y, x + tw + pad * 2, y + 52], radius=26, fill=bg)
    d.text((x + pad, y + 10), t, font=f, fill=fg)
    return x + tw + pad * 2 + 14

x = 252
x = pill(x, 306, "بدون إنترنت", (255, 255, 255), BROWN)
x = pill(x, 306, "بدون أدوات خارجية", (255, 255, 255), BROWN)
x = pill(x, 306, "توقيع v1+v2+v3", (217, 115, 59), (255, 253, 248))

banner.save(os.path.join(ROOT, "docs/brand/banner.png"))

# ---------- social preview (1280x640) ----------
SW, SH = 1280, 640
social = Image.new("RGB", (SW, SH), CREAM)
glow = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
gd = ImageDraw.Draw(glow)
gd.ellipse([SW - 420, -260, SW + 180, 340], fill=(217, 115, 59, 34))
gd.ellipse([-200, SH - 300, 320, SH + 140], fill=(122, 138, 74, 30))
social = Image.alpha_composite(social.convert("RGBA"), glow.filter(ImageFilter.GaussianBlur(3))).convert("RGB")
d = ImageDraw.Draw(social)

big = logo.resize((190, 190), Image.LANCZOS)
social.paste(big, (86, 84), big)

tf, tt = ar("حاقن برو", 104, "bold")
d.text((320, 84), tt, font=tf, fill=BROWN)

sub_text = "حقن دايلوك وزر عائم داخل تطبيقاتك، ثم بناء وتوقيع وتثبيت — على الجهاز"
size = 38
while size > 22:
    sf, st = ar(sub_text, size, "medium")
    if d.textlength(st, font=sf) <= 870:
        break
    size -= 1
d.text((322, 232), st, font=sf, fill=(92, 74, 56))

en2 = ImageFont.truetype(FONT % "semibold", 33)
d.text((322, 302), "Injector Pro — on-device APK injection studio", font=en2, fill=(140, 118, 96))

x, y = 322, 396
for label in ["minSdk 24", "Kotlin + Compose", "توقيع v1+v2+v3", "عربي أولاً"]:
    f = ImageFont.truetype(FONT % "semibold", 29)
    is_ar = any("\u0600" <= ch <= "\u06ff" for ch in label)
    shown = label
    if is_ar:
        f, shown = ar(label, 29, "semibold")
    tw = d.textlength(shown, font=f)
    if x + tw + 60 > SW - 60:
        x, y = 322, y + 82
    d.rounded_rectangle([x, y, x + tw + 52, y + 60], radius=30, fill=SURFACE, outline=(232, 219, 201), width=2)
    d.text((x + 26, y + 12), shown, font=f, fill=BROWN)
    x += tw + 52 + 16
social.save(os.path.join(ROOT, "docs/brand/social-preview.png"))
print("brand assets written")
