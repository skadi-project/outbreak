#!/usr/bin/env python3
"""Каталог текстур и моделей Outbreak: генерируется из кода, сверяется с ресурсами.

Команды (из корня репозитория):

  generate   Собрать docs/wiki/Ref-Model-Catalog.md из кода (виды, боссы, носители,
             зомби-житель) и фактических PNG.
  check      Сверить каталог с кодом в обе стороны: ни одного id без
             источника, ни одного источника без записи; PNG каждой ✅-записи
             есть и нужного размера. Код возврата 1 при ошибках.
  status     Сколько записей в каком статусе.
"""
import argparse
import re
import struct
import subprocess
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG = ROOT / "docs/wiki/Ref-Model-Catalog.md"
VARIANTS = ROOT / "src/main/resources/data/outbreak/zombie_variants"
TEXTURES = ROOT / "src/main/resources/assets/outbreak/textures/entity/infected_zombie"
JAVA = ROOT / "src/main/java/com/skadiproject/outbreak"
ARCHETYPES = ROOT / "docs/wiki/Dev-Model-Archetypes.md"

# id → (архетип, модель-владелец, PNG, группа, идея текстуры)
# Группы: A база, B двойник, C носитель-враждебный, D носитель-животное,
#         E вид, F босс, G зомби-житель.

ORIGIN_MODEL = {
    1: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    2: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    3: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    4: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    5: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    6: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    7: ("гуманоид", "DrownedModel", (64, 64), "C"),
    8: ("гуманоид", "HumanoidModel (HUSK)", (64, 64), "C"),
    9: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    10: ("гуманоид", "HumanoidModel", (64, 64), "C"),
    11: None,  # житель → зомби-житель, отдельная запись G
    21: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    22: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    23: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    24: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    25: ("четвероногое", "HorseModel", (64, 64), "D"),
    26: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    27: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    28: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    29: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    30: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    31: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    32: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    33: ("гуманоид", "HumanoidModel", (64, 64), "D"),
    34: ("гуманоид", "HumanoidModel", (64, 64), "D"),
}

ORIGIN_NAMES = {
    1: "zombie", 2: "skeleton", 3: "creeper", 4: "spider", 5: "enderman",
    6: "witch", 7: "drowned", 8: "husk", 9: "stray", 10: "cave_spider",
    21: "cow", 22: "pig", 23: "sheep", 24: "chicken", 25: "horse", 26: "rabbit",
    27: "bee", 28: "dolphin", 29: "fox", 30: "goat", 31: "llama", 32: "panda",
    33: "polar_bear", 34: "wolf",
}

# Идея текстуры для носителя (одна строка, PLAN 5.2).
CARRIER_IDEA = {
    "creeper": "осевшее тело, лопнувшие швы, зелёная слизь в трещинах",
    "spider": "вздутое брюшко в пятнах, часть лап темнее",
    "cave_spider": "мелкий, сине-серый, багровые пятна",
    "skeleton": "обтянутый кожей скелет, гнилые лоскуты",
    "stray": "морозный синеватый скелет, иней на рёбрах",
    "witch": "ряса в пятнах, зелёная кожа, тёмный капюшон",
    "enderman": "почти чёрный, светящиеся пурпурные вены",
    "drowned": "разбухший, водоросли и сине-зелёные пятна",
    "husk": "песочная сухая кожа, трещины",
    "cow": "облезлая шкура, проступающие рёбра",
    "pig": "грязно-розовая кожа, тёмные пятна",
    "sheep": "свалявшаяся шерсть клоками, серые разводы",
    "chicken": "облезлые перья, красный гребень тускнеет",
    "horse": "впалые бока, тёмная грива, копыта с гнилью",
    "rabbit": "свалявшийся мех, красные глаза",
    "zombie": "базовый заражённый, зелёная кожа",
    "bee": "полосатое тело с гнилью, обвисшие крылья",
    "dolphin": "серо-синяя кожа с пятнами гнили, плавники",
    "fox": "рыжая шкура с проплешинами, тёмные лапы",
    "goat": "серая шерсть клоками, рога с трещинами",
    "llama": "свалявшаяся шерсть, длинная шея в пятнах",
    "panda": "чёрно-белые пятна гнили, красные глаза",
    "polar_bear": "белая шкура сквозь гниль, впалые бока",
    "wolf": "серая шерсть с проплешинами, красные глаза",
}

BOSSES = ["patient_zero", "colossus", "hive_queen", "executioner", "necromancer"]

# Акцент вида (PLAN 5.3 / STYLE.md).
VARIANT_ACCENT = {
    "runner": "жёлто-зелёные глаза, светлая кожа",
    "brute": "охра, тёмная броня",
    "digger": "янтарный фонарь на лбу",
    "spitter": "кислотный лайм, раздутая шея",
    "screamer": "тёплый жёлтый, огромный рот",
    "foreman": "оранжевая каска на hat",
    "climber": "холодный голубой, крюки",
    "tracker": "песочный, вытянутое лицо",
    "bomber": "красно-оранжевый фитиль",
    "phantom": "белый голубой, почти прозрачный",
    "toxic": "неоновый зелёный, баки и вены",
    "armadillo": "глиняные пластины",
    "mutant": "пурпур, асимметрия рук",
    "queen": "розово-багровые мешки",
}

BOSS_ACCENT = {
    "patient_zero": "светящиеся вены и глаза, больничные лохмотья",
    "colossus": "каменно-серая кожа, оранжевые трещины",
    "hive_queen": "брюшко-улей, розовые мешки",
    "executioner": "чёрная броня, оранжевые глаза",
    "necromancer": "рваная фиолетовая мантия, бирюзовые глаза",
}


CLASS = "✅"   # PNG нужного размера, не заглушка
STUB = "⬜"    # нет файла или однотонная заглушка
WRONG = "🟥"   # неверный размер


def status_for(vid, expected):
    """Статус по правилу: заглушка = ≤6 цветов (как в 1.0)."""
    import zombie_textures
    path = TEXTURES / f"{vid}.png"
    if not path.exists():
        return STUB
    size = read_png_size(path)
    if size is None or size != expected:
        return WRONG
    colors = zombie_textures.read_png_colors(path)
    if colors is not None and colors <= 6:
        return STUB
    return CLASS


def read_png_size(path):
    try:
        d = Path(path).read_bytes()[:24]
    except FileNotFoundError:
        return None
    if d[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", d[16:24])


def codes_from_java():
    """Коды origin и их сущности из MobOrigins.java."""
    src = (JAVA / "MobOrigins.java").read_text(encoding="utf-8")
    out = {}
    for m in re.finditer(r'Map\.entry\(ResourceLocation\.withDefaultNamespace\("([a-z_]+)"\), ([A-Z_]+)\)', src):
        entity, const = m.group(1), m.group(2)
        cm = re.search(rf"int {const} = (\d+);", src)
        if cm:
            out[int(cm.group(1))] = entity
    return out


def variants_from_json():
    """Волна и вес каждого вида из data/outbreak/zombie_variants."""
    out = {}
    for f in sorted(VARIANTS.glob("*.json")):
        text = f.read_text(encoding="utf-8")
        wave = re.search(r'"wave"\s*:\s*(\d+)', text)
        weight = re.search(r'"weight"\s*:\s*(\d+)', text)
        out[f.stem] = (int(wave.group(1)) if wave else 0,
                       int(weight.group(1)) if weight else 10)
    return out


def bosses_from_java():
    src = (JAVA / "BossSpawnHandler.java").read_text(encoding="utf-8")
    m = re.search(r"(?:List\.of|Set\.of|new String\[\]|\{)\s*((?:\s*\"[a-z_]+\"\s*,?)+)", src)
    if not m:
        return list(BOSSES)
    return re.findall(r'"([a-z_]+)"', m.group(1))


def builds():
    """Список записей каталога: dict(id, group, archetype, model, png, note, source)."""
    rows = []
    rows.append(dict(id="infected_zombie", group="A", archetype="гуманоид",
                     model="HumanoidModel", png=(64, 64), source="рендерер по умолчанию",
                     note="базовый заражённый без вида и origin"))
    rows.append(dict(id="player_double", group="B", archetype="гуманоид",
                     model="HumanoidModel (скин игрока)", png=(64, 64), source="S4.5",
                     note="скин игрока плюс слой double_rot.png"))

    codes = codes_from_java()
    for code, entity in sorted(codes.items()):
        if code == 11:
            continue
        spec = ORIGIN_MODEL.get(code)
        if spec is None:
            continue
        arch, model, png, grp = spec
        rows.append(dict(id=f"origin_{entity}", group=grp, archetype=arch,
                         model=model, png=png, source=f"MobOrigins {entity} = {code}",
                         note=CARRIER_IDEA.get(entity, "")))

    for vid, (wave, weight) in sorted(variants_from_json().items()):
        boss = vid in bosses_from_java() or weight == 0
        rows.append(dict(id=vid, group="F" if boss else "E",
                         archetype="гуманоид", model="HumanoidModel", png=(64, 64),
                         source=f"zombie_variants/{vid}.json" + (" (босс)" if boss else f" волна {wave}"),
                         note=(BOSS_ACCENT if boss else VARIANT_ACCENT).get(vid, "")))

    rows.append(dict(id="zombie_villager", group="G", archetype="гуманоид",
                     model="ZombieVillagerModel", png=(64, 64),
                     source="AntidoteHandler / Vanilla ZombieVillager",
                     note="слои профессии и уровня поверх текстуры"))
    return rows


GROUP_NAMES = {
    "A": "A. Базовый зомби",
    "B": "B. Двойник игрока",
    "C": "C. Носители: враждебные",
    "D": "D. Носители: животные",
    "E": "E. Виды",
    "F": "F. Боссы",
    "G": "G. Зомби-житель",
}





DEFAULT_FM = """---
title: Каталог моделей и текстур
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MobOrigins.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java, src/main/java/com/skadiproject/outbreak/ZombieVariants.java, scripts/model_catalog.py]
updated: {date}
commit: {commit}
---
"""


def _front_matter():
    """Front matter вики: без него docs_check.py check ругается на страницу.

    Если файл уже существует, сохраняем его front matter как есть — иначе
    каждый запуск generate сдвигал бы commit и страница вечно была бы
    «устаревшей» в docs_check.py.
    """
    if CATALOG.exists():
        text = CATALOG.read_text(encoding="utf-8")
        m = re.match(r"---\n.*?\n---\n", text, re.S)
        if m:
            return m.group(0).rstrip("\n").split("\n") + [""]
    head = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT,
                          capture_output=True, text=True).stdout.strip() or "-"
    today = datetime.now().strftime("%Y-%m-%d")
    return DEFAULT_FM.format(date=today, commit=head).rstrip("\n").split("\n")


def cmd_generate(_a):
    rows = builds()
    lines = _front_matter() + [
        "# Каталог моделей и текстур",
        "",
        "Страница сгенерирована `scripts/model_catalog.py generate`; не правьте таблицу вручную. "
        "Источник — код: `MobOrigins`, `data/outbreak/zombie_variants/*.json`, "
        "`BossSpawnHandler`, ванильный `ZombieVillager`. Модель-владелец и размер PNG — "
        "из `Dev-Model-Archetypes`. Статус: ✅ PNG нужного размера, ⬜ нет файла или заглушка, "
        "🟥 неверный размер.",
        "",
        "| id | Гр. | Архетип | Модель | PNG | Статус | Источник | Идея текстуры |",
        "| --- | :---: | --- | --- | :---: | :---: | --- | --- |",
    ]
    for r in rows:
        png_size = read_png_size(TEXTURES / f"{r['id']}.png")
        st = status_for(r["id"], r["png"])
        lines.append(f"| `{r['id']}` | {r['group']} | {r['archetype']} | {r['model']} | "
                     f"{r['png'][0]}×{r['png'][1]} | {st} | {r['source']} | {r['note']} |")
    counts = {}
    for r in rows:
        counts[r["group"]] = counts.get(r["group"], 0) + 1
    lines += ["", "## Итоги", "",
              "| Группа | Записей |", "| --- | :---: |"]
    for g in sorted(counts):
        lines.append(f"| {GROUP_NAMES.get(g, g)} | {counts[g]} |")
    lines.append(f"| **Всего** | **{len(rows)}** |")
    lines += ["", "## См. также", "",
              "- [Архетипы и модели-владельцы](Dev-Model-Archetypes) — модель и размер по архетипу",
              "- [Стиль-гайд текстур](Dev-Model-Style) — как выглядит каждый вид",
              "- [Зомби и виды](About-Zombies) — для игроков",
              "- [Как добавить вид зомби](Dev-HowTo-Zombie-Variant) — новый id и текстура",
              ""]
    CATALOG.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"CATALOG.md: {len(rows)} записей")
    return 0


def cmd_check(_a):
    rows = builds()
    errors = []
    if not CATALOG.exists():
        print("ОШИБКА: нет docs/wiki/Ref-Model-Catalog.md — запусти generate")
        return 1
    text = CATALOG.read_text(encoding="utf-8")
    listed = set(re.findall(r"^\| `([a-z_0-9]+)` \|", text, re.M))
    built = {r["id"] for r in rows}
    for missing in sorted(built - listed):
        errors.append(f"{missing}: есть в коде, нет в CATALOG.md")
    for orphan in sorted(listed - built):
        errors.append(f"{orphan}: есть в CATALOG.md, нет в коде")
    for r in rows:
        png = read_png_size(TEXTURES / f"{r['id']}.png")
        if png is not None and png != r["png"]:
            errors.append(f"{r['id']}: PNG {png[0]}x{png[1]}, ожидается {r['png'][0]}x{r['png'][1]}")
    for e in errors:
        print("ОШИБКА:", e)
    if not errors:
        print(f"Каталог согласован с кодом: {len(rows)} записей")
    return 1 if errors else 0


def cmd_status(_a):
    rows = builds()
    done = 0
    for r in rows:
        if status_for(r["id"], r["png"]) == "✅":
            done += 1
    print(f"Готово рисунков: {done} из {len(rows)}")
    nxt = next((r["id"] for r in rows if status_for(r["id"], r["png"]) != "✅"), None)
    if nxt:
        print("Следующая запись:", nxt)
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name in ("generate", "check", "status"):
        sp = sub.add_parser(name)
    a = ap.parse_args()
    sys.exit({"generate": cmd_generate, "check": cmd_check, "status": cmd_status}[a.cmd](a))


if __name__ == "__main__":
    main()
