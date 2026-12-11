"""Builds Play Store graphics for ScrollStop.

    python store/make_graphics.py                  -> feature graphic + 512 icon
    python store/make_graphics.py shots <dir>      -> also frames raw phone screenshots in <dir>

Outputs go to dist/store/.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "dist", "store")
FONTS = "C:/Windows/Fonts"

TEAL = (15, 118, 110)
TEAL_DARK = (11, 87, 80)
TEAL_DEEP = (8, 62, 58)
MINT = (94, 234, 212)
CORAL = (249, 115, 102)
CREAM = (250, 249, 246)
WHITE = (255, 255, 255)


def font(name, size):
    return ImageFont.truetype(os.path.join(FONTS, name), size)


def vertical_gradient(w, h, top, bottom):
    img = Image.new("RGB", (w, h), top)
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))
    return img


def draw_icon(size, background=True, zoom=1.0, bg=TEAL):
    """The launcher icon (phone + coral pause badge), drawn in its 108-unit viewport.
    zoom > 1 crops the empty adaptive-icon margin so the phone looks bigger."""
    if zoom != 1.0:
        big = draw_icon(int(round(size * zoom)), background, 1.0, bg)
        o = (big.width - size) // 2
        return big.crop((o, o, o + size, o + size))
    ss = 4  # supersampling
    s = size * ss
    k = s / 108.0
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if background:
        d.rectangle([0, 0, s, s], fill=bg)
    # phone body
    d.rounded_rectangle([37 * k, 30 * k, 69 * k, 78 * k], radius=5 * k, fill=CREAM)
    # screen
    d.rectangle([42 * k, 36 * k, 64 * k, 68 * k], fill=TEAL_DARK)
    # play triangle
    d.polygon([(49 * k, 45 * k), (58 * k, 51 * k), (49 * k, 57 * k)], fill=MINT)
    # coral badge + pause bars
    d.ellipse([53 * k, 53 * k, 79 * k, 79 * k], fill=CORAL)
    d.rectangle([61.5 * k, 59.5 * k, 65 * k, 72.5 * k], fill=WHITE)
    d.rectangle([67 * k, 59.5 * k, 70.5 * k, 72.5 * k], fill=WHITE)
    return img.resize((size, size), Image.LANCZOS)


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius=radius, fill=255)
    return m


def shadow(base, box, radius, blur=18, offset=(0, 10), alpha=90):
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    x0, y0, x1, y1 = box
    ImageDraw.Draw(layer).rounded_rectangle(
        [x0 + offset[0], y0 + offset[1], x1 + offset[0], y1 + offset[1]], radius=radius, fill=(0, 0, 0, alpha)
    )
    base.alpha_composite(layer.filter(ImageFilter.GaussianBlur(blur)))


def pill(d, x, y, text, f, fg, bg):
    l, t, r, b = d.textbbox((0, 0), text, font=f)
    w, h = r - l + 36, b - t + 20
    d.rounded_rectangle([x, y, x + w, y + h], radius=h // 2, fill=bg)
    d.text((x + 18 - l, y + 10 - t), text, font=f, fill=fg)
    return x + w


def feature_graphic():
    W, H = 1024, 500
    img = vertical_gradient(W, H, TEAL, TEAL_DEEP).convert("RGBA")
    d = ImageDraw.Draw(img)
    # soft decorative circles
    deco = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dd = ImageDraw.Draw(deco)
    dd.ellipse([-120, 260, 260, 640], fill=(255, 255, 255, 18))
    dd.ellipse([820, -140, 1140, 180], fill=(249, 115, 102, 40))
    img.alpha_composite(deco)

    # icon tile
    tile = 280
    tx, ty = 90, (H - tile) // 2
    shadow(img, (tx, ty, tx + tile, ty + tile), radius=64, blur=22, alpha=110)
    ring = 6
    ImageDraw.Draw(img).rounded_rectangle(
        [tx - ring, ty - ring, tx + tile + ring, ty + tile + ring], radius=64 + ring, fill=(255, 255, 255, 60)
    )
    icon = draw_icon(tile, zoom=1.25, bg=(20, 145, 135))
    img.paste(icon, (tx, ty), rounded_mask((tile, tile), 64))

    # text
    x = tx + tile + 64
    d.text((x, 118), "ScrollStop", font=font("segoeuib.ttf", 92), fill=WHITE)
    d.text((x, 238), "Block Shorts & Reels.", font=font("seguisb.ttf", 40), fill=CREAM)
    d.text((x, 290), "Keep the rest of your apps.", font=font("segoeui.ttf", 36), fill=(204, 251, 241))
    f = font("seguisb.ttf", 24)
    px = x
    for label in ("Free", "No ads", "Works offline"):
        px = pill(d, px, 368, label, f, TEAL_DEEP, MINT) + 14
    img.convert("RGB").save(os.path.join(OUT, "feature-graphic-1024x500.png"))


def hi_res_icon():
    draw_icon(512, zoom=1.3).convert("RGB").save(os.path.join(OUT, "icon-512.png"))


# Captions for framed screenshots: file name (without .png) -> (headline, sub line)
CAPTIONS = {
    "s_home": ("Block Shorts & Reels", "One switch for YouTube, Instagram, Facebook & TikTok"),
    "s_detail": ("Your rules, per app", "Always block, daily limit, or reduce slowly"),
    "s_settings": ("Made for parents", "Settings locked with a 6-digit PIN"),
    "s_stats": ("See your progress", "Shorts blocked and time saved every day"),
    "s_schedule": ("Night & study time", "Everything blocked when it matters"),
}


def frame_screenshot(src, headline, sub, dst):
    W, H = 1080, 1920
    img = vertical_gradient(W, H, TEAL, TEAL_DEEP).convert("RGBA")
    d = ImageDraw.Draw(img)
    fh, fs = font("segoeuib.ttf", 76), font("segoeui.ttf", 38)

    def centered(text, f, y, fill):
        l, t, r, b = d.textbbox((0, 0), text, font=f)
        d.text(((W - (r - l)) // 2 - l, y - t), text, font=f, fill=fill)

    centered(headline, fh, 110, WHITE)
    centered(sub, fs, 222, (204, 251, 241))

    shot = Image.open(src).convert("RGBA")
    # drop the status bar so no personal icons show
    sb = int(shot.height * 0.05)
    shot = shot.crop((0, sb, shot.width, shot.height))
    target_h = H - 330 - 40
    scale = target_h / shot.height
    sw, sh = int(shot.width * scale), target_h
    if sw > W - 140:
        sw = W - 140
        sh = int(shot.height * sw / shot.width)
    shot = shot.resize((sw, sh), Image.LANCZOS)
    x, y = (W - sw) // 2, 330
    shadow(img, (x, y, x + sw, y + sh), radius=44, blur=26, alpha=120)
    border = 10
    d.rounded_rectangle([x - border, y - border, x + sw + border, y + sh + border], radius=52, fill=(17, 24, 39))
    img.paste(shot, (x, y), rounded_mask((sw, sh), 40))
    img.convert("RGB").save(dst)


def main():
    os.makedirs(OUT, exist_ok=True)
    feature_graphic()
    hi_res_icon()
    if len(sys.argv) >= 3 and sys.argv[1] == "shots":
        src_dir = sys.argv[2]
        n = 0
        for key, (headline, sub) in CAPTIONS.items():
            p = os.path.join(src_dir, key + ".png")
            if os.path.exists(p):
                n += 1
                frame_screenshot(p, headline, sub, os.path.join(OUT, f"screenshot-{n}-{key[2:]}.png"))
    print("written to", OUT)


if __name__ == "__main__":
    main()
