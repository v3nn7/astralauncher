"""Builds the title-screen cube map (panorama_0..5.png) from one wide panorama.

The source (src/assets/title-panorama.png, 4096x1024) is treated as a 360°
cylindrical view with the horizon at HORIZON_ROW. Every cube-face pixel is
turned into a view direction and sampled from the source:

* azimuth maps linearly onto the source width (face 0 centred on SOURCE_FRONT_X),
* above the horizon one source row = 360/width degrees (same as horizontally),
* below the horizon rows are compressed exponentially so the foreground reaches
  BOTTOM_ELEVATION; this stretches near ground like real perspective instead of
  leaving an empty void under the camera (the title camera looks 10° down),
* anything above the top row fades into the sky colour.

Usage: python tools/gen_panorama.py [--preview out.png]  (run from src-tauri/builtin-mod)
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

FACE = 1024
HORIZON_ROW = 676
SOURCE_FRONT_X = 512
BOTTOM_ELEVATION = 72.0

root = Path(__file__).resolve().parent.parent
source_path = root.parent.parent / "src" / "assets" / "title-panorama.png"
out_dir = root / "assets" / "minecraft" / "textures" / "gui" / "title" / "background"


def load_source() -> np.ndarray:
    return np.asarray(Image.open(source_path).convert("RGB"), dtype=np.float32)


def sample(src: np.ndarray, azimuth: np.ndarray, elevation: np.ndarray) -> np.ndarray:
    height, width, _ = src.shape
    deg_per_px = 360.0 / width
    x = (SOURCE_FRONT_X + azimuth / deg_per_px) % width

    below = HORIZON_ROW and (height - 1 - HORIZON_ROW)
    scale = BOTTOM_ELEVATION / 2.2  # exp falloff; derivative at horizon ≈ uniform scale
    norm = 1.0 / (1.0 - math.exp(-BOTTOM_ELEVATION / scale))
    down = np.clip(-elevation, 0, None)
    row_below = HORIZON_ROW + below * norm * (1.0 - np.exp(-down / scale))
    row_above = HORIZON_ROW - elevation / deg_per_px
    row = np.where(elevation >= 0, row_above, row_below)

    sky_blend = np.clip(-row / 180.0, 0, 1)[..., None]  # rows above the image
    xi = np.clip(x.astype(np.int32), 0, width - 1)
    yi = np.clip(row.astype(np.int32), 0, height - 1)
    colour = src[yi, xi]
    sky = src[0:6].mean(axis=(0, 1))
    return colour * (1 - sky_blend) + sky * sky_blend


def face_directions(face: int) -> tuple[np.ndarray, np.ndarray]:
    coords = (np.arange(FACE) + 0.5) / FACE * 2 - 1
    u, v = np.meshgrid(coords, coords)  # u → right, v → down
    if face < 4:
        azimuth = face * 90.0 + np.degrees(np.arctan(u))
        elevation = -np.degrees(np.arctan(v / np.sqrt(1 + u * u)))
    elif face == 4:  # top: bottom edge touches the front face
        azimuth = np.degrees(np.arctan2(u, v))
        elevation = np.degrees(np.arctan(1 / np.maximum(np.sqrt(u * u + v * v), 1e-6)))
    else:  # bottom: top edge touches the front face
        azimuth = np.degrees(np.arctan2(u, -v))
        elevation = -np.degrees(np.arctan(1 / np.maximum(np.sqrt(u * u + v * v), 1e-6)))
    return azimuth, elevation


def preview(src: np.ndarray, path: str) -> None:
    """Renders what the title screen shows: pitch 10° down, vertical FOV 85°."""
    w, h = 480, 270
    tiles = []
    for yaw in (0, 60, 150, 250):
        ys, xs = np.meshgrid((np.arange(h) + 0.5) / h * 2 - 1, (np.arange(w) + 0.5) / w * 2 - 1, indexing="ij")
        t = math.tan(math.radians(85 / 2))
        dx, dy, dz = xs * t * w / h, -ys * t, np.ones_like(xs)
        pitch = math.radians(-10)
        dy, dz = dy * math.cos(pitch) + dz * math.sin(pitch), -dy * math.sin(pitch) + dz * math.cos(pitch)
        azimuth = yaw + np.degrees(np.arctan2(dx, dz))
        elevation = np.degrees(np.arctan2(dy, np.sqrt(dx * dx + dz * dz)))
        tiles.append(sample(src, azimuth, elevation))
    sheet = np.concatenate([np.concatenate(tiles[:2], axis=1), np.concatenate(tiles[2:], axis=1)], axis=0)
    Image.fromarray(sheet.astype(np.uint8)).save(path)


def main() -> None:
    src = load_source()
    if "--preview" in sys.argv:
        preview(src, sys.argv[sys.argv.index("--preview") + 1])
        return
    for face in range(6):
        azimuth, elevation = face_directions(face)
        image = Image.fromarray(sample(src, azimuth, elevation).astype(np.uint8))
        image.save(out_dir / f"panorama_{face}.png", optimize=True)
        print(f"wrote panorama_{face}.png")


if __name__ == "__main__":
    main()
