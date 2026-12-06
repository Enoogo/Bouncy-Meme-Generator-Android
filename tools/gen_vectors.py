"""Generate reference vectors from the original Python implementation."""
import importlib.util
import os
import json
import random
import sys
from pathlib import Path

# 1. 克隆原版仓库：git clone https://github.com/Enoogo/Bouncy-Meme-Generator
# 2. 把下面的路径改成 q_bounce_gui.py 的实际位置（需要 Pillow 与 Tkinter）
SRC = Path(os.environ.get("QB_SRC", "../Bouncy-Meme-Generator/q_bounce_gui.py"))
spec = importlib.util.spec_from_file_location("qb", SRC)
qb = importlib.util.module_from_spec(spec)
spec.loader.exec_module(qb)

OUT = Path(__file__).resolve().parent.parent / "app/src/test/resources"
OUT.mkdir(parents=True, exist_ok=True)

random.seed(20260305)

def rand_settings():
    pick = random.random()
    unit = lambda: random.choice(["%", "px"])
    base = dict(
        base_height=random.choice([100, 100, 240, 50, 125.5]),
        base_height_unit="%",
        base_width=random.choice([100, 100, 60, 150, 300]),
        base_width_unit="%",
        pressed_height=random.choice([49, 49, 30, 75.5, 100]),
        pressed_height_unit="%",
        pressed_width=random.choice([200, 200, 150, 300, 500]),
        pressed_width_unit="%",
        press_ms=random.choice([60, 60, 20, 120, 300]),
        release_ms=random.choice([90, 90, 20, 140, 500]),
        top_hold_ms=random.choice([160, 0, 20, 300, 50]),
        bottom_hold_ms=random.choice([170, 0, 20, 400, 10]),
        ease_start_percent=random.choice([10, 0, 25, 50, 100]),
        ease_end_percent=random.choice([14, 0, 25, 50, 100]),
        transition_frames=random.choice([3, 1, 5, 8, 12]),
    )
    # Occasionally switch a shape field to px
    for key in ("base_width", "base_height", "pressed_height", "pressed_width"):
        if random.random() < 0.3:
            base[key + "_unit"] = "px"
            if key == "base_width":
                base[key] = random.choice([100, 300, 640, 1080])
            elif key == "base_height":
                base[key] = random.choice([100, 210, 400])
            elif key == "pressed_height":
                base[key] = random.choice([40, 90, 200])
            else:
                base[key] = random.choice([400, 600, 900])
    if base["ease_start_percent"] + base["ease_end_percent"] > 100:
        base["ease_end_percent"] = 100 - base["ease_start_percent"]
    if base["top_hold_ms"] == 10:
        base["top_hold_ms"] = 20
    if base["bottom_hold_ms"] == 10:
        base["bottom_hold_ms"] = 20
    return base, qb.parse_settings(base)


def settings_line(s):
    keys = ["base_width", "base_width_unit", "base_height", "base_height_unit",
            "pressed_height", "pressed_height_unit", "pressed_width", "pressed_width_unit",
            "press_ms", "release_ms", "top_hold_ms", "bottom_hold_ms",
            "ease_start_percent", "ease_end_percent", "transition_frames"]
    values = qb.settings_text(s)
    return ",".join(str(values[k]) for k in keys)


lines = ["# reference vectors generated from q_bounce_gui.py"]
seen = set()
cases = []
for _ in range(160):
    raw, s = rand_settings()
    code = qb.encode_settings(s)
    line = f"P,{settings_line(s)},{code}"
    if line in seen:
        continue
    seen.add(line)
    cases.append((s, code))
    lines.append(line)
    # decode must round trip
    back = qb.decode_settings(code)
    lines.append(f"D,{code},{settings_line(back)}")

# Plan vectors
for s, code in cases[:60]:
    for sw, sh in ((300, 210), (1080, 1920), (64, 64), (512, 300)):
        canvas, plan = qb.animation_plan((sw, sh), s)
        frames = ";".join(f"{f.width}x{f.height}@{f.duration_ms}" for f in plan)
        lines.append(f"A,{settings_line(s)},{sw},{sh},{canvas[0]},{canvas[1]},{frames}")

# Defaults and a couple of well known codes from the README example
default = qb.load_settings()
lines.append(f"P,{settings_line(default)},{qb.encode_settings(default)}")

(OUT / "vectors.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
print("lines:", len(lines))
print("sample codes:", [c for _, c in cases[:8]])
print("default code:", qb.encode_settings(default))
