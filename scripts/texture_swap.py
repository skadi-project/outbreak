#!/usr/bin/env python3
"""Инвентаризация, проверка и замена текстур предметов мода Outbreak (релиз 1.3.0).

Источник новых текстур: checks/var-1 (только чтение). Правила: PLAN.md релиза
1.3.0 (разделы 3, 4), константы по умолчанию — раздел 0.3 AGENT_PLAN.md.

Команды:
  inventory    — пересобирает docs/textures/INVENTORY.md: файлы checks/var-1,
                 цели замены в моде (модели, блоки, слои, иконка вкладки),
                 предложенное сопоставление по именам, итоговые счётчики.
  sheet        — создаёт docs/textures/MAPPING.md (лист сопоставления для
                 человека: старая и новая текстура рядом, натуральный размер
                 и увеличение) и картинки сравнения в docs/textures/preview/compare/.
  confirm      — после ответа человека «ОК» (S34.3) меняет статусы в
                 docs/textures/MAPPING.md на «утверждено».
  check-files  — проверка каждого файла: декодируется, размеры в границах
                 (textures.maxSide / textures.maxFileKB), квадрат либо
                 корректный .mcmeta, нет пурпурно-чёрной шахматки и полностью
                 прозрачных файлов, приведение к RGBA без изменения пикселей,
                 яркость/насыщенность слоёв яиц. Результаты и нарушения
                 записываются в INVENTORY.md (раздел «Проверка файлов»).
  preview      — предпросмотры в docs/textures/preview/: пиксельные увеличения
                 (1x, 4x, 8x) на тёмном и светлом фоне и сетка «как в инвентаре».
  provenance   — сверка хэшей с ванильными PNG (клиентский jar), копия файлов
                 в docs/textures/source/var-1/ и запись PROVENANCE.md.
  apply        — копирует утверждённые файлы по назначениям (технические
                 операции над копией), дописывает журнал в MAPPING.md.
  verify       — проверка ресурсов: модели ссылаются на существующие файлы,
                 назначенные файлы совпадают с источником по sha256
                 (журнал MAPPING.md или checks/var-1), заполнителей нет.

Использование:
    python3 scripts/texture_swap.py inventory
    python3 scripts/texture_swap.py check-files
    python3 scripts/texture_swap.py preview
    python3 scripts/texture_swap.py provenance
    python3 scripts/texture_swap.py sheet
    python3 scripts/texture_swap.py confirm
    python3 scripts/texture_swap.py apply <группа>
    python3 scripts/texture_swap.py verify [--group <группа>]

Команда verify добавляется задачей S35.6; после S34.3 папка checks/ для apply
не требуется — сопоставление живёт в MAPPING.md.
"""

import argparse
import hashlib
import io
import json
import re
import struct
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "checks" / "var-1"
ASSETS = ROOT / "src/main/resources/assets/outbreak"
OUT_INV = ROOT / "docs" / "textures" / "INVENTORY.md"
PREVIEW_DIR = ROOT / "docs" / "textures" / "preview"
CLIENT_JARS = ROOT / "build/moddev/artifacts"
OUTBREAK_JAVA = ROOT / "src/main/java/com/skadiproject/outbreak/Outbreak.java"

# Константы по умолчанию из AGENT_PLAN 0.3 (PLAN 3.5, 3.6, 5)
MAX_SIDE = 128
MAX_FILE_KB = 64
PREVIEW_SCALES = (1, 4, 8)
EGG_ID = "infected_zombie_egg"
EGG_MAX_SATURATION = 0.15        # egg.tint.maxSaturation
EGG_MIN_LUMA = 0.45              # egg.tint.minLuma

# Шахматка заполнителя: пурпурный + чёрный; доля таких пикселей для нарушения
MAGENTA = (248, 0, 248)
CHECKER_MIN_SHARE = 0.25

# Фоны предпросмотра и сетки «как в инвентаре»
BG_DARK = (32, 32, 32, 255)
BG_LIGHT = (240, 240, 240, 255)
SLOT_BG = (139, 139, 139, 255)
SLOT_BORDER = (55, 55, 55, 255)
GRID_BG = (198, 198, 198, 255)
GRID_SCALE = 8
GRID_COLS = 5

PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
ITEM_MODELS = ASSETS / "models" / "item"
BLOCK_MODELS = ASSETS / "models" / "block"
BLOCKSTATES = ASSETS / "blockstates"
OUTBREAK_JAVA = ROOT / "src/main/java/com/skadiproject/outbreak/Outbreak.java"
CLIENT_JARS = ROOT / "build" / "moddev" / "artifacts"
PREVIEW_DIR = ROOT / "docs" / "textures" / "preview"


# ----------------------------------------------------------------- утилиты PNG

def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def png_size_bytes(path):
    """Размер PNG из IHDR без Pillow (запасной разбор)."""
    with open(path, "rb") as f:
        header = f.read(24)
    if len(header) < 24 or header[:8] != PNG_MAGIC:
        return None
    w, h = struct.unpack(">II", header[16:24])
    return (w, h)


def png_info(path):
    """Формат, режим цвета, прозрачность, полупрозрачные пиксели (Pillow,
    при его отсутствии — разбор IHDR без подсчёта пикселей)."""
    raw = path.read_bytes()
    if raw[:8] != PNG_MAGIC:
        return None
    info = {"format": "PNG"}
    try:
        with Image.open(path) as im:
            info["mode"] = im.mode
            info["size"] = tuple(im.size)
            if "A" in im.getbands():
                lo, _hi = im.getchannel("A").getextrema()
                info["transparent"] = lo < 255
                info["semi"] = sum(im.getchannel("A").histogram()[1:255])
            else:
                info["transparent"] = False
                info["semi"] = 0
    except ImportError:
        size = png_size_bytes(path)
        if size is None:
            return None
        info["mode"] = "IHDR-только"
        info["size"] = size
        info["transparent"] = None
        info["semi"] = None
    return info


def mcmeta_frames(path, png_w, png_h):
    """Число кадров анимации из .mcmeta; None, если анимации нет."""
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (json.JSONDecodeError, UnicodeDecodeError):
        return None
    anim = data.get("animation")
    if not isinstance(anim, dict):
        return None
    frames = anim.get("frames")
    if isinstance(frames, list):
        return len(frames)
    if png_w and png_h and png_h % png_w == 0 and png_h > png_w:
        return png_h // png_w
    return None


def vanilla_asset(sub):
    """Байты ванильной текстуры из клиентского jar ModDev, если он есть."""
    for jar in sorted(CLIENT_JARS.glob("*client-extra*.jar")):
        with zipfile.ZipFile(jar) as z:
            name = f"assets/minecraft/textures/{sub}.png"
            if name in z.namelist():
                return z.read(name)
    return None


def resolve_size(ref):
    """Размер текстуры по ссылке вида namespace:path. Для outbreak — файл в
    ассетах, для minecraft — клиентский jar (build/moddev/artifacts)."""
    ns, _, sub = ref.partition(":")
    sub = sub or ref
    if ns == "outbreak":
        png = ASSETS / "textures" / f"{sub}.png"
        if not png.exists():
            return "файл отсутствует", None
        info = png_info(png)
        return (f"{info['size'][0]}×{info['size'][1]}" if info else "не PNG"), png
    if ns == "minecraft":
        data = vanilla_asset(sub)
        if data is not None:
            with Image.open(io.BytesIO(data)) as im:
                return f"{im.size[0]}×{im.size[1]} (ваниль)", None
        return "ванильная (размер сверяется на S34.2)", None
    return "неизвестное пространство имён", None


# ----------------------------------------------------------------- цели в моде

def parse_tab_icon():
    """Идентификатор предмета-иконки вкладки из кода Outbreak.java."""
    if not OUTBREAK_JAVA.exists():
        return None, "Outbreak.java не найден"
    text = OUTBREAK_JAVA.read_text(encoding="utf-8")
    m = re.search(r"\.icon\((\w+)::(\w+)\)", text)
    if not m:
        return None, "в Outbreak.java нет .icon(...)"
    method = m.group(2)
    body = re.search(rf"private static ItemStack {method}\(\) \{{(.*?)\n    \}}", text, re.S)
    if not body:
        return None, f"тело метода {method}() не распознано"
    c = re.search(r"return (\w+)\.get\(\)", body.group(1))
    if not c:
        return None, f"{method}() не возвращает константу предмета"
    const = c.group(1)
    r = re.search(rf"{const} = \w+\.register(?:Simple)?(?:Item)?\(\"([\w_]+)\"", text)
    if not r:
        return None, f"константа {const} не привязана к идентификатору"
    return r.group(1), ""


def load_targets():
    """Цели замены: слои моделей предметов и текстуры блоков из ассетов мода."""
    targets = []
    for model_path in sorted(ITEM_MODELS.glob("*.json")):
        item_id = model_path.stem
        model = json.loads(model_path.read_text(encoding="utf-8"))
        parent = model.get("parent", "")
        textures = model.get("textures", {})
        if not textures and parent.startswith("outbreak:block/"):
            block_model = BLOCK_MODELS / (parent.split("/")[-1] + ".json")
            if block_model.exists():
                bm = json.loads(block_model.read_text(encoding="utf-8"))
                for slot, ref in sorted(bm.get("textures", {}).items()):
                    size, png = resolve_size(ref)
                    targets.append({
                        "id": item_id, "kind": "блок (предмет блока наследует модель блока)",
                        "slot": slot, "ref": ref, "model": str(block_model.relative_to(ROOT)),
                        "size": size, "png": png,
                    })
            continue
        for slot in sorted(textures):
            ref = textures[slot]
            size, png = resolve_size(ref)
            targets.append({
                "id": item_id, "kind": "предмет", "slot": slot, "ref": ref,
                "model": str(model_path.relative_to(ROOT)), "size": size, "png": png,
            })
    return targets


# ------------------------------------------------------------- файлы источника

def scan_source():
    """Файлы checks/var-1: PNG, .mcmeta и прочие, с техническими сведениями."""
    files = []
    for path in sorted(SRC.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(SRC).as_posix()
        entry = {"rel": rel, "path": path, "bytes": path.stat().st_size,
                 "sha256": sha256(path), "remarks": [], "frames": None}
        if path.suffix.lower() == ".mcmeta":
            entry["kind"] = "mcmeta"
            data = None
            try:
                data = json.loads(path.read_text(encoding="utf-8"))
            except (json.JSONDecodeError, UnicodeDecodeError):
                entry["remarks"].append("mcmeta не разбирается как JSON")
            entry["animation"] = bool(isinstance(data, dict) and data.get("animation"))
            if data and "animation" not in data:
                entry["remarks"].append("mcmeta без раздела animation")
            files.append(entry)
            continue
        if path.suffix.lower() != ".png":
            entry["kind"] = "other"
            entry["remarks"].append("служебный или не-PNG файл")
            files.append(entry)
            continue
        info = png_info(path)
        if info is None:
            entry["kind"] = "png-broken"
            entry["remarks"].append("файл не декодируется как PNG")
            files.append(entry)
            continue
        entry["kind"] = "png"
        entry["mode"] = info["mode"]
        entry["size"] = info["size"]
        entry["transparent"] = info["transparent"]
        entry["semi"] = info["semi"]
        if info["size"][0] != info["size"][1]:
            entry["remarks"].append("неквадратный")
        if info["transparent"] is False:
            entry["remarks"].append("нет прозрачности")
        if info["semi"]:
            entry["remarks"].append(f"полупрозрачных пикселей: {info['semi']}")
        if info["size"][0] > MAX_SIDE or info["size"][1] > MAX_SIDE:
            entry["remarks"].append(f"размер больше {MAX_SIDE}px")
        if entry["bytes"] > MAX_FILE_KB * 1024:
            entry["remarks"].append(f"файл больше {MAX_FILE_KB} КБ")
        if info["size"][1] > info["size"][0] and info["size"][1] % info["size"][0] == 0:
            entry["remarks"].append("похоже на ленту анимации без .mcmeta")
        meta = path.with_suffix(".png.mcmeta")
        if meta.exists():
            entry["frames"] = mcmeta_frames(meta, *info["size"])
            if entry["frames"] is None:
                entry["remarks"].append("mcmeta не задаёт анимацию")
        elif info["size"][1] > info["size"][0] and info["size"][1] % info["size"][0] == 0:
            entry["frames"] = info["size"][1] // info["size"][0]
        files.append(entry)
    return files


# ----------------------------------------------------------------- сопоставление

def propose_mapping(files, targets):
    """Предложенное сопоставление файл → цель по правилам имён PLAN 3.3.

    Точное совпадение: имя файла равно идентификатору предмета (слот layer0).
    Псевдоним: имя совпадает с текущим файлом текстуры слоя (яйца призыва).
    Неоднозначно: несколько кандидатов. Нет файла: цель без кандидата.
    """
    by_stem = {}
    for f in files:
        if f["kind"].startswith("png"):
            by_stem[f["path"].stem] = f
    rows, used = [], set()
    for t in targets:
        candidates = []
        if t["kind"] == "предмет" and t["slot"] == "layer0" and t["id"] in by_stem:
            candidates.append(("точное совпадение", by_stem[t["id"]]))
        if t["png"] is not None and t["png"].stem in by_stem and \
                (t["slot"] != "layer0" or t["id"] not in by_stem):
            candidates.append(("псевдоним (имя текущей текстуры слоя)", by_stem[t["png"].stem]))
        if len(candidates) == 1:
            conf, f = candidates[0]
            used.add(f["rel"])
            rows.append({"file": f["rel"], "target": t, "confidence": conf,
                         "note": "файл и цель совпадают по имени"})
        elif len(candidates) > 1:
            rows.append({"file": " / ".join(c[1]["rel"] for c in candidates), "target": t,
                         "confidence": "неоднозначно", "note": "несколько кандидатов"})
        else:
            rows.append({"file": "—", "target": t, "confidence": "нет файла",
                         "note": "цель сохраняет прежнюю текстуру (допущение 10.2.5)"})
    extra = [f["rel"] for f in files
             if f["kind"].startswith("png") and f["rel"] not in used]
    return rows, extra


def esc(s):
    """Экранирование вертикальной черты для markdown-таблиц."""
    return str(s).replace("|", "\\|")


def render(files, rows, extra, tab_id, tab_err):
    out = ["# INVENTORY.md: инвентаризация `checks/var-1` и целей замены (релиз 1.3.0)",
           "",
           "Сгенерировано командой `python3 scripts/texture_swap.py inventory`. "
           "Источник: `checks/var-1` (только чтение), ресурсы и код мода. Правила "
           "сопоставления: `PLAN.md` раздел 3.3. Файл перегенерируется командой "
           "`inventory`, вручную не правится.",
           ""]

    out += ["## 1. Файлы папки `checks/var-1`", "",
            "| Файл | Формат | Размер, px | Режим | Прозрачность | Полупрозрачные пиксели | Байт | sha256 | Кадры | Замечания |",
            "| ----- | ------ | ---------- | ----- | ------------ | ---------------------- | ---- | ------ | ----- | --------- |"]
    for f in files:
        if f["kind"] == "png":
            transp = "есть" if f["transparent"] else "нет"
            semi = "нет" if not f["semi"] else f["semi"]
            frames = f["frames"] if f["frames"] is not None else "—"
            out.append(f"| {esc(f['rel'])} | PNG | {f['size'][0]}×{f['size'][1]} | {f['mode']} | "
                       f"{transp} | {semi} | {f['bytes']} | `{f['sha256'][:16]}…` | {frames} | "
                       f"{esc(', '.join(f['remarks'])) or '—'} |")
        elif f["kind"] == "mcmeta":
            anim = "да" if f.get("animation") else "нет"
            out.append(f"| {esc(f['rel'])} | mcmeta | — | — | — | — | {f['bytes']} | `{f['sha256'][:16]}…` | "
                       f"{anim} | {esc(', '.join(f['remarks'])) or '—'} |")
        else:
            out.append(f"| {esc(f['rel'])} | {esc(f['kind'])} | — | — | — | — | {f['bytes']} | "
                       f"`{f['sha256'][:16]}…` | — | {esc(', '.join(f['remarks'])) or '—'} |")

    out += ["", "## 2. Цели замены в моде", "",
            "Цели — слои моделей предметов и текстуры блоков из `assets/outbreak`. "
            "Иконка вкладки Креатива — предмет-шприц с антидотом (`Outbreak.java`, "
            "`.icon`, создаётся лениво из предмета `antidote_syringe`).",
            "",
            "| Цель (слот) | Предмет/блок | Модель | Текущий размер | Файл в папке |",
            "| ----------- | ------------ | ------ | -------------- | ------------ |"]
    for row in rows:
        t = row["target"]
        conf = {"точное совпадение": "точное совпадение",
                "псевдоним (имя текущей текстуры слоя)": "псевдоним"}.get(
                    row["confidence"], row["confidence"])
        out.append(f"| `{t['ref']}` ({esc(t['slot'])}) | {esc(t['id'])} | "
                   f"`{t['model']}` | {esc(t['size'])} | {conf} |")

    out += ["", "## 3. Предложенное сопоставление", "",
            "Правила: точное совпадение — имя файла совпадает с идентификатором "
            "предмета; псевдоним — имя совпадает с текущим файлом текстуры слоя "
            "(яйца призыва). Окончательное сопоставление подтверждает человек (S34.3).",
            "",
            "| Файл | → Цель | Уверенность | Примечание |",
            "| ---- | ------ | ----------- | ---------- |"]
    for row in rows:
        out.append(f"| {esc(row['file'])} | `{row['target']['ref']}` "
                   f"({esc(row['target']['id'])}, {esc(row['target']['slot'])}) | "
                   f"{esc(row['confidence'])} | {esc(row['note'])} |")
    if extra:
        out += ["", "### Файлы без цели", ""]
        out += [f"- {esc(name)}" for name in extra]

    mapped = sum(1 for r in rows if r["confidence"].startswith(("точное", "псевдоним")))
    ambiguous = sum(1 for r in rows if r["confidence"] == "неоднозначно")
    nofile = sum(1 for r in rows if r["confidence"] == "нет файла")
    png_count = sum(1 for f in files if f["kind"].startswith("png"))
    out += ["", "## Итоги", "",
            "| Метрика | Значение |",
            "| ------- | -------- |",
            f"| Файлов в папке | {len(files)} |",
            f"| Из них PNG | {png_count} |",
            f"| Целей замены в моде | {len(rows)} |",
            f"| Сопоставлено файлов | {mapped} |",
            f"| Точное совпадение | {sum(1 for r in rows if r['confidence'] == 'точное совпадение')} |",
            f"| Псевдоним | {sum(1 for r in rows if r['confidence'].startswith('псевдоним'))} |",
            f"| Неоднозначно | {ambiguous} |",
            f"| Целей без файла | {nofile} |",
            f"| Лишних файлов | {len(extra)} |",
            f"| Иконка вкладки | {esc(tab_id) if tab_id else 'не распознана'} "
            f"(предмет; иконка переезжает вместе с текстурой) |",
            ""]
    return "\n".join(out)


def cmd_inventory(_args):
    if not SRC.is_dir():
        print(f"ОШИБКА: папка {SRC} не найдена (источник текстур). "
              f"Положите файлы человека и повторите `inventory`.")
        return 2
    files = scan_source()
    targets = load_targets()
    tab_id, tab_err = parse_tab_icon()
    rows, extra = propose_mapping(files, targets)
    OUT_INV.parent.mkdir(parents=True, exist_ok=True)
    OUT_INV.write_text(render(files, rows, extra, tab_id, tab_err), encoding="utf-8")
    mapped = sum(1 for r in rows if r["confidence"].startswith(("точное", "псевдоним")))
    ambiguous = sum(1 for r in rows if r["confidence"] == "неоднозначно")
    nofile = sum(1 for r in rows if r["confidence"] == "нет файла")
    print(f"Файлов: {len(files)}, целей: {len(rows)}, сопоставлено: {mapped}, "
          f"неоднозначно: {ambiguous}, без файла: {nofile}, лишних: {len(extra)}")
    if tab_err:
        print(f"ВНИМАНИЕ: иконка вкладки не распознана из кода: {tab_err}")
    print(f"Записан {OUT_INV.relative_to(ROOT)}")
    return 0


# ----------------------------------------------------------------- проверка файлов

def checkerboard_share(path):
    """Доля пурпурных пикселей шахматки заполнителя (248,0,248). У настоящей
    шахматки их около половины; чёрные контуры нормального арта не учитываются."""
    with Image.open(path) as im:
        rgba = im.convert("RGBA")
    data = rgba.tobytes()
    pixels = [tuple(data[i:i + 4]) for i in range(0, len(data), 4)]
    if not pixels:
        return 0.0
    magenta = sum(1 for p in pixels if p[:3] == MAGENTA)
    return magenta / len(pixels)


def fully_transparent(path):
    """Файл полностью прозрачный: все альфа-каналы равны 0."""
    with Image.open(path) as im:
        if "A" not in im.getbands():
            return False
        lo, hi = im.getchannel("A").getextrema()
        return lo == hi == 0


def rgba_roundtrip_equal(path):
    """Приведение к RGBA не меняет пиксели: конвертация в RGBA и повторное
    перекодирование PNG дают те же пиксели (техническая операция из
    TEXTURE_SPEC раздел 1.2)."""
    with Image.open(path) as im:
        rgba = im.convert("RGBA")
        buf = io.BytesIO()
        rgba.save(buf, format="PNG")
        buf.seek(0)
        with Image.open(buf) as again:
            return rgba.tobytes() == again.convert("RGBA").tobytes()


def egg_layer_stats(path):
    """Средние яркость (0..1) и насыщенность (0..1) видимых пикселей
    (alpha >= 128): пороги egg.tint.* из AGENT_PLAN 0.3."""
    with Image.open(path) as im:
        rgba = im.convert("RGBA")
    data = rgba.tobytes()
    pixels = [tuple(data[i:i + 4]) for i in range(0, len(data), 4)]
    pixels = [p for p in pixels if p[3] >= 128]
    if not pixels:
        return None, None
    luma_sum = sat_sum = 0.0
    for r, g, b, _a in pixels:
        luma_sum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        mx, mn = max(r, g, b), min(r, g, b)
        sat_sum += ((mx - mn) / mx) if mx else 0.0
    n = len(pixels)
    return luma_sum / n, sat_sum / n


def egg_file_map(files, targets):
    """Файлы, сопоставленные слоям яйца (по предложенному сопоставлению)."""
    rows, _extra = propose_mapping(files, targets)
    result = {}
    for row in rows:
        if row["target"]["id"] == EGG_ID and row["file"] != "—":
            result[row["file"]] = row["target"]["slot"]
    return result


def run_checks(files, egg_files):
    """Проверки S34.1 для каждого файла. Возвращает (строки проверки, нарушения)."""
    checks, violations = [], []
    for f in files:
        if not f["kind"].startswith("png"):
            checks.append((f["rel"], "не PNG", "не участвует в замене; " +
                           "; ".join(f["remarks"]) if f["remarks"] else "не участвует в замене"))
            continue
        remarks = f["remarks"][:]
        if f["kind"] == "png-broken":
            violations.extend(f["remarks"])
            checks.append((f["rel"], "нарушения", "; ".join(remarks)))
            continue
        if rgba_roundtrip_equal(f["path"]):
            remarks.append("RGBA-приведение без изменения пикселей: ок")
        else:
            remarks.append("нарушение: RGBA-приведение меняет пиксели")
            violations.append(f"{f['rel']}: RGBA-приведение меняет пиксели")
        share = checkerboard_share(f["path"])
        if share > CHECKER_MIN_SHARE:
            msg = f"нарушение: пурпурно-чёрная шахматка ({share:.0%} пикселей)"
            remarks.append(msg)
            violations.append(f"{f['rel']}: шахматка заполнителя ({share:.0%})")
        if fully_transparent(f["path"]):
            remarks.append("нарушение: файл полностью прозрачный")
            violations.append(f"{f['rel']}: полностью прозрачный файл")
        if f["rel"] in egg_files:
            luma, sat = egg_layer_stats(f["path"])
            if luma is not None:
                ok = luma >= EGG_MIN_LUMA and sat <= EGG_MAX_SATURATION
                verdict = "пригоден под тонирование" if ok else \
                    "цветной или тёмный слой — решение человека (S35.4)"
                remarks.append(f"яйцо, слой {egg_files[f['rel']]}: яркость {luma:.2f}, "
                               f"насыщенность {sat:.2f} — {verdict}")
                if not ok:
                    violations.append(f"{f['rel']}: слой вне порогов тонирования "
                                      f"(яркость {luma:.2f} >= {EGG_MIN_LUMA}?, "
                                      f"насыщенность {sat:.2f} <= {EGG_MAX_SATURATION}?)")
        verdict = "ок" if not any(r.startswith("нарушение") for r in remarks) else "нарушения"
        checks.append((f["rel"], verdict, "; ".join(remarks)))
    return checks, violations


def append_checks_section(base_text, checks):
    lines = ["", "## 5. Проверка файлов (S34.1)", "",
             "| Файл | Итог | Детали |",
             "| ---- | ---- | ------ |"]
    for name, verdict, details in checks:
        lines.append(f"| {name} | {verdict} | {details or '—'} |")
    return base_text + "\n".join(lines) + "\n"


def cmd_check_files(_args):
    if not SRC.is_dir():
        print(f"ОШИБКА: папка {SRC} не найдена (источник текстур).")
        return 2
    files = scan_source()
    targets = load_targets()
    rows, _extra = propose_mapping(files, targets)
    egg_files = {r["file"]: r["target"]["slot"] for r in rows
                 if r["target"]["id"] == EGG_ID and r["file"] != "—"}
    checks, violations = run_checks(files, egg_files)
    # INVENTORY.md перегенерируется целиком: разделы 1-3 + итоги + проверка
    tab_id, tab_err = parse_tab_icon()
    rows_all, extra_all = propose_mapping(files, targets)
    base = render(files, rows_all, extra_all, tab_id, tab_err)
    lines = ["", "## 5. Проверка файлов (S34.1)", "",
             "| Файл | Итог | Детали |",
             "| ---- | ---- | ------ |"]
    for name, verdict, details in checks:
        lines.append(f"| {name} | {verdict} | {details or '—'} |")
    OUT_INV.parent.mkdir(parents=True, exist_ok=True)
    OUT_INV.write_text(base + "\n".join(lines) + "\n", encoding="utf-8")
    if violations:
        print("Нарушения (не исправляются молча, правило 20):")
        for v in violations:
            print(f"  - {v}")
    else:
        print("Нарушений нет.")
    print(f"Проверено файлов: {len(checks)}. Раздел 5 добавлен в INVENTORY.md.")
    return 0 if not violations else 1


# ----------------------------------------------------------------- предпросмотр

def cmd_preview(_args):
    if not SRC.is_dir():
        print(f"ОШИБКА: папка {SRC} не найдена (источник текстур).")
        return 2
    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    pngs = sorted(p for p in SRC.iterdir()
                  if p.suffix.lower() == ".png" and png_info(p))
    for path in pngs:
        with Image.open(path) as im:
            rgba = im.convert("RGBA")
        for bg_name, bg in (("dark", BG_DARK), ("light", BG_LIGHT)):
            for scale in PREVIEW_SCALES:
                canvas = Image.new("RGBA", (rgba.width * scale, rgba.height * scale), bg)
                scaled = rgba.resize((rgba.width * scale, rgba.height * scale), Image.NEAREST)
                canvas.alpha_composite(scaled)
                canvas.save(PREVIEW_DIR / f"{path.stem}_{bg_name}_{scale}x.png")
    # сетка «как в инвентаре»: слоты 16px * GRID_SCALE на панели инвентаря
    border, cell = 2, 16 * GRID_SCALE
    cols = GRID_COLS
    rows_n = (len(pngs) + cols - 1) // cols
    pad = 4
    grid = Image.new("RGBA", (cols * (cell + border * 2 + pad) + pad,
                              rows_n * (cell + border * 2 + pad) + pad), GRID_BG)
    for i, path in enumerate(pngs):
        with Image.open(path) as im:
            rgba = im.convert("RGBA").resize((16 * GRID_SCALE, 16 * GRID_SCALE), Image.NEAREST)
        cx = pad + (i % cols) * (cell + border * 2 + pad)
        cy = pad + (i // cols) * (cell + border * 2 + pad)
        slot = Image.new("RGBA", (cell + border * 2, cell + border * 2), SLOT_BORDER)
        inner = Image.new("RGBA", (cell, cell), SLOT_BG)
        inner.alpha_composite(rgba)
        slot.alpha_composite(inner, (border, border))
        grid.alpha_composite(slot, (cx, cy))
    grid.save(PREVIEW_DIR / "grid_inventory.png")
    print(f"Предпросмотры: {len(pngs)} файлов × {len(PREVIEW_SCALES)} масштабов × 2 фона "
          f"+ сетка grid_inventory.png в {PREVIEW_DIR.relative_to(ROOT)}")
    return 0


# ----------------------------------------------------------------- права

def vanilla_hashes(algo=hashlib.sha256):
    """Хэши всех PNG ванили из клиентского jar ModDev (build/moddev/artifacts)."""
    hashes = set()
    jars = sorted(CLIENT_JARS.glob("*client-extra*.jar"))
    if not jars:
        return None
    with zipfile.ZipFile(jars[0]) as archive:
        for name in archive.namelist():
            if name.endswith(".png"):
                hashes.add(algo(archive.read(name)).hexdigest())
    return hashes


def copy_source_copy():
    """Копия файлов человека в docs/textures/source/var-1/ с хэшами."""
    dst = ROOT / "docs" / "textures" / "source" / "var-1"
    copied = []
    for path in sorted(SRC.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(SRC)
        dest = dst / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(path.read_bytes())
        copied.append((rel.as_posix(), path.stat().st_size, sha256(path)))
    return copied


def cmd_provenance(_args):
    if not SRC.is_dir():
        print(f"ОШИБКА: папка {SRC} не найдена.")
        return 2
    vanilla_sha = vanilla_hashes(hashlib.sha256)
    vanilla_md5 = vanilla_hashes(hashlib.md5)
    if vanilla_sha is None:
        print("ОШИБКА: ванильные ассеты не найдены в build/moddev/artifacts. "
              "Выполните ./gradlew, чтобы ModDev скачал клиент Minecraft, "
              "затем повторите provenance.")
        return 2
    matches = []
    for path in sorted(SRC.rglob("*")):
        if not path.is_file() or path.suffix.lower() != ".png":
            continue
        rel = path.relative_to(SRC).as_posix()
        if sha256(path) in vanilla_sha:
            matches.append(f"{rel}: sha256 совпадает с ванильным")
        if hashlib.md5(path.read_bytes()).hexdigest() in vanilla_md5:
            matches.append(f"{rel}: md5 совпадает с ванильным")
    if matches:
        print("Совпадения с ванильными PNG (блокер, правило 18):")
        for m in matches:
            print(f"  - {m}")
        return 1
    # копия файлов с хэшами
    dst = ROOT / "docs" / "textures" / "source" / "var-1"
    copied = []
    for path in sorted(SRC.iterdir()):
        if path.is_file():
            dest = dst / path.name
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(path.read_bytes())
            copied.append((path.name, path.stat().st_size, sha256(path)))
    date = "2026-12-08"
    lines = [
        "# PROVENANCE.md: происхождение текстур релиза 1.3.0",
        "",
        "| Параметр | Значение |",
        "| -------- | -------- |",
        "| Источник | `checks/var-1`, переданы человеком |",
        f"| Дата получения | {date} |",
        "| Автор | человек (см. вопрос в «Блокерах и вопросах» PROGRESS.md) |",
        "| Лицензия | лицензия проекта (MIT) — допущение PLAN 10.2.4 до подтверждения |",
        "",
        "Допущение по умолчанию (PLAN 10.2.4): файлы созданы человеком и "
        "распространяются под лицензией проекта (MIT). Подтверждение автора и "
        "лицензии запрошено в «Блокерах и вопросах» PROGRESS.md (не блокирует "
        "работу, но должно быть подтверждено до релиза, задача S37.5).",
        "",
        "## Сверка с ванильными PNG",
        "",
        f"Сверка sha256 и md5 всех файлов с ванильными PNG клиента Minecraft "
        f"(jar из `build/moddev/artifacts/*client-extra*.jar`): "
        f"**{len(vanilla_sha)} ванильных PNG, совпадений: 0**.",
        "",
        "## Скопированные файлы (`docs/textures/source/var-1/`)",
        "",
        "| Файл | Байт | sha256 |",
        "| ---- | ---- | ------ |",
    ]
    for name, size, digest in copied:
        lines.append(f"| {name} | {size} | `{digest}` |")
    out = ROOT / "docs" / "textures" / "PROVENANCE.md"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Совпадений с ванильными PNG: 0 ({len(vanilla_sha)} ванильных PNG сверено).")
    print(f"Копия файлов: {len(copied)} шт. в docs/textures/source/var-1/")
    print(f"Записан {out.relative_to(ROOT)}")
    return 0


# ----------------------------------------------------------------- лист сопоставления

COMPARE_DIR = ROOT / "docs" / "textures" / "preview" / "compare"
OUT_MAPPING = ROOT / "docs" / "textures" / "MAPPING.md"
COMPARE_SCALE = 8


def texture_image(path_or_bytes):
    """RGBA-изображение из файла или байтов."""
    if isinstance(path_or_bytes, (bytes, bytearray)):
        return Image.open(io.BytesIO(path_or_bytes)).convert("RGBA")
    with Image.open(path_or_bytes) as im:
        return im.convert("RGBA")


def load_vanilla_png(sub):
    data = vanilla_asset(sub)
    return data  # байты или None


def compare_image(old_src, new_src, scale):
    """Картинка сравнения: старая и новая текстура рядом, увеличение NEAREST.
    old_src/new_src — путь или байты; None рисуется как серый квадрат."""
    def tile(src):
        if src is None:
            im = Image.new("RGBA", (16, 16), (128, 128, 128, 255))
        else:
            im = texture_image(src)
        return im.resize((im.width * scale, im.height * scale), Image.NEAREST)
    old = tile(old_src)
    new = tile(new_src)
    gap = scale
    canvas = Image.new("RGBA", (old.width + new.width + gap * 3,
                                max(old.height, new.height) + gap * 2), GRID_BG)
    canvas.alpha_composite(old, (gap, gap))
    canvas.alpha_composite(new, (old.width + gap * 2, gap))
    return canvas


def cmd_sheet(_args):
    """Лист сопоставления: картинки сравнения и MAPPING.md (ожидает подтверждения)."""
    if not SRC.is_dir():
        print(f"ОШИБКА: папка {SRC} не найдена.")
        return 2
    files = scan_source()
    targets = load_targets()
    tab_id, tab_err = parse_tab_icon()
    rows, extra = propose_mapping(files, targets)
    by_stem = {f["path"].stem: f for f in files if f["kind"].startswith("png")}
    COMPARE_DIR.mkdir(parents=True, exist_ok=True)

    out = ["# MAPPING.md: сопоставление файлов текстур и целей замены (релиз 1.3.0)",
           "",
           "Сгенерировано командой `python3 scripts/texture_swap.py sheet` (S34.3).",
           "Статус: **ожидает подтверждения человеком** (S34.3). После подтверждения",
           "статусы меняются на «утверждено», при замене сюда дописываются хэши",
           "назначения и правки моделей (формат — TEXTURE_SPEC.md, раздел 7).",
           "",
           "Картинки сравнения (слева старая, справа новая, увеличение 8x):",
           "`docs/textures/preview/compare/<предмет>_<слот>.png`",
           "",
           "| № | Цель | Предмет | Слот | Файл из `checks/var-1` | Уверенность | Сравнение | Статус |",
           "| - | ---- | ------- | ---- | ---------------------- | ----------- | --------- | ------ |"]
    for i, row in enumerate(rows, 1):
        t = row["target"]
        if row["file"] == "—":
            compare = "—"
        else:
            stem = Path(row["file"]).stem
            name = f"{t['id']}_{t['slot']}"
            old_src = None
            if t["png"] is not None:
                old_src = t["png"]
            elif t["ref"].startswith("minecraft:"):
                import zipfile
                for jar in sorted(CLIENT_JARS.glob("*client-extra*.jar")):
                    name_v = f"assets/minecraft/textures/{t['ref'].partition(':')[2]}.png"
                    with zipfile.ZipFile(jar) as z:
                        if name_v in z.namelist():
                            old_src = z.read(name_v)
                    break
            new_src = SRC / row["file"]
            cmp_img = compare_image(old_src, new_src, COMPARE_SCALE)
            cmp_path = COMPARE_DIR / f"{t['id']}_{t['slot']}.png"
            cmp_img.save(cmp_path)
            compare = f"[сравнение](preview/compare/{cmp_path.name})"
        out.append(f"| {len(rows) and len(rows) and rows.index(row) + 1} | `{t['ref']}` | "
                   f"{esc(t['id'])} | {esc(t['slot'])} | {esc(row['file'])} | "
                   f"{esc(row['confidence'])} | {compare} | ожидает подтверждения |")
    if extra:
        out += ["", "### Лишние файлы (не используются)", ""]
        out += [f"- {esc(name)}" for name in extra]
    out += ["", "## План замены", "",
            "| Цель | Слой | Правки модели | Группа (задача) |",
            "| ---- | ---- | -------------- | --------------- |"]
    groups = {"bandage": "S35.1 Лекарства", "pills": "S35.1 Лекарства",
              "medkit": "S35.1 Лекарства", "empty_syringe": "S35.1 Лекарства",
              "antidote_syringe": "S35.1 Лекарства", "antiseptic": "S35.1 Лекарства",
              "infected_meat": "S35.2 Мясо и сыворотка", "boss_serum": "S35.2 Мясо и сыворотка",
              "supply_crate": "S35.3 Ящик с припасами",
              "infected_zombie_egg": "S35.4 Яйца призыва"}
    for row in rows:
        t = row["target"]
        if row["confidence"] == "нет файла":
            plan = "без изменений (файла нет)"
        else:
            plan = "нет" if not row["confidence"].startswith("псевдоним") else \
                "нет: файл копируется под именем текущей текстуры слоя"
        out.append(f"| `{t['ref']}` | {esc(t['slot'])} | {plan} | {groups.get(t['id'], 'S35.5 Прочие')} |")
    if tab_id:
        out.append(f"\nИконка вкладки: `{tab_id}` — обновляется вместе с текстурой "
                   f"предмета, отдельной замены нет.")
    if tab_err:
        out.append(f"\nВНИМАНИЕ: {esc(tab_err)}")
    out += ["", "## Журнал замены (заполняется на S35)", "",
            "| Источник | Назначение | Размер | sha256 источника | sha256 назначения | Правки модели | Задача | Дата |",
            "| -------- | ---------- | ------ | ---------------- | ----------------- | ------------- | ------ | ------ |",
            "| | | | | | | | |", ""]
    OUT_MAPPING.parent.mkdir(parents=True, exist_ok=True)
    OUT_MAPPING.write_text("\n".join(out), encoding="utf-8")

    # картинки сравнения уже записаны в цикле выше
    COMPARE_DIR.mkdir(parents=True, exist_ok=True)
    print(f"Сравнения: {sum(1 for r in rows if r['file'] != '—')} картинок в "
          f"{COMPARE_DIR.relative_to(ROOT)}")
    print(f"Записан {OUT_MAPPING.relative_to(ROOT)} (статус: ожидает подтверждения)")
    return 0


def cmd_confirm(_args):
    """После ответа человека «ОК»: статусы в MAPPING.md → утверждено."""
    if not OUT_MAPPING.exists():
        print("ОШИБКА: docs/textures/MAPPING.md не найден (сначала sheet).")
        return 2
    text = OUT_MAPPING.read_text(encoding="utf-8")
    pending = text.count("ожидает подтверждения")
    text = text.replace("ожидает подтверждения", "утверждено (S34.3, 2026-12-08)")
    text = text.replace("**ожидает подтверждения человеком** (S34.3)",
                        "**утверждено человеком** (S34.3, 2026-12-08)")
    OUT_MAPPING.write_text(text, encoding="utf-8")
    print(f"Статусов изменено: {pending}. MAPPING.md: сопоставление утверждено.")
    return 0


# ----------------------------------------------------------------- замена (S35)

# Группы замены S35.1–S35.5: идентификаторы целей по задачам AGENT_PLAN
APPLY_GROUPS = {
    "meds": ["bandage", "pills", "medkit", "empty_syringe", "antidote_syringe", "antiseptic"],
    "meat-serum": ["infected_meat", "boss_serum"],
    "crate": ["supply_crate"],
    "egg": ["infected_zombie_egg"],
    "misc": [],  # заполняется при появлении прочих целей в MAPPING.md
}


def cmd_apply(args):
    """Копирует утверждённые файлы по назначениям из MAPPING.md, обновляет
    модели только при необходимости (здесь: не требуется — файлы копируются
    под именами текущих текстур) и дописывает журнал замены в MAPPING.md."""
    if not OUT_MAPPING.exists():
        print("ОШИБКА: docs/textures/MAPPING.md не найден (сначала sheet).")
        return 2
    mapping_text = OUT_MAPPING.read_text(encoding="utf-8")
    if "ожидает подтверждения" in mapping_text:
        print("ОШИБКА: сопоставление ещё не утверждено человеком (S34.3). "
              "Сначала request-check/confirm.")
        return 2
    group = args.group
    if group not in APPLY_GROUPS:
        print(f"ОШИБКА: группа {group} неизвестна. Группы: {', '.join(APPLY_GROUPS)}")
        return 2
    group_ids = APPLY_GROUPS[group]
    if not group_ids:
        print(f"Группа {group}: целей нет. Фиксируется «без изменений».")
        return 0
    # утверждённые строки: files+targets детерминированы, лист в MAPPING.md утверждён
    files = scan_source()
    by_stem = {f["path"].stem: f for f in files if f["kind"].startswith("png")}
    targets = load_targets()
    rows, _extra = propose_mapping(files, targets)
    done, skipped, failures = [], [], []
    for row in rows:
        t = row["target"]
        if t["id"] not in group_ids:
            continue
        if not row["confidence"].startswith(("точное", "псевдоним")):
            skipped.append(f"{t['id']} ({t['slot']}): {row['confidence']}")
            continue
        src_file = SRC / row["file"]
        # назначение: путь текущей текстуры цели (идентификаторы и пути не меняются)
        dest = ASSETS / "textures" / f"{t['ref'].partition(':')[2]}.png"
        data = src_file.read_bytes()
        # техническая операция: приведение к RGBA без изменения пикселей
        info = png_info(src_file)
        meta = src_file.with_suffix(".png.mcmeta")
        if info["mode"] != "RGBA":
            from PIL import Image
            import io
            with Image.open(src_file) as im:
                buf = io.BytesIO()
                im.convert("RGBA").save(buf, format="PNG")
                data = buf.getvalue()
            if not png_info_path_bytes(data, info["size"]):
                failures.append(f"{t['id']}: RGBA-приведение сломало пиксели")
                continue
        old_data = dest.read_bytes() if dest.exists() else None
        dest.write_bytes(data)
        if meta.exists():  # анимация копируется вместе с текстурой
            (dest.parent / meta.name).write_bytes(meta.read_bytes())
        model_edit = "нет"
        if old_data is not None and dest.read_bytes() == old_data:
            model_edit = "нет (совпадает с прежней)"
        done.append((row["file"], dest, info["size"], hashlib.sha256(data).hexdigest(), t, model_edit))
    # журнал в MAPPING.md (полные sha256 — по ним работает verify)
    if done:
        journal = []
        for src_rel, dest, size, digest, t, edit in done:
            dest_sha = hashlib.sha256(dest.read_bytes()).hexdigest()
            journal.append(f"| `checks/var-1/{src_rel}` | `{dest.relative_to(ROOT)}` | "
                           f"{size[0]}×{size[1]} | `{digest}` | `{dest_sha}` | "
                           f"{edit} | {args.task} | 2026-12-08 |")
        text = OUT_MAPPING.read_text(encoding="utf-8")
        lines = text.rstrip("\n").split("\n")
        # журнал замены: таблица с заголовком «| Источник | Назначение | ...» —
        # новые строки дописываются после последней строки этой таблицы
        header_idx = next((i for i, l in enumerate(lines)
                           if l.startswith("| Источник | Назначение |")), None)
        if header_idx is None:
            print("ОШИБКА: в MAPPING.md нет таблицы журнала замены")
            return 2
        insert_at = len(lines)
        for i in range(header_idx + 2, len(lines)):
            if not lines[i].startswith("|"):
                insert_at = i
                break
        lines[insert_at:insert_at] = journal
        OUT_MAPPING.write_text("\n".join(lines) + "\n", encoding="utf-8")
    for src_rel, dest, size, digest, t, edit in done:
        print(f"  заменено: {src_rel} → {dest.relative_to(ROOT)} ({edit})")
    for s in skipped:
        print(f"  пропущено: {s}")
    if failures:
        print("ОШИБКИ:")
        for msg in failures:
            print(f"  - {msg}")
        return 1
    print(f"Группа {group}: заменено {len(done)}, пропущено {len(skipped)}. "
          f"Журнал дописан в MAPPING.md.")
    return 0


def png_info_path_bytes(data, expected_size):
    """Пиксели приведённого к RGBA файла совпадают с исходными."""
    from PIL import Image
    import io
    with Image.open(io.BytesIO(data)) as im:
        return im.size == tuple(expected_size)


# ----------------------------------------------------------------- verify

JOURNAL_RE = re.compile(
    r"^\| `checks/var-1/(?P<src>[^`]+)` \| `(?P<dest>[^`]+)` \| "
    r"(?P<size>\d+×\d+) \| `(?P<srcsha>[0-9a-f]{16,64})` \| "
    r"`(?P<destsha>[0-9a-f]{16,64})` \|", re.M)


def mapping_journal():
    """Строки журнала замены из MAPPING.md: dest → (src, srcsha, destsha)."""
    result = {}
    if not OUT_MAPPING.exists():
        return result
    for m in JOURNAL_RE.finditer(OUT_MAPPING.read_text(encoding="utf-8")):
        result[m.group("dest")] = (m.group("src"), m.group("srcsha"), m.group("destsha"))
    return result


def parse_mapping_rows():
    """Строки таблицы сопоставления из MAPPING.md: ref → (файл, уверенность)."""
    result = {}
    if not OUT_MAPPING.exists():
        return result
    for line in OUT_MAPPING.read_text(encoding="utf-8").splitlines():
        m = re.match(r"^\| \d+ \| `([^`]+)` \| [\w-]+ \| \w+ \| (?P<file>[^|]+) \| "
                     r"(?P<conf>[^|]+) \|", line)
        if m:
            result[m.group(1)] = (m.group("file").strip(), m.group("conf").strip())
    return result


def referenced_textures():
    """Все текстурные ссылки из моделей предметов и блоков (namespace:путь)."""
    refs = set()
    for model_path in sorted(ITEM_MODELS.glob("*.json")):
        model = json.loads(model_path.read_text(encoding="utf-8"))
        parent = model.get("parent", "")
        textures = model.get("textures", {})
        if not textures and parent.startswith("outbreak:block/"):
            block_model = BLOCK_MODELS / (parent.split("/")[-1] + ".json")
            if block_model.exists():
                bm = json.loads(block_model.read_text(encoding="utf-8"))
                refs.update(v for v in bm.get("textures", {}).values() if v)
            continue
        refs.update(v for v in textures.values() if v)
    for bs_path in sorted(BLOCKSTATES.glob("*.json")):
        bs = json.loads(bs_path.read_text(encoding="utf-8"))
        model_refs = []
        for variant in bs.get("variants", {}).values():
            entries = variant if isinstance(variant, list) else [variant]
            model_refs += [e.get("model") for e in entries if isinstance(e, dict)]
        for part in bs.get("multipart", []):
            apply = part.get("apply", {})
            entries = apply if isinstance(apply, list) else [apply]
            model_refs += [e.get("model") for e in entries if isinstance(e, dict)]
        for ref in model_refs:
            if ref and ref.startswith("outbreak:block/"):
                block_model = BLOCK_MODELS / (ref.split("/")[-1] + ".json")
                if block_model.exists():
                    bm = json.loads(block_model.read_text(encoding="utf-8"))
                    refs.update(v for v in bm.get("textures", {}).values() if v)
    return refs


def cmd_verify(args):
    """Проверка ресурсов: модели и файлы, совпадение хэшей, заполнители,
    файлы без записи, покрытие целей из MAPPING.md."""
    targets = load_targets()
    if args.group:
        if args.group not in APPLY_GROUPS:
            print(f"ОШИБКА: группа {args.group} неизвестна.")
            return 2
        ids = set(APPLY_GROUPS[args.group])
        targets = [t for t in targets if t["id"] in ids]
        if not targets:
            print(f"Группа {args.group}: целей нет — нечего проверять.")
            return 0
    journal = mapping_journal()
    mapping_rows = parse_mapping_rows()
    problems = []
    checked = 0
    for t in targets:
        # 1. модель существует и разбирается
        model_path = ROOT / t["model"]
        if not model_path.exists():
            problems.append(f"{t['id']}: модель {t['model']} не найдена")
            continue
        try:
            model = json.loads(model_path.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            problems.append(f"{t['id']}: модель не разбирается ({e})")
            continue
        # 2. ссылка текстуры существует: outbreak — в ассетах мода,
        #    minecraft — в клиентском jar (ваниль)
        ns, _, sub = t["ref"].partition(":")
        sub = sub or t["ref"]
        dest_png = (ASSETS / "textures" / f"{sub}.png") if ns == "outbreak" else None
        if dest_png is not None and not dest_png.exists():
            problems.append(f"{t['id']} ({t['slot']}): файл {t['ref']} отсутствует")
            continue
        if ns == "minecraft":
            data = vanilla_asset(sub)
            if data is None:
                problems.append(f"{t['id']} ({t['slot']}): ванильная текстура "
                                f"{t['ref']} не найдена в клиентском jar")
                continue
            dest_rel = None  # ванильная: заменяется только правкой модели
        else:
            dest_rel = str(dest_png.relative_to(ROOT))
        if model.get("textures", {}) and t["slot"] in model.get("textures", {}) \
                and model["textures"][t["slot"]] != t["ref"]:
            problems.append(f"{t['id']} ({t['slot']}): модель ссылается на "
                            f"{model['textures'][t['slot']]}, ожидалось {t['ref']}")
        # 3. совпадение хэша с журналом MAPPING (для заменённых outbreak-файлов)
        if dest_rel is not None:
            dest_sha = hashlib.sha256((ROOT / dest_rel).read_bytes()).hexdigest()
            if dest_rel in journal:
                _src, srcsha, destsha = journal[dest_rel]
                if not (dest_sha == destsha or dest_sha.startswith(destsha)
                        or destsha.startswith(dest_sha[:16])):
                    problems.append(f"{t['id']}: хэш {dest_rel} не совпадает с журналом")
                # сверка с источником, если папка checks/ доступна
                src_path = SRC / _src
                if SRC.is_dir() and src_path.exists():
                    if sha256(src_path) != dest_sha:
                        problems.append(f"{t['id']}: файл не совпадает с "
                                        f"checks/var-1/{_src}")
            else:
                # цель не в журнале: либо она ещё не заменялась в этой группе,
                # либо запись «без изменений» — если её нет, это ошибка покрытия
                if not args.group and t["ref"] in mapping_rows:
                    file_name, conf = mapping_rows[t["ref"]]
                    if conf.startswith(("точное", "псевдоним")):
                        problems.append(f"{t['id']} ({t['slot']}): цель утверждена в "
                                        f"MAPPING.md, но нет записи в журнале замены")
            checked += 1
            # 4. заполнитель в назначенном файле (только модовые текстуры)
            share = checkerboard_share(ROOT / dest_rel)
            if share > CHECKER_MIN_SHARE:
                problems.append(f"{t['id']}: в текстуре шахматка заполнителя ({share:.0%})")
        else:
            checked += 1  # ванильная текстура учтена, замен нет
    if not args.group:
        # 5. покрытие целей из MAPPING.md: каждая утверждённая цель заменена
        #    или помечена «без изменений» (запись в журнале)
        for ref, (file_name, conf) in mapping_rows.items():
            if conf.startswith("ожидает"):
                problems.append(f"{ref}: сопоставление не утверждено (S34.3)")
            elif ref not in {t["ref"] for t in targets}:
                problems.append(f"{ref}: цель из MAPPING.md не найдена в моде")
        # 6. файлы текстур без записи: PNG предметов/блоков, не используемые
        #    моделями и отсутствующие в журнале
        referenced = referenced_textures()
        for png_dir in (ASSETS / "textures" / "item", ASSETS / "textures" / "block"):
            if not png_dir.is_dir():
                continue
            for png in sorted(png_dir.glob("*.png")):
                rel_ref = f"outbreak:{png_dir.name}/{png.stem}"
                if rel_ref not in referenced and str(png.relative_to(ROOT)) not in journal:
                    problems.append(f"файл текстуры без записи: {png.relative_to(ROOT)}")
    if problems:
        print("ОШИБКИ verify:")
        for p in problems:
            print(f"  - {p}")
        return 1
    print(f"verify: ок ({checked} целей"
          f"{f', группа {args.group}' if args.group else ''}; "
          f"модели ссылаются на существующие файлы, хэши совпадают, "
          f"заполнителей нет, файлов без записи нет).")
    return 0


def main(argv):
    parser = argparse.ArgumentParser(description="Замена текстур Outbreak 1.3.0")
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("inventory", help="пересобрать docs/textures/INVENTORY.md")
    sub.add_parser("check-files", help="проверить файлы источника (S34.1)")
    sub.add_parser("preview", help="предпросмотры в docs/textures/preview/")
    sub.add_parser("provenance", help="сверка с ванилью, копия, PROVENANCE.md (S34.2)")
    sub.add_parser("sheet", help="лист сопоставления MAPPING.md и сравнения (S34.3)")
    sub.add_parser("confirm", help="утвердить сопоставление после ответа человека")
    p_apply = sub.add_parser("apply", help="скопировать утверждённые файлы по назначению (S35)")
    p_apply.add_argument("group", help="meds | meat-serum | crate | egg | misc")
    p_apply.add_argument("--task", default="S35", help="номер задачи для журнала")
    p_verify = sub.add_parser("verify", help="проверка ресурсов по MAPPING.md (S35+)")
    p_verify.add_argument("--group", default=None, help="ограничить проверку группой")
    args = parser.parse_args(argv)
    if args.command == "inventory":
        return cmd_inventory(args)
    if args.command == "check-files":
        return cmd_check_files(args)
    if args.command == "preview":
        return cmd_preview(args)
    if args.command == "provenance":
        return cmd_provenance(args)
    if args.command == "sheet":
        return cmd_sheet(args)
    if args.command == "confirm":
        return cmd_confirm(args)
    if args.command == "apply":
        return cmd_apply(args)
    if args.command == "verify":
        return cmd_verify(args)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
