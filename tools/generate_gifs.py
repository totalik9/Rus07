#!/usr/bin/env python3
"""
Generate small, lightweight, transparent-background animated GIF89a illustrations
for Rus07 (Android 13+ native ImageDecoder / AnimatedImageDrawable).

Zero external dependencies: pure Python rasterizer + GIF89a LZW encoder.
Outputs to app/src/main/assets/gifs/*.gif.
"""

from __future__ import annotations

import math
import os
import struct
from pathlib import Path

WIDTH = 96
HEIGHT = 96

# 16-color curated palette matching Rus07's crisp blue/teal/amber identity
# Index 0 is reserved for transparency.
PALETTE = [
    (0, 0, 0),          # 0: transparent
    (0, 120, 215),      # 1: RusBlue (#0078D7)
    (0, 59, 115),       # 2: RusDarkBlue (#003B73)
    (51, 163, 255),     # 3: RusBrightBlue (#33A3FF)
    (199, 228, 255),    # 4: LightBlueTint (#C7E4FF)
    (0, 130, 114),      # 5: RusTeal (#008272)
    (76, 175, 80),      # 6: RusGreen (#4CAF50)
    (217, 119, 6),      # 7: RusAmber (#D97706)
    (251, 191, 36),     # 8: WarmYellow (#FBBF24)
    (239, 83, 80),      # 9: CoralRed (#EF5350)
    (255, 255, 255),    # 10: White
    (232, 243, 255),    # 11: IceWhite
    (148, 184, 214),    # 12: SoftSlate
    (15, 37, 55),       # 13: DeepInk
    (253, 224, 180),    # 14: WarmSkin/Sand
    (124, 194, 255),    # 15: SkyBlue
]

TRANSPARENT = 0
BLUE = 1
DARK_BLUE = 2
BRIGHT_BLUE = 3
TINT = 4
TEAL = 5
GREEN = 6
AMBER = 7
YELLOW = 8
RED = 9
WHITE = 10
ICE = 11
SLATE = 12
INK = 13
SAND = 14
SKY = 15


class Canvas:
    def __init__(self, w: int = WIDTH, h: int = HEIGHT):
        self.w = w
        self.h = h
        self.px = bytearray(w * h)

    def put(self, x: int, y: int, c: int):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def fill_circle(self, cx: float, cy: float, r: float, c: int):
        r2 = r * r
        x0 = max(0, int(math.floor(cx - r)))
        x1 = min(self.w - 1, int(math.ceil(cx + r)))
        y0 = max(0, int(math.floor(cy - r)))
        y1 = min(self.h - 1, int(math.ceil(cy + r)))
        for y in range(y0, y1 + 1):
            dy = y - cy
            dy2 = dy * dy
            row = y * self.w
            for x in range(x0, x1 + 1):
                dx = x - cx
                if dx * dx + dy2 <= r2:
                    self.px[row + x] = c

    def ring(self, cx: float, cy: float, r: float, thickness: float, c: int):
        r_out2 = (r + thickness * 0.5) ** 2
        r_in2 = max(0.0, r - thickness * 0.5) ** 2
        x0 = max(0, int(math.floor(cx - r - thickness)))
        x1 = min(self.w - 1, int(math.ceil(cx + r + thickness)))
        y0 = max(0, int(math.floor(cy - r - thickness)))
        y1 = min(self.h - 1, int(math.ceil(cy + r + thickness)))
        for y in range(y0, y1 + 1):
            dy = y - cy
            dy2 = dy * dy
            row = y * self.w
            for x in range(x0, x1 + 1):
                d2 = (x - cx) ** 2 + dy2
                if r_in2 <= d2 <= r_out2:
                    self.px[row + x] = c

    def fill_rect(self, x0: float, y0: float, x1: float, y1: float, c: int):
        ix0 = max(0, int(round(min(x0, x1))))
        ix1 = min(self.w - 1, int(round(max(x0, x1))))
        iy0 = max(0, int(round(min(y0, y1))))
        iy1 = min(self.h - 1, int(round(max(y0, y1))))
        for y in range(iy0, iy1 + 1):
            row = y * self.w
            for x in range(ix0, ix1 + 1):
                self.px[row + x] = c

    def fill_round_rect(self, x0: float, y0: float, x1: float, y1: float, r: float, c: int):
        self.fill_rect(x0 + r, y0, x1 - r, y1, c)
        self.fill_rect(x0, y0 + r, x1, y1 - r, c)
        self.fill_circle(x0 + r, y0 + r, r, c)
        self.fill_circle(x1 - r, y0 + r, r, c)
        self.fill_circle(x0 + r, y1 - r, r, c)
        self.fill_circle(x1 - r, y1 - r, r, c)

    def line(self, x0: float, y0: float, x1: float, y1: float, thickness: float, c: int):
        dist = math.hypot(x1 - x0, y1 - y0)
        steps = max(1, int(math.ceil(dist * 2)))
        rad = thickness * 0.5
        for i in range(steps + 1):
            t = i / steps
            self.fill_circle(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, rad, c)

    def fill_poly(self, pts: list[tuple[float, float]], c: int):
        if len(pts) < 3:
            return
        ys = [p[1] for p in pts]
        y_min = max(0, int(math.floor(min(ys))))
        y_max = min(self.h - 1, int(math.ceil(max(ys))))
        n = len(pts)
        for y in range(y_min, y_max + 1):
            intersections = []
            fy = y + 0.5
            for i in range(n):
                x1, y1 = pts[i]
                x2, y2 = pts[(i + 1) % n]
                if (y1 <= fy < y2) or (y2 <= fy < y1):
                    x = x1 + (fy - y1) * (x2 - x1) / (y2 - y1)
                    intersections.append(x)
            intersections.sort()
            row = y * self.w
            for i in range(0, len(intersections) - 1, 2):
                x_start = max(0, int(math.ceil(intersections[i])))
                x_end = min(self.w - 1, int(math.floor(intersections[i + 1])))
                for x in range(x_start, x_end + 1):
                    self.px[row + x] = c

    def badge_bg(self, c: int = TINT, border: int = BLUE):
        self.fill_round_rect(4, 4, self.w - 5, self.h - 5, 14, border)
        self.fill_round_rect(7, 7, self.w - 8, self.h - 8, 12, c)


def lzw_encode(indices: bytes, min_code_size: int = 4) -> bytes:
    clear_code = 1 << min_code_size
    eoi_code = clear_code + 1
    code_size = min_code_size + 1
    next_code = eoi_code + 1
    table: dict[bytes, int] = {bytes([i]): i for i in range(clear_code)}

    out = bytearray()
    bit_buf = 0
    bit_count = 0

    def emit(code: int):
        nonlocal bit_buf, bit_count
        bit_buf |= code << bit_count
        bit_count += code_size
        while bit_count >= 8:
            out.append(bit_buf & 0xFF)
            bit_buf >>= 8
            bit_count -= 8

    emit(clear_code)
    if not indices:
        emit(eoi_code)
    else:
        w = bytes([indices[0]])
        for b in indices[1:]:
            wk = w + bytes([b])
            if wk in table:
                w = wk
            else:
                emit(table[w])
                if next_code < 4096:
                    table[wk] = next_code
                    next_code += 1
                    if next_code > (1 << code_size) and code_size < 12:
                        code_size += 1
                else:
                    emit(clear_code)
                    table = {bytes([i]): i for i in range(clear_code)}
                    code_size = min_code_size + 1
                    next_code = eoi_code + 1
                w = bytes([b])
        emit(table[w])
        emit(eoi_code)

    if bit_count > 0:
        out.append(bit_buf & 0xFF)

    # Split into GIF sub-blocks (max 255 bytes each)
    blocks = bytearray()
    blocks.append(min_code_size)
    pos = 0
    while pos < len(out):
        chunk = out[pos : pos + 255]
        blocks.append(len(chunk))
        blocks.extend(chunk)
        pos += 255
    blocks.append(0)
    return bytes(blocks)


def write_gif(path: Path, frames: list[Canvas], delay_cs: int = 10):
    data = bytearray()
    # Header
    data.extend(b"GIF89a")
    # Logical Screen Descriptor (16 colors -> packed 0xF3: GCT=1, CR=7, Sort=0, Size=3 (2^(3+1)=16))
    data.extend(struct.pack("<HHBBB", WIDTH, HEIGHT, 0xF3, 0, 0))
    # Global Color Table (16 RGB triples)
    for r, g, b in PALETTE:
        data.extend((r, g, b))
    # NETSCAPE2.0 looping extension (infinite loop)
    data.extend(b"\x21\xFF\x0BNETSCAPE2.0\x03\x01\x00\x00\x00")

    for frame in frames:
        # Graphic Control Extension: disposal=2 (restore to background), transparent=1, index=0
        data.extend(struct.pack("<BBBBHBB", 0x21, 0xF9, 4, 0x09, delay_cs, TRANSPARENT, 0))
        # Image Descriptor
        data.extend(struct.pack("<BHHHHB", 0x2C, 0, 0, WIDTH, HEIGHT, 0x00))
        # Image Data
        data.extend(lzw_encode(bytes(frame.px), min_code_size=4))

    data.append(0x3B)  # Trailer
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(bytes(data))


def rot(x: float, y: float, cx: float, cy: float, ang: float) -> tuple[float, float]:
    dx, dy = x - cx, y - cy
    ca, sa = math.cos(ang), math.sin(ang)
    return cx + dx * ca - dy * sa, cy + dx * sa + dy * ca


# ---- 16 Learner-Friendly Animated GIF Scenes ----

def anim_greetings() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        ang = math.sin(i * 2 * math.pi / 12) * 0.38
        cx, cy = 48.0, 68.0
        # Palm
        palm = [rot(48, 56, cx, cy, ang), rot(34, 46, cx, cy, ang), rot(62, 46, cx, cy, ang)]
        px, py = rot(48, 53, cx, cy, ang)
        c.fill_circle(px, py, 14, YELLOW)
        c.line(*rot(48, 72, cx, cy, ang), px, py, 14, YELLOW)
        # Fingers
        for fx, fy in [(37, 32), (44, 27), (52, 27), (59, 32), (31, 46)]:
            p0 = rot(48, 52, cx, cy, ang)
            p1 = rot(fx, fy, cx, cy, ang)
            c.line(p0[0], p0[1], p1[0], p1[1], 6.5, YELLOW)
        # Motion wave arcs
        pulse = (i % 6) / 6.0
        c.line(18 - pulse * 4, 28, 24 - pulse * 4, 36, 3.5, BLUE)
        c.line(78 + pulse * 4, 28, 72 + pulse * 4, 36, 3.5, BLUE)
        frames.append(c)
    return frames


def anim_people() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        bob = math.sin(i * 2 * math.pi / 12) * 3.0
        # Left person
        c.fill_circle(33, 38 + bob, 10, BLUE)
        c.fill_round_rect(20, 52 + bob, 46, 76, 10, BLUE)
        # Right person
        c.fill_circle(63, 40 - bob, 10, TEAL)
        c.fill_round_rect(50, 54 - bob, 76, 76, 10, TEAL)
        # Pulsing heart between them
        hr = 5.0 + 1.8 * abs(math.sin(i * math.pi / 6))
        c.fill_circle(45, 24, hr * 0.75, RED)
        c.fill_circle(51, 24, hr * 0.75, RED)
        c.fill_poly([(40, 26), (56, 26), (48, 34 + hr * 0.4)], RED)
        frames.append(c)
    return frames


def anim_time() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        c.fill_circle(48, 48, 32, WHITE)
        c.ring(48, 48, 32, 5, BLUE)
        for h in range(12):
            a = h * math.pi / 6
            c.fill_circle(48 + math.cos(a) * 25, 48 + math.sin(a) * 25, 2.0, DARK_BLUE)
        m_ang = -math.pi / 2 + i * (2 * math.pi / 12)
        h_ang = -math.pi / 2 + (i / 12.0) * (2 * math.pi / 6)
        c.line(48, 48, 48 + math.cos(h_ang) * 14, 48 + math.sin(h_ang) * 14, 4.5, DARK_BLUE)
        c.line(48, 48, 48 + math.cos(m_ang) * 21, 48 + math.sin(m_ang) * 21, 3.0, AMBER)
        c.fill_circle(48, 48, 3.5, BLUE)
        frames.append(c)
    return frames


def anim_food() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, AMBER)
        # Saucer
        c.fill_round_rect(18, 74, 78, 81, 3, DARK_BLUE)
        # Cup body
        c.fill_round_rect(25, 44, 67, 74, 8, WHITE)
        c.fill_round_rect(28, 47, 64, 71, 6, BLUE)
        # Handle
        c.ring(70, 58, 9, 4.5, BLUE)
        # Rising steam wisps
        for idx, sx in enumerate([36, 47, 58]):
            phase = (i + idx * 4) % 12
            sy = 40 - phase * 1.9
            sway = math.sin((i + idx * 2) * math.pi / 6) * 3.0
            c.line(sx + sway, sy, sx - sway, sy - 9, 3.0, SKY)
        frames.append(c)
    return frames


def anim_travel() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, TEAL)
        c.fill_circle(48, 48, 31, WHITE)
        c.ring(48, 48, 31, 5, TEAL)
        ang = math.sin(i * 2 * math.pi / 12) * 0.9 - math.pi / 4
        # Compass needle (red north, dark south)
        n_tip = rot(48, 22, 48, 48, ang)
        s_tip = rot(48, 74, 48, 48, ang)
        l_mid = rot(41, 48, 48, 48, ang)
        r_mid = rot(55, 48, 48, 48, ang)
        c.fill_poly([n_tip, l_mid, r_mid], RED)
        c.fill_poly([s_tip, l_mid, r_mid], DARK_BLUE)
        c.fill_circle(48, 48, 4.5, WHITE)
        frames.append(c)
    return frames


def anim_shopping() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, AMBER)
        # Shopping bag
        c.ring(48, 42, 12, 4, DARK_BLUE)
        c.fill_round_rect(24, 42, 72, 80, 6, BLUE)
        # Coin bouncing into bag
        t = i / 12.0
        cy = 18 + abs(math.sin(t * math.pi)) * 22
        c.fill_circle(48, cy, 10, YELLOW)
        c.ring(48, cy, 7, 2.5, AMBER)
        # Price sparkle
        if i % 4 < 2:
            c.line(74, 22, 82, 22, 3, YELLOW)
            c.line(78, 18, 78, 26, 3, YELLOW)
        frames.append(c)
    return frames


def anim_routines() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        day = i < 6
        c.badge_bg(ICE if day else DARK_BLUE, BLUE)
        # Horizon hills
        c.fill_round_rect(10, 62, 86, 84, 8, TEAL if day else INK)
        # Sun / Moon arc
        t = (i % 6) / 5.0
        ang = math.pi * (1.0 - t)
        ox = 48 + math.cos(ang) * 26
        oy = 58 - math.sin(ang) * 32
        if day:
            c.fill_circle(ox, oy, 11, YELLOW)
            c.ring(ox, oy, 15, 2.5, AMBER)
        else:
            c.fill_circle(ox, oy, 10, WHITE)
            c.fill_circle(ox + 4, oy - 2, 8, DARK_BLUE)
            c.fill_circle(24, 24, 2, YELLOW)
            c.fill_circle(70, 26, 2, YELLOW)
        frames.append(c)
    return frames


def anim_work() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, DARK_BLUE)
        # Laptop screen
        c.fill_round_rect(20, 24, 76, 60, 5, DARK_BLUE)
        c.fill_round_rect(24, 28, 72, 56, 3, WHITE)
        # Base
        c.fill_round_rect(12, 62, 84, 70, 3, BLUE)
        # Animated typing lines
        bars = (i % 6) + 1
        for b in range(min(bars, 3)):
            w = 18 + ((i * 7 + b * 11) % 24)
            c.fill_rect(29, 34 + b * 7, 29 + w, 37 + b * 7, BRIGHT_BLUE)
        # Completion check badge
        if i >= 7:
            c.fill_circle(68, 28, 11, GREEN)
            c.line(63, 28, 67, 32, 3, WHITE)
            c.line(67, 32, 74, 24, 3, WHITE)
        frames.append(c)
    return frames


def anim_health() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, RED)
        scale = 1.0 + (0.14 if i in (1, 2, 4) else 0.0)
        # Heart
        r = 14 * scale
        c.fill_circle(38, 38, r, RED)
        c.fill_circle(58, 38, r, RED)
        c.fill_poly([(24, 43), (72, 43), (48, 68 + 4 * scale)], RED)
        # Moving pulse dot across ECG line
        pts = [(22, 48), (36, 48), (42, 34), (48, 58), (54, 44), (60, 48), (74, 48)]
        for a, b in zip(pts, pts[1:]):
            c.line(a[0], a[1], b[0], b[1], 3.0, WHITE)
        px = 22 + (i / 11.0) * 52
        c.fill_circle(px, 48, 3.5, YELLOW)
        frames.append(c)
    return frames


def anim_weather() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BRIGHT_BLUE)
        # Sun peeking behind cloud
        c.fill_circle(62, 30, 13, YELLOW)
        # Cloud
        c.fill_circle(36, 44, 13, WHITE)
        c.fill_circle(50, 38, 15, WHITE)
        c.fill_circle(64, 45, 11, WHITE)
        c.fill_rect(34, 42, 65, 56, WHITE)
        # Animated raindrops
        for idx, rx in enumerate([34, 48, 60]):
            y = 58 + ((i * 4 + idx * 7) % 22)
            c.line(rx, y, rx - 3, y + 7, 3.0, BLUE)
        frames.append(c)
    return frames


def anim_home() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        # Chimney + smoke puffs
        c.fill_rect(60, 24, 68, 42, DARK_BLUE)
        puff_y = 20 - (i % 6) * 2.5
        c.fill_circle(64 + math.sin(i) * 2, puff_y, 4.5, SLATE)
        c.fill_circle(68, puff_y - 6, 3.5, SLATE)
        # Roof
        c.fill_poly([(18, 48), (48, 22), (78, 48)], RED)
        # House body
        c.fill_round_rect(24, 47, 72, 79, 3, WHITE)
        c.ring(48, 48, 0, 0, BLUE)
        # Door
        c.fill_round_rect(30, 56, 44, 79, 2, DARK_BLUE)
        # Warm glowing window
        win_col = YELLOW if (i % 8) < 5 else AMBER
        c.fill_round_rect(50, 54, 66, 68, 2, win_col)
        c.line(58, 54, 58, 68, 2, DARK_BLUE)
        c.line(50, 61, 66, 61, 2, DARK_BLUE)
        frames.append(c)
    return frames


def anim_past() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, DARK_BLUE)
        # Calendar card
        c.fill_round_rect(22, 24, 74, 76, 6, WHITE)
        c.fill_round_rect(22, 24, 74, 38, 6, RED)
        # Rewind circular arrow rotating counter-clockwise
        ang = -i * (2 * math.pi / 12)
        c.ring(48, 57, 13, 4.0, BLUE)
        ax = 48 + math.cos(ang) * 13
        ay = 57 + math.sin(ang) * 13
        c.fill_circle(ax, ay, 5, AMBER)
        frames.append(c)
    return frames


def anim_arrow(direction: str) -> list[Canvas]:
    frames = []
    for i in range(10):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        shift = math.sin(i * 2 * math.pi / 10) * 7.0
        if direction == "left":
            cx = 48 - shift
            c.fill_rect(cx - 4, 42, cx + 22, 54, BLUE)
            c.fill_poly([(cx - 24, 48), (cx - 2, 28), (cx - 2, 68)], BLUE)
        elif direction == "right":
            cx = 48 + shift
            c.fill_rect(cx - 22, 42, cx + 4, 54, BLUE)
            c.fill_poly([(cx + 24, 48), (cx + 2, 28), (cx + 2, 68)], BLUE)
        else:  # straight / up
            cy = 48 - shift
            c.fill_rect(42, cy - 4, 54, cy + 22, TEAL)
            c.fill_poly([(48, cy - 24), (28, cy - 2), (68, cy - 2)], TEAL)
        frames.append(c)
    return frames


def anim_sound_wave() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        xs = [24, 36, 48, 60, 72]
        for idx, x in enumerate(xs):
            h = 10 + 18 * abs(math.sin((i * 2 * math.pi / 12) + idx * 0.85))
            col = BLUE if idx % 2 == 0 else TEAL
            c.fill_round_rect(x - 4, 48 - h, x + 4, 48 + h, 3, col)
        frames.append(c)
    return frames


def anim_debate() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, TEAL)
        bob = math.sin(i * 2 * math.pi / 12) * 3.0
        # Left speech bubble
        c.fill_round_rect(14, 22 + bob, 56, 48 + bob, 8, BLUE)
        c.fill_poly([(24, 48 + bob), (34, 48 + bob), (20, 58 + bob)], BLUE)
        # Right speech bubble
        c.fill_round_rect(40, 46 - bob, 82, 72 - bob, 8, TEAL)
        c.fill_poly([(62, 72 - bob), (72, 72 - bob), (76, 82 - bob)], TEAL)
        # Typing dots
        for k in range(3):
            col = YELLOW if (i // 2) % 3 == k else WHITE
            c.fill_circle(26 + k * 10, 35 + bob, 3, col)
            c.fill_circle(52 + k * 10, 59 - bob, 3, col)
        frames.append(c)
    return frames


def anim_motion() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, BLUE)
        # Track
        c.line(12, 68, 84, 68, 4, DARK_BLUE)
        # Moving train/vehicle looping left to right
        tx = 16 + ((i * 6) % 64)
        c.fill_round_rect(tx - 14, 38, tx + 16, 62, 5, BLUE)
        c.fill_rect(tx - 10, 43, tx + 10, 52, SKY)
        c.fill_circle(tx - 7, 64, 4.5, INK)
        c.fill_circle(tx + 9, 64, 4.5, INK)
        # Speed lines
        c.line(14, 26, 36 + (i % 4) * 4, 26, 3, TEAL)
        c.line(48, 22, 76, 22, 3, AMBER)
        frames.append(c)
    return frames


def anim_emotions() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, AMBER)
        pulse = 1.0 + 0.1 * math.sin(i * 2 * math.pi / 12)
        c.fill_circle(48, 50, 22 * pulse, YELLOW)
        c.fill_circle(40, 45, 3, INK)
        c.fill_circle(56, 45, 3, INK)
        # Smile arc
        for a in range(20, 160, 12):
            rad = math.radians(a)
            c.fill_circle(48 + math.cos(rad) * 11, 51 + math.sin(rad) * 9, 2.2, INK)
        # Orbiting sparkle stars
        ang = i * 2 * math.pi / 12
        sx = 48 + math.cos(ang) * 32
        sy = 48 + math.sin(ang) * 32
        c.fill_circle(sx, sy, 4, RED)
        c.fill_circle(96 - sx, 96 - sy, 3.5, BLUE)
        frames.append(c)
    return frames


def anim_tech() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(DARK_BLUE, BRIGHT_BLUE)
        # Chip / core
        c.fill_round_rect(30, 30, 66, 66, 6, BLUE)
        c.fill_round_rect(36, 36, 60, 60, 4, INK)
        # Pulsing pins
        for k, pos in enumerate([36, 48, 60]):
            col = YELLOW if (i + k) % 3 == 0 else BRIGHT_BLUE
            c.line(pos, 18, pos, 29, 3, col)
            c.line(pos, 67, pos, 78, 3, col)
            c.line(18, pos, 29, pos, 3, col)
            c.line(67, pos, 78, pos, 3, col)
        # Signal dot inside
        r = 5 + 3 * abs(math.sin(i * math.pi / 6))
        c.fill_circle(48, 48, r, GREEN)
        frames.append(c)
    return frames


def anim_culture() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, DARK_BLUE)
        # Open book
        c.fill_round_rect(16, 34, 48, 72, 4, WHITE)
        c.fill_round_rect(48, 34, 80, 72, 4, ICE)
        c.line(48, 34, 48, 74, 4, BLUE)
        # Animated flipping page arc
        t = (i % 6) / 5.0
        px = 76 - t * 56
        py = 34 - math.sin(t * math.pi) * 14
        c.line(48, 70, px, py, 3, AMBER)
        c.fill_rect(22, 44, 42, 47, BLUE)
        c.fill_rect(22, 53, 40, 56, SLATE)
        c.fill_rect(54, 44, 74, 47, TEAL)
        frames.append(c)
    return frames


def anim_business() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, DARK_BLUE)
        # Growing chart bars
        heights = [16, 26, 38, 48]
        cols = [SLATE, BRIGHT_BLUE, BLUE, GREEN]
        for idx, (h, col) in enumerate(zip(heights, cols)):
            grow = min(1.0, max(0.25, ((i + 4 - idx * 2) % 12) / 6.0))
            bh = h * grow
            x0 = 18 + idx * 16
            c.fill_round_rect(x0, 76 - bh, x0 + 11, 76, 2, col)
        # Rising trend arrow
        c.line(18, 54, 74, 22, 3.5, AMBER)
        c.fill_poly([(78, 19), (66, 20), (74, 30)], AMBER)
        frames.append(c)
    return frames


def anim_idioms() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, AMBER)
        # Lightbulb glowing
        glow = i % 6 < 4
        c.fill_circle(48, 42, 18, YELLOW if glow else SAND)
        c.fill_round_rect(39, 58, 57, 72, 3, DARK_BLUE)
        c.fill_rect(41, 73, 55, 78, SLATE)
        if glow:
            for a in range(0, 360, 45):
                rad = math.radians(a + i * 5)
                c.line(48 + math.cos(rad) * 23, 42 + math.sin(rad) * 23,
                       48 + math.cos(rad) * 30, 42 + math.sin(rad) * 30, 3, AMBER)
        frames.append(c)
    return frames


def anim_science() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(DARK_BLUE, TEAL)
        c.ring(48, 48, 24, 2.5, SKY)
        c.fill_circle(48, 48, 8, YELLOW)
        for k in range(3):
            ang = i * (2 * math.pi / 12) + k * (2 * math.pi / 3)
            ex = 48 + math.cos(ang) * 24
            ey = 48 + math.sin(ang) * 24
            c.fill_circle(ex, ey, 5, BRIGHT_BLUE if k % 2 == 0 else GREEN)
        frames.append(c)
    return frames


def anim_rhetoric() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, DARK_BLUE)
        # Podium & mic
        c.fill_round_rect(26, 56, 70, 80, 4, DARK_BLUE)
        c.fill_round_rect(20, 48, 76, 58, 3, BLUE)
        c.line(48, 32, 48, 48, 3.5, INK)
        c.fill_circle(48, 30, 6, RED)
        # Sound rings radiating outward
        r = 10 + (i % 6) * 4
        c.ring(48, 30, r, 2.5, AMBER)
        frames.append(c)
    return frames


def anim_proverbs() -> list[Canvas]:
    frames = []
    for i in range(12):
        c = Canvas()
        c.badge_bg(ICE, AMBER)
        # Golden scroll unrolling gently
        spread = 14 + int(abs(math.sin(i * math.pi / 6)) * 12)
        c.fill_round_rect(24, 48 - spread, 72, 48 + spread, 4, SAND)
        c.fill_round_rect(20, 48 - spread - 6, 76, 48 - spread + 2, 4, AMBER)
        c.fill_round_rect(20, 48 + spread - 2, 76, 48 + spread + 6, 4, AMBER)
        c.line(32, 44, 64, 44, 3, DARK_BLUE)
        c.line(32, 52, 58, 52, 3, DARK_BLUE)
        frames.append(c)
    return frames


def main():
    root = Path(__file__).resolve().parent.parent
    out_dir = root / "app" / "src" / "main" / "assets" / "gifs"
    out_dir.mkdir(parents=True, exist_ok=True)

    generators = {
        "greetings.gif": (anim_greetings, 9),
        "people.gif": (anim_people, 10),
        "time.gif": (anim_time, 12),
        "food.gif": (anim_food, 10),
        "travel.gif": (anim_travel, 10),
        "shopping.gif": (anim_shopping, 10),
        "routines.gif": (anim_routines, 14),
        "work.gif": (anim_work, 12),
        "health.gif": (anim_health, 9),
        "weather.gif": (anim_weather, 10),
        "home.gif": (anim_home, 12),
        "past.gif": (anim_past, 10),
        "dir_left.gif": (lambda: anim_arrow("left"), 9),
        "dir_right.gif": (lambda: anim_arrow("right"), 9),
        "dir_straight.gif": (lambda: anim_arrow("straight"), 9),
        "sound_wave.gif": (anim_sound_wave, 8),
        "debate.gif": (anim_debate, 10),
        "motion.gif": (anim_motion, 9),
        "emotions.gif": (anim_emotions, 10),
        "tech.gif": (anim_tech, 10),
        "culture.gif": (anim_culture, 11),
        "business.gif": (anim_business, 11),
        "idioms.gif": (anim_idioms, 10),
        "science.gif": (anim_science, 9),
        "rhetoric.gif": (anim_rhetoric, 10),
        "proverbs.gif": (anim_proverbs, 11),
    }

    total_bytes = 0
    for name, (fn, delay) in generators.items():
        frames = fn()
        target = out_dir / name
        write_gif(target, frames, delay_cs=delay)
        sz = target.stat().st_size
        total_bytes += sz
        print(f"Generated {name:18s} {sz:6d} bytes ({len(frames)} frames)")

    print(f"Total: {len(generators)} GIFs, {total_bytes / 1024:.1f} KB")


if __name__ == "__main__":
    main()
