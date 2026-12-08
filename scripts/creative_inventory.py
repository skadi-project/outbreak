#!/usr/bin/env python3
"""Инвентаризация предметов, блоков и каталога зомби мода Outbreak (S21.2).

Данные берутся только из кода и ресурсов мода, не из PLAN.md:

  generate   — пересобирает docs/_meta/creative/INVENTORY.md: таблица предметов и блоков
               (тип, группа по PLAN 2, переводы en_us/ru_ru, модель и текстура,
               ванильные вкладки сейчас, предлагаемое решение) и каталог зомби
               для яиц (базовый, виды, боссы, носители MobOrigins).
  check      — сверяет docs/_meta/creative/INVENTORY.md с кодом: каждый предмет и блок
               мода присутствует в каталоге и обратно; каталог зомби совпадает
               с данными и MobOrigins. Отдельно печатает предметы без перевода,
               модели или текстуры. Код возврата 1 — каталог разошёлся с кодом.

Использование:
    python3 scripts/creative_inventory.py generate
    python3 scripts/creative_inventory.py check
"""

import json
import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/skadiproject/outbreak"
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/outbreak"
DATA = RES / "data/outbreak"
OUT = ROOT / "docs/_meta/creative/INVENTORY.md"

OUTBREAK_JAVA = JAVA / "Outbreak.java"
MOB_ORIGINS_JAVA = JAVA / "MobOrigins.java"
ZOMBIE_VARIANTS_JAVA = JAVA / "ZombieVariants.java"

VANILLA_TAB_KEYS = {
    "BUILDING_BLOCKS": "minecraft:building_blocks",
    "TOOLS_AND_UTILITIES": "minecraft:tools_and_utilities",
    "COMBAT": "minecraft:combat",
    "INGREDIENTS": "minecraft:ingredients",
    "SPAWN_EGGS": "minecraft:spawn_eggs",
}

# Группы вкладки по PLAN.md 1.2, раздел 2. Правила классификации выведены из кода:
# MedicalItem.UseKind.SERUM → «Трофеи», прочие MedicalItem → «Лечение»,
# предмет с .food( → «Еда и материалы», BlockItem → «Блоки»,
# идентификаторы, начинающиеся с example_ (шаблонные предметы MDK) → исключить.
GROUP_EXCLUDE = "(исключить: служебный)"
GROUP_TREATMENT = "Лечение"
GROUP_FOOD = "Еда и материалы"
GROUP_TROPHY = "Трофеи"
GROUP_BLOCKS = "Блоки"
GROUP_EGGS = "Яйца призыва"

# Яйца носителей, не входящие в каталог (решение 25): origin zombie — дубль
# базового яйца заражённого зомби
EGGS_EXCLUDED_CARRIERS = {"zombie"}

# Границы текстур по TEXTURE_SPEC.md релиза 1.3.0 (AGEN_PLAN 0.3): квадрат
# до 128×128, полупрозрачность разрешена (с 1.3.0 жёсткие 16×16 сняты)
MAX_TEX_SIDE = 128


class ItemRow:
    def __init__(self, item_id):
        self.item_id = item_id
        self.is_block_item = False
        self.group = ""
        self.lang_en = ""
        self.lang_ru = ""
        self.model = ""
        self.texture = ""
        self.texture_size = ""
        self.vanilla_tabs = []
        self.solution = ""


def read(path):
    return path.read_text(encoding="utf-8")


def png_size(path):
    with open(path, "rb") as f:
        header = f.read(33)
    if len(header) < 24 or header[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    w, h = struct.unpack(">II", header[16:24])
    return (w, h)


def parse_statement(text, pos):
    end = text.find(";", pos)
    return text[pos:end] if end != -1 else text[pos:]


def parse_registrations(text):
    """Предметы, блоки и классификация из Outbreak.java."""
    items = {}
    blocks = {}

    for m in re.finditer(r'BLOCKS\.register(?:SimpleBlock)?\("(\w+)"', text):
        blocks[m.group(1)] = True

    for m in re.finditer(r'ITEMS\.registerSimpleBlockItem\("(\w+)"', text):
        items[m.group(1)] = ItemRow(m.group(1))
        items[m.group(1)].is_block_item = True

    for m in re.finditer(r'ITEMS\.register(?:SimpleItem|Item)?\("(\w+)"', text):
        stmt = parse_statement(text, m.start())
        if m.group(1) not in items:
            items[m.group(1)] = ItemRow(m.group(1))
        is_food = ".food(" in stmt
        kind_serum = re.search(r"MedicalItem\.UseKind\.(\w+)", stmt)
        is_medical = "new MedicalItem(" in stmt or "new AntisepticItem(" in stmt
        row = items[m.group(1)]
        row.is_food = is_food
        row.is_medical = is_medical
        row.use_kind = kind_serum.group(1) if kind_serum else ""

    return items, blocks


def field_to_id(text):
    mapping = {}
    for m in re.finditer(r"DeferredItem<Item> (\w+) = ITEMS\.register", text):
        idm = re.search(r'ITEMS\.register(?:SimpleItem|Item)?\("(\w+)"', text[m.start() : m.start() + 300])
        if idm:
            mapping[m.group(1)] = idm.group(1)
    for m in re.finditer(r"DeferredItem<BlockItem> (\w+) = ITEMS\.registerSimpleBlockItem\(\"(\w+)\"", text):
        mapping[m.group(1)] = m.group(2)
    return mapping


def parse_vanilla_tabs(text):
    """В каких ванильных вкладках предметы сейчас: обработчик addCreative
    (BuildCreativeModeTabContentsEvent); после S22.3 обработчика нет.
    Также собирает зарегистрированные вкладки мода (название, ключ, предметы)."""
    result = {}
    mapping = field_to_id(text)

    marker = "private void addCreative"
    pos = text.find(marker)
    if pos != -1:
        end = text.find("@SubscribeEvent", pos)
        segment = text[pos : end if end != -1 else len(text)]
        for tab, vanilla_id in VANILLA_TAB_KEYS.items():
            for m in re.finditer(rf"CreativeModeTabs\.{tab}\) \{{(.*?)\}}", segment, re.DOTALL):
                for acc in re.finditer(r"event\.accept\((\w+)\)", m.group(1)):
                    item_id = mapping.get(acc.group(1), acc.group(1))
                    result.setdefault(item_id, []).append(vanilla_id)

    tabs = []
    for mtab in re.finditer(r'CREATIVE_MODE_TABS\.register\("(\w+)"', text):
        seg = text[mtab.start() : mtab.start() + 1500]
        title = re.search(r'Component\.translatable\("([^"]+)"\)', seg)
        accepts = re.findall(r"output\.accept\((\w+)\.get\(\)\)", seg)
        items = [mapping.get(a, a) for a in accepts]
        for a in accepts:
            item_id = mapping.get(a, a)
            result.setdefault(item_id, []).append(f"outbreak:{mtab.group(1)}")
        tabs.append({"tab": mtab.group(1), "title": title.group(1) if title else "?", "items": items})
    return result, tabs


def parse_zombie_variants_java(text):
    m = re.search(r'BASE_ID = "(\w+)"', text)
    return m.group(1) if m else "base"


def load_variant_catalog():
    """Каталог зомби: базовый вид, виды (weight > 0) и боссы (weight == 0,
    по коду ZombieVariants.availableAt: «Виды с весом 0 (боссы)»)."""
    base_id = parse_zombie_variants_java(read(ZOMBIE_VARIANTS_JAVA))
    kinds, bosses = [], []
    for path in sorted((DATA / "zombie_variants").glob("*.json")):
        vid = path.stem
        data = json.loads(read(path))
        entry = {
            "id": vid,
            "wave": data.get("wave", "-"),
            "weight": data.get("weight", "-"),
            "texture": data.get("texture", ""),
            "lang_key": f"entity.outbreak.infected_zombie.{vid}",
            "egg_primary": data.get("egg_primary"),
            "egg_secondary": data.get("egg_secondary"),
        }
        (kinds if data.get("weight", 0) > 0 else bosses).append(entry)
    kinds.sort(key=lambda e: (e["wave"], e["id"]))
    bosses.sort(key=lambda e: (e["wave"], e["id"]))
    return base_id, kinds, bosses


def load_origins():
    """Носители из MobOrigins.java: (идентификатор, константа, код).
    Диапазоны по комментариям кода: 1-10 враждебные, 11-20 жители, 21-30 животные."""
    text = read(MOB_ORIGINS_JAVA)
    consts = dict(re.findall(r"public static final int (\w+) = (\d+);", text))
    origins = []
    for m in re.finditer(
        r"Map\.entry\(ResourceLocation\.withDefaultNamespace\(\"(\w+)\"\), (\w+)\)", text
    ):
        mob_id, const = m.group(1), m.group(2)
        code = int(consts.get(const, 0))
        if 1 <= code <= 10:
            category = "враждебные"
        elif 11 <= code <= 20:
            category = "жители"
        elif 21 <= code <= 30:
            category = "животные"
        else:
            category = "прочие"
        origins.append({"id": mob_id, "code": code, "category": category})
    return origins


def item_model_report(item_id):
    """Модель предмета и текстуры: файл модели, слои, размер, существование."""
    model_path = ASSETS / "models/item" / f"{item_id}.json"
    if not model_path.exists():
        return "", "", "", []
    model = json.loads(read(model_path))
    textures = []
    seen = set()
    tex_paths = []
    parent = model.get("parent", "")
    for key, value in model.get("textures", {}).items():
        if value and value not in seen:
            seen.add(value)
            tex_paths.append(value)
    # для BlockItem с родителем в block/: вытянуть текстуры модели блока
    pm = re.match(r"(outbreak|minecraft):block/(\w+)", parent)
    if pm and pm.group(1) == "outbreak":
        block_model = ASSETS / "models/block" / f"{pm.group(2)}.json"
        if block_model.exists():
            for value in json.loads(read(block_model)).get("textures", {}).values():
                if value and value not in seen:
                    seen.add(value)
                    tex_paths.append(value)
    for tp in tex_paths:
        ns, _, sub = tp.partition(":")
        sub = sub or tp
        if ns == "outbreak":
            png = ASSETS / "textures" / f"{sub}.png"
            if png.exists():
                size = png_size(png)
                textures.append(f"{tp} ({size[0]}x{size[1]})" if size else f"{tp} (не PNG?)")
            else:
                textures.append(f"{tp} (ФАЙЛ ОТСУТСТВУЕТ)")
        else:
            textures.append(f"{tp} (ванильная)")
    layers = sorted(k for k in model.get("textures", {}) if k.startswith("layer"))
    return parent, "есть" if textures else "нет", "нет" if not textures else "; ".join(textures), layers


def classify(row):
    if row.item_id.startswith("example_"):
        return GROUP_EXCLUDE
    if row.item_id == "infected_zombie_egg":
        return GROUP_EGGS
    if getattr(row, "is_medical", False):
        return GROUP_TROPHY if row.use_kind == "SERUM" else GROUP_TREATMENT
    if row.is_block_item:
        return GROUP_BLOCKS
    if getattr(row, "is_food", False):
        return GROUP_FOOD
    return "(не классифицирован)"


def collect():
    text = read(OUTBREAK_JAVA)
    items, blocks = parse_registrations(text)
    vanilla_tabs, mod_tabs = parse_vanilla_tabs(text)
    lang_en = json.loads(read(ASSETS / "lang/en_us.json"))
    lang_ru = json.loads(read(ASSETS / "lang/ru_ru.json"))
    base_id, kinds, bosses = load_variant_catalog()
    origins = load_origins()

    rows = []
    for item_id, row in sorted(items.items()):
        if row.is_block_item:
            key = f"block.outbreak.{item_id}"
        else:
            key = f"item.outbreak.{item_id}"
        row.lang_en = "есть" if key in lang_en else "НЕТ"
        row.lang_ru = "есть" if key in lang_ru else "НЕТ"
        parent, model, texture_report, layers = item_model_report(item_id)
        row.model = "есть" if model == "есть" else "НЕТ"
        row.texture = texture_report
        row.vanilla_tabs = vanilla_tabs.get(item_id, [])
        row.group = classify(row)
        if row.group == GROUP_EXCLUDE:
            row.solution = "исключить (шаблонный предмет MDK, не входит в план 1.2)"
        else:
            row.solution = "в вкладку"
        rows.append(row)

    return {
        "items": rows,
        "blocks": sorted(blocks),
        "base_id": base_id,
        "kinds": kinds,
        "bosses": bosses,
        "origins": origins,
        "mod_tabs": mod_tabs,
    }


def texture_column(value):
    return value if value else "НЕТ"


def render(data):
    lines = []
    lines.append("# INVENTORY.md: инвентаризация предметов и блоков мода (S21.2)")
    lines.append("")
    lines.append("Сгенерировано `scripts/creative_inventory.py generate` из кода и ресурсов мода. "
                 "Не править руками: правки потеряются при следующей генерации. Источник истины — код "
                 "(`Outbreak.java`, `MobOrigins.java`, `ZombieVariants.java`, `data/outbreak/zombie_variants/`). "
                 "Группы — по PLAN.md 1.2, раздел 2.")
    lines.append("")
    lines.append("## Предметы и блоки")
    lines.append("")
    lines.append("| Идентификатор | Тип | Группа (PLAN 2) | en_us | ru_ru | Модель | Текстура | Ванильные вкладки сейчас | Решение |")
    lines.append("|---|---|---|---|---|---|---|---|---|")
    for row in data["items"]:
        kind = "блок (BlockItem)" if row.is_block_item else "предмет"
        tabs = ", ".join(row.vanilla_tabs) if row.vanilla_tabs else "— (ни в одной)"
        lines.append(
            f"| `outbreak:{row.item_id}` | {kind} | {row.group} | {row.lang_en} | {row.lang_ru} "
            f"| {row.model} | {texture_column(row.texture)} | {tabs} | {row.solution} |"
        )
    lines.append("")
    lines.append(f"Блоков зарегистрировано: {len(data['blocks'])} ({', '.join('`outbreak:' + b + '`' for b in data['blocks'])})")
    if data["mod_tabs"]:
        lines.append("")
        lines.append("Вкладки мода: " + "; ".join(
            f"`outbreak:{t['tab']}` (ключ `{t['title']}`, предметов: {len(t['items'])})" for t in data["mod_tabs"]))
    lines.append("")
    lines.append("## Каталог зомби для яиц призыва")
    lines.append("")
    lines.append("Список яиц берётся из этого каталога (правило 20 AGENT_PLAN 1.2): базовый, виды по волнам, "
                 "боссы (виды с весом 0), носители — значения origin из `MobOrigins.java`. "
                 "Новые виды/носители получают яйцо автоматически.")
    lines.append("")
    lines.append(f"### Базовый зомби")
    lines.append("")
    lines.append(f"| Идентификатор | Название (en) | Источник цвета |")
    lines.append(f"|---|---|---|")
    lines.append(f"| `{data['base_id']}` (variant 0, без JSON) | ключ `entity.outbreak.infected_zombie` есть | запасной из идентификатора |")
    lines.append("")
    lines.append("### Виды (weight > 0), по волнам")
    lines.append("")
    lines.append("| Идентификатор | Волна | Название | Текстура сущности | Источник цвета |")
    lines.append("|---|---|---|---|---|")
    for k in data["kinds"]:
        tex = f"`{k['texture']}.png`" + (" (есть)" if (ASSETS / "textures" / f"{k['texture'].removeprefix('textures/')}.png" if k['texture'].startswith("textures/") else "").exists() or (ASSETS / (k["texture"] + ".png")).exists() else " (нет)")
        color = "`egg_primary`/`egg_secondary` заданы" if k["egg_primary"] else "запасной из идентификатора"
        lines.append(f"| `{k['id']}` | {k['wave']} | — (ключа перевода нет) | {tex} | {color} |")
    lines.append("")
    lines.append("### Боссы (weight = 0)")
    lines.append("")
    lines.append("| Идентификатор | Волна | Название | Текстура сущности | Источник цвета |")
    lines.append("|---|---|---|---|---|")
    for b in data["bosses"]:
        tex = f"`{b['texture']}.png`" + (" (есть)" if (ASSETS / (b["texture"] + ".png")).exists() else " (НЕТ)")
        color = "`egg_primary`/`egg_secondary` заданы" if b["egg_primary"] else "запасной из идентификатора"
        lines.append(f"| `{b['id']}` | {b['wave']} | — (ключа перевода нет) | {tex} | {color} |")
    lines.append("")
    lines.append("### Носители (origin из MobOrigins.java)")
    lines.append("")
    for category in ("враждебные", "жители", "животные"):
        entries = [o for o in data["origins"] if o["category"] == category]
        if not entries:
            continue
        title = {"враждебные": "Враждебные (коды 1–10)", "жители": "Жители (коды 11–20)", "животные": "Животные (коды 21–30)"}[category]
        lines.append(f"**{title}**")
        lines.append("")
        lines.append("| Идентификатор | Код | Источник цвета |")
        lines.append("|---|---|---|")
        for o in entries:
            if o["id"] in EGGS_EXCLUDED_CARRIERS:
                lines.append(f"| `{o['id']}` | {o['code']} | яйцо не входит в каталог (дубль базового яйца, решение 25) |")
            else:
                lines.append(f"| `{o['id']}` | {o['code']} | ванильное яйцо оригинала + зелёный оттенок заражения; при отсутствии яйца у оригинала — из идентификатора |")
        lines.append("")
    lines.append("### Итоговые счётчики")
    lines.append("")
    excluded = [r.item_id for r in data["items"] if r.group == GROUP_EXCLUDE]
    included = len(data["items"]) - len(excluded)
    carriers_hostile = sum(1 for o in data["origins"] if o["category"] == "враждебные")
    carriers_villager = sum(1 for o in data["origins"] if o["category"] == "жители")
    carriers_animal = sum(1 for o in data["origins"] if o["category"] == "животные")
    egg_carriers_hostile = carriers_hostile - sum(1 for o in data["origins"] if o["category"] == "враждебные" and o["id"] in EGGS_EXCLUDED_CARRIERS)
    eggs = 1 + len(data["kinds"]) + len(data["bosses"]) + egg_carriers_hostile + carriers_animal
    lines.append(f"- Предметов всего: {len(data['items'])}, во вкладку: {included}, исключить: {len(excluded)} ({', '.join('`' + e + '`' for e in excluded)})")
    lines.append(f"- Блоков: {len(data['blocks'])}")
    lines.append(f"- Вкладка: группы «Лечение» ({sum(1 for r in data['items'] if r.group == GROUP_TREATMENT)}), "
                 f"«Еда и материалы» ({sum(1 for r in data['items'] if r.group == GROUP_FOOD)}), "
                 f"«Трофеи» ({sum(1 for r in data['items'] if r.group == GROUP_TROPHY)}), "
                 f"«Блоки» ({sum(1 for r in data['items'] if r.group == GROUP_BLOCKS)}), "
                 f"«Яйца призыва» ({sum(1 for r in data['items'] if r.group == GROUP_EGGS)} предмет с {eggs} вариантами)")
    lines.append(f"- Каталог зомби: базовый {1} + видов {len(data['kinds'])} + боссов {len(data['bosses'])} "
                 f"+ носители враждебные {egg_carriers_hostile} + животные {carriers_animal} = яиц {eggs}"
                 + (f" (без яиц носителей: {', '.join(sorted(EGGS_EXCLUDED_CARRIERS))} — дубль базового яйца, решение 25)" if EGGS_EXCLUDED_CARRIERS else ""))
    lines.append(f"- Носители-жители: {carriers_villager} ( `{', '.join(o['id'] for o in data['origins'] if o['category'] == 'жители')}` ) — яйцо не входит (допущение 9: зомби-житель вне состава)")
    lines.append("")
    lines.append("## Проблемы, найденные при инвентаризации")
    lines.append("")
    lines.append("| Предмет | Проблема |")
    lines.append("|---|---|")
    for row in data["items"]:
        problems = []
        if row.lang_en == "НЕТ":
            problems.append("нет перевода en_us")
        if row.lang_ru == "НЕТ":
            problems.append("нет перевода ru_ru")
        if row.model == "НЕТ":
            problems.append("нет модели предмета")
        if row.texture and ("ФАЙЛ ОТСУТСТВУЕТ" in row.texture or row.texture == "нет"):
            problems.append("текстура отсутствует или не совпадает с моделью")
        if row.texture and re.search(r"\((\d+)x(\d+)\)", row.texture):
            w, h = map(int, re.search(r"\((\d+)x(\d+)\)", row.texture).groups())
            if not row.is_block_item and not (w == h and w <= MAX_TEX_SIDE):
                problems.append(f"размер текстуры {w}x{h}: ожидается квадрат до "
                                f"{MAX_TEX_SIDE}x{MAX_TEX_SIDE} (TEXTURE_SPEC.md)")
        if problems:
            lines.append(f"| `outbreak:{row.item_id}` | {'; '.join(problems)} |")
    lines.append("")
    return "\n".join(lines) + "\n"


def parse_inventory_tables():
    """Обратный разбор INVENTORY.md: идентификаторы из таблиц предметов и каталога
    зомби (разделы «Виды», «Боссы», «Носители» — по заголовкам, чтобы не смешивать)."""
    if not OUT.exists():
        return None
    text = read(OUT)
    item_ids = set(re.findall(r"\| `outbreak:(\w+)` \| (?:блок \(BlockItem\)|предмет) \|", text))
    kinds, bosses, carriers = set(), set(), set()
    section = None
    for line in text.splitlines():
        if line.startswith("### Виды"):
            section = "kinds"
        elif line.startswith("### Боссы"):
            section = "bosses"
        elif line.startswith("### Носители"):
            section = "carriers"
        elif line.startswith("### ") or line.startswith("## "):
            section = None
        m = re.match(r"\| `(\w+)` \| ", line)
        if m and section == "kinds":
            kinds.add(m.group(1))
        elif m and section == "bosses":
            bosses.add(m.group(1))
        elif m and section == "carriers":
            carriers.add(m.group(1))
    return item_ids, kinds, bosses, carriers


def cmd_generate(_args):
    OUT.parent.mkdir(parents=True, exist_ok=True)
    data = collect()
    OUT.write_text(render(data), encoding="utf-8")
    print(f"Записан {OUT.relative_to(ROOT)}")
    print("Проверка согласованности:")
    cmd_check(_args, quiet_header=True)


def vanilla_png_hashes():
    """Хэши всех PNG ванили из ресурсов клиента (jar из ModDevGradle).
    None — ресурсы клиента недоступны, сверка пропускается."""
    import hashlib
    import zipfile
    jars = sorted((ROOT / "build/moddev/artifacts").glob("*client-extra*.jar"))
    if not jars:
        return None
    hashes = set()
    with zipfile.ZipFile(jars[0]) as archive:
        for name in archive.namelist():
            if name.startswith("assets/") and name.endswith(".png"):
                hashes.add(hashlib.sha256(archive.read(name)).hexdigest())
    return hashes


def problems_of(row, vanilla_hashes):
    """Проблемы предмета: перевод, модель, текстура (существование, путь,
    размер по TEXTURE_SPEC.md — квадрат до 128, совпадение хэша с ванилью)."""
    found = []
    if row.group != GROUP_EXCLUDE:
        if row.lang_en == "НЕТ" or row.lang_ru == "НЕТ":
            missed = [l for l, v in (("en_us", row.lang_en), ("ru_ru", row.lang_ru)) if v == "НЕТ"]
            found.append(f"нет перевода ({' '.join(missed)})")
        if row.model == "НЕТ":
            found.append("нет модели предмета (заполнитель в игре)")
    if row.texture and "ФАЙЛ ОТСУТСТВУЕТ" in row.texture:
        found.append("текстура объявлена в модели, но файл отсутствует")
    if row.texture and re.search(r"\((\d+)x(\d+)\)", row.texture):
        w, h = map(int, re.search(r"\((\d+)x(\d+)\)", row.texture).groups())
        if not row.is_block_item and not (w == h and w <= MAX_TEX_SIDE):
            found.append(f"размер текстуры {w}x{h}: ожидается квадрат до "
                         f"{MAX_TEX_SIDE}x{MAX_TEX_SIDE} (TEXTURE_SPEC.md)")
    if vanilla_hashes is not None and row.texture:
        for m in re.finditer(r"`?outbreak:[\w/]+", row.texture):
            png = ASSETS / "textures" / m.group(0).split("outbreak:", 1)[1]
            png = Path(str(png) + ".png") if png.suffix != ".png" else png
            if png.exists():
                import hashlib
                if hashlib.sha256(png.read_bytes()).hexdigest() in vanilla_hashes:
                    found.append(f"хэш {png.name} совпадает с ванильной текстурой (не собственная)")
    return found


def cmd_check(_args, quiet_header=False):
    data = collect()
    file_data = parse_inventory_tables()
    errors = []
    if file_data is None:
        errors.append(f"{OUT.relative_to(ROOT)} не найден — запусти generate")
    else:
        file_items, file_kinds, file_bosses, file_carriers = file_data
        code_items = {r.item_id for r in data["items"]}
        missing = code_items - file_items
        extra = file_items - code_items
        for item_id in sorted(missing):
            errors.append(f"предмет `outbreak:{item_id}` зарегистрирован в коде, но отсутствует в каталоге")
        for item_id in sorted(extra):
            errors.append(f"в каталоге есть `outbreak:{item_id}`, но он не найден в коде")

        code_kinds = {k["id"] for k in data["kinds"]}
        code_bosses = {b["id"] for b in data["bosses"]}
        code_carriers = {o["id"] for o in data["origins"]}
        for title, code_set, file_set in (
            ("вид", code_kinds, file_kinds),
            ("босс", code_bosses, file_bosses),
            ("носитель", code_carriers, file_carriers),
        ):
            for zid in sorted(code_set - file_set):
                errors.append(f"зомби {title} `{zid}` есть в коде, но отсутствует в каталоге")
            for zid in sorted(file_set - code_set):
                errors.append(f"в каталоге есть {title} `{zid}`, но его нет в коде")

    vanilla_hashes = vanilla_png_hashes()
    problems = []
    for row in data["items"]:
        for p in problems_of(row, vanilla_hashes):
            problems.append(f"outbreak:{row.item_id}: {p}")

    if not quiet_header:
        print(f"Предметов и блоков в коде: {len(data['items'])}; в каталоге: {len(file_data[0]) if file_data else 0}")
        print(f"Каталог зомби: видов {len(data['kinds'])}, боссов {len(data['bosses'])}, носителей {len(data['origins'])}")
        if vanilla_hashes is None:
            print("Хэш-сверка с ванилью пропущена: ресурсы клиента не найдены (build/moddev/artifacts/*client-extra*.jar)")
        else:
            print(f"Хэш-сверка с ванилью: {len(vanilla_hashes)} ванильных PNG, ресурсы клиента доступны")
    if problems:
        print("\nПроблемы ресурсов (для «Известные проблемы» PROGRESS.md):")
        for p in problems:
            print(f"  - {p}")
    if errors:
        print("\nРАСХОЖДЕНИЯ каталога с кодом:")
        for e in errors:
            print(f"  - {e}")
        sys.exit(1)
    if not quiet_header:
        print("\nОК: каждый предмет и блок мода присутствует в каталоге и обратно; каталог зомби совпадает с кодом.")


def main(argv):
    if len(argv) != 2 or argv[1] not in ("generate", "check"):
        print(__doc__)
        return 2
    {"generate": cmd_generate, "check": cmd_check}[argv[1]](None)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
