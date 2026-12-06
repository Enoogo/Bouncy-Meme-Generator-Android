"""Draws the sample picture used in the README demo (no third-party assets)."""
from PIL import Image, ImageDraw, ImageFilter
import math

S = 1024
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

cx, cy, r = S / 2, S / 2 + 20, S * 0.38

# soft shadow under the ball
shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ImageDraw.Draw(shadow).ellipse(
    [cx - r * 0.8, cy + r * 0.95, cx + r * 0.8, cy + r * 1.12], fill=(0, 0, 0, 55)
)
img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(14)))

# body
d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 201, 60, 255), outline=(226, 158, 20, 255), width=8)
# top highlight
d.ellipse([cx - r * 0.55, cy - r * 0.78, cx + r * 0.1, cy - r * 0.4], fill=(255, 232, 150, 150))

# eyes
for side in (-1, 1):
    ex = cx + side * r * 0.34
    ey = cy - r * 0.16
    d.ellipse([ex - 46, ey - 58, ex + 46, ey + 58], fill=(38, 32, 26, 255))
    d.ellipse([ex - 18, ey - 32, ex + 6, ey - 8], fill=(255, 255, 255, 235))

# smile
d.arc([cx - r * 0.42, cy + r * 0.06, cx + r * 0.42, cy + r * 0.6], 20, 160, fill=(38, 32, 26, 255), width=14)
# blush
for side in (-1, 1):
    bx = cx + side * r * 0.58
    d.ellipse([bx - 52, cy + r * 0.18, bx + 52, cy + r * 0.36], fill=(255, 138, 128, 90))

# little bounce marks
for side in (-1, 1):
    for i, (dy, w) in enumerate([(0, 10), (46, 8), (86, 6)]):
        x0 = cx + side * (r + 60)
        d.line(
            [x0, cy - r * 0.55 + dy, x0 + side * 46, cy - r * 0.62 + dy],
            fill=(120, 144, 200, 150),
            width=w,
        )

img = img.resize((512, 512), Image.LANCZOS)
img.save("app/src/test/resources/demo-face.png")
print("wrote", img.size)
