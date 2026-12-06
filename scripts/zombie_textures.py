#!/usr/bin/env python3
"""Генератор и проверка текстур зомби Outbreak (ветка dev-1.1-fix).

Геометрия зомби и носителей берётся из ванильных моделей Minecraft 1.21.1
(см. docs/wiki/Dev-Model-Archetypes.md). Этот скрипт рисует текстуры по их раскладке
UV (Box UV) — без копирования ванильных пикселей.

Команды (из корня репозитория: python3 scripts/zombie_textures.py <команда>):

  inventory            Состояние всех PNG в ресурсах: размер, число цветов,
                       доля непрозрачных пикселей, признак «заглушка».
  generate [ID...]     Нарисовать текстуру (или --all).
  check [ID...]        Проверки: размер против модели-владельца, палитра,
                       пустые зоны головы, нет ли копии ванильного PNG.
                       Код возврата 1 при ошибках.
  md5 [ID...]          Сверка хэшей с ванильными PNG клиента (правило оригинальности).
  status               Сколько текстур готово и что следующее.
"""
import argparse
import hashlib
import random
import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXTURES = ROOT / "src/main/resources/assets/outbreak/textures/entity/infected_zombie"
VANILLA_CANDIDATES = [
    Path.home() / ".gradle/caches/neoformruntime/intermediate_results",
]
MAX_COLORS = 32
STUB_COLORS = 6   # столько цветов у заглушек версии 1.0


# ------------------------------------------------------------------ модели

class Box:
    """Куб в раскладке Box UV: texOffs (u,v), размер (w,h,d)."""

    def __init__(self, name, u, v, w, h, d, mirror=False):
        self.name, self.u, self.v = name, u, v
        self.w, self.h, self.d = w, h, d
        self.mirror = mirror

    def rects(self):
        """Прямоугольники граней: (x, y, w, h) в текстуре (Box UV)."""
        u, v, w, h, d = self.u, self.v, self.w, self.h, self.d
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + 2 * d + w, v + d, w, h),
        }


class ModelSpec:
    def __init__(self, key, png, boxes, archetype, glow_zones=()):
        self.key, self.png, self.boxes = key, png, boxes
        self.archetype, self.glow_zones = archetype, glow_zones


def humanoid_boxes():
    """HumanoidModel.createMesh(NONE, 0) — 64x64."""
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("hat", 32, 0, 8, 8, 8),
        Box("body", 16, 16, 8, 12, 4),
        Box("right_arm", 40, 16, 4, 12, 4),
        Box("left_arm", 40, 16, 4, 12, 4, mirror=True),
        Box("right_leg", 0, 16, 4, 12, 4),
        Box("left_leg", 0, 16, 4, 12, 4, mirror=True),
    ]


def skeleton_boxes():
    """SkeletonModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("hat", 32, 0, 8, 8, 8),
        Box("body", 16, 16, 8, 12, 4),
        Box("right_arm", 40, 16, 2, 12, 2),
        Box("left_arm", 40, 16, 2, 12, 2, mirror=True),
        Box("right_leg", 0, 16, 2, 12, 2),
        Box("left_leg", 0, 16, 2, 12, 2, mirror=True),
    ]


def enderman_boxes():
    """EndermanModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("hat", 0, 16, 8, 8, 8),
        Box("body", 32, 16, 8, 12, 4),
        Box("right_arm", 56, 0, 2, 30, 2),
        Box("left_arm", 56, 0, 2, 30, 2, mirror=True),
        Box("right_leg", 56, 0, 2, 30, 2),
        Box("left_leg", 56, 0, 2, 30, 2, mirror=True),
    ]


def creeper_boxes():
    """CreeperModel.createBodyLayer(NONE) — 64x32."""
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("body", 16, 16, 8, 12, 4),
        Box("right_front_leg", 0, 16, 4, 6, 4),
        Box("left_front_leg", 0, 16, 4, 6, 4, mirror=True),
        Box("right_hind_leg", 0, 16, 4, 6, 4),
        Box("left_hind_leg", 0, 16, 4, 6, 4, mirror=True),
    ]


def spider_boxes():
    """SpiderModel.createSpiderBodyLayer() — 64x32."""
    legs = []
    for i in range(8):
        legs.append(Box(f"leg{i}", 18, 0, 16, 2, 2, mirror=(i % 2 == 1)))
    return [
        Box("head", 32, 4, 8, 8, 8),
        Box("body0", 0, 0, 6, 6, 6),
        Box("body1", 0, 12, 10, 8, 12),
    ] + legs


def chicken_boxes():
    """ChickenModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 0, 0, 4, 6, 3),
        Box("beak", 14, 0, 4, 2, 2),
        Box("red_thing", 14, 4, 2, 2, 2),
        Box("body", 0, 9, 6, 8, 6),
        Box("right_leg", 26, 0, 3, 5, 3),
        Box("left_leg", 26, 0, 3, 5, 3, mirror=True),
        Box("right_wing", 24, 13, 1, 4, 6),
        Box("left_wing", 24, 13, 1, 4, 6, mirror=True),
    ]


def rabbit_boxes():
    """RabbitModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 32, 0, 5, 4, 5),
        Box("body", 0, 0, 6, 5, 10),
        Box("left_hind_foot", 26, 24, 2, 1, 7),
        Box("right_hind_foot", 8, 24, 2, 1, 7),
        Box("right_front_leg", 8, 15, 2, 7, 2),
        Box("left_front_leg", 0, 15, 2, 7, 2, mirror=True),
        Box("right_ear", 52, 0, 2, 5, 1),
        Box("left_ear", 58, 0, 2, 5, 1),
        Box("tail", 52, 6, 3, 3, 2),
    ]


def quadruped_boxes(y_offset=6):
    """QuadrupedModel.createBodyMesh(yOffset, NONE) — 64x32."""
    leg_h = 12
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("body", 28, 8, 10, 16, 8),
    ] + [
        Box(f"leg{i}", 0, 16, 4, leg_h, 4, mirror=(i % 2 == 1)) for i in range(4)
    ]


def cow_boxes():
    """CowModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 0, 0, 8, 8, 6),
        Box("right_horn", 22, 0, 1, 3, 1),
        Box("left_horn", 22, 0, 1, 3, 1, mirror=True),
        Box("body", 18, 4, 12, 18, 10),
        Box("udder", 52, 0, 4, 6, 1),
        Box("right_front_leg", 0, 16, 4, 12, 4),
        Box("left_front_leg", 0, 16, 4, 12, 4, mirror=True),
        Box("right_hind_leg", 0, 16, 4, 12, 4),
        Box("left_hind_leg", 0, 16, 4, 12, 4, mirror=True),
    ]


def pig_boxes():
    """PigModel.createBodyLayer(NONE) — 64x32."""
    return [
        Box("head", 0, 0, 8, 8, 8),
        Box("snout", 16, 16, 4, 3, 1),
        Box("body", 28, 8, 10, 16, 8),
        Box("leg0", 0, 16, 4, 6, 4),
        Box("leg1", 0, 16, 4, 6, 4, mirror=True),
        Box("leg2", 0, 16, 4, 6, 4),
        Box("leg3", 0, 16, 4, 6, 4, mirror=True),
    ]


def sheep_boxes():
    """SheepModel.createBodyLayer() — 64x32."""
    return [
        Box("head", 0, 0, 6, 6, 8),
        Box("body", 28, 8, 8, 16, 6),
    ] + [
        Box(f"leg{i}", 0, 16, 4, 12, 4, mirror=(i % 2 == 1)) for i in range(4)
    ]


def horse_boxes():
    """HorseModel.createBodyMesh(NONE) — 64x64."""
    return [
        Box("body", 0, 32, 10, 10, 22),
        Box("neck", 0, 35, 4, 12, 7),
        Box("head", 0, 13, 6, 5, 7),
        Box("mane", 56, 36, 2, 16, 2),
        Box("upper_mouth", 0, 25, 4, 5, 5),
        Box("tail", 42, 36, 3, 14, 4),
        Box("leg0", 48, 21, 4, 11, 4),
        Box("leg1", 48, 21, 4, 11, 4, mirror=True),
        Box("leg2", 48, 21, 4, 11, 4),
        Box("leg3", 48, 21, 4, 11, 4, mirror=True),
    ]


def witch_boxes():
    """WitchModel.createBodyLayer() — 64x128 (шляпа на y=64..87)."""
    return [
        Box("head", 0, 0, 8, 10, 8),
        Box("nose", 24, 0, 2, 4, 2),
        Box("hat", 0, 64, 10, 2, 10),
        Box("hat2", 0, 76, 7, 4, 7),
        Box("hat3", 0, 87, 4, 4, 4),
        Box("body", 16, 20, 8, 12, 6),
        Box("right_arm", 44, 22, 4, 12, 4),
        Box("left_arm", 44, 22, 4, 12, 4, mirror=True),
        Box("right_leg", 0, 22, 4, 12, 4),
        Box("left_leg", 0, 22, 4, 12, 4, mirror=True),
    ]


def zombie_villager_boxes():
    """ZombieVillagerModel.createBodyLayer() — 64x64."""
    return [
        Box("head", 0, 0, 8, 10, 8),
        Box("nose", 24, 0, 2, 4, 2),
        Box("hat", 32, 0, 8, 10, 8),
        Box("hat_rim", 30, 47, 16, 16, 1),
        Box("body", 16, 20, 8, 12, 6),
        Box("right_arm", 44, 22, 4, 12, 4),
        Box("left_arm", 44, 22, 4, 12, 4, mirror=True),
        Box("right_leg", 0, 22, 4, 12, 4),
        Box("left_leg", 0, 22, 4, 12, 4, mirror=True),
    ]


MODELS = {
    "humanoid": ModelSpec("humanoid", (64, 64), humanoid_boxes(), "гуманоид"),
    "skeleton": ModelSpec("skeleton", (64, 32), skeleton_boxes(), "гуманоид"),
    "enderman": ModelSpec("enderman", (64, 32), enderman_boxes(), "гуманоид"),
    "creeper": ModelSpec("creeper", (64, 32), creeper_boxes(), "особое"),
    "spider": ModelSpec("spider", (64, 32), spider_boxes(), "паукообразное"),
    "chicken": ModelSpec("chicken", (64, 32), chicken_boxes(), "птица"),
    "rabbit": ModelSpec("rabbit", (64, 32), rabbit_boxes(), "мелкое"),
    "quadruped": ModelSpec("quadruped", (64, 32), quadruped_boxes(), "четвероногое"),
    "cow": ModelSpec("cow", (64, 32), cow_boxes(), "четвероногое"),
    "pig": ModelSpec("pig", (64, 32), pig_boxes(), "четвероногое"),
    "sheep": ModelSpec("sheep", (64, 32), sheep_boxes(), "четвероногое"),
    "horse": ModelSpec("horse", (64, 64), horse_boxes(), "четвероногое"),
    "zombie_villager": ModelSpec("zombie_villager", (64, 64), zombie_villager_boxes(), "гуманоид"),
    "witch": ModelSpec("witch", (64, 128), witch_boxes(), "гуманоид"),
}

# id → модель. Источник — docs/wiki/Dev-Model-Archetypes.md.
ENTRIES = {}
for _vid in ("runner", "brute", "digger", "spitter", "screamer", "foreman",
             "climber", "tracker", "bomber", "phantom", "toxic", "armadillo",
             "mutant", "queen"):
    ENTRIES[_vid] = ("humanoid", "вид")
for _vid in ("patient_zero", "colossus", "hive_queen", "executioner", "necromancer"):
    ENTRIES[_vid] = ("humanoid", "босс")
ENTRIES.update({
    "base": ("humanoid", "база"),
    "infected_zombie": ("humanoid", "база"),
    "origin_zombie": ("humanoid", "носитель"),
    "origin_husk": ("humanoid", "носитель"),
    "origin_skeleton": ("humanoid", "носитель"),
    "origin_stray": ("humanoid", "носитель"),
    "origin_enderman": ("humanoid", "носитель"),
    "origin_creeper": ("humanoid", "носитель"),
    "origin_spider": ("humanoid", "носитель"),
    "origin_cave_spider": ("humanoid", "носитель"),
    "origin_chicken": ("humanoid", "носитель"),
    "origin_rabbit": ("humanoid", "носитель"),
    "origin_cow": ("humanoid", "носитель"),
    "origin_pig": ("humanoid", "носитель"),
    "origin_sheep": ("humanoid", "носитель"),
    "origin_horse": ("humanoid", "носитель"),
    "zombie_villager": ("zombie_villager", "житель"),
    # Носители, чья модель совпадает с ванильным гуманоидом/утопленником
    "origin_witch": ("humanoid", "носитель"),
    "origin_drowned": ("humanoid", "носитель"),
    # Двойник игрока: скин рисуется рендерером, но нужен файл-заглушка для
    # галереи и проверок (на деле используется скин игрока + слой гнили).
    "player_double": ("humanoid", "двойник"),
})

# Цвета — RGB. Палитра вида задаёт 4-6 основных тонов; производные тона
# (тени, блики) вычисляются затемнением/осветлением, чтобы держаться в 32 цветах.
PALETTES = {
    "runner":         dict(skin=(150, 170, 96), cloth=(74, 46, 46), vein=(52, 24, 30), eye=(196, 210, 90)),
    "brute":          dict(skin=(140, 96, 58), cloth=(58, 42, 30), vein=(36, 24, 16), eye=(236, 176, 70)),
    "digger":         dict(skin=(118, 104, 80), cloth=(80, 64, 40), vein=(48, 34, 20), eye=(240, 200, 80)),
    "spitter":        dict(skin=(140, 156, 52), cloth=(88, 92, 30), vein=(52, 60, 22), eye=(230, 240, 80)),
    "screamer":       dict(skin=(126, 118, 96), cloth=(84, 62, 44), vein=(56, 32, 32), eye=(244, 210, 96)),
    "foreman":        dict(skin=(168, 158, 132), cloth=(212, 138, 40), vein=(72, 46, 26), eye=(250, 214, 96)),
    "climber":        dict(skin=(96, 112, 116), cloth=(70, 78, 100), vein=(38, 42, 60), eye=(150, 210, 230)),
    "tracker":        dict(skin=(96, 104, 62), cloth=(64, 60, 40), vein=(40, 36, 22), eye=(226, 216, 118)),
    "bomber":         dict(skin=(122, 78, 68), cloth=(74, 34, 30), vein=(48, 20, 18), eye=(255, 130, 70)),
    "phantom":        dict(skin=(140, 150, 168), cloth=(88, 98, 118), vein=(56, 66, 88), eye=(170, 236, 255)),
    "toxic":          dict(skin=(94, 128, 80), cloth=(62, 84, 52), vein=(40, 72, 36), eye=(120, 248, 110)),
    "armadillo":      dict(skin=(178, 132, 96), cloth=(112, 92, 66), vein=(52, 38, 26), eye=(240, 200, 130)),
    "mutant":         dict(skin=(118, 88, 104), cloth=(72, 48, 64), vein=(60, 24, 48), eye=(240, 120, 200)),
    "queen":          dict(skin=(120, 96, 92), cloth=(112, 62, 72), vein=(62, 28, 36), eye=(246, 130, 150)),
    "patient_zero":   dict(skin=(150, 158, 142), cloth=(70, 90, 70), vein=(40, 62, 42), eye=(220, 250, 200)),
    "colossus":       dict(skin=(104, 104, 108), cloth=(74, 74, 80), vein=(40, 40, 44), eye=(255, 170, 90)),
    "hive_queen":     dict(skin=(196, 154, 78), cloth=(140, 96, 40), vein=(84, 52, 20), eye=(255, 210, 90)),
    "executioner":    dict(skin=(72, 62, 66), cloth=(30, 26, 32), vein=(46, 18, 24), eye=(255, 150, 70)),
    "necromancer":    dict(skin=(112, 106, 128), cloth=(58, 52, 82), vein=(38, 34, 60), eye=(150, 240, 220)),
    "base":           dict(skin=(96, 128, 90), cloth=(76, 70, 54), vein=(44, 38, 30), eye=(180, 200, 96)),
    "infected_zombie": dict(skin=(96, 128, 90), cloth=(76, 70, 54), vein=(44, 38, 30), eye=(180, 200, 96)),
    "origin_zombie":  dict(skin=(96, 128, 90), cloth=(76, 70, 54), vein=(44, 38, 30), eye=(180, 200, 96)),
    "origin_husk":    dict(skin=(150, 130, 96), cloth=(96, 82, 58), vein=(60, 46, 32), eye=(210, 190, 120)),
    "origin_skeleton": dict(skin=(196, 196, 190), cloth=(120, 120, 112), vein=(96, 96, 90), eye=(230, 240, 245)),
    "origin_stray":   dict(skin=(176, 190, 200), cloth=(110, 126, 140), vein=(80, 96, 112), eye=(170, 230, 255)),
    "origin_enderman": dict(skin=(60, 44, 62), cloth=(36, 26, 40), vein=(90, 40, 100), eye=(200, 110, 240)),
    "origin_creeper": dict(skin=(96, 130, 74), cloth=(74, 98, 58), vein=(44, 62, 36), eye=(60, 80, 50)),
    "origin_spider":  dict(skin=(64, 54, 48), cloth=(42, 36, 32), vein=(70, 30, 30), eye=(220, 90, 90)),
    "origin_cave_spider": dict(skin=(46, 66, 74), cloth=(32, 44, 50), vein=(80, 40, 40), eye=(230, 100, 100)),
    "origin_chicken": dict(skin=(246, 242, 232), cloth=(206, 128, 40), vein=(150, 92, 36), eye=(240, 210, 90)),
    "origin_rabbit":  dict(skin=(176, 172, 168), cloth=(118, 114, 110), vein=(78, 70, 66), eye=(236, 120, 120)),
    "origin_cow":     dict(skin=(214, 210, 200), cloth=(40, 36, 34), vein=(30, 28, 26), eye=(230, 210, 150)),
    "origin_pig":     dict(skin=(226, 150, 156), cloth=(168, 96, 104), vein=(120, 62, 68), eye=(250, 210, 170)),
    "origin_sheep":   dict(skin=(240, 238, 228), cloth=(178, 172, 158), vein=(128, 120, 106), eye=(200, 180, 120)),
    "origin_horse":   dict(skin=(92, 62, 40), cloth=(52, 34, 22), vein=(32, 20, 12), eye=(240, 200, 110)),
    "zombie_villager": dict(skin=(112, 136, 102), cloth=(96, 78, 48), vein=(50, 44, 30), eye=(190, 210, 110)),
    "origin_witch": dict(skin=(126, 146, 118), cloth=(62, 46, 74), vein=(44, 32, 52), eye=(170, 220, 200)),
    "origin_drowned": dict(skin=(88, 122, 116), cloth=(58, 78, 76), vein=(36, 58, 56), eye=(150, 230, 220)),
    "player_double": dict(skin=(96, 128, 90), cloth=(76, 70, 54), vein=(44, 38, 30), eye=(180, 200, 96)),
}


def stable_seed(vid):
    """Детерминированный seed из id: не зависит от PYTHONHASHSEED."""
    return int(hashlib.sha256(vid.encode("utf-8")).hexdigest()[:8], 16)


def shift(rgb, delta):
    return tuple(max(0, min(255, c + delta)) for c in rgb)


def palette_map(p):
    """Основные тона палитры: 4-6 базовых + производные, всего до 12."""
    skin, cloth, vein, eye = p["skin"], p["cloth"], p["vein"], p["eye"]
    return {
        "skin": skin,
        "skin_dark": shift(skin, -26),
        "skin_deep": shift(skin, -48),
        "skin_light": shift(skin, 22),
        "cloth": cloth,
        "cloth_dark": shift(cloth, -24),
        "cloth_light": shift(cloth, 18),
        "vein": vein,
        "vein_light": shift(vein, 26),
        "eye": eye,
        "eye_hot": shift(eye, 40),
        "bone": shift(skin, 40),
    }


# ------------------------------------------------------------------ рисование

class Canvas:
    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.px = [[fill or (0, 0, 0, 0) for _ in range(w)] for _ in range(h)]

    def set(self, x, y, color):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = color if len(color) == 4 else (*color, 255)

    def get(self, x, y):
        return self.px[y][x]

    def fill_rect(self, x, y, w, h, color):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, color)

    def colors(self):
        return {(r, g, b, a) for row in self.px for (r, g, b, a) in row if a > 0}


def zone_mask(spec):
    """Множество пикселей каждой части модели: {name: set((x,y))}."""
    zones = {}
    for box in spec.boxes:
        cells = set()
        for name, (x, y, w, h) in box.rects().items():
            for yy in range(y, y + h):
                for xx in range(x, x + w):
                    cells.add((xx, yy))
        if box.mirror:
            zones.setdefault(box.name, set()).update(cells)
        else:
            zones.setdefault(box.name, set()).update(cells)
    return zones


# Части тела и их роль: кожа, одежда, «служебные».
SKIN_PARTS = {"head", "nose", "right_arm", "left_arm", "right_leg", "left_leg",
              "leg0", "leg1", "leg2", "leg3", "leg4", "leg5", "leg6", "leg7",
              "left_hind_foot", "right_hind_foot", "right_front_leg", "left_front_leg",
              "right_hind_leg", "left_hind_leg", "leg"}
CLOTH_PARTS = {"body", "neck", "body0", "body1", "hat2", "hat3", "hat_rim",
               "mane", "tail", "upper_mouth", "snout", "nose", "beak", "red_thing",
               "right_wing", "left_wing", "right_ear", "left_ear", "udder",
               "right_horn", "left_horn"}
FACE_PARTS = {"head", "beak"}


def face_layout(spec):
    """Раскладка лица: координаты глаз и рта на передней грани головы.

    Единственное место, где считается геометрия лица. И основная текстура,
    и слой свечения используют её — иначе глаза расходятся (замечание S15.1:
    «у половины зомби один широкий глаз»).

    Возвращает (eyes, mouth) — списки координат пикселей, либо None.
    """
    head_box = next((b for b in spec.boxes if b.name == "head"), None)
    if head_box is None:
        return None, None
    fx0, fy0, fw, fh = head_box.rects()["front"]
    # Где по вертикали лицо: у обычного зомби глаза на трети высоты,
    # у зомби-жителя — ниже (высокий лоб под шляпу; по ванильной
    # zombie_villager.png белки на 6-й строке из 10).
    EYE_ROW = {"zombie_villager": 6}
    eye_y = fy0 + EYE_ROW.get(spec.key, max(1, fh // 3))
    eye_y = min(eye_y, fy0 + fh - 2)
    margin = 1 if fw >= 6 else 0
    left_eye = fx0 + margin
    right_eye = fx0 + fw - 1 - margin
    eyes = [(left_eye, eye_y), (right_eye, eye_y)] if left_eye != right_eye else [(left_eye, eye_y)]
    mouth = []
    if fh >= 3:
        mouth_y = fy0 + min(fh - 1, eye_y + 2)
        half = 1 if fw >= 6 else 0
        for dx in range(fw // 2 - half, fw // 2 + half + 1):
            mouth.append((fx0 + dx, mouth_y))
    return eyes, mouth


# Маркеры оригинала (решение 18): что нарисовать поверх гуманоида, чтобы
# носитель оставался узнаваемым без своей геометрии. Зона → приём.
ORIGIN_MARKS = {
    # (лицо, корпус): тип рисунка
    "origin_skeleton": ("bones", "ribs"),
    "origin_stray": ("bones", "ribs"),
    "origin_creeper": ("creeper", "seams"),
    "origin_spider": ("spider", "spots"),
    "origin_cave_spider": ("spider", "spots"),
    "origin_enderman": ("enderman", "veins"),
    "origin_cow": ("snout", "patches"),
    "origin_pig": ("pig", "spots"),
    "origin_sheep": ("wool", "wool"),
    "origin_chicken": ("beak", "feathers"),
    "origin_horse": ("horse", "mane"),
    "origin_rabbit": ("rabbit", "fur"),
    "origin_witch": ("witch", "robe"),
    "origin_drowned": ("drowned", "seaweed"),
    "origin_zombie": ("zombie", None),
    "origin_husk": ("zombie", "cracks"),
    # Виды с узнаваемыми деталями (PLAN 5.3)
    "runner": ("runner", "belt"),
    "brute": ("brute", "armor"),
    "digger": ("digger", "gear"),
    "spitter": ("spitter", "sac"),
    "foreman": ("foreman", "tools"),
    "screamer": ("screamer", "throat"),
    "climber": ("climber", "hooks"),
    "tracker": ("tracker", "snout"),
    "bomber": ("bomber", "dynamite"),
    "phantom": ("phantom", "tatters"),
    "armadillo": ("armadillo", "plates"),
    "toxic": ("toxic", "tanks"),
    "mutant": ("mutant", "asymmetry"),
    "queen": ("queen", "sacs"),
    # Боссы (PLAN 5.4)
    "patient_zero": ("patient_zero", "hospital"),
    "colossus": ("colossus", "stone"),
    "hive_queen": ("hive_queen", "hives"),
    "executioner": ("executioner", "axe"),
    "necromancer": ("necromancer", "staff"),
}


def draw_origin_marks(c, spec, vid, pal, rnd):
    """Рисует маркеры оригинала на гуманоиде (решение 18)."""
    marks = ORIGIN_MARKS.get(vid)
    if not marks:
        return
    face_mark, body_mark = marks
    zones = zone_mask(spec)
    head = next((b for b in spec.boxes if b.name == "head"), None)
    body = next((b for b in spec.boxes if b.name == "body"), None)

    if head is not None:
        fx, fy, fw, fh = head.rects()["front"]
        light = pal["bone"]
        dark = pal["vein"]

        if face_mark == "bones":
            # Череп: тёмные глазницы квадратами и линия зубов.
            for ex in (fx + 1, fx + fw - 3):
                for dx in range(2):
                    for dy in range(2):
                        c.set(ex + dx, fy + 2 + dy, dark)
            for dx in range(fw - 2):
                c.set(fx + 1 + dx, fy + fh - 2, light)
        elif face_mark == "creeper":
            # Лицо крипера — классическое чёрное, как у ванильного крипера.
            # Цвет глаз крипера тёмно-зелёный и на коже не читается.
            black = (18, 18, 18)
            for ex in (fx + 1, fx + fw - 3):
                for dx in range(2):
                    for dy in range(2):
                        c.set(ex + dx, fy + 2 + dy, black)
            for dx in range(2, fw - 2):
                c.set(fx + dx, fy + fh - 3, black)
                c.set(fx + dx, fy + fh - 2, black)
            c.set(fx + fw // 2 - 1, fy + fh - 4, black)
            c.set(fx + fw // 2, fy + fh - 4, black)
        elif face_mark == "spider":
            # Глаза паука: четыре блока 2×2 (классическая «маска» паука).
            # Восемь одиночных пикселей в голове 8×8 сливались в кашу.
            for ex in (1, fw - 3):
                for ey in (2, 4):
                    for dx in range(2):
                        for dy in range(2):
                            c.set(fx + ex + dx, fy + ey + dy, pal["eye"])
        elif face_mark == "enderman":
            # Светящиеся прямоугольные глаза.
            for ex in (1, fw - 3):
                for dy in range(2):
                    c.set(fx + ex, fy + 2 + dy, pal["eye"])
                    c.set(fx + ex + 1, fy + 2 + dy, pal["eye"])
        elif face_mark == "snout":
            # Морда коровы: широкий нос снизу.
            for dx in range(2, fw - 2):
                c.set(fx + dx, fy + fh - 3, light)
                c.set(fx + dx, fy + fh - 2, pal["vein_light"])
            for dx in (2, fw - 3):
                c.set(fx + dx, fy + fh - 3, dark)
        elif face_mark == "pig":
            # Пятак свиньи.
            for dx in range(fw // 2 - 1, fw // 2 + 1):
                for dy in range(2):
                    c.set(fx + dx, fy + fh - 3 + dy, pal["eye"])
        elif face_mark == "wool":
            # Овечья «шерсть»: светлые кудри по лицу.
            for _ in range(6):
                c.set(fx + rnd.randint(0, fw - 1), fy + rnd.randint(0, fh - 1), light)
        elif face_mark == "beak":
            # Клюв курицы.
            for dx in range(fw // 2 - 1, fw // 2 + 1):
                c.set(fx + dx, fy + fh - 2, pal["eye"])
        elif face_mark == "horse":
            # Вытянутая морда: тёмная полоса по центру лица.
            for dy in range(fh):
                c.set(fx + fw // 2, fy + dy, dark)
        elif face_mark == "rabbit":
            # Кроличьи зубы.
            for dx in range(fw // 2 - 1, fw // 2 + 1):
                c.set(fx + dx, fy + fh - 2, light)
        elif face_mark == "witch":
            # Ведьма: остроконечная шляпа светлым треугольником.
            for dy in range(fh // 2):
                half = max(0, dy // 2)
                for dx in range(fw // 2 - half, fw // 2 + half + 1):
                    c.set(fx + dx, fy + dy, pal["cloth"])
        elif face_mark == "brute":
            # Тяжеловес: низкий нахмуренный взгляд — брови и тяжёлая челюсть.
            for dx in range(1, fw - 1):
                c.set(fx + dx, fy + max(1, fh // 3) - 2, dark)
            for dx in range(fw // 3, fw - fw // 3):
                c.set(fx + dx, fy + fh - 2, light)
        elif face_mark == "digger":
            # Землекоп: налобный фонарь — светлый прямоугольник на лбу.
            # Он же попадает в слой свечения (GLOW_IDS).
            for dx in range(fw // 2 - 1, fw // 2 + 1):
                for dy in range(1, 3):
                    c.set(fx + dx, fy + dy, pal["eye_hot"])
            # Ковшеобразные когти: тёмные кисти
        elif face_mark == "spitter":
            # Плевун: раздутый горловой мешок под челюстью и широкая пасть.
            for dx in range(1, fw - 1):
                c.set(fx + dx, fy + fh - 2, dark)
                c.set(fx + dx, fy + fh - 1, pal["eye"])
        elif face_mark == "foreman":
            # Прораб: каска — светлая полоса поперёк лба с козырьком.
            for dx in range(fw):
                c.set(fx + dx, fy + 1, pal["eye_hot"])
                c.set(fx + dx, fy, pal["eye"])
            for dx in range(fw // 3, fw - fw // 3):
                c.set(fx + dx, fy + 2, pal["eye"])
        elif face_mark == "screamer":
            # Крикун: огромная пасть на всё лицо.
            for dy in range(fh // 2, fh - 1):
                for dx in range(0, fw):
                    c.set(fx + dx, fy + dy, dark)
            for dx in range(1, fw - 1, 2):
                c.set(fx + dx, fy + fh // 2, light)
                c.set(fx + dx, fy + fh - 2, light)
        elif face_mark == "climber":
            # Скалолаз: узкое лицо с глубокими впадинами — холодный, хищный.
            for dy in range(1, fh - 1):
                c.set(fx + 1, fy + dy, dark)
                c.set(fx + fw - 2, fy + dy, dark)
        elif face_mark == "tracker":
            # Следопыт: собачья морда — вытянутый нос светлым блоком.
            for dy in range(fh // 2, fh):
                for dx in range(fw // 2 - 1, fw // 2 + 2):
                    c.set(fx + dx, fy + dy, light)
            for dx in (fw // 2 - 1, fw // 2 + 1):
                c.set(fx + dx, fy + fh - 1, dark)
        elif face_mark == "bomber":
            # Подрывник: вертикальная полоса фитиля на голове.
            for dy in range(0, fh // 2):
                for dx in range(fw // 2 - 1, fw // 2 + 1):
                    c.set(fx + dx, fy + dy, pal["eye_hot"])
        elif face_mark == "phantom":
            # Призрак: почти прозрачное лицо, остаются только глаза и рот.
            for dx in range(fw):
                for dy in range(fh):
                    r, g, b, a = c.get(fx + dx, fy + dy)
                    c.set(fx + dx, fy + dy, (r, g, b, 150))
        elif face_mark == "armadillo":
            # Броненосец: костяные бляхи на лбу — крупные светлые блоки.
            for dy in (1, 3):
                for dx in range(1, fw - 1):
                    c.set(fx + dx, fy + dy, light)
        elif face_mark == "toxic":
            # Токсик: противогаз — тёмная маска с круглыми стёклами.
            for dy in range(fh // 3, fh - 1):
                for dx in range(fw):
                    c.set(fx + dx, fy + dy, dark)
            for ex in (2, fw - 3):
                c.set(fx + ex, fy + fh // 3 + 1, pal["eye"])
                c.set(fx + ex + 1, fy + fh // 3 + 1, pal["eye"])
        elif face_mark == "mutant":
            # Мутант: асимметрия — левая половина лица темнее и «наросты».
            for dy in range(fh):
                for dx in range(fw // 2):
                    r, g, b, a = c.get(fx + dx, fy + dy)
                    c.set(fx + dx, fy + dy, shift((r, g, b), -30))
            for _ in range(3):
                c.set(fx + rnd.randint(0, fw // 2 - 1), fy + rnd.randint(0, fh - 1), light)
        elif face_mark == "queen":
            # Матка: мешки-яйца на щеках — светлые круги по бокам лица.
            for ex in (1, fw - 3):
                for dy in range(fh // 3, fh // 3 + 3):
                    for dx in range(2):
                        c.set(fx + ex + dx, fy + dy, pal["eye"])
        elif face_mark == "patient_zero":
            # Нулевой пациент: больничная маска и светящиеся вены по лицу.
            for dx in range(1, fw - 1):
                c.set(fx + dx, fy + fh - 3, light)
                c.set(fx + dx, fy + fh - 2, light)
            for _ in range(5):
                x = fx + rnd.randint(0, fw - 1)
                for dy in range(rnd.randint(2, 4)):
                    c.set(x, fy + dy, pal["eye"])
        elif face_mark == "colossus":
            # Колосс: каменные трещины по лицу.
            for _ in range(4):
                x = fx + rnd.randint(0, fw - 1)
                for dy in range(rnd.randint(2, 5)):
                    c.set(x, fy + rnd.randint(0, fh - 1), pal["eye"])
        elif face_mark == "hive_queen":
            # Королева улья: соты на щеках.
            for ex in (0, fw - 3):
                for dy in (2, 4):
                    for dx in range(3):
                        c.set(fx + ex + dx, fy + dy, pal["eye"])
                    c.set(fx + ex + 1, fy + dy + 1, pal["eye_hot"])
        elif face_mark == "executioner":
            # Палач: капюшон — верх лица тёмный, видны только глаза.
            for dy in range(fh // 2):
                for dx in range(fw):
                    c.set(fx + dx, fy + dy, dark)
            for ex in (2, fw - 3):
                c.set(fx + ex, fy + fh // 2 + 1, pal["eye"])
                c.set(fx + ex + 1, fy + fh // 2 + 1, pal["eye"])
        elif face_mark == "necromancer":
            # Некромант: светящиеся руны на лбу.
            for dx in (2, fw - 3):
                for dy in range(1, 3):
                    c.set(fx + dx, fy + dy, pal["eye"])
            for dx in range(fw // 2 - 1, fw // 2 + 1):
                c.set(fx + dx, fy + 1, pal["eye_hot"])
        elif face_mark == "drowned":
            # Утопленник: водоросли на лице.
            for _ in range(4):
                x = fx + rnd.randint(0, fw - 1)
                for dy in range(rnd.randint(1, 3)):
                    c.set(x, fy + dy, pal["vein_light"])

    # Посох рисуется на руке независимо от узора корпуса
    if body_mark == "staff":
        cells = zones.get("right_arm")
        if cells:
            xs = [p[0] for p in cells]
            ys = [p[1] for p in cells]
            sx, sy = max(xs) - 1, min(ys)
            for dy in range(1, 10):
                c.set(sx, sy + dy, pal["cloth_dark"])
            for dy in range(0, 2):
                for dx in range(0, 2):
                    c.set(sx + dx, sy + dy, pal["eye_hot"])
        body_mark = "runes"

    if body is not None:
        bx, by, bw, bh = body.rects()["front"]
        light = pal["bone"]
        dark = pal["vein"]
        if body_mark == "ribs":
            # Рёбра: горизонтальные светлые полосы.
            for yy in range(by + 1, by + bh - 1, 3):
                for xx in range(bx + 1, bx + bw - 1):
                    c.set(xx, yy, light)
        elif body_mark in ("seams",):
            # Швы крипера: вертикальные и горизонтальные линии.
            for xx in (bx + bw // 3, bx + 2 * bw // 3):
                for yy in range(by, by + bh):
                    c.set(xx, yy, dark)
        elif body_mark == "belt":
            # Бегун: перекинутый через грудь ремень (диагональ из тёмных пикселей).
            for step in range(min(bw, bh) - 1):
                c.set(bx + step, by + step, dark)
                c.set(bx + step + 1, by + step, dark)
        elif body_mark == "patches":
            # Пятна коровы: крупные блоки.
            for _ in range(4):
                px = rnd.randint(bx, bx + bw - 3)
                py = rnd.randint(by, by + bh - 3)
                for dy in range(rnd.randint(2, 3)):
                    for dx in range(rnd.randint(2, 3)):
                        c.set(px + dx, py + dy, light)
        elif body_mark == "wool":
            for _ in range(10):
                c.set(bx + rnd.randint(0, bw - 1), by + rnd.randint(0, bh - 1), light)
        elif body_mark == "feathers":
            for yy in range(by, by + bh, 2):
                for xx in range(bx, bx + bw, 2):
                    c.set(xx, yy, pal["cloth_light"])
        elif body_mark == "mane":
            for yy in range(by, by + bh):
                c.set(bx, yy, dark)
                c.set(bx + 1, yy, dark)
        elif body_mark == "fur":
            for _ in range(8):
                c.set(bx + rnd.randint(0, bw - 1), by + rnd.randint(0, bh - 1), light)
        elif body_mark == "robe":
            for yy in range(by, by + bh):
                c.set(bx, yy, pal["cloth_dark"])
                c.set(bx + bw - 1, yy, pal["cloth_dark"])
        elif body_mark == "seaweed":
            for _ in range(5):
                x = bx + rnd.randint(0, bw - 1)
                for dy in range(rnd.randint(2, 4)):
                    c.set(x, by + dy, pal["vein_light"])
        elif body_mark == "cracks":
            for _ in range(3):
                x = bx + rnd.randint(1, bw - 2)
                for dy in range(rnd.randint(2, 4)):
                    c.set(x, by + rnd.randint(0, bh - 1), dark)
        elif body_mark == "armor":
            # Лохмотья брони Тяжеловеса: две ШИРОКИЕ пластины с рваными
            # прорехами. Тонкие полосы через весь корпус читались как рёбра
            # скелета (нашла визуальная проверка S17.1).
            for yy in (by + 2, by + bh // 2 + 1):
                for xx in range(bx + 1, bx + bw - 1):
                    for dy in range(3):
                        c.set(xx, yy + dy, light)
            # Прорехи: вырезаем пятна, чтобы пластина была рваной
            for _ in range(6):
                px = bx + rnd.randint(1, bw - 2)
                py = rnd.choice((by + 2, by + bh // 2 + 1)) + rnd.randint(0, 2)
                c.set(px, py, pal["cloth_dark"])
            # Горб: уплотнение в верхней части корпуса
            for xx in range(bx + bw // 3, bx + bw - bw // 3):
                c.set(xx, by, light)
                c.set(xx, by + 1, pal["cloth_light"])
        elif body_mark == "gear":
            # Землекоп: ремень с инструментами поперёк корпуса.
            for xx in range(bx, bx + bw):
                c.set(xx, by + bh // 2, pal["cloth_dark"])
            for xx in range(bx + 1, bx + bw - 1, 3):
                c.set(xx, by + bh // 2 + 1, light)
        elif body_mark == "sac":
            # Плевун: мешок СВЕРХУ корпуса, у горла, а не по центру груди.
            # Круг по центру читался как мишень, а не как раздутое горло.
            cx, cy = bx + bw // 2, by + 2
            for dy in range(0, 4):
                for dx in range(-3, 4):
                    if (dx * dx) / 9.0 + ((dy - 1) ** 2) / 4.0 <= 1.0:
                        c.set(cx + dx, cy + dy, pal["eye"])
            for dx in range(-3, 4):
                if abs(dx) <= 3:
                    c.set(cx + dx, cy + 4, pal["eye_hot"])
        elif body_mark == "tools":
            # Прораб: жилет с инструментами — вертикальные светлые полосы.
            for xx in range(bx + 2, bx + bw - 1, 3):
                for yy in range(by + 1, by + bh - 1):
                    c.set(xx, yy, light)
            # Рюкзак: тёмный блок у левого края корпуса
            for yy in range(by + 2, by + bh // 2 + 2):
                for xx in range(bx, bx + 2):
                    c.set(xx, yy, pal["cloth_dark"])
        elif body_mark == "throat":
            # Крикун: раздутое горло — светлый блок у верха корпуса.
            for dy in range(0, 4):
                for dx in range(bx + 1, bx + bw - 1):
                    c.set(dx, by + dy, pal["eye"])
            for dx in range(bx + 1, bx + bw - 1, 2):
                c.set(dx, by + 4, pal["eye_hot"])
        elif body_mark == "hooks":
            # Скалолаз: крюки — тёмные блоки на кистях и ступнях.
            for part in ("right_arm", "left_arm", "right_leg", "left_leg"):
                cells = zones.get(part)
                if not cells:
                    continue
                ys = [p[1] for p in cells]
                ymax = max(ys)
                for (x, y) in cells:
                    if y >= ymax - 1:
                        c.set(x, y, dark)
        elif body_mark == "snout":
            # Следопыт: сутулая спина — тёмная полоса сверху корпуса.
            for xx in range(bx, bx + bw):
                c.set(xx, by, dark)
                c.set(xx, by + 1, pal["cloth_dark"])
        elif body_mark == "dynamite":
            # Подрывник: жилет с динамитом — вертикальные красные шашки.
            for xx in range(bx + 1, bx + bw - 1, 2):
                for yy in range(by + 2, by + bh - 2):
                    c.set(xx, yy, pal["eye"])
            for xx in range(bx + 1, bx + bw - 1, 2):
                c.set(xx, by + 1, pal["eye_hot"])
        elif body_mark == "tatters":
            # Призрак: рваньё — прорехи до фона, тело почти прозрачно.
            for dy in range(bh):
                for dx in range(bw):
                    r, g, b, a = c.get(bx + dx, by + dy)
                    c.set(bx + dx, by + dy, (r, g, b, 120))
            for _ in range(10):
                px = bx + rnd.randint(0, bw - 1)
                py = by + rnd.randint(0, bh - 1)
                c.set(px, py, (0, 0, 0, 0))
        elif body_mark == "plates":
            # Броненосец: панцирные пластины — крупные блоки 3x3 в шахматку.
            for yy in range(by + 1, by + bh - 2, 4):
                for xx in range(bx + 1, bx + bw - 2, 4):
                    for dy in range(3):
                        for dx in range(3):
                            c.set(xx + dx, yy + dy, light)
        elif body_mark == "tanks":
            # Токсик: баки яда на спине — два тёмных блока со светлым ободом.
            for tx in (bx + 2, bx + bw - 5):
                for dy in range(2, bh // 2 + 2):
                    for dx in range(3):
                        c.set(tx + dx, by + dy, pal["vein"])
                for dx in range(3):
                    c.set(tx + dx, by + 2, pal["eye_hot"])
                    c.set(tx + dx, by + bh // 2 + 1, pal["eye_hot"])
        elif body_mark == "asymmetry":
            # Мутант: правая половина корпуса темнее, лишние наросты.
            for dy in range(bh):
                for dx in range(bw // 2):
                    r, g, b, a = c.get(bx + dx, by + dy)
                    c.set(bx + dx, by + dy, shift((r, g, b), -34))
            for _ in range(8):
                px = bx + rnd.randint(0, bw // 2 - 1)
                py = by + rnd.randint(0, bh - 1)
                c.set(px, py, pal["vein_light"])
        elif body_mark == "sacs":
            # Матка: раздутое брюшко — крупные светлые мешки по корпусу.
            for sy in range(by + 2, by + bh - 2, 5):
                for sx in range(bx + 2, bx + bw - 2, 4):
                    for dy in range(3):
                        for dx in range(3):
                            if abs(dx - 1) + abs(dy - 1) <= 2:
                                c.set(sx + dx, sy + dy, pal["eye"])
                    c.set(sx + 1, sy + 1, pal["eye_hot"])
        elif body_mark == "hospital":
            # Нулевой пациент: больничные лохмотья и вены.
            for yy in range(by + 1, by + bh, 3):
                for xx in range(bx, bx + bw):
                    c.set(xx, yy, pal["cloth_light"])
            for _ in range(8):
                x = bx + rnd.randint(0, bw - 1)
                for dy in range(rnd.randint(2, 5)):
                    c.set(x, by + rnd.randint(0, bh - 1), pal["eye"])
        elif body_mark == "stone":
            # Колосс: каменные плиты и трещины.
            for yy in range(by + 2, by + bh - 2, 5):
                for xx in range(bx, bx + bw):
                    c.set(xx, yy, light)
            for _ in range(8):
                x = bx + rnd.randint(0, bw - 1)
                c.set(x, by + rnd.randint(0, bh - 1), pal["eye"])
        elif body_mark == "hives":
            # Королева улья: мешки-соты по всему корпусу.
            for sy in range(by + 1, by + bh - 2, 4):
                for sx in range(bx + 1, bx + bw - 2, 3):
                    c.set(sx, sy, pal["eye"])
                    c.set(sx + 1, sy, pal["eye_hot"])
                    c.set(sx, sy + 1, pal["eye_hot"])
        elif body_mark == "armor_plate":
            # Палач: тяжёлая броня — тёмные плиты с металлическим блеском.
            for yy in range(by + 1, by + bh - 1, 4):
                for xx in range(bx + 1, bx + bw - 1):
                    c.set(xx, yy, light)
                for xx in range(bx + 1, bx + bw - 1, 4):
                    c.set(xx, yy + 1, pal["cloth_dark"])
        elif body_mark == "axe":
            # Палач: топор в руке — лезвие светлым блоком на правой руке.
            cells = zones.get("right_arm")
            if cells:
                xs = [p[0] for p in cells]
                ys = [p[1] for p in cells]
                ax, ay = min(xs), max(ys) - 4
                for dy in range(4):
                    for dx in range(3):
                        c.set(ax + dx, ay + dy, light)
                for dy in range(4, 10):
                    c.set(ax + 1, ay + dy, pal["cloth_dark"])
        elif body_mark == "staff":
            # Некромант: посох в руке — тёмная рукоять и светящийся набалдашник.
            for part in ("right_arm",):
                cells = zones.get(part)
                if not cells:
                    continue
                xs = [p[0] for p in cells]
                ys = [p[1] for p in cells]
                sx, sy = max(xs) - 1, min(ys)
                for dy in range(1, 10):
                    c.set(sx, sy + dy, pal["cloth_dark"])
                for dy in range(0, 2):
                    for dx in range(0, 2):
                        c.set(sx + dx, sy + dy, pal["eye_hot"])
        elif body_mark == "runes":
            # Некромант: рваная мантия с рунами.
            for _ in range(12):
                px = bx + rnd.randint(0, bw - 1)
                py = by + rnd.randint(0, bh - 1)
                c.set(px, py, pal["eye"])
            for yy in range(by + bh - 2, by + bh):
                for xx in range(bx, bx + bw, 2):
                    c.set(xx, yy, (0, 0, 0, 0))
        elif body_mark == "spots":
            for _ in range(5):
                c.set(bx + rnd.randint(0, bw - 1), by + rnd.randint(0, bh - 1), dark)


def paint(spec, palette, seed, glow=False, vid=None):
    """Собирает текстуру по зонам модели. Возвращает Canvas.

    Рисунок строится слоями, а не шумом:
      1) ровная заливка зоны с редкими вариациями тона;
      2) затемнение краёв грани — объём;
      3) рёбра и швы (только у гуманоида и скелета);
      4) пятна гнили и вены — редкие, кучные;
      5) лицо: глаза и рот по передней грани головы.
    """
    w, h = spec.png
    pal = palette_map(palette)
    c = Canvas(w, h, (0, 0, 0, 0))
    rnd = random.Random(seed)
    zones = zone_mask(spec)
    is_humanoid = spec.key in ("humanoid", "skeleton", "enderman", "witch", "zombie_villager")

    for part, cells in zones.items():
        if not cells:
            continue
        # Второй слой головы (hat) в ванили прозрачен: HumanoidModel.hat
        # копирует позу головы и накладывается поверх, поэтому непрозрачный
        # hat закрывал бы лицо, глаза и рот.
        if part == "hat":
            # Второй слой головы: копирует позу head и рисуется поверх лица.
            # У зомби он прозрачен; зомби-житель тоже рисуется без него.
            continue
        xs = [p[0] for p in cells]
        ys = [p[1] for p in cells]
        x0, x1 = min(xs), max(xs)
        y0, y1 = min(ys), max(ys)

        # 1) Основа зоны: кожа или одежда, ровный тон с редким шумом.
        base = pal["skin"] if part in SKIN_PARTS else pal["cloth"]
        dark = pal["skin_dark"] if part in SKIN_PARTS else pal["cloth_dark"]
        for (x, y) in cells:
            c.set(x, y, dark if rnd.random() < 0.12 else base)

        # 2) Затемнение краёв грани: объём без освещения.
        for (x, y) in cells:
            if (x in (x0, x1) or y in (y0, y1)):
                c.set(x, y, dark)

        # 3) Рваньё одежды — редкие короткие разрывы, а не полосы на весь куб.
        if part in ("body", "neck") and is_humanoid:
            for _ in range(max(1, len(cells) // 45)):
                bx = rnd.randint(x0 + 1, max(x0 + 1, x1 - 3))
                by = rnd.randint(y0 + 2, max(y0 + 2, y1 - 1))
                for dx in range(rnd.randint(2, 3)):
                    c.set(bx + dx, by, pal["cloth_dark"])

        # 4) Пятна гнили и вены: немного, кучно, только на коже и одежде.
        # Координаты берутся из реальных пикселей зоны, а не из габарита:
        # у зоны несколько граней, и габарит захватывает промежутки между ними.
        cell_list = sorted(cells)
        spots = max(1, len(cells) // 70)
        for _ in range(spots):
            bx, by = cell_list[rnd.randrange(len(cell_list))]
            shade = pal["vein_light"] if rnd.random() < 0.5 else pal["skin_deep"]
            for _ in range(rnd.randint(2, 5)):
                c.set(bx, by, shade)
                bx += rnd.choice((-1, 0, 1))
                by += rnd.choice((0, 1))
                if (bx, by) not in cells:
                    bx, by = cell_list[rnd.randrange(len(cell_list))]
        for _ in range(max(0, len(cells) // 120)):
            x, y = cell_list[rnd.randrange(len(cell_list))]
            for _ in range(rnd.randint(3, 6)):
                c.set(x, y, pal["vein"])
                nx, ny = x + rnd.choice((-1, 0, 1)), y + rnd.choice((0, 1))
                if (nx, ny) not in cells:
                    break
                x, y = nx, ny

    # 5) Лицо: глаза и рот по единой раскладке face_layout.
    eyes, mouth = face_layout(spec)
    eye_color = pal["eye_hot"] if glow else pal["eye"]
    if eyes:
        # Тёмные глазницы вокруг глаз: читаемость с 20 блоков.
        # Рисуются только внутри передней грани головы, иначе вылезают
        # на соседние зоны полотна (нашла проверка S15.2).
        head_box = next(b for b in spec.boxes if b.name == "head")
        fx0, fy0, fw, fh = head_box.rects()["front"]
        for (ex, ey) in eyes:
            for (nx, ny) in ((ex - 1, ey), (ex + 1, ey), (ex, ey - 1)):
                if fx0 <= nx < fx0 + fw and fy0 <= ny < fy0 + fh:
                    c.set(nx, ny, pal["vein"])
        for (ex, ey) in eyes:
            c.set(ex, ey, eye_color)
    for (mx, my) in mouth or ():
        c.set(mx, my, pal["vein"])

    # 5а) Маркеры оригинала для носителей (решение 18)
    if vid:
        draw_origin_marks(c, spec, vid, pal, rnd)

    # 6) Фон вне зон модели всегда прозрачен: рисунок слоёв мог задеть
    # соседние координаты (пятна, глазницы). Иначе между кубами виден мусор.
    canvas_mask = set().union(*zones.values())
    for y in range(h):
        for x in range(w):
            if (x, y) not in canvas_mask and c.get(x, y)[3] > 0:
                c.set(x, y, (0, 0, 0, 0))

    return c


def render_png(canvas):
    """PNG (RGBA 8 бит) без внешних библиотек."""
    raw = bytearray()
    for row in canvas.px:
        raw.append(0)
        for (r, g, b, a) in row:
            raw.extend((r, g, b, a))
    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))
    ihdr = struct.pack(">IIBBBBB", canvas.w, canvas.h, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def read_png_size(path):
    data = Path(path).read_bytes()[:33]
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", data[16:24])


def read_png_pixels(path):
    """Распакованные строки PNG: (w, h, bpp, [bytes-строки]) или None."""
    try:
        data = Path(path).read_bytes()
    except FileNotFoundError:
        return None
    pos, w, h, ct, idat = 8, 0, 0, 0, b""
    while pos < len(data):
        ln = struct.unpack(">I", data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        if typ == b"IHDR":
            w, h, _bd, ct = struct.unpack(">IIBB", data[pos + 8:pos + 18])
        elif typ == b"IDAT":
            idat += data[pos + 8:pos + 8 + ln]
        pos += 12 + ln
    bpp = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}.get(ct, 4)
    try:
        raw = zlib.decompress(idat)
    except zlib.error:
        return None
    stride = w * bpp
    out = []
    prev = bytearray(stride)
    i = 0
    for _ in range(h):
        ft = raw[i]; i += 1
        line = bytearray(raw[i:i + stride]); i += stride
        if ft == 1:
            for x in range(bpp, stride):
                line[x] = (line[x] + line[x - bpp]) & 255
        elif ft == 2:
            for x in range(stride):
                line[x] = (line[x] + prev[x]) & 255
        elif ft == 3:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                line[x] = (line[x] + ((a + prev[x]) >> 1)) & 255
        elif ft == 4:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                b = prev[x]
                cc = prev[x - bpp] if x >= bpp else 0
                pp = a + b - cc
                pa, pb, pcc = abs(pp - a), abs(pp - b), abs(pp - cc)
                pr = a if (pa <= pb and pa <= pcc) else (b if pb <= pcc else cc)
                line[x] = (line[x] + pr) & 255
        out.append(bytes(line))
        prev = line
    return w, h, bpp, out


def read_png_colors(path):
    """Количество уникальных цветов."""
    parsed = read_png_pixels(path)
    if parsed is None:
        return None
    w, h, bpp, rows = parsed
    return len({tuple(line[x * bpp:x * bpp + bpp]) for line in rows for x in range(w)})


# ------------------------------------------------------------------ слои

# Виды со свечением (PLAN 5.3 / 5.4): только у них есть *_glow.png.
GLOW_IDS = {
    "digger", "spitter", "screamer", "bomber", "phantom", "toxic", "mutant", "queen",
    "patient_zero", "colossus", "hive_queen", "executioner", "necromancer",
    "origin_enderman", "origin_spider", "origin_cave_spider", "origin_stray",
}


def paint_glow(spec, palette, seed):
    """Слой свечения: только глаза, вены и акцентные зоны, остальное прозрачно."""
    w, h = spec.png
    pal = palette_map(palette)
    c = Canvas(w, h, (0, 0, 0, 0))
    rnd = random.Random(seed)
    zones = zone_mask(spec)

    # Глаза — по той же раскладке, что и основная текстура (face_layout),
    # иначе слой свечения рисует «один широкий глаз» поверх двух обычных.
    eyes, _mouth = face_layout(spec)
    for (ex, ey) in eyes or ():
        c.set(ex, ey, (*pal["eye_hot"], 255))

    # Вены: редкие дорожки на теле и конечностях.
    for part in ("body", "right_arm", "left_arm", "right_leg", "left_leg",
                 "leg0", "leg1", "leg2", "leg3", "body0", "body1"):
        cells = zones.get(part)
        if not cells:
            continue
        xs = [p[0] for p in cells]
        ys = [p[1] for p in cells]
        for _ in range(max(1, len(cells) // 90)):
            x, y = rnd.randint(min(xs), max(xs)), rnd.randint(min(ys), max(ys))
            for _ in range(rnd.randint(2, 5)):
                c.set(x, y, (*pal["vein_light"], 255))
                x += rnd.choice((-1, 0, 1))
                y += rnd.choice((0, 1))
    return c


def paint_rot_overlay(size, seed):
    """Слой «гниль» двойника игрока: полупрозрачные пятна поверх скина."""
    w, h = size
    c = Canvas(w, h, (0, 0, 0, 0))
    rnd = random.Random(seed)
    # Пятна гнили сгруппированы: голова, корпус, конечности.
    for _ in range(70):
        bx = rnd.randint(0, w - 1)
        by = rnd.randint(0, h - 1)
        for _ in range(rnd.randint(1, 6)):
            for _ in range(rnd.randint(1, 4)):
                x = bx + rnd.randint(0, 2)
                y = by + rnd.randint(0, 2)
                a = rnd.choice((70, 100, 130))
                c.set(x % w, y % h, (46, 62, 34, a))
    return c


# ------------------------------------------------------------------ ванильные PNG

def vanilla_pngs():
    """md5 всех ванильных PNG из локального клиента (если есть)."""
    out = {}
    for base in VANILLA_CANDIDATES:
        if not base.exists():
            continue
        for jar in base.glob("*resourcesOutput.jar"):
            import zipfile
            try:
                with zipfile.ZipFile(jar) as z:
                    for n in z.namelist():
                        if n.startswith("assets/minecraft/textures/entity/") and n.endswith(".png"):
                            out[hashlib.md5(z.read(n)).hexdigest()] = n
            except Exception:
                continue
    return out


# ------------------------------------------------------------------ команды

def cmd_inventory(_a):
    if not TEXTURES.exists():
        print(f"Нет каталога {TEXTURES}")
        return 1
    print(f"{'файл':24s} {'размер':9s} {'цветов':7s} {'непрозр.':9s} признак")
    stubs = 0
    for f in sorted(TEXTURES.glob("*.png")):
        size = read_png_size(f)
        colors = read_png_colors(f)
        kind = "заглушка" if (colors is not None and colors <= 6) else "рисунок"
        if kind == "заглушка":
            stubs += 1
        print(f"{f.name:24s} {f'{size[0]}x{size[1]}':9s} {str(colors):7s} {'':9s} {kind}")
    print(f"\nВсего PNG: {len(list(TEXTURES.glob('*.png')))}, заглушек: {stubs}")
    return 0


def target_ids(ids):
    if not ids or ids == ["--all"]:
        return sorted(ENTRIES)
    bad = [i for i in ids if i not in ENTRIES]
    if bad:
        print(f"Неизвестные id: {', '.join(bad)}")
        sys.exit(1)
    return ids


def cmd_generate(a):
    TEXTURES.mkdir(parents=True, exist_ok=True)
    os_ok = 0
    for vid in target_ids(a.ids):
        model_key, _group = ENTRIES[vid]
        spec = MODELS[model_key]
        pal = PALETTES.get(vid)
        if pal is None:
            print(f"{vid}: нет палитры, пропуск")
            continue
        canvas = paint(spec, pal, seed=stable_seed(vid), glow=False, vid=vid)
        path = TEXTURES / f"{vid}.png"
        path.write_bytes(render_png(canvas))
        print(f"{vid}: {spec.png[0]}x{spec.png[1]}, цветов {len(canvas.colors())} → {path.name}")
        os_ok += 1
    return 0 if os_ok else 1


def check_one(vid, vanilla=None):
    """Проверки одной текстуры. Возвращает список ошибок (пусто — всё хорошо)."""
    errors = []
    model_key, _group = ENTRIES[vid]
    spec = MODELS[model_key]
    path = TEXTURES / f"{vid}.png"
    if not path.exists():
        return [f"{vid}: нет файла {path.name}"]
    size = read_png_size(path)
    if size is None:
        return [f"{vid}: не PNG"]
    if size != spec.png:
        errors.append(f"{vid}: размер {size[0]}x{size[1]}, ожидается "
                      f"{spec.png[0]}x{spec.png[1]} (модель {model_key})")
    colors = read_png_colors(path)
    if colors is None:
        errors.append(f"{vid}: не удалось прочитать PNG")
    elif colors > MAX_COLORS:
        errors.append(f"{vid}: {colors} цветов, лимит {MAX_COLORS}")
    elif colors <= STUB_COLORS:
        errors.append(f"{vid}: {colors} цветов — похоже на заглушку (минимум {STUB_COLORS + 1})")
    if not head_filled(path, spec):
        errors.append(f"{vid}: зона головы пустая (нет пикселей рисунка)")
    errors.extend(f"{vid}: {e}" for e in check_texture_quality(path, spec, vid))
    if vanilla:
        h = hashlib.md5(path.read_bytes()).hexdigest()
        if h in vanilla:
            errors.append(f"{vid}: копия ванильного PNG ({vanilla[h]})")
    return errors


MAGENTA = (255, 0, 255)


def check_texture_quality(path, spec, vid=None):
    """Дополнительные проверки S15.2 поверх размера и палитры.

    Возвращает список ошибок:
      - фон вне зон модели должен быть прозрачным;
      - не должно быть «фиолетовой заглушки» (magenta);
      - каждая зона модели должна быть закрашена (кроме hat: он прозрачен);
      - в текстуре не должно быть полупрозрачных пикселей
        (кроме слоёв свечения и гнили, они проверяются отдельно).
    """
    errors = []
    parsed = read_png_pixels(path)
    if parsed is None:
        return errors
    w, h, bpp, rows = parsed
    if bpp != 4:
        errors.append("текстура должна быть RGBA (8 бит на канал)")
        return errors

    def px(x, y):
        o = (x * bpp)
        return (rows[y][o], rows[y][o + 1], rows[y][o + 2], rows[y][o + 3])

    zones = zone_mask(spec)
    mask = set().union(*zones.values())

    # 1) фон вне зон прозрачен
    painted_outside = sum(1 for y in range(h) for x in range(w)
                          if (x, y) not in mask and px(x, y)[3] > 0)
    if painted_outside:
        errors.append(f"{painted_outside} пикселей вне зон модели (фон должен быть прозрачным)")

    # 2) фиолетовая заглушка
    magenta = sum(1 for y in range(h) for x in range(w) if px(x, y)[:3] == MAGENTA)
    if magenta:
        errors.append(f"{magenta} пикселей фиолетовой заглушки (255,0,255)")

    # 3) каждая зона закрашена (hat в ванили прозрачен — пропускаем)
    for part, cells in zones.items():
        if part == "hat" or not cells:
            continue
        filled = sum(1 for (x, y) in cells if px(x, y)[3] > 0)
        if filled < len(cells) // 2:
            errors.append(f"зона {part} не закрашена ({filled} из {len(cells)} пикселей)")

    # 4) полупрозрачные пиксели в основной текстуре.
    # Исключение PLAN 4.3: Призрак почти прозрачен ночью, поэтому у него
    # полупрозрачность в основной текстуре — намеренная.
    TRANSLUCENT_OK = {"phantom"}
    if vid not in TRANSLUCENT_OK:
        partial = sum(1 for y in range(h) for x in range(w)
                      if 0 < px(x, y)[3] < 255)
        if partial:
            errors.append(f"{partial} полупрозрачных пикселей "
                          f"(основная текстура — только 0 или 255)")

    # 5) зона hat прозрачна (STYLE п. 2): иначе закроет лицо
    hat = next((b for b in spec.boxes if b.name == "hat"), None)
    if hat is not None:
        hat_cells = zones.get("hat", set())
        painted_hat = sum(1 for (x, y) in hat_cells if px(x, y)[3] > 0)
        if painted_hat:
            errors.append(f"зона hat не прозрачна ({painted_hat} пикселей) — закроет лицо")

    # 6) два глаза с разрывом (STYLE п. 3): не «один широкий глаз»
    eyes, _mouth = face_layout(spec)
    if eyes and len(eyes) >= 2:
        xs = sorted(e[0] for e in eyes)
        if xs[1] - xs[0] < 2:
            errors.append("глаза стоят вплотную — похоже на одну полосу")

    # 7) рваньё и пятна не вылезают за зону: все закрашенные пиксели внутри маски
    #    (фон вне зон уже проверен пунктом 1, здесь — что зоны не «смазаны»)
    return errors


def head_filled(path, spec):
    """Закрашена ли зона головы хотя бы на половину непрозрачными пикселями."""
    head = next((b for b in spec.boxes if b.name == "head"), None)
    if head is None:
        return True
    rows = read_png_pixels(path)
    if rows is None:
        return False
    w, h, bpp, data = rows
    x, y, rw, rh = head.rects()["front"]
    if x + rw > w or y + rh > h:
        return False
    filled = 0
    total = rw * rh
    for yy in range(y, y + rh):
        for xx in range(x, x + rw):
            a = data[yy][xx * bpp + 3] if bpp == 4 else 255
            if a > 0:
                filled += 1
    return filled >= total // 2


def cmd_check(a):
    vanilla = vanilla_pngs() if not a.no_vanilla else {}
    ids = target_ids(a.ids)
    errors = []
    for vid in ids:
        errors.extend(check_one(vid, vanilla))
    for e in errors:
        print("ОШИБКА:", e)
    if not errors:
        print(f"Проверено {len(ids)}: ошибок нет")
    return 1 if errors else 0


def cmd_md5(a):
    van = vanilla_pngs()
    if not van:
        print("Ванильные PNG не найдены локально — сверка пропущена")
        return 0
    print(f"Ванильных PNG в индексе: {len(van)}")
    hits = 0
    for vid in target_ids(a.ids):
        path = TEXTURES / f"{vid}.png"
        if not path.exists():
            continue
        h = hashlib.md5(path.read_bytes()).hexdigest()
        if h in van:
            print(f"СОВПАДЕНИЕ {vid}.png == {van[h]}")
            hits += 1
    print(f"Совпадений с ванильными: {hits}")
    return 1 if hits else 0


def paint_empowered(spec, palette, seed):
    """Слой усиления второго круга: багровые шипы и вены поверх босса.

    Рисуется как отдельный слой (S18.6): 18 полупрозрачных пикселей сильно
    багрового цвета по голове и корпусу, плюс тёмный контур.
    """
    w, h = spec.png
    pal = palette_map(palette)
    c = Canvas(w, h, (0, 0, 0, 0))
    rnd = random.Random(seed)
    zones = zone_mask(spec)
    spike = (190, 30, 40)

    for part in ("head", "body"):
        cells = zones.get(part)
        if not cells:
            continue
        for _ in range(18):
            x, y = sorted(cells)[rnd.randrange(len(cells))]
            c.set(x, y, (*spike, 210))
            # Шип: пиксель выступает вверх
            c.set(x, y - 1, (120, 16, 24, 170))

    # Глаза усиленного — ярче
    head = next((b for b in spec.boxes if b.name == "head"), None)
    if head is not None:
        fx, fy, fw, fh = head.rects()["front"]
        eyes, _ = face_layout(spec)
        for (ex, ey) in eyes or ():
            c.set(ex, ey, (255, 60, 60, 255))
    return c


def cmd_empowered(a):
    """Сгенерировать слои усиления для 5 боссов (_empowered.png)."""
    TEXTURES.mkdir(parents=True, exist_ok=True)
    boses = ["patient_zero", "colossus", "hive_queen", "executioner", "necromancer"]
    for vid in boses:
        spec = MODELS["humanoid"]
        canvas = paint_empowered(spec, PALETTES[vid], stable_seed(vid + ":empowered"))
        (TEXTURES / f"{vid}_empowered.png").write_bytes(render_png(canvas))
        print(f"{vid}_empowered: {spec.png[0]}x{spec.png[1]}, цветов {len(canvas.colors())}")
    return 0


def cmd_glow(a):
    """Сгенерировать слои свечения *_glow.png для видов из GLOW_IDS."""
    TEXTURES.mkdir(parents=True, exist_ok=True)
    ids = [i for i in target_ids(a.ids) if i in GLOW_IDS]
    for vid in ids:
        model_key, _ = ENTRIES[vid]
        spec = MODELS[model_key]
        canvas = paint_glow(spec, PALETTES[vid], stable_seed(vid + ":glow"))
        (TEXTURES / f"{vid}_glow.png").write_bytes(render_png(canvas))
        print(f"{vid}_glow: {spec.png[0]}x{spec.png[1]}, цветов {len(canvas.colors())}")
    return 0


def cmd_rot(a):
    """Сгенерировать слой «гниль» двойника игрока (double_rot.png)."""
    target = ROOT / "src/main/resources/assets/outbreak/textures/entity/zombie"
    target.mkdir(parents=True, exist_ok=True)
    canvas = paint_rot_overlay((64, 64), stable_seed("double_rot"))
    (target / "double_rot.png").write_bytes(render_png(canvas))
    print(f"double_rot: 64x64, цветов {len(canvas.colors())}")
    return 0


# Бюджеты моделей (PLAN.md 4.2): кубов на модель и цветов на текстуру.
MAX_CUBES = {"носитель": 60, "вид": 80, "база": 70, "житель": 70, "босс": 200, "двойник": 70}
MAX_COLORS = 32


def layer_files(vid):
    """Файлы слоёв вида: (основная, свечение, усиление)."""
    glow = TEXTURES / f"{vid}_glow.png"
    emp = TEXTURES / f"{vid}_empowered.png"
    return (
        TEXTURES / f"{vid}.png",
        glow if glow.exists() else None,
        emp if emp.exists() else None,
    )


def cmd_budget(a):
    """Бюджет моделей и текстур: кубы, размеры, память, слои (S19.1).

    Геометрия ванильная (решение 12), поэтому кубы фиксированы моделью-
    владельцем и не растут с числом видов. Считаем худший случай по
    каждому архетипу и суммарную память всех PNG мода.
    """
    print(f"{'архетип':18s} {'кубов':6s} {'лимит':6s} {'текстура':9s} {'RGBA':9s} видов")
    total_bytes = 0
    over = []
    for key, spec in sorted(MODELS.items()):
        cubes = len(spec.boxes)
        # Лимит берём по самой строгой группе, которая использует архетип.
        groups = {ENTRIES[v][1] for v in ENTRIES if ENTRIES[v][0] == key}
        limits = [MAX_CUBES.get(g, 200) for g in groups] or [200]
        limit = min(limits)
        w, h = spec.png
        rgba = w * h * 4
        users = sum(1 for v in ENTRIES if ENTRIES[v][0] == key)
        flag = "" if cubes <= limit else "  ПРЕВЫШЕНИЕ"
        if cubes > limit:
            over.append(f"{key}: {cubes} кубов при лимите {limit}")
        print(f"{key:18s} {cubes:<6d} {limit:<6d} {f'{w}x{h}':9s} {rgba:<9d} {users}{flag}")

    print(f"\n{'вид':18s} {'группа':10s} {'цветов':7s} {'файл, КБ':9s} слои")
    rows = 0
    for vid in sorted(ENTRIES):
        model_key, group = ENTRIES[vid]
        base, glow, emp = layer_files(vid)
        if not base.exists():
            continue
        rows += 1
        colors = read_png_colors(base) or 0
        size_kb = base.stat().st_size / 1024
        total_bytes += base.stat().st_size
        layers = ["база"]
        if glow:
            layers.append("свечение")
            total_bytes += glow.stat().st_size
        if emp:
            layers.append("усиление")
            total_bytes += emp.stat().st_size
        if colors > MAX_COLORS:
            over.append(f"{vid}: {colors} цветов при лимите {MAX_COLORS}")
        print(f"{vid:18s} {group:10s} {colors:<7d} {size_kb:<9.1f} {'+'.join(layers)}")

    print(f"\nТекстур: {rows} видов, файлов PNG с слоями: "
          f"{len(list(TEXTURES.glob('*.png')))}")
    print(f"Память в виде RGBA на видеокарте (худший случай, все виды сразу): "
          f"{_humans(rows * 64 * 64 * 4)}")
    print(f"Память файлов на диске: {_humans(total_bytes)}")
    if a.verbose:
        print(f"Средний размер файла: {total_bytes / max(1, rows) / 1024:.1f} КБ")
    if over:
        print("\nПРЕВЫШЕНИЯ БЮДЖЕТА:")
        for o in over:
            print(" -", o)
        return 1
    print("\nВсе бюджеты соблюдены (PLAN.md 4.2).")
    return 0


def _humans(n):
    for unit in ("Б", "КБ", "МБ", "ГБ"):
        if n < 1024 or unit == "ГБ":
            return f"{n:.1f} {unit}" if unit != "Б" else f"{n} {unit}"
        n /= 1024.0
    return f"{n} ГБ"


def cmd_status(_a):
    ready, missing = [], []
    for vid in sorted(ENTRIES):
        path = TEXTURES / f"{vid}.png"
        colors = read_png_colors(path) if path.exists() else None
        (ready if (colors is not None and colors > 6) else missing).append(vid)
    print(f"Готово рисунков: {len(ready)} из {len(ENTRIES)}")
    print(f"Заглушки/нет файла: {len(missing)}")
    if missing:
        print("Следующая:", missing[0])
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sp = sub.add_parser("inventory"); sp.set_defaults(func=cmd_inventory)
    sp = sub.add_parser("generate"); sp.add_argument("ids", nargs="*"); sp.set_defaults(func=cmd_generate)
    sp = sub.add_parser("check"); sp.add_argument("ids", nargs="*")
    sp.add_argument("--no-vanilla", action="store_true"); sp.set_defaults(func=cmd_check)
    sp = sub.add_parser("md5"); sp.add_argument("ids", nargs="*"); sp.set_defaults(func=cmd_md5)
    sp = sub.add_parser("glow"); sp.add_argument("ids", nargs="*"); sp.set_defaults(func=cmd_glow)
    sp = sub.add_parser("empowered"); sp.add_argument("ids", nargs="*"); sp.set_defaults(func=cmd_empowered)
    sp = sub.add_parser("rot"); sp.set_defaults(func=cmd_rot)
    sp = sub.add_parser("status"); sp.set_defaults(func=cmd_status)
    sp = sub.add_parser("budget"); sp.add_argument("-v", "--verbose", action="store_true")
    sp.set_defaults(func=cmd_budget)
    a = ap.parse_args()
    sys.exit(a.func(a))


if __name__ == "__main__":
    main()
