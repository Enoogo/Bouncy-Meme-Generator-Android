"""Rounds the toolbar-less screenshots so they read as phone screens in the README."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app" / "build" / "tmp" / "screenshots"
OUT = ROOT / "docs" / "screenshots"

SHOTS = {
    "01-empty": ("empty", 900),
    "02-loaded": ("editor", 900),
    "05-picker-apps": ("picker", 900),
    "06-compress": ("compress", 900),
    "07-params": ("params", 620),
}


def trim_bottom(img: Image.Image) -> Image.Image:
    """Drops the empty tail a fixed-height capture leaves behind."""
    px = img.load()
    bg = px[2, img.height - 2]
    last = img.height - 1
    while last > 0:
        row = [px[x, last] for x in range(0, img.width, 17)]
        if any(max(abs(c - b) for c, b in zip(p, bg)) > 3 for p in row):
            break
        last -= 1
    return img.crop((0, 0, img.width, min(img.height, last + 34)))


def frame(path: Path, target: Path, width: int = 900) -> None:
    img = Image.open(path).convert("RGB")
    if "params" in path.name:
        img = trim_bottom(img)
    scale = width / img.width
    img = img.resize((width, round(img.height * scale)), Image.LANCZOS)

    radius = round(44 * scale)
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, img.size[0] - 1, img.size[1] - 1], radius, fill=255)

    canvas = Image.new("RGBA", img.size, (0, 0, 0, 0))
    canvas.paste(img, (0, 0), mask)
    border = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(border).rounded_rectangle(
        [0, 0, img.size[0] - 1, img.size[1] - 1], radius, outline=(206, 198, 220, 255), width=2
    )
    canvas.alpha_composite(border)
    canvas.save(target)


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for src, (name, width) in SHOTS.items():
        frame(SRC / f"{src}.png", OUT / f"{name}.png", width)
        print("framed", name)


if __name__ == "__main__":
    main()
