#!/usr/bin/env python3
"""Инвентаризация, проверка и замена текстур предметов мода Outbreak (релиз 1.3.0).

Источник новых текстур: checks/var-1 (только чтение). Правила: PLAN.md релиза
1.3.0 (разделы 3, 4), константы по умолчанию — раздел 0.3 AGENT_PLAN.md.

Команды:
  inventory    — пересобирает docs/textures/INVENTORY.md: файлы checks/var-1,
                 цели замены в моде (модели, блоки, слои, иконка вкладки),
                 предложенное сопоставление по именам, итоговые счётчики.

Использование:
    python3 scripts/texture_swap.py inventory

Остальные команды (check-files, preview, apply, verify) добавляются задачами
S34.1 и S35; папка checks/ им не требуется после подтверждения сопоставления.
"""

import argparse
import hashlib
import json
import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "checks" / "var-1"
ASSETS = ROOT / "src/main/resources/assets/outbreak"
OUT = ROOT / "docs" / "textures" / "INVENTORY.md"
CLIENT_JARS = ROOT / "build/moddev/artifacts"

# Константы по умолчанию из AGENT_PLAN 0.3 (PLAN 3.5, 3.6)
MAX_SIDE = 128
MAX_FILE_KB = 64

PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
ITEM_MODELS = ASSETS / "models" / "item"
BLOCK_MODELS = ASSETS / "models" / "block"
BLOCKSTATES = ASSETS / "blockstates"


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
        from PIL import Image
        with Image.open(path) as im:
            info["mode"] = im.mode
            info["size"] = tuple(im.size)
            if "A" in im.getbands():
                alpha = im.getchannel("A")
                lo, hi = alpha.getextrema()
                info["transparent"] = lo < 255
                semi = 0
                if 0 < lo or lo < 255:
                    hist = alpha.histogram()
                    semi = sum(hist[1:255])
                info["semi"] = semi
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


# ----------------------------------------------------------------- цели в моде

def parse_tab_icon():
    """Идентификатор предмета-иконки вкладки из кода Outbreak.java."""
    java = ROOT / "src/main/java/com/skadiproject/outbreak/Outbreak.java"
    if not java.exists():
        return None, "Outbreak.java не найден"
    text = java.read_text(encoding="utf-8")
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


def resolve_size(ref):
    """Размер текстуры по ссылке вида namespace:path. Для outbreak — файл в
    ассетах, для minecraft — поиск в клиентском jar (build/moddev/artifacts)."""
    ns, _, sub = ref.partition(":")
    sub = sub or ref
    if ns == "outbreak":
        png = ASSETS / "textures" / f"{sub}.png"
        if not png.exists():
            return "файл отсутствует", None
        info = png_info(png)
        return (f"{info['size'][0]}×{info['size'][1]}" if info else "не PNG"), png
    if ns == "minecraft":
        for jar in sorted(CLIENT_JARS.glob("*client-extra*.jar")):
            import zipfile
            name = f"assets/minecraft/textures/{sub}.png"
            with zipfile.ZipFile(jar) as z:
                if name in z.namelist():
                    from PIL import Image
                    import io
                    with Image.open(io.BytesIO(z.read(name))) as im:
                        return (f"{im.size[0]}×{im.size[1]} (ваниль)"), None
        return "ванильная (размер сверяется на S34.2)", None
    return "неизвестное пространство имён", None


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


def add_tab_icon_notes(targets):
    """Отметить цель-иконку вкладки (предмет из .icon() в Outbreak.java)."""
    tab_id, err = parse_tab_icon()
    for t in targets:
        t["tab_icon"] = (t["id"] == tab_id and t["kind"] == "предмет")
    return tab_id, err


# ------------------------------------------------------------- файлы источника

def scan_source():
    """Файлы checks/var-1: PNG, .mcmeta и прочие. Путь относительный, ключи
    словаря — технические сведения для таблиц."""
    files = []
    for path in sorted(SRC.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(SRC).as_posix()
        entry = {"rel": rel, "path": path, "bytes": path.stat().st_size,
                 "sha256": sha256(path), "remarks": [], "frames": None}
        if path.suffix.lower() == ".mcmeta":
            entry["kind"] = "mcmeta"
            raw = path.stem  # имя без .mcmeta, пары с PNG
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
        # кадры из парного .mcmeta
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
    """Предложенное сопоставление файл → цель по правилам имён PLAN 3.3."""
    by_stem = {}
    for f in files:
        if f["kind"].startswith("png"):
            by_stem[f["path"].stem] = f
    rows, used = [], set()
    for t in targets:
        candidates = []
        if t["kind"] == "предмет" and t["slot"] == "layer0" and t["id"] in by_stem:
            candidates.append(("точное совпадение", by_stem[t["id"]]))
        # слой: <id>_<слой> или совпадение с именем текущей текстуры слоя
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


def render(files, rows, extra, tab_id, tab_err):
    def esc(s):
        return str(s).replace("|", "\\|")

    out = ["# INVENTORY.md: инвентаризация `checks/var-1` и целей замены (релиз 1.3.0)",
           "",
           f"Сгенерировано командой `python3 scripts/texture_swap.py inventory`. "
           f"Источник: `checks/var-1` (только чтение), ресурсы и код мода. Правила "
           f"сопоставления: `PLAN.md` раздел 3.3. Файл перегенерируется командой "
           f"`inventory`, вручную не правится.",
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
            "Иконка вкладки Креатива — предмет-шприц с антидотом (`Outbreak.java`, `.icon`).",
            "",
            "| Цель (слот) | Предмет/блок | Текущая текстура | Модель | Текущий размер | Файл в папке |",
            "| ----------- | ------------ | ---------------- | ------ | -------------- | ------------ |"]
    for row in rows:
        t = row["target"]
        conf = row["confidence"]
        mark = {"точное совпадение": "точное совпадение",
                "псевдоним (имя текущей текстуры слоя)": "псевдоним"}.get(conf, conf)
        out.append(f"| `{t['ref']}` ({esc(t['slot'])}) | {esc(t['id'])} | `{t['ref']}` | "
                   f"`{t['model']}` | {esc(t['size'])} | {mark} |")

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
            f"| Иконка вкладки | {esc(tab_id)} (предмет; иконка переезжает вместе с текстурой) |",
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
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(render(files, rows, extra, tab_id, tab_err), encoding="utf-8")
    mapped = sum(1 for r in rows if r["confidence"].startswith(("точное", "псевдоним")))
    ambiguous = sum(1 for r in rows if r["confidence"] == "неоднозначно")
    nofile = sum(1 for r in rows if r["confidence"] == "нет файла")
    print(f"Файлов: {len(files)}, целей: {len(rows)}, сопоставлено: {mapped}, "
          f"неоднозначно: {ambiguous}, без файла: {nofile}, лишних: {len(extra)}")
    if tab_err:
        print(f"ВНИМАНИЕ: иконка вкладки не распознана из кода: {tab_err}")
    print(f"Записан {OUT.relative_to(ROOT)}")
    return 0


def main(argv):
    parser = argparse.ArgumentParser(description="Замена текстур Outbreak 1.3.0")
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("inventory", help="пересобрать docs/textures/INVENTORY.md")
    # check-files, preview, apply, verify добавляются задачами S34.1 и S35
    args = parser.parse_args(argv)
    if args.command == "inventory":
        return cmd_inventory(args)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
