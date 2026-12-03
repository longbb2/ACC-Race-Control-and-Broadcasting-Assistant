"""Generates the logo files of ACC Race Control and Broadcasting Assistant.
Same style as the original ACC Race Control logo: stopwatch, small line,
bold italic title. Anton (SIL OFL) is the title font."""
import math, sys
from PIL import Image, ImageDraw, ImageFont

ANTON = '/usr/share/fonts/truetype/google-fonts/ofl/anton/Anton-Regular.ttf'
YELLOW = (224, 227, 32, 255)
DARK = (26, 26, 26, 255)
WHITE = (255, 255, 255, 255)
W, H = 1600, 730            # design size, everything is drawn at this size
CX, CY, R, RW = 330, 360, 285, 44


def text_fit(draw_target, text, width, font_path=ANTON, spacing=0):
    """Largest font that makes the text exactly `width` px wide."""
    lo, hi = 10, 600
    while lo < hi:
        mid = (lo + hi + 1) // 2
        f = ImageFont.truetype(font_path, mid)
        w = draw_target.textlength(text, font=f) + spacing * (len(text) - 1)
        if w <= width:
            lo = mid
        else:
            hi = mid - 1
    return ImageFont.truetype(font_path, lo)


def spaced(d, xy, text, font, fill, spacing, anchor=None):
    x, y = xy
    for ch in text:
        d.text((x, y), ch, font=font, fill=fill, anchor=anchor)
        x += d.textlength(ch, font=font) + spacing


def stopwatch(d, ink, accent, cx=CX, cy=CY, r=R, rw=RW):
    # ring open at the lower right (where the title sits).
    d.arc([cx - r, cy - r, cx + r, cy + r], 120, 340, fill=ink, width=rw)
    # round the ends of the arc.
    for ang in (120, 340):
        a = math.radians(ang)
        px, py = cx + (r - rw / 2) * math.cos(a), cy + (r - rw / 2) * math.sin(a)
        d.ellipse([px - rw / 2, py - rw / 2, px + rw / 2, py + rw / 2], fill=ink)
    # crown on top.
    d.rounded_rectangle([cx - 38, cy - r - 62, cx + 38, cy - r + 8], 10, fill=ink)
    # side button, angled.
    a = math.radians(-52)
    bx, by = cx + (r + 8) * math.cos(a), cy + (r + 8) * math.sin(a)
    btn = Image.new('RGBA', (140, 140), (0, 0, 0, 0))
    ImageDraw.Draw(btn).rounded_rectangle([40, 10, 100, 70], 10, fill=ink)
    btn = btn.rotate(-38, resample=Image.BICUBIC)
    d._image.alpha_composite(btn, (int(bx - 70), int(by - 52)))
    # ticks at 9 o'clock and at the lower left.
    for ang in (180, 118):
        a = math.radians(ang)
        x1, y1 = cx + (r - rw) * math.cos(a), cy + (r - rw) * math.sin(a)
        x2, y2 = cx + (r - rw - 44) * math.cos(a), cy + (r - rw - 44) * math.sin(a)
        d.line([x1, y1, x2, y2], fill=ink, width=26)
    # needle: thin triangle from the pivot to the upper left, in the accent colour.
    a = math.radians(-132)
    tip = (cx + (r - 70) * math.cos(a), cy + (r - 70) * math.sin(a))
    px, py = cx, cy
    nx, ny = -math.sin(a), math.cos(a)
    d.polygon([tip, (px + nx * 17, py + ny * 17), (px - nx * 17, py - ny * 17)], fill=accent)
    d.ellipse([px - 26, py - 26, px + 26, py + 26], fill=accent)
    d.ellipse([px - 8, py - 8, px + 8, py + 8], fill=ink)


def italic_text(img, text, box_left, box_right, baseline_y, color, shear=0.22):
    """Bold italic title, fitted to the box width."""
    tmp = Image.new('RGBA', (W, 400), (0, 0, 0, 0))
    td = ImageDraw.Draw(tmp)
    width = box_right - box_left - 80  # leave room for the shear
    f = text_fit(td, text, width, spacing=6)
    spaced(td, (40, 40), text, f, color, 6)
    bbox = td.textbbox((40, 40), text, font=f)
    th = 400
    sheared = tmp.transform(tmp.size, Image.AFFINE, (1, shear, -shear * th * 0.6, 0, 1, 0),
                            resample=Image.BICUBIC)
    # place so the glyph bottom sits on baseline_y.
    glyph_bottom = bbox[3]
    img.alpha_composite(sheared, (int(box_left - 40), int(baseline_y - glyph_bottom)))
    return f.size


def render(ink, small_ink, accent, bar_text):
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    stopwatch(d, ink, accent)
    left, right = 350, 1570
    # title
    italic_text(img, 'RACE CONTROL', left, right, 575, ink)
    # small line: ASSETTO CORSA (ink) COMPETIZIONE (accent)
    small = ImageFont.truetype(ANTON, 64)
    t1, t2 = 'ASSETTO CORSA ', 'COMPETIZIONE'
    total = d.textlength(t1 + t2, font=small) + 4 * (len(t1 + t2) - 1)
    # fit to the space right of the needle pivot.
    fit_w = 1490 - 460
    small = text_fit(d, t1 + t2, fit_w, spacing=4)
    spaced(d, (460, 248), t1, small, small_ink, 4)
    x2 = 460 + d.textlength(t1, font=small) + 4 * len(t1)
    spaced(d, (x2, 248), t2, small, accent, 4)
    # third line: a bar in the accent colour with dark text.
    d.rectangle([left, 608, right - 20, 694], fill=YELLOW)
    bar = text_fit(d, 'AND BROADCASTING ASSISTANT', (right - 20 - left) - 70, spacing=7)
    spaced(d, (left + 35, 608 + 45), 'AND BROADCASTING ASSISTANT', bar, DARK, 7, anchor='lm')
    return img


def save(img, path, size):
    out = img.resize(size, Image.LANCZOS)
    out.save(path)


def icon(ink, accent):
    """Small window icon: stopwatch with RC."""
    S = 640
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, cy, r, rw = 300, 340, 250, 46
    d.arc([cx - r, cy - r, cx + r, cy + r], 60, 340, fill=ink, width=rw)
    d.rounded_rectangle([cx - 38, cy - r - 70, cx + 38, cy - r + 4], 10, fill=ink)
    f = ImageFont.truetype(ANTON, 300)
    d.text((214, 218), 'R', font=f, fill=WHITE)
    d.text((380, 218), 'C', font=f, fill=accent)
    a = math.radians(-135)
    tip = (cx + (r - 40) * math.cos(a), cy + (r - 40) * math.sin(a))
    nx, ny = -math.sin(a), math.cos(a)
    d.polygon([tip, (cx + nx * 14, cy + ny * 14), (cx - nx * 14, cy - ny * 14)], fill=accent)
    return img


if __name__ == '__main__':
    out = sys.argv[1]
    dark_bg_logo = render(WHITE, WHITE, YELLOW, DARK)          # for dark backgrounds
    light_bg_logo = render(DARK, DARK, (190, 193, 8, 255), DARK)  # for white backgrounds
    dark_bg_logo.save(out + '/logo-for-dark.png')
    light_bg_logo.save(out + '/logo-for-light.png')
    icon(WHITE, YELLOW).save(out + '/icon.png')
