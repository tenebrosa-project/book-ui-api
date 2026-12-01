"""Тесты на синтетической 20x18 "книге" (настоящей ванильной текстуры в репозитории нет).
Запуск: python3 -m unittest tools/test_recolor_button.py  (из корня проекта) или python3 test_recolor_button.py
"""
import colorsys
import tempfile
import unittest
from pathlib import Path

from PIL import Image

import recolor_button as rb

GREENS = [(30, 90, 30), (60, 150, 60), (120, 210, 110), (40, 140, 90), (90, 150, 40), (20, 60, 25)]
NEUTRAL = [(26, 26, 26), (255, 255, 255), (128, 128, 128), (200, 170, 110)]  # последний - тёплый "страницы", вне зелёного окна


def synthetic(highlight=False):
    img = Image.new("RGBA", (20, 18), (0, 0, 0, 0))
    px = img.load()
    for y in range(1, 17):
        for x in range(1, 19):
            px[x, y] = NEUTRAL[0] + (255,)
    for i, c in enumerate(GREENS):
        for y in range(2 + i * 2, 4 + i * 2):
            for x in range(2, 14):
                px[x, y] = tuple(min(255, v + 25) for v in c) + (255,) if highlight else c + (255,)
    for i, c in enumerate(NEUTRAL[1:]):
        px[15, 3 + i * 3] = c + (255,)
    px[0, 0] = (10, 200, 10, 0)           # полностью прозрачный: не трогать
    px[19, 17] = (40, 160, 40, 128)       # полупрозрачный зелёный: альфа сохраняется
    return img


class RecolorTests(unittest.TestCase):
    def run_cli(self, tmp, *extra, imgs=None):
        imgs = imgs or {"button.png": synthetic()}
        paths = []
        for name, im in imgs.items():
            p = Path(tmp) / name
            im.save(p)
            paths.append(str(p))
        out = Path(tmp) / "out"
        code = rb.main(paths + ["-c", "#C03030", "-o", str(out), *extra])
        self.assertEqual(code, 0)
        return out

    def test_properties(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = self.run_cli(tmp)
            src, res = synthetic(), Image.open(out / "button.png")
            self.assertEqual(res.size, src.size)
            hues = set()
            for a, b in zip(rb.pixels(src), rb.pixels(res)):
                self.assertEqual(a[3], b[3], "alpha must be preserved")
                if a[3] == 0:
                    self.assertEqual(a, b)
                if a[:3] in NEUTRAL:
                    self.assertEqual(a, b, "neutral pixels must be untouched")
                if a[:3] in GREENS and a[3] == 255:
                    la = rb.luminance(*(c / 255 for c in a[:3]))
                    lb = rb.luminance(*(c / 255 for c in b[:3]))
                    self.assertAlmostEqual(la, lb, delta=0.01)
                    h = colorsys.rgb_to_hsv(*(c / 255 for c in b[:3]))[0] * 360
                    self.assertTrue(h < 45 or h > 315, f"hue {h} should be around red (+-relative deviation)")
                    hues.add(round(h))
            self.assertGreater(len(hues), 2, "hue variety must be preserved")

    def test_deterministic(self):
        with tempfile.TemporaryDirectory() as t1, tempfile.TemporaryDirectory() as t2:
            a = Image.open(self.run_cli(t1) / "button.png").tobytes()
            b = Image.open(self.run_cli(t2) / "button.png").tobytes()
            self.assertEqual(a, b)

    def test_multiple_files_and_extras(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = self.run_cli(tmp, "--preview", imgs={"button.png": synthetic(), "button_highlighted.png": synthetic(True)})
            self.assertTrue((out / "button.png").exists() and (out / "button_highlighted.png").exists())
            self.assertTrue((out / "preview.png").exists())

    def test_hovered_from_normal(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = self.run_cli(tmp, "--hovered-from-normal")
            n, h = Image.open(out / "button.png"), Image.open(out / "button_highlighted.png")
            self.assertGreater(sum(map(sum, (p[:3] for p in rb.pixels(h)))), sum(map(sum, (p[:3] for p in rb.pixels(n)))))

    def test_errors(self):
        self.assertEqual(rb.main(["nope.png", "-c", "#FF0000"]), 2)
        self.assertEqual(rb.main(["nope.png", "-c", "red"]), 2)
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / "gray.png"
            Image.new("RGBA", (4, 4), (128, 128, 128, 255)).save(p)
            self.assertEqual(rb.main([str(p), "-c", "#FF0000", "-o", tmp]), 2)  # нет зелёных пикселей


if __name__ == "__main__":
    unittest.main()
