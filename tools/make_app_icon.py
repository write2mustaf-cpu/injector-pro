#!/usr/bin/env python3
"""Draws the 512x512 store icon in docs/appteka-icon.png.

The stores want a raster PNG, the app ships vector drawables, so the icon is generated from the
design tokens instead of being hand-drawn: warm cream background, terracotta dialog card, olive
floating button. Run `python3 tools/make_app_icon.py` after changing the palette.
"""

from pathlib import Path

from PIL import Image, ImageDraw

CREAM = (251, 246, 236)
TERRACOTTA = (217, 115, 59)
TERRACOTTA_LIGHT = (233, 149, 92)
OLIVE = (110, 139, 74)
INK = (43, 33, 24)
WHITE = (255, 255, 255)

SIZE = 512
SCALE = 4


def rounded(draw, box, radius, fill):
    draw.rounded_rectangle(box, radius=radius, fill=fill)


def main():
    canvas = Image.new("RGB", (SIZE * SCALE, SIZE * SCALE), CREAM)
    draw = ImageDraw.Draw(canvas)
    s = SCALE

    # Soft diagonal wash so the icon does not read as a flat square in a list.
    for i in range(SIZE):
        blend = i / SIZE
        colour = tuple(
            int(CREAM[c] + (TERRACOTTA_LIGHT[c] - CREAM[c]) * blend * 0.35) for c in range(3)
        )
        draw.line([(0, i * s), (SIZE * s, i * s)], fill=colour)

    # The dialog card.
    card = (96 * s, 128 * s, 416 * s, 344 * s)
    rounded(draw, (card[0] + 6 * s, card[1] + 14 * s, card[2] + 6 * s, card[3] + 14 * s), 44 * s, (232, 219, 200))
    rounded(draw, card, 44 * s, WHITE)

    # Header band of the dialog.
    rounded(draw, (card[0], card[1], card[2], card[1] + 84 * s), 44 * s, TERRACOTTA)
    draw.rectangle([card[0], card[1] + 44 * s, card[2], card[1] + 84 * s], fill=TERRACOTTA)

    # Title and body lines.
    draw.rounded_rectangle((132 * s, 152 * s, 300 * s, 176 * s), radius=12 * s, fill=CREAM)
    for index, width in enumerate((232, 208, 150)):
        top = (236 + index * 34) * s
        draw.rounded_rectangle((132 * s, top, (132 + width) * s, top + 20 * s), radius=10 * s, fill=INK)

    # The injected floating button.
    centre = (392 * s, 392 * s)
    radius = 84 * s
    draw.ellipse(
        [centre[0] - radius, centre[1] - radius, centre[0] + radius, centre[1] + radius],
        fill=OLIVE,
    )
    arm = 40 * s
    thickness = 16 * s
    draw.rounded_rectangle(
        (centre[0] - arm, centre[1] - thickness // 2, centre[0] + arm, centre[1] + thickness // 2),
        radius=thickness // 2,
        fill=WHITE,
    )
    draw.rounded_rectangle(
        (centre[0] - thickness // 2, centre[1] - arm, centre[0] + thickness // 2, centre[1] + arm),
        radius=thickness // 2,
        fill=WHITE,
    )

    icon = canvas.resize((SIZE, SIZE), Image.LANCZOS)
    target = Path(__file__).resolve().parent.parent / "docs" / "appteka-icon.png"
    icon.save(target, "PNG", optimize=True)
    print(f"wrote {target} ({target.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
