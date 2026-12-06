"""Builds the README artwork: banner, output demo GIFs and the size chart."""
from __future__ import annotations

import shutil
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
DEMO_DIR = ROOT / "app" / "build" / "tmp" / "demo"
OUT = ROOT / "docs"
FONT_DIR = ROOT / "app" / "build" / "tmp" / "fonts"


def sc_faces() -> tuple[Path, Path]:
    """Extracts the Simplified Chinese faces from the Noto CJK collections.

    Both Pillow and matplotlib understand a plain .otf much better than a .ttc,
    and matplotlib would otherwise pick the Japanese face of the collection.
    """
    FONT_DIR.mkdir(parents=True, exist_ok=True)
    out = []
    for weight in ("Regular", "Bold"):
        source = Path(f"/usr/share/fonts/opentype/noto/NotoSansCJK-{weight}.ttc")
        target = FONT_DIR / f"NotoSansSC-{weight}.otf"
        if not target.exists():
            from fontTools.ttLib import TTCollection

            for face in TTCollection(source).fonts:
                if face["name"].getDebugName(1) == "Noto Sans CJK SC":
                    face.save(target)
                    break
        out.append(target)
    return out[0], out[1]


SANS_R, SANS = (str(p) for p in sc_faces())


def font(path: str, size: int, index: int = 0) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(path, size, index=index)


def gradient(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (1, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        d.point((0, y), tuple(round(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    return img.resize((w, h), Image.BILINEAR)


def rounded(img: Image.Image, radius: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, img.size[0] - 1, img.size[1] - 1], radius, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def banner() -> Image.Image:
    W, H = 1600, 470
    img = gradient((W, H), (40, 22, 74), (82, 44, 146)).convert("RGBA")

    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([W - 620, -300, W + 260, 560], fill=(124, 77, 255, 105))
    gd.ellipse([-300, H - 340, 460, H + 260], fill=(120, 200, 255, 42))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(90)))

    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    # soft bounce arcs on the right, echoing the launcher icon
    for i, (spread, alpha) in enumerate([(0, 210), (52, 150), (104, 100), (156, 60)]):
        box = [W - 250 - 300 - spread, H - 60 - 300 - spread, W - 250 + 300 + spread, H - 60 + 300 + spread]
        od.arc(box, 200, 340, fill=(255, 255, 255, alpha), width=6)
    img.alpha_composite(overlay)

    icon = Image.open(ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png").convert("RGBA")
    icon = rounded(icon.resize((176, 176), Image.LANCZOS), 44)
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([82, 164, 82 + 176, 164 + 176], 44, fill=(12, 4, 26, 170))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(24)))
    img.alpha_composite(icon, (82, 154))

    x = 306
    d = ImageDraw.Draw(img)
    d.text((x, 118), "Q弹表情包", font=font(SANS, 94), fill=(255, 255, 255))
    d.text(
        (x + 3, 238),
        "Bouncy Meme Generator  ·  Android 重写版",
        font=font(SANS_R, 34),
        fill=(208, 190, 255),
    )
    d.text(
        (x + 3, 292),
        "选图 → 调参 → 导出循环 GIF，全程离线，不上传任何图片",
        font=font(SANS_R, 25),
        fill=(168, 149, 208),
    )

    pills = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pd = ImageDraw.Draw(pills)
    px, py = x + 3, 350
    for label in ["Kotlin + Compose", "GIF89a 自研编码器", "可压缩导出"]:
        f = font(SANS_R, 23)
        tw = pd.textlength(label, font=f)
        pd.rounded_rectangle([px, py, px + tw + 42, py + 48], 24, fill=(255, 255, 255, 34))
        pd.text((px + 21, py + 11), label, font=f, fill=(232, 221, 255))
        px += tw + 58
    img.alpha_composite(pills)
    return img


def size_chart(rows: list[tuple[str, int, str]]) -> Image.Image:
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from matplotlib import font_manager
    from matplotlib.patches import Patch

    font_manager.fontManager.addfont(SANS_R)
    font_manager.fontManager.addfont(SANS)
    plt.rcParams["font.family"] = "Noto Sans CJK SC"
    plt.rcParams["axes.unicode_minus"] = False

    rows = sorted(rows, key=lambda r: r[1])
    labels = [r[0] for r in rows]
    values = [r[1] / 1024 for r in rows]
    kinds = [r[2] for r in rows]
    base = values[-1]
    palette = {"base": "#4A2493", "single": "#C6B2F2", "preset": "#8E67D9"}
    colors = [palette[k] for k in kinds]

    fig, ax = plt.subplots(figsize=(8.2, 4.4), dpi=150)
    fig.patch.set_facecolor("white")
    ax.set_facecolor("white")
    bars = ax.barh(labels, values, color=colors, height=0.62, zorder=3)
    for bar, value in zip(bars, values):
        ax.text(
            value + max(values) * 0.012,
            bar.get_y() + bar.get_height() / 2,
            f"{value:.1f} KB · {value / base * 100:.0f}%",
            va="center",
            fontsize=10.5,
            color="#3B2A56",
        )
    ax.set_xlim(0, max(values) * 1.3)
    ax.set_xlabel("文件大小（KB）", fontsize=10.5, color="#5B4A76")
    ax.tick_params(axis="y", labelsize=11.5, colors="#2E2140")
    ax.tick_params(axis="x", labelsize=10, colors="#7A6B92")
    for spine in ("top", "right", "left"):
        ax.spines[spine].set_visible(False)
    ax.spines["bottom"].set_color("#DDD4EC")
    ax.grid(axis="x", color="#EFE9F8", zorder=0)
    ax.set_title("同一张图、同一套动画参数，只改压缩选项", fontsize=13, color="#2E2140", pad=10, loc="left")
    ax.legend(
        handles=[
            Patch(facecolor=palette["base"], label="基准"),
            Patch(facecolor=palette["single"], label="单项手段"),
            Patch(facecolor=palette["preset"], label="组合预设"),
        ],
        loc="lower right",
        frameon=False,
        fontsize=10,
    )
    fig.tight_layout()
    out = ROOT / "docs/demo/sizes.png"
    fig.savefig(out, facecolor="white")
    plt.close(fig)
    return Image.open(out)


def main() -> None:
    (OUT / "demo").mkdir(parents=True, exist_ok=True)
    banner().save(OUT / "banner.png")
    shutil.copy(DEMO_DIR / "original.gif", OUT / "demo/loop.gif")
    shutil.copy(DEMO_DIR / "smaller.gif", OUT / "demo/smaller.gif")
    shutil.copy(DEMO_DIR / "tiny.gif", OUT / "demo/tiny.gif")

    names = {
        "original": ("原画质（默认）", "base"),
        "optimize": ("裁掉透明边距", "single"),
        "colors16": ("16 色", "single"),
        "step2": ("抽帧 1/2（4 帧）", "single"),
        "half": ("缩放 50%（512×256）", "single"),
        "balanced": ("预设「均衡」", "preset"),
        "smaller": ("预设「更小」", "preset"),
        "tiny": ("预设「最小」", "preset"),
    }
    rows = []
    for line in (DEMO_DIR / "sizes.tsv").read_text().splitlines():
        _, key, size, *_ = line.split("\t")
        label, kind = names[key]
        rows.append((label, int(size), kind))
    size_chart(rows)
    for name, size, _ in rows:
        print(f"{name}\t{size}\t{size / 1024:.1f} KB")


if __name__ == "__main__":
    main()
