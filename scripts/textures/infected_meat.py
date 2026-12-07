#!/usr/bin/env python3
"""Генерация текстуры заражённого мяса Outbreak (S22.4, PLAN 1.2 раздел 4.1).

Дизайн-задание: кусок гнилого мяса на кости, зеленовато-серая плоть,
тёмные пятна гнили, красные прожилки, светлая кость. 16x16, до 16 цветов,
прозрачный фон без полупрозрачных пикселей. Силуэт (кусок на кости по
диагонали) отличается от ванильного гнилого мяса и говядины.

Запуск: python3 scripts/textures/infected_meat.py
Результат: src/main/resources/assets/outbreak/textures/item/infected_meat.png

PNG пишется стандартной библиотекой (zlib + struct), Pillow не требуется.
Текстура оригинальная: не копия и не перекраска ванильных (сверка хэшей
в scripts/creative_inventory.py check).
"""

import struct
import sys
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/outbreak/textures/item/infected_meat.png"

# Палитра (11 цветов, лимит 16): плоть зеленовато-серая, кость светлая,
# гниль тёмная, прожилки красные.
PALETTE = {
    ".": None,                # прозрачный фон (alpha 0, без полупрозрачности)
    "O": (0x22, 0x28, 0x1C),  # контур, почти чёрный зелёный
    "K": (0xE8, 0xE3, 0xCE),  # кость, светлая
    "k": (0xC9, 0xC2, 0xA6),  # кость, тень
    "G": (0xA3, 0xB2, 0x7F),  # плоть, светлый край
    "F": (0x8A, 0x9A, 0x6B),  # плоть, основной зеленовато-серый
    "f": (0x6E, 0x7E, 0x52),  # плоть, тень
    "R": (0x3F, 0x4A, 0x33),  # пятна гнили
    "r": (0x2C, 0x36, 0x26),  # гниль, глубже
    "S": (0x9B, 0x3B, 0x3B),  # красные прожилки
    "s": (0x6E, 0x25, 0x30),  # прожилки, темнее
}

# Пиксельная карта 16x16: кусок мяса на диагональной кости; костяной мизац
# сверху справа, плоть снизу слева; прожилки у входа кости, гниль в тени.
PIXELS = [
    "................",
    "..............OK",
    ".............OKK",
    "............OKKO",
    "...........OKKO.",
    "..........OKKO..",
    "......OOOKKO....",
    ".....OFGsKO.....",
    "....OFGSSFFO....",
    "...OFGsSFFFO....",
    "..OFRsSFFFFGO...",
    "..OFrRRrFFFFO...",
    ".OFfRRrRSFGFO...",
    ".OfFFFSFFFfO....",
    "..OfFFFFFfO.....",
    "...OOOOOOO......",
]


def render_rows(rows):
    assert len(rows) == 16, f"строк {len(rows)}, нужно 16"
    pixels = []
    for y, row in enumerate(rows):
        assert len(row) == 16, f"строка {y}: {len(row)} символов, нужно 16"
        for ch in row:
            assert ch in PALETTE, f"неизвестный символ {ch!r}"
            color = PALETTE[ch]
            if color is None:
                pixels.append((0, 0, 0, 0))
            else:
                pixels.append((color[0], color[1], color[2], 255))
    return pixels


def write_png(path, pixels, width=16, height=16):
    """PNG без зависимостей: сигнатура, IHDR, IDAT (zlib), IEND."""
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("4B", *pixels[y * width + x]) for x in range(width))
        for y in range(height)
    )

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)  # RGBA 8 бит
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def main():
    used = {ch for row in PIXELS for ch in row}
    semi = sum(1 for p in render_rows(PIXELS) if p[3] not in (0, 255))
    print(f"Цветов в карте: {len(used)} (лимит 16), полупрозрачных пикселей: {semi}")
    write_png(OUT, render_rows(PIXELS))
    print(f"Записан {OUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
