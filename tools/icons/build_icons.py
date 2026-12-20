#!/usr/bin/env python3
"""Builds the alternative launcher icons from the bundled character pictures.

For each option it writes an adaptive-icon foreground and monochrome layer per density
(mipmap-*/ic_launcher_fg_<key>.webp, ic_launcher_mono_<key>.webp) and two adaptive icons in
mipmap-anydpi: ic_launcher_<key>.xml (cream background) and ic_launcher_<key>_clear.xml (no background).
The original Plate Buddy icon (ic_launcher.xml and its *_img layers) is kept as is.
Run from the repository root: python3 tools/icons/build_icons.py
"""
from pathlib import Path
from PIL import Image, ImageChops

RES = Path("app/src/main/res")
MASCOTS = Path("app/src/main/assets/mascots")
# key: (picture, share of its height kept from the top; Coach is cropped to head and chest so he reads at icon size)
OPTIONS = {"flex": ("buddy_flexing_strong", 1.0), "coach": ("coach_waving_hello", 0.58), "thumbs": ("coach_ready_thumbs_up", 0.58)}
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
BOX = (62, 66)  # character fits in 62 x 66 dp, inside the 66 dp safe zone of the 108 dp canvas


def layers(src: Image.Image, scale: float):
    side = round(108 * scale)
    w, h = src.size
    k = min(BOX[0] * scale / w, BOX[1] * scale / h)
    char = src.resize((max(1, round(w * k)), max(1, round(h * k))), Image.LANCZOS)
    fg = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    fg.paste(char, ((side - char.width) // 2, (side - char.height) // 2), char)
    # Monochrome: only alpha counts (the system tints it). Dark outlines are made see-through so details show.
    r, g, b, a = fg.split()
    lum = Image.merge("RGB", (r, g, b)).convert("L")
    alpha = ImageChops.darker(Image.eval(lum, lambda v: min(255, 64 + v)), a)
    mono = Image.new("RGBA", fg.size, (255, 255, 255, 0))
    mono.putalpha(alpha)
    return fg, mono


def xml(fg: str, mono: str, bg: str) -> str:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="{bg}" />\n'
        f'    <foreground android:drawable="@mipmap/{fg}" />\n'
        f'    <monochrome android:drawable="@mipmap/{mono}" />\n'
        "</adaptive-icon>\n"
    )


def main():
    anydpi = RES / "mipmap-anydpi"
    for key, (mascot, keep) in OPTIONS.items():
        src = Image.open(MASCOTS / f"{mascot}.webp").convert("RGBA")
        src = src.crop(src.getbbox())
        src = src.crop((0, 0, src.width, round(src.height * keep)))
        src = src.crop(src.getbbox())
        for d, scale in DENSITIES.items():
            fg, mono = layers(src, scale)
            out = RES / f"mipmap-{d}"
            fg.save(out / f"ic_launcher_fg_{key}.webp", "WEBP", quality=90, method=6)
            mono.save(out / f"ic_launcher_mono_{key}.webp", "WEBP", quality=90, method=6)
        (anydpi / f"ic_launcher_{key}.xml").write_text(xml(f"ic_launcher_fg_{key}", f"ic_launcher_mono_{key}", "@color/icon_bg"))
        (anydpi / f"ic_launcher_{key}_clear.xml").write_text(xml(f"ic_launcher_fg_{key}", f"ic_launcher_mono_{key}", "@android:color/transparent"))
    (anydpi / "ic_launcher_buddy_clear.xml").write_text(xml("ic_launcher_foreground_img", "ic_launcher_monochrome_img", "@android:color/transparent"))
    print("icons written")


if __name__ == "__main__":
    main()
