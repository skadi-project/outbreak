#!/usr/bin/env python3
"""Проверка и учёт документации мода Outbreak (GitHub Wiki: исходники в docs/wiki/, служебное в docs/_meta/).

Состояние документации хранится в front matter каждой страницы (status, source, updated, commit).
Скрипт ничего не пишет сам, кроме команды stamp.

Команды (из корня репозитория: python3 scripts/docs_check.py <команда>):

  status                 Что готово, чего нет, что устарело, какая страница следующая.
                         ЗАПУСКАТЬ В НАЧАЛЕ КАЖДОЙ СЕССИИ документатора.
  check                  Проверка: обязательные страницы, имена файлов по правилам GitHub Wiki,
                         front matter, ссылки [текст](Имя-Страницы), страницы-сироты (достижимость
                         из Home.md), маркеры «недописано», покрытие ключей конфига и реестра.
                         Код возврата 1 при ошибках.
  stale                  Страницы, чьи исходники (source) менялись после коммита страницы.
  tree                   Иерархия страниц с названиями и статусами.
  stamp PATH [PATH...] [--status draft|planned|outdated] [--status reviewed --human-confirmed]
                         Обновить updated и commit в front matter после того, как страница
                         проверена на соответствие коду. Статус reviewed ставит только человек.
"""
import argparse
import re
import subprocess
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs"
WIKI = DOCS / "wiki"

REQUIRED = [
    "wiki/Home.md", "wiki/_Sidebar.md", "wiki/_Footer.md",
    "wiki/About-Overview.md", "wiki/About-Waves.md", "wiki/About-Zombies.md", "wiki/About-Infection.md",
    "wiki/About-Items-And-Recipes.md", "wiki/About-Events.md", "wiki/About-World-Rules.md",
    "wiki/About-Glossary.md", "wiki/About-FAQ.md",
    "wiki/Player-Installation.md", "wiki/Player-First-Days.md", "wiki/Player-Healing-Guide.md",
    "wiki/Player-Events-Guide.md", "wiki/Player-Singleplayer-Vs-Multiplayer.md",
    "wiki/Player-Troubleshooting.md",
    "wiki/Config-Overview.md", "wiki/Config-Client.md", "wiki/Config-Server.md",
    "wiki/Config-Presets.md", "wiki/Config-Cookbook.md", "wiki/Config-Commands.md",
    "wiki/Config-Datapacks.md", "wiki/Config-Server-Admin.md", "wiki/Config-Troubleshooting.md",
    "wiki/Dev-Overview.md", "wiki/Dev-Getting-Started.md", "wiki/Dev-Architecture.md",
    "wiki/Dev-Project-Structure.md", "wiki/Dev-Code-Map.md",
    "wiki/Dev-Package-Core.md", "wiki/Dev-Package-Config.md", "wiki/Dev-Package-Mob.md",
    "wiki/Dev-Package-Infection.md", "wiki/Dev-Package-Item.md", "wiki/Dev-Package-Event.md",
    "wiki/Dev-Package-World.md", "wiki/Dev-Package-Client.md",
    "wiki/Dev-System-Wave.md", "wiki/Dev-System-Infection.md", "wiki/Dev-System-Zombie-AI.md",
    "wiki/Dev-System-Spawning.md", "wiki/Dev-System-Events.md", "wiki/Dev-System-Networking.md",
    "wiki/Dev-System-Persistence.md", "wiki/Dev-System-Performance.md",
    "wiki/Dev-Extension-Points.md", "wiki/Dev-HowTo-Zombie-Variant.md", "wiki/Dev-HowTo-AI-Skill.md",
    "wiki/Dev-HowTo-Event.md", "wiki/Dev-HowTo-Item-And-Recipe.md", "wiki/Dev-HowTo-Config-Option.md",
    "wiki/Dev-HowTo-Sound-And-Lang.md", "wiki/Dev-Writing-An-Addon.md",
    "wiki/Dev-Testing.md", "wiki/Dev-Debugging.md", "wiki/Dev-Code-Style.md",
    "wiki/Dev-Build-And-Release.md", "wiki/Dev-Known-Issues.md",
    "wiki/Ref-Config.md", "wiki/Ref-Commands.md", "wiki/Ref-Registry.md", "wiki/Ref-Events.md",
    "wiki/Ref-Network.md", "wiki/Ref-Data-Files.md", "wiki/Ref-Lang-Keys.md",
    "_meta/inventory.md", "_meta/style-guide.md", "_meta/screenshots-needed.md",
    "_meta/REVIEW.md", "_meta/LOG.md",
]

FM_KEYS = ["title", "audience", "status", "source", "updated", "commit"]
STATUSES = {"draft", "reviewed", "outdated", "planned"}
AUDIENCES = {"player", "admin", "developer", "all"}
MARKERS = ["TODO", "TBD", "FIXME", "АГЕНТ:", "ЗАПОЛНИТЬ", "<!-- fill"]
META_EXEMPT = ("_meta/",)          # страницы _meta могут не иметь входящих ссылок и полного front matter
NO_FM = {"wiki/_Sidebar.md", "wiki/_Footer.md"}   # служебные страницы GitHub Wiki без front matter
SPECIAL = {"_Sidebar.md", "_Footer.md"}
# имя страницы: Раздел-Страница.md, латиница/цифры/дефис, слова с заглавной (DOCS_AGENT.md, раздел 2.1)
PAGE_RE = re.compile(r"^[A-Z][A-Za-z0-9]*(?:-[A-Z0-9][A-Za-z0-9]*)*\.md$")
IMG_RE = re.compile(r"^[a-z0-9]+(?:[-_][a-z0-9]+)*\.(?:png|jpg|gif)$")
# 1.3.1: картинки могут лежать в подпапках images/ (items/, recipes/, ui/,
# zombies/) — не больше одного уровня вложенности: images/<группа>/<файл>
IMG_SUBDIR_RE = re.compile(r"^images/[a-z0-9]+(?:-[a-z0-9]+)*/[A-Za-z0-9._-]+$")
MAX_NAME = 60

CFG_RE = re.compile(r"\.(?:define|defineInRange|defineEnum|defineList|defineListAllowEmpty|defineInList|"
                    r"comment\([^)]*\)\s*\.define\w*)\(\s*\"([^\"]+)\"")
REG_RE = re.compile(r"\.register\(\s*\"([a-z0-9_./]+)\"")
LINK_RE = re.compile(r"!?\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
FENCE_RE = re.compile(r"```.*?```", re.S)


def die(msg):
    print(f"ОШИБКА: {msg}", file=sys.stderr)
    sys.exit(1)


def git(*args):
    try:
        r = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True)
    except FileNotFoundError:
        return None
    return r.stdout.strip() if r.returncode == 0 else None


def have_git():
    return git("rev-parse", "--is-inside-work-tree") == "true"


def parse_front(text):
    if not text.startswith("---"):
        return None, text
    end = text.find("\n---", 3)
    if end == -1:
        return None, text
    block = text[3:end].strip("\n")
    fm = {}
    for line in block.split("\n"):
        if ":" not in line:
            continue
        k, v = line.split(":", 1)
        v = v.strip()
        if v.startswith("[") and v.endswith("]"):
            v = [x.strip().strip("'\"") for x in v[1:-1].split(",") if x.strip()]
        else:
            v = v.strip("'\"")
        fm[k.strip()] = v
    body = text[end + 4:]
    return fm, body


def all_pages():
    if not DOCS.exists():
        return []
    return sorted(p for p in DOCS.rglob("*.md"))


def rel(p):
    return str(p.relative_to(DOCS)).replace("\\", "/")


def kind(name):
    """meta | wiki | wiki_nested | stray | textures (имя относительно docs/)."""
    if name.startswith("_meta/"):
        return "meta"
    if name.startswith(("textures/", "release131/", "release140/")):
        # рабочие документы релизов вне wiki (проверяются своими этапами):
        # 1.3.0 — docs/textures/ (INVENTORY, TEXTURE_SPEC, MAPPING, PROVENANCE);
        # 1.3.1 — docs/release131/ (FACTS, SPEC, LOOT; PLAN 1.3.1, раздел 8.1);
        # 1.4.0 — docs/release140/ (FACTS, SPEC; PLAN 1.4.0, раздел 8.1)
        return "textures"
    if name.startswith("wiki/"):
        return "wiki" if name.count("/") == 1 else "wiki_nested"
    return "stray"


def check_wiki_link(link):
    """Разбор ссылки в странице вики: ('skip',None) | ('page',имя) | ('image',путь) | ('bad',причина)."""
    if re.match(r"^[A-Za-z][A-Za-z0-9+.-]*:", link) or link.startswith("#"):
        return ("skip", None)
    target = link.split("#")[0]
    if not target:
        return ("skip", None)
    if target.startswith("images/") and (target.count("/") == 1
                                          or IMG_SUBDIR_RE.match(target)):
        return ("image", target)
    if target.startswith(("/", "./", "../")) or "/" in target or "\\" in target:
        return ("bad", "в ссылках вики нужно просто имя страницы, без путей и ./ ../")
    if target.lower().endswith(".md"):
        return ("bad", "в ссылках вики имя страницы пишется без .md")
    return ("page", target)


def strip_code(text):
    return FENCE_RE.sub("", text)


def load_pages():
    out = {}
    for p in all_pages():
        text = p.read_text(encoding="utf-8")
        fm, body = parse_front(text)
        out[rel(p)] = {"path": p, "fm": fm, "body": body, "text": text}
    return out


def resolve_link(page_path, link):
    if re.match(r"^[a-z]+:", link) or link.startswith("#"):
        return None
    link = link.split("#")[0]
    if not link:
        return None
    target = (page_path.parent / link).resolve()
    return target


def stale_pages(pages):
    res = []
    if not have_git():
        return res
    for name, pg in pages.items():
        fm = pg["fm"]
        if not fm or not fm.get("commit") or not fm.get("source"):
            continue
        srcs = fm["source"] if isinstance(fm["source"], list) else [fm["source"]]
        srcs = [s for s in srcs if (ROOT / s).exists()]
        if not srcs:
            continue
        if git("cat-file", "-e", f"{fm['commit']}^{{commit}}") is None and \
                subprocess.run(["git", "cat-file", "-e", f"{fm['commit']}^{{commit}}"], cwd=ROOT,
                               capture_output=True).returncode != 0:
            continue
        changed = git("log", "--oneline", f"{fm['commit']}..HEAD", "--", *srcs)
        if changed:
            res.append((name, len(changed.split("\n"))))
    return res


def code_keys(regex):
    keys = set()
    src = ROOT / "src"
    if not src.exists():
        return keys
    for f in src.rglob("*.java"):
        try:
            for m in regex.finditer(f.read_text(encoding="utf-8", errors="ignore")):
                keys.add(m.group(1))
        except OSError:
            pass
    return keys


# ----------------------------------------------------------------- команды

def cmd_check(a):
    errors, warns = [], []
    if not DOCS.exists():
        die("Папки docs/ нет. Создай каркас по DOCS_AGENT.md.")
    if not WIKI.exists():
        die("Папки docs/wiki/ нет. Создай каркас по DOCS_AGENT.md (раздел 2).")
    pages = load_pages()

    for req in REQUIRED:
        if req not in pages:
            errors.append(f"нет обязательной страницы docs/{req}")

    # --- имена и расположение файлов (раздел 2.1)
    stems, lower_seen = {}, {}
    for name in pages:
        k = kind(name)
        if k == "stray":
            errors.append(f"docs/{name}: файл вне docs/wiki/ и docs/_meta/ (структура GitHub Wiki плоская; перенеси по Приложению B)")
        elif k == "textures":
            continue  # рабочие документы релиза 1.3.0 (docs/textures/), проверяются texture_swap.py
        elif k == "wiki_nested":
            errors.append(f"docs/{name}: подкаталоги в docs/wiki/ запрещены (допустим только images/)")
        elif k == "wiki":
            fname = name.split("/", 1)[1]
            stems[fname[:-3]] = name
            if fname == "README.md":
                errors.append("docs/wiki/README.md: главная страница вики называется Home.md")
            elif fname not in SPECIAL and not PAGE_RE.match(fname):
                errors.append(f"docs/wiki/{fname}: имя не соответствует правилам GitHub Wiki "
                              f"(латиница, цифры, дефис, слова с заглавной: Раздел-Страница.md)")
            if len(fname) > MAX_NAME:
                errors.append(f"docs/wiki/{fname}: имя длиннее {MAX_NAME} символов")
            if fname.lower() in lower_seen:
                errors.append(f"docs/wiki/{fname}: дубль имени без учёта регистра ({lower_seen[fname.lower()]})")
            lower_seen[fname.lower()] = fname
    lower_stems = {s.lower(): s for s in stems}
    for entry in sorted(WIKI.iterdir()):
        if entry.is_dir() and entry.name != "images":
            errors.append(f"docs/wiki/{entry.name}/: подкаталоги в docs/wiki/ запрещены (допустим только images/)")
        elif entry.is_file() and entry.suffix != ".md":
            errors.append(f"docs/wiki/{entry.name}: в корне docs/wiki/ допустимы только .md, картинки лежат в images/")
    # 1.3.1: images/ может содержать подпапки-группы (items/, recipes/, ui/,
    # zombies/) — одна вложенность; имя файла: латиница в нижнем регистре,
    # дефис или подчёркивание, png/jpg/gif
    imgs = WIKI / "images"
    if imgs.is_dir():
        for f in sorted(imgs.rglob("*")):
            if f.is_dir():
                continue
            rel = f.relative_to(imgs)
            if len(rel.parts) > 2 or not IMG_RE.match(f.name):
                errors.append(f"docs/wiki/images/{rel.as_posix()}: имя картинки: латиница в нижнем "
                              f"регистре через дефис/подчёркивание, png/jpg/gif, не глубже одной подпапки")

    # --- содержимое страниц
    graph = {}
    for name, pg in pages.items():
        k = kind(name)
        if k not in ("wiki", "meta"):
            continue
        meta = k == "meta"
        nofm = meta or name in NO_FM
        fm = pg["fm"]
        if fm is None:
            if not nofm:
                errors.append(f"docs/{name}: нет front matter (--- title, audience, status, source, updated, commit ---)")
        else:
            if not nofm:
                for key in FM_KEYS:
                    if key not in fm or fm[key] in ("", []):
                        errors.append(f"docs/{name}: в front matter нет поля «{key}»")
                if fm.get("status") and fm["status"] not in STATUSES:
                    errors.append(f"docs/{name}: недопустимый status «{fm['status']}» (разрешено: {', '.join(sorted(STATUSES))})")
                if fm.get("audience") and fm["audience"] not in AUDIENCES:
                    errors.append(f"docs/{name}: недопустимый audience «{fm['audience']}»")
                if isinstance(fm.get("source"), list):
                    for s in fm["source"]:
                        if not (ROOT / s).exists():
                            warns.append(f"docs/{name}: source «{s}» не найден в репозитории")
        body_nc = strip_code(pg["body"])
        for mk in MARKERS:
            if mk in body_nc:
                errors.append(f"docs/{name}: остался маркер «{mk}»")
        if len(body_nc.strip()) < 200 and not nofm:
            warns.append(f"docs/{name}: страница почти пустая ({len(body_nc.strip())} символов)")
        edges = graph.setdefault(name, set())
        for m in LINK_RE.finditer(body_nc):
            link = m.group(1)
            if meta:
                # служебные страницы не публикуются: обычные относительные ссылки на файлы
                t = resolve_link(pg["path"], link)
                if t is not None and not t.exists():
                    errors.append(f"docs/{name}: битая ссылка «{link}»")
                continue
            kd, val = check_wiki_link(link)
            if kd == "skip":
                continue
            if kd == "bad":
                errors.append(f"docs/{name}: ссылка «{link}»: {val}")
            elif kd == "image":
                if not (WIKI / val).is_file():
                    errors.append(f"docs/{name}: нет картинки «{link}»")
            elif val in stems:
                edges.add(stems[val])
            elif val.lower() in lower_stems:
                errors.append(f"docs/{name}: ссылка «{link}» отличается регистром от страницы {lower_stems[val.lower()]}")
            else:
                errors.append(f"docs/{name}: битая ссылка «{link}» (нет страницы docs/wiki/{val}.md)")

    # --- сироты: страница должна быть достижима по ссылкам из Home.md
    home = "wiki/Home.md"
    if home in pages:
        reach, todo = {home}, [home]
        while todo:
            for nxt in graph.get(todo.pop(), ()):
                if nxt not in reach:
                    reach.add(nxt)
                    todo.append(nxt)
        for name in sorted(pages):
            if kind(name) != "wiki" or name == home or name in NO_FM:
                continue
            if name not in reach:
                errors.append(f"docs/{name}: страница-сирота, из Home.md до неё не дойти по ссылкам (добавь в оглавление)")

    # покрытие конфига и реестра
    cfg_doc = pages.get("wiki/Ref-Config.md", {}).get("text", "")
    for k in sorted(code_keys(CFG_RE)):
        if f"`{k}`" not in cfg_doc:
            errors.append(f"ключ конфига «{k}» есть в коде, но не описан в docs/wiki/Ref-Config.md")
    reg_doc = pages.get("wiki/Ref-Registry.md", {}).get("text", "")
    for k in sorted(code_keys(REG_RE)):
        if k not in reg_doc:
            warns.append(f"идентификатор «{k}» зарегистрирован в коде, но не упомянут в docs/wiki/Ref-Registry.md")

    st = stale_pages(pages)
    for n, c in st[:10]:
        warns.append(f"docs/{n}: устарела ({c} коммит(ов) в исходниках после последней сверки)")
    if len(st) > 10:
        warns.append(f"ещё устаревших страниц: {len(st) - 10} (полный список: python3 scripts/docs_check.py stale)")

    for m in errors:
        print("ОШИБКА:", m)
    for m in warns:
        print("ПРЕДУПРЕЖДЕНИЕ:", m)
    if not errors and not warns:
        print("Документация согласована.")
    sys.exit(1 if errors else 0)


def cmd_status(a):
    pages = load_pages()
    missing = [r for r in REQUIRED if r not in pages]
    cnt = {}
    for n, pg in pages.items():
        st = (pg["fm"] or {}).get("status", "без статуса")
        cnt[st] = cnt.get(st, 0) + 1
    print(f"Обязательных страниц: {len(REQUIRED)}; создано: {len(REQUIRED) - len(missing)}; "
          f"отсутствует: {len(missing)}")
    print("По статусам:", ", ".join(f"{k}: {v}" for k, v in sorted(cnt.items())) or "страниц нет")
    st = stale_pages(pages)
    print(f"Устаревших страниц: {len(st)}")
    for n, c in st[:10]:
        print(f"  docs/{n} ({c} коммит(ов))")
    drafts = [n for n in REQUIRED if n in pages and (pages[n]["fm"] or {}).get("status") == "draft"]
    print(f"Черновиков: {len(drafts)}")
    nxt = None
    for n in REQUIRED:
        if n not in pages:
            nxt = (n, "создать")
            break
    if not nxt and st:
        nxt = (st[0][0], "обновить (устарела)")
    if not nxt and drafts:
        nxt = (drafts[0], "доработать черновик")
    if nxt:
        print(f"\nСЛЕДУЮЩАЯ СТРАНИЦА: docs/{nxt[0]}: {nxt[1]}")
    else:
        print("\nВсе обязательные страницы созданы и актуальны. Дальше: ревью человеком (docs/_meta/REVIEW.md).")
    print("\nСтраницы со статусом reviewed не переписываются без причины (изменение исходников, ошибка в тексте).")


def cmd_stale(a):
    st = stale_pages(load_pages())
    if not st:
        print("Устаревших страниц нет.")
        return
    for n, c in st:
        print(f"docs/{n}: {c} коммит(ов) в исходниках после сверки")


def cmd_tree(a):
    pages = load_pages()
    for name in sorted(pages):
        fm = pages[name]["fm"] or {}
        depth = name.count("/")
        print(f"{'  ' * depth}{name.split('/')[-1]}  [{fm.get('status', '-')}] {fm.get('title', '')}")


def cmd_stamp(a):
    if a.status == "reviewed" and not a.human_confirmed:
        die("Статус reviewed ставит только человек после ревью. Добавь --human-confirmed только если человек подтвердил.")
    head = git("rev-parse", "--short", "HEAD") if have_git() else "-"
    for path in a.paths:
        p = Path(path)
        if not p.is_absolute():
            p = ROOT / p
        if not p.exists():
            die(f"Нет файла {path}")
        text = p.read_text(encoding="utf-8")
        fm, body = parse_front(text)
        if fm is None:
            die(f"{path}: нет front matter.")
        end = text.find("\n---", 3)
        block = text[3:end]
        def setkey(blk, key, val):
            if re.search(rf"^{key}:.*$", blk, re.M):
                return re.sub(rf"^{key}:.*$", f"{key}: {val}", blk, flags=re.M)
            return blk.rstrip("\n") + f"\n{key}: {val}\n"
        block = setkey(block, "updated", datetime.now().strftime("%Y-%m-%d"))
        block = setkey(block, "commit", head)
        if a.status:
            block = setkey(block, "status", a.status)
        p.write_text("---" + block + text[end:], encoding="utf-8")
        print(f"Обновлено: {path}")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)
    sub.add_parser("status").set_defaults(f=cmd_status)
    sub.add_parser("check").set_defaults(f=cmd_check)
    sub.add_parser("stale").set_defaults(f=cmd_stale)
    sub.add_parser("tree").set_defaults(f=cmd_tree)
    s = sub.add_parser("stamp"); s.add_argument("paths", nargs="+")
    s.add_argument("--status", choices=sorted(STATUSES)); s.add_argument("--human-confirmed", action="store_true")
    s.set_defaults(f=cmd_stamp)
    a = p.parse_args()
    a.f(a)


if __name__ == "__main__":
    main()
