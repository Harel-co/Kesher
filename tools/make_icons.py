#!/usr/bin/env python3
"""Build every launcher icon from one transparent PNG.

    python3 tools/make_icons.py path/to/icon.png [--res app/src/main/res]

Produces, from a single transparent source:
  * adaptive icon layers at every density - foreground (the artwork, centred in the
    safe zone) and monochrome (a single-colour silhouette Android 13+ recolours for
    themed icons)
  * legacy square and round launcher icons with a white background
  * the adaptive icon XML wiring them together

The artwork is scaled to 72/108 of the canvas, which is the adaptive icon safe zone,
and the same geometry is used for the monochrome layer so the silhouette lines up
exactly with the colour version.
"""
import argparse
import os
from PIL import Image, ImageDraw

# density -> scale factor relative to mdpi
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108      # adaptive icon canvas
SAFE_DP = 72           # artwork fits inside this, centred
LEGACY_DP = 48         # legacy launcher icon
LEGACY_CONTENT = 0.82  # artwork size inside the legacy icon

ADAPTIVE_XML = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
"""


def load_art(path):
    """The source with its transparent margin trimmed, so the artwork fills the canvas."""
    image = Image.open(path).convert("RGBA")
    bbox = image.getbbox()
    if bbox:
        image = image.crop(bbox)
    return image


def place(art, canvas_px, content_frac):
    """Centre the artwork on a transparent square canvas, its long side at content_frac."""
    side = int(round(canvas_px * content_frac))
    scale = side / max(art.width, art.height)
    size = (max(1, round(art.width * scale)), max(1, round(art.height * scale)))
    scaled = art.resize(size, Image.LANCZOS)
    canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    canvas.paste(scaled, ((canvas_px - size[0]) // 2, (canvas_px - size[1]) // 2), scaled)
    return canvas


def silhouette(layer):
    """One flat colour keeping the artwork's alpha - what themed icons recolour."""
    alpha = layer.split()[3]
    out = Image.new("RGBA", layer.size, (0, 0, 0, 255))
    out.putalpha(alpha)
    return out


def on_white(layer, round_mask=False):
    background = Image.new("RGBA", layer.size, (255, 255, 255, 255))
    background.alpha_composite(layer)
    if round_mask:
        mask = Image.new("L", layer.size, 0)
        ImageDraw.Draw(mask).ellipse((0, 0, layer.size[0] - 1, layer.size[1] - 1), fill=255)
        background.putalpha(mask)
    return background


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source")
    parser.add_argument("--res", default="app/src/main/res")
    args = parser.parse_args()

    art = load_art(args.source)
    for density, factor in DENSITIES.items():
        folder = os.path.join(args.res, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)

        adaptive_px = round(ADAPTIVE_DP * factor)
        foreground = place(art, adaptive_px, SAFE_DP / ADAPTIVE_DP)
        foreground.save(os.path.join(folder, "ic_launcher_foreground.png"))
        silhouette(foreground).save(os.path.join(folder, "ic_launcher_monochrome.png"))

        legacy_px = round(LEGACY_DP * factor)
        legacy = place(art, legacy_px, LEGACY_CONTENT)
        on_white(legacy).save(os.path.join(folder, "ic_launcher.png"))
        on_white(legacy, round_mask=True).save(os.path.join(folder, "ic_launcher_round.png"))

    anydpi = os.path.join(args.res, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    open(os.path.join(anydpi, "ic_launcher.xml"), "w").write(ADAPTIVE_XML)
    open(os.path.join(anydpi, "ic_launcher_round.xml"), "w").write(ADAPTIVE_XML)

    # The vector foreground the app shipped with is replaced by the generated mipmaps.
    stale = os.path.join(args.res, "drawable", "ic_launcher_foreground.xml")
    if os.path.exists(stale):
        os.remove(stale)

    colors = os.path.join(args.res, "values", "colors.xml")
    if os.path.exists(colors):
        import re
        text = open(colors).read()
        text = re.sub(
            r'<color name="ic_launcher_background">[^<]*</color>',
            '<color name="ic_launcher_background">#FFFFFF</color>',
            text,
        )
        open(colors, "w").write(text)
    print("icons written from", args.source)


if __name__ == "__main__":
    main()
