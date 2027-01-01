#!/usr/bin/env python3
"""Pre-render photo-real typewriter key, stem, and typebar sprites."""
import math
import os
import numpy as np
from PIL import Image, ImageFilter

OUTS = [
    "/workspace/android/app/src/main/res/drawable-nodpi",
    "/workspace/web/assets/keys",
]


def save(name, arr):
    img = Image.fromarray(arr, "RGBA")
    for folder in OUTS:
        os.makedirs(folder, exist_ok=True)
        img.save(os.path.join(folder, name), "PNG")
    print(name, img.size)


def smooth(edge, width):
    return np.clip(0.5 - edge / width, 0.0, 1.0)


def key_sprite(face, dark=False, red=False):
    n = 512
    yy, xx = np.mgrid[0:n, 0:n]
    cx = cy = (n - 1) / 2
    dx = (xx - cx) / (n * 0.492)
    dy = (yy - cy) / (n * 0.492)
    r = np.sqrt(dx * dx + dy * dy)
    # Slight perspective: the cap is a touch shorter than wide.
    ang = np.arctan2(dy, dx)
    rgba = np.zeros((n, n, 4), np.float32)

    ring = smooth(r - 0.996, 0.010) * smooth(0.835 - r, 0.012)
    # Chrome: bright upper-left, darker lower-right, thin specular line.
    light = 0.62 + 0.38 * np.clip(-0.40 * dx - 0.85 * dy, -1, 1)
    spec = np.exp(-((r - 0.952) ** 2) / 0.00045) * np.clip(-dx - dy, 0, 1)
    chrome = np.clip(light * 228 + spec * 36, 78, 255)
    if dark:
        chrome = chrome * 0.72
    rgba[..., 0] = np.where(ring > 0.02, chrome * 0.97, rgba[..., 0])
    rgba[..., 1] = np.where(ring > 0.02, chrome * 0.98, rgba[..., 1])
    rgba[..., 2] = np.where(ring > 0.02, chrome, rgba[..., 2])
    rgba[..., 3] = np.maximum(rgba[..., 3], ring * 255)

    face_m = smooth(r - 0.842, 0.012)
    # Glass cap: mostly flat cream, brighter toward the upper left, shaded at the rim.
    dome = np.clip(1.0 - r * 0.16, 0, 1)
    hx, hy = -0.22, -0.28
    catch = np.exp(-((dx - hx) ** 2 + (dy - hy) ** 2) / 0.16)
    shade = np.clip(0.06 * dx + 0.12 * dy, -0.08, 0.18)
    base = np.array(face, np.float32)
    col = base[None, None, :] * (0.94 + 0.08 * dome)[..., None]
    col = col * (1.0 - shade)[..., None]
    col = col + catch[..., None] * (18 if not dark and not red else 12)
    # Soft rim darkening so the silver ring reads as a raised edge.
    rim = np.clip((r - 0.70) / 0.18, 0, 1) ** 1.4
    col = col * (1.0 - 0.12 * rim)[..., None]
    for i in range(3):
        rgba[..., i] = np.where(face_m > 0.02, np.clip(col[..., i], 0, 255), rgba[..., i])
    rgba[..., 3] = np.maximum(rgba[..., 3], face_m * 255)
    return np.clip(rgba, 0, 255).astype(np.uint8)


def pill_sprite(face, dark=False, red=False, w=640, h=260):
    yy, xx = np.mgrid[0:h, 0:w]
    # Stadium distance.
    rad = h * 0.46
    cx0, cx1 = rad + 8, w - rad - 8
    cy = h / 2
    px = np.clip(xx, cx0, cx1)
    dx = (xx - px) / rad
    dy = (yy - cy) / rad
    r = np.sqrt(dx * dx + dy * dy)
    rgba = np.zeros((h, w, 4), np.float32)
    ring = smooth(r - 1.0, 0.025) * smooth(0.74 - r, 0.025)
    light = 0.62 + 0.36 * np.clip(-0.15 * dx - 0.9 * dy, -1, 1)
    chrome = np.clip(light * 225, 50, 255)
    if dark:
        chrome *= 0.76
    rgba[..., 0] = np.where(ring > 0.02, chrome * 0.96, rgba[..., 0])
    rgba[..., 1] = np.where(ring > 0.02, chrome * 0.97, rgba[..., 1])
    rgba[..., 2] = np.where(ring > 0.02, chrome, rgba[..., 2])
    rgba[..., 3] = np.maximum(rgba[..., 3], ring * 255)

    face_m = smooth(r - 0.76, 0.025)
    dome = np.clip(1.0 - np.abs(dy) * 0.18, 0, 1)
    catch = np.exp(-((yy - cy + rad * 0.28) ** 2) / (rad * 0.18) ** 2) * np.clip(1 - np.abs(xx - w * 0.38) / (w * 0.4), 0, 1)
    base = np.array(face, np.float32)
    col = base[None, None, :] * (0.90 + 0.10 * dome)[..., None]
    col = col + catch[..., None] * (16 if not red else 10)
    shade = np.clip((yy - cy) / rad, 0, 1) * 0.08
    col = col * (1.0 - shade)[..., None]
    for i in range(3):
        rgba[..., i] = np.where(face_m > 0.02, np.clip(col[..., i], 0, 255), rgba[..., i])
    rgba[..., 3] = np.maximum(rgba[..., 3], face_m * 255)
    return np.clip(rgba, 0, 255).astype(np.uint8)


def stem_sprite(dark=False):
    w, h = 48, 280
    yy, xx = np.mgrid[0:h, 0:w]
    cx = (w - 1) / 2
    u = (xx - cx) / (w * 0.28)
    body = smooth(np.abs(u) - 1.0, 0.08)
    light = np.clip(0.55 - 0.55 * u, 0.15, 1.0)
    metal = (28 if dark else 32) + light * (62 if dark else 70)
    # Darker toward the foot.
    metal = metal * (1.0 - 0.18 * yy / h)
    rgba = np.zeros((h, w, 4), np.float32)
    rgba[..., 0] = metal * 0.96
    rgba[..., 1] = metal * 0.97
    rgba[..., 2] = metal
    rgba[..., 3] = body * 255
    # Highlight stripe.
    hi = np.exp(-((u + 0.35) ** 2) / 0.04) * body
    rgba[..., 0] += hi * 50
    rgba[..., 1] += hi * 50
    rgba[..., 2] += hi * 55
    return np.clip(rgba, 0, 255).astype(np.uint8)


def typebar_sprite(dark=False):
    w, h = 64, 720
    yy, xx = np.mgrid[0:h, 0:w]
    cx = (w - 1) / 2.0
    rgba = np.zeros((h, w, 4), np.float32)

    # Thin shaft, mid metal, with a narrow specular edge.
    shaft_half = 3.2
    u = (xx - cx) / shaft_half
    shaft = smooth(np.abs(u) - 1.0, 0.18) * (yy > 108)
    light = np.clip(0.55 - 0.62 * u, 0.12, 1.0)
    metal = (118 if dark else 36) + light * (70 if dark else 46)
    rgba[..., 0] = np.where(shaft > 0.02, metal * 0.97, rgba[..., 0])
    rgba[..., 1] = np.where(shaft > 0.02, metal * 0.98, rgba[..., 1])
    rgba[..., 2] = np.where(shaft > 0.02, metal, rgba[..., 2])
    rgba[..., 3] = np.maximum(rgba[..., 3], shaft * 255)
    hi = np.exp(-((u + 0.28) ** 2) / 0.035) * shaft
    rgba[..., 0] += hi * 42
    rgba[..., 1] += hi * 44
    rgba[..., 2] += hi * 48

    # Type slug: short rounded cylinder with a bright vertical slot.
    head_top, head_bot = 6.0, 112.0
    head_half = 11.5
    hx = (xx - cx) / head_half
    hy = np.zeros_like(yy, dtype=np.float32)
    hy = np.where(yy < head_top + 12, (yy - (head_top + 12)) / 12.0, hy)
    hy = np.where(yy > head_bot - 12, (yy - (head_bot - 12)) / 12.0, hy)
    hr = np.sqrt(hx * hx + hy * hy)
    in_head = (yy >= head_top) & (yy <= head_bot)
    head = smooth(hr - 1.0, 0.10) * in_head
    hlight = np.clip(0.48 - 0.55 * hx, 0.10, 1.0)
    hmetal = (108 if dark else 42) + hlight * (78 if dark else 64)
    rgba[..., 0] = np.where(head > 0.02, hmetal, rgba[..., 0])
    rgba[..., 1] = np.where(head > 0.02, hmetal * 1.01, rgba[..., 1])
    rgba[..., 2] = np.where(head > 0.02, np.minimum(255, hmetal * 1.04), rgba[..., 2])
    rgba[..., 3] = np.maximum(rgba[..., 3], head * 255)
    slot = (
        np.exp(-((xx - cx) ** 2) / 2.2)
        * head
        * np.clip((yy - head_top - 14) / 8, 0, 1)
        * np.clip((head_bot - 16 - yy) / 8, 0, 1)
    )
    rgba[..., 0] += slot * (120 if dark else 140)
    rgba[..., 1] += slot * (122 if dark else 142)
    rgba[..., 2] += slot * (128 if dark else 148)
    rim = head * np.exp(-((yy - head_top - 6) ** 2) / 12)
    rgba[..., 0] += rim * 40
    rgba[..., 1] += rim * 40
    rgba[..., 2] += rim * 44
    # Darken the outer edge so the slug reads as a cylinder.
    edge = head * np.clip((np.abs(hx) - 0.62) / 0.38, 0, 1)
    rgba[..., 0] -= edge * 36
    rgba[..., 1] -= edge * 36
    rgba[..., 2] -= edge * 34
    return np.clip(rgba, 0, 255).astype(np.uint8)


def main():
    save("key_cream.png", key_sprite((236, 232, 224)))
    save("key_dark.png", key_sprite((46, 46, 50), dark=True))
    save("key_red.png", key_sprite((214, 46, 54), red=True))
    save("key_red_dark.png", key_sprite((168, 36, 42), dark=True, red=True))
    save("pill_cream.png", pill_sprite((236, 232, 224)))
    save("pill_dark.png", pill_sprite((46, 46, 50), dark=True))
    save("back_red.png", key_sprite((214, 46, 54), red=True))
    save("back_red_dark.png", key_sprite((168, 36, 42), dark=True, red=True))
    save("space_cream.png", pill_sprite((238, 234, 226), w=1024, h=240))
    save("space_dark.png", pill_sprite((42, 42, 46), dark=True, w=1024, h=240))
    save("enter_cream.png", pill_sprite((236, 232, 224), w=640, h=240))
    save("enter_dark.png", pill_sprite((46, 46, 50), dark=True, w=640, h=240))
    save("stem_cream.png", stem_sprite(False))
    save("stem_dark.png", stem_sprite(True))
    save("typebar.png", typebar_sprite(False))
    save("typebar_dark.png", typebar_sprite(True))


if __name__ == "__main__":
    main()
