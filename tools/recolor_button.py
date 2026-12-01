#!/usr/bin/env python3
"""Перекраска кнопки книги рецептов Minecraft в заданный цвет (для PageIcon страниц).

Зависимости: Python 3 + Pillow. Результат детерминирован.

Метод (HSV-сдвиг с сохранением светлоты), только для пикселей "зелёного семейства":
  1. Зелёное семейство: оттенок в пределах --hue-range градусов от --green-center и насыщенность >= --min-saturation.
     Нейтральные пиксели (серые/чёрные/белые: рамка, обводка, блики) и прочие цвета остаются НЕТРОНУТЫМИ.
  2. Опорный оттенок/насыщенность источника: усреднение (оттенок - по кругу) по ВСЕМ входным файлам сразу,
     с весом s*v, чтобы обычная и подсвеченная версии получили согласованный результат.
  3. Оттенок: new_h = target_h + (h - ref_h): опорный оттенок становится целевым, относительные отклонения
     пикселей (зелёно-бирюзовые/жёлтые нюансы) сохраняются, а не схлопываются в один цвет.
  4. Насыщенность: new_s = s * target_s / ref_s (масштаб относительно целевого цвета, с обрезкой до 1).
  5. Светлота: яркость HSV (V) подбирается бисекцией так, чтобы относительная яркость (luminance по линейному sRGB,
     Rec.709) пикселя совпала с исходной. Если при V=1 цвет всё ещё темнее нужного (синий вместо светло-зелёного),
     насыщенность уменьшается (смешивание с белым), пока светлота не совпадёт.
Почему не "просто colorize" (один оттенок + исходная яркость): тот метод теряет различия в оттенках и насыщенности;
почему не RGB-множители: они ломают светлоту и "грязнят" цвет.
Альфа-канал сохраняется без изменений.
"""
import argparse
import colorsys
import math
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw
except ImportError:  # pragma: no cover
    sys.exit("error: Pillow is required (pip install pillow)")


def pixels(img):
    """Список RGBA-кортежей (getdata устарел в новых Pillow, get_flattened_data есть не везде)."""
    return list(img.get_flattened_data() if hasattr(img, "get_flattened_data") else img.getdata())


class Fail(Exception):
    """Понятная пользователю ошибка (печатается без traceback)."""


# ---------------------------------------------------------------- цвет

def parse_color(text):
    t = text.strip()
    if t.startswith("#"):
        t = t[1:]
    if len(t) != 6 or any(c not in "0123456789abcdefABCDEF" for c in t):
        raise Fail(f"invalid color '{text}': expected #RRGGBB")
    return tuple(int(t[i:i + 2], 16) for i in (0, 2, 4))


def _lin(c):  # c: 0..1 (sRGB) -> линейный
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def luminance(r, g, b):
    """Относительная яркость (Rec.709, линейный sRGB), вход 0..1."""
    return 0.2126 * _lin(r) + 0.7152 * _lin(g) + 0.0722 * _lin(b)


def hue_diff(a, b):
    """Знаковая разность углов a-b в градусах, в [-180, 180)."""
    return (a - b + 180.0) % 360.0 - 180.0


def fit_luminance(h, s, target_l):
    """Подбирает (s', v') так, чтобы luminance(hsv(h, s', v')) == target_l (насколько возможно)."""
    def lum(sat, val):
        return luminance(*colorsys.hsv_to_rgb(h, sat, val))

    if lum(s, 1.0) >= target_l:
        lo, hi = 0.0, 1.0
        for _ in range(30):
            mid = (lo + hi) / 2
            if lum(s, mid) < target_l:
                lo = mid
            else:
                hi = mid
        return s, (lo + hi) / 2
    lo, hi = 0.0, s  # светлее при V=1 можно стать только разбавив белым
    for _ in range(30):
        mid = (lo + hi) / 2
        if lum(mid, 1.0) < target_l:
            hi = mid
        else:
            lo = mid
    return (lo + hi) / 2, 1.0


# ---------------------------------------------------------------- ядро

def classify(img, green_center, hue_range, min_sat):
    """Список (индекс, h(0..360), s, v) пикселей зелёного семейства."""
    out = []
    for i, (r, g, b, a) in enumerate(pixels(img)):
        if a == 0:
            continue
        h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
        if s >= min_sat and abs(hue_diff(h * 360, green_center)) <= hue_range:
            out.append((i, h * 360, s, v))
    return out


def reference(families):
    """Опорные оттенок и насыщенность по всем файлам (взвешенно s*v; оттенок - круговое среднее)."""
    sx = sy = sw = ss = 0.0
    for fam in families:
        for _, h, s, v in fam:
            w = s * v
            sx += math.cos(math.radians(h)) * w
            sy += math.sin(math.radians(h)) * w
            ss += s * w
            sw += w
    if sw <= 0:
        return None
    return math.degrees(math.atan2(sy, sx)) % 360.0, ss / sw


def recolor(img, family, ref_h, ref_s, target):
    th, ts, _ = colorsys.rgb_to_hsv(*(c / 255 for c in target))
    th *= 360
    px = pixels(img)
    for i, h, s, v in family:
        r, g, b, a = px[i]
        orig_l = luminance(r / 255, g / 255, b / 255)
        new_h = ((th + hue_diff(h, ref_h)) % 360.0) / 360.0
        new_s = min(1.0, max(0.0, s * ts / ref_s))
        sat, val = fit_luminance(new_h, new_s, orig_l)
        nr, ng, nb = colorsys.hsv_to_rgb(new_h, sat, val)
        px[i] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    out = Image.new("RGBA", img.size)
    out.putdata(px)
    return out


def lighten(img, amount):
    """Подсвеченная версия из обычной: смешивание непрозрачных пикселей с белым."""
    px = [(round(r + (255 - r) * amount), round(g + (255 - g) * amount), round(b + (255 - b) * amount), a) if a else (r, g, b, a)
          for r, g, b, a in pixels(img)]
    out = Image.new("RGBA", img.size)
    out.putdata(px)
    return out


def contact_sheet(pairs, scale=8):
    """Лист 'до/после' в увеличенном виде (nearest) на шахматном фоне, чтобы видеть прозрачность."""
    label_h, pad = 12, 6
    cell_w = max(a.width for _, a, _ in pairs) * scale
    cell_h = max(a.height for _, a, _ in pairs) * scale
    width = pad + 2 * (cell_w + pad)
    height = pad + len(pairs) * (cell_h + label_h + pad)
    sheet = Image.new("RGBA", (width, height), (60, 60, 60, 255))
    d = ImageDraw.Draw(sheet)
    y = pad
    for name, before, after in pairs:
        d.text((pad, y), f"{name}: before | after", fill=(255, 255, 255, 255))
        y += label_h
        for k, im in enumerate((before, after)):
            big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            x = pad + k * (cell_w + pad)
            for cy in range(0, big.height, 8):
                for cx in range(0, big.width, 8):
                    shade = 90 if (cx // 8 + cy // 8) % 2 == 0 else 120
                    d.rectangle([x + cx, y + cy, x + cx + 7, y + cy + 7], fill=(shade, shade, shade, 255))
            sheet.alpha_composite(big, (x, y))
        y += cell_h + pad
    return sheet


# ---------------------------------------------------------------- CLI

def load(path):
    p = Path(path)
    if not p.is_file():
        raise Fail(f"file not found: {path}")
    try:
        img = Image.open(p)
        img.load()
    except Exception as e:
        raise Fail(f"cannot read '{path}' as an image: {e}")
    return img.convert("RGBA")


def is_highlighted(name):
    n = name.lower()
    return "highlighted" in n or "hovered" in n


def build_parser():
    ap = argparse.ArgumentParser(description="Recolor the Minecraft recipe book button to a single target color.")
    ap.add_argument("files", nargs="+", help="PNG(s): normal and/or highlighted (processed together for consistent colors)")
    ap.add_argument("-c", "--color", required=True, help="target color #RRGGBB")
    ap.add_argument("-o", "--output", help="output directory (default: ./recolored); for one input may be a .png path")
    ap.add_argument("--hue-range", type=float, default=45.0, help="half-width (degrees) of the green hue window (default 45)")
    ap.add_argument("--green-center", type=float, default=120.0, help="center hue of the green window in degrees (default 120)")
    ap.add_argument("--min-saturation", type=float, default=0.25, help="pixels below this saturation are neutral and untouched (default 0.25)")
    ap.add_argument("--preview", nargs="?", const="", metavar="PNG", help="write a before/after contact sheet (default: <output dir>/preview.png)")
    ap.add_argument("--hovered-from-normal", action="store_true",
                    help="if no highlighted input is given, derive <stem>_highlighted.png by lightening the recolored normal one")
    ap.add_argument("--hover-lighten", type=float, default=0.18, help="lightening amount for --hovered-from-normal (default 0.18)")
    return ap


def run(args):
    target = parse_color(args.color)
    if not 0 < args.hue_range <= 180:
        raise Fail("--hue-range must be in (0, 180]")
    if not 0 <= args.min_saturation <= 1:
        raise Fail("--min-saturation must be in [0, 1]")
    if not 0 <= args.hover_lighten <= 1:
        raise Fail("--hover-lighten must be in [0, 1]")

    images = [(Path(f).name, load(f)) for f in args.files]
    families = [classify(im, args.green_center, args.hue_range, args.min_saturation) for _, im in images]
    ref = reference(families)
    if ref is None:
        raise Fail("no green-family pixels found; try a larger --hue-range, a lower --min-saturation, or another --green-center")
    ref_h, ref_s = ref

    results = [(name, im, recolor(im, fam, ref_h, ref_s, target)) for (name, im), fam in zip(images, families)]

    if args.hovered_from_normal and not any(is_highlighted(n) for n, _, _ in results):
        extra = []
        for name, before, after in results:
            stem = Path(name).stem
            extra.append((f"{stem}_highlighted.png", before, lighten(after, args.hover_lighten)))
        results += extra

    single_file = args.output and args.output.lower().endswith(".png") and len(results) == 1
    outdir = Path(".") if single_file else Path(args.output or "recolored")
    if not single_file:
        outdir.mkdir(parents=True, exist_ok=True)
    written = []
    for name, _, after in results:
        dest = Path(args.output) if single_file else outdir / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        after.save(dest, "PNG")
        written.append(dest)

    if args.preview is not None:
        prev = Path(args.preview) if args.preview else (dest.parent / "preview.png")
        contact_sheet([(n, b, a) for n, b, a in results]).save(prev, "PNG")
        written.append(prev)

    print(f"reference hue {ref_h:.1f} deg, saturation {ref_s:.2f}; target #{target[0]:02X}{target[1]:02X}{target[2]:02X}")
    for w in written:
        print(f"wrote {w}")


def main(argv=None):
    try:
        run(build_parser().parse_args(argv))
    except Fail as e:
        print(f"error: {e}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
