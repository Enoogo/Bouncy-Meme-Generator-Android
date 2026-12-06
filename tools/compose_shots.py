"""Builds the single overview strip used at the top of the README."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "docs" / "screenshots"
OUT = SHOTS / "overview.png"
FONT = ROOT / "app" / "build" / "tmp" / "fonts" / "NotoSansSC-Regular.otf"

CAPTIONS = [
    ("empty.png", "① 空状态"),
    ("editor.png", "② 编辑与实时预览"),
    ("picker.png", "③ 选择图片来源"),
    ("compress.png", "④ 导出压缩"),
]

H = 900          # height of every phone in the strip
GAP = 34
PAD = 40
LABEL_H = 56


def main() -> None:
    shots = []
    for name, caption in CAPTIONS:
        img = Image.open(SHOTS / name).convert("RGBA")
        w = round(img.width * H / img.height)
        shots.append((img.resize((w, H), Image.LANCZOS), caption))

    width = PAD * 2 + sum(s.width for s, _ in shots) + GAP * (len(shots) - 1)
    canvas = Image.new("RGB", (width, H + PAD * 2 + LABEL_H), (247, 245, 251))
    d = ImageDraw.Draw(canvas)
    font = ImageFont.truetype(str(FONT), 30)

    x = PAD
    for img, caption in shots:
        shadow = Image.new("RGBA", (img.width + 40, img.height + 40), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle(
            [20, 24, img.width + 20, img.height + 26], 40, fill=(90, 60, 140, 40)
        )
        from PIL import ImageFilter

        canvas.paste(shadow.filter(ImageFilter.GaussianBlur(12)), (x - 20, PAD - 20), shadow.filter(ImageFilter.GaussianBlur(12)))
        canvas.paste(img, (x, PAD), img)
        tw = d.textlength(caption, font=font)
        d.text((x + (img.width - tw) / 2, PAD + H + 16), caption, font=font, fill=(74, 58, 102))
        x += img.width + GAP
    canvas.save(OUT)
    print("overview", canvas.size)


if __name__ == "__main__":
    main()
