#!/usr/bin/env python3
"""Генерация текстур яйца призыва Outbreak (S23.3, PLAN 1.2 раздел 5).

Собственная пара текстур 16x16 для тонирования (два слоя, как у ванильных
яиц): основа (egg_base) и пятна (egg_spots). Оба слоя почти белые — цвет
задаёт обработчик тонирования на клиенте (EggColors). Форма и рисунок
оригинальные (не копия ванильного яйца): слегка асимметричное яйцо с
гравировкой-потёками и разбросанными пятнами.

Запуск: python3 scripts/textures/infected_egg.py
Результат: src/main/resources/assets/outbreak/textures/item/egg_base.png,
           src/main/resources/assets/outbreak/textures/item/egg_spots.png

PNG пишется стандартной библиотекой (zlib + struct), Pillow не требуется.
"""

import struct
import sys
import zlib
from pathlib import Path

TEX_DIR = Path(__file__).resolve().parents[2] / "src/main/resources/assets/outbreak/textures/item"

# Слои почти белые: цвет даёт тонирование (tintIndex 0 — основа, 1 — пятна)
PALETTE_BASE = {
    ".": None,                # прозрачный фон
    "W": (0xFF, 0xFF, 0xFF),  # основа (чистый цвет тонирования)
    "w": (0xE2, 0xE2, 0xE2),  # лёгкая тень основы
    "g": (0xC8, 0xC8, 0xC8),  # глубокая тень низа
}
PALETTE_SPOTS = {
    ".": None,
    "s": (0xFF, 0xFF, 0xFF),  # пятно (чистый цвет тонирования)
    "S": (0xDD, 0xDD, 0xDD),  # пятно, глубже
}

# Основание: слегка асимметричное яйцо (уже кверху), тень справа и снизу
EGG_BASE = [
    "................",
    "......WWWW......",
    ".....WWWWWW.....",
    "....WWWWWWWW....",
    "...WWWWWWWWWW...",
    "..WWWWWWWWWWWw..",
    "..WWWWWWWWWWww..",
    ".WWWWWWWWWWWww..",
    ".WWWWWWWWWWWww..",
    ".WWWWWWWWWWWww..",
    ".WWWWWWWWWWWWWw.",
    ".wWWWWWWWWWWWWWw",
    ".wwWWWWWWWWWWWw.",
    "..wwwWWWWWWWww..",
    "....gggggggg....",
    "................",
]

# Пятна: разбросанные кляксы и потёки (оригинальный рисунок, не ванильный)
EGG_SPOTS = [
    "................",
    "................",
    "......ss........",
    ".....s.s........",
    "....sS.s........",
    "......ss..s.....",
    ".......ssss.....",
    "......s.Sss.....",
    ".....ss.s..s....",
    "....s.sss.S.s...",
    "....Ss.s.ss.s...",
    "...s.Ss.ss..s...",
    "....ss.s.Ss.....",
    ".....s.ss.s.....",
    "................",
    "................",
]


def write_png(path, rows, palette, width=16, height=16):
    assert len(rows) == height, f"строк {len(rows)}, нужно {height}"
    pixels = bytearray()
    for y, row in enumerate(rows):
        assert len(row) == width, f"строка {y}: {len(row)} символов"
        for ch in row:
            assert ch in palette, f"неизвестный символ {ch!r}"
            color = palette[ch]
            if color is None:
                pixels += struct.pack("4B", 0, 0, 0, 0)
            else:
                pixels += struct.pack("4B", color[0], color[1], color[2], 255)
    raw = b"".join(b"\x00" + bytes(pixels[y * width * 4:(y + 1) * width * 4]) for y in range(height))

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def main():
    base = TEX_DIR / "egg_base.png"
    spots = TEX_DIR / "egg_spots.png"
    write_png(base, EGG_BASE, PALETTE_BASE)
    write_png(spots, EGG_SPOTS, PALETTE_SPOTS)
    print(f"Записаны {base.name} и {spots.name} (16x16, два слоя под тонирование)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
