#!/usr/bin/env python3
"""Проверка и учёт документации мода Outbreak (папка docs/).

Состояние документации хранится в front matter каждой страницы (status, source, updated, commit).
Скрипт ничего не пишет сам, кроме команды stamp.

Команды (из корня репозитория: python3 scripts/docs_check.py <команда>):

  status                 Что готово, чего нет, что устарело, какая страница следующая.
                         ЗАПУСКАТЬ В НАЧАЛЕ КАЖДОЙ СЕССИИ документатора.
  check                  Проверка: обязательные страницы, front matter, ссылки, страницы-сироты,
                         маркеры «недописано», покрытие ключей конфига и идентификаторов реестра.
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

REQUIRED = [
    "README.md",
    "01-about/overview.md", "01-about/waves.md", "01-about/zombies.md", "01-about/infection.md",
    "01-about/items-and-recipes.md", "01-about/events.md", "01-about/world-rules.md",
    "01-about/glossary.md", "01-about/faq.md",
    "02-player-guide/installation.md", "02-player-guide/first-days.md", "02-player-guide/healing-guide.md",
    "02-player-guide/events-guide.md", "02-player-guide/singleplayer-vs-multiplayer.md",
    "02-player-guide/troubleshooting.md",
    "03-configuration/overview.md", "03-configuration/client-config.md", "03-configuration/server-config.md",
    "03-configuration/presets.md", "03-configuration/recipes-cookbook.md", "03-configuration/commands.md",
    "03-configuration/datapacks.md", "03-configuration/server-admin.md", "03-configuration/troubleshooting.md",
    "05-developer/overview.md", "05-developer/getting-started.md", "05-developer/architecture.md",
    "05-developer/project-structure.md", "05-developer/code-map.md",
    "05-developer/packages/core.md", "05-developer/packages/config.md", "05-developer/packages/mob.md",
    "05-developer/packages/infection.md", "05-developer/packages/item.md", "05-developer/packages/event.md",
    "05-developer/packages/world.md", "05-developer/packages/client.md",
    "05-developer/systems/wave-system.md", "05-developer/systems/infection-system.md",
    "05-developer/systems/zombie-ai.md", "05-developer/systems/spawning-and-conversion.md",
    "05-developer/systems/event-system.md", "05-developer/systems/networking.md",
    "05-developer/systems/data-and-persistence.md", "05-developer/systems/performance.md",
    "05-developer/extending/extension-points.md", "05-developer/extending/how-to-add-zombie-variant.md",
    "05-developer/extending/how-to-add-ai-skill.md", "05-developer/extending/how-to-add-event.md",
    "05-developer/extending/how-to-add-item-and-recipe.md", "05-developer/extending/how-to-add-config-option.md",
    "05-developer/extending/how-to-add-sound-and-lang.md", "05-developer/extending/writing-an-addon.md",
    "05-developer/testing.md", "05-developer/debugging.md", "05-developer/code-style.md",
    "05-developer/build-and-release.md", "05-developer/known-issues.md",
    "06-reference/config-reference.md", "06-reference/commands-reference.md",
    "06-reference/registry-reference.md", "06-reference/events-reference.md",
    "06-reference/network-reference.md", "06-reference/data-files-reference.md",
    "06-reference/lang-keys-reference.md",
    "_meta/inventory.md", "_meta/style-guide.md", "_meta/screenshots-needed.md",
    "_meta/REVIEW.md", "_meta/LOG.md",
]

FM_KEYS = ["title", "audience", "status", "source", "updated", "commit"]
STATUSES = {"draft", "reviewed", "outdated", "planned"}
AUDIENCES = {"player", "admin", "developer", "all"}
MARKERS = ["TODO", "TBD", "FIXME", "АГЕНТ:", "ЗАПОЛНИТЬ", "<!-- fill"]
META_EXEMPT = ("_meta/",)          # страницы _meta могут не иметь входящих ссылок и полного front matter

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
    pages = load_pages()

    for req in REQUIRED:
        if req not in pages:
            errors.append(f"нет обязательной страницы docs/{req}")

    inbound = set()
    for name, pg in pages.items():
        meta = name.startswith(META_EXEMPT)
        fm = pg["fm"]
        if fm is None:
            if not meta:
                errors.append(f"docs/{name}: нет front matter (--- title, audience, status, source, updated, commit ---)")
        else:
            if not meta:
                for k in FM_KEYS:
                    if k not in fm or fm[k] in ("", []):
                        errors.append(f"docs/{name}: в front matter нет поля «{k}»")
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
        if len(body_nc.strip()) < 200 and not meta:
            warns.append(f"docs/{name}: страница почти пустая ({len(body_nc.strip())} символов)")
        for m in LINK_RE.finditer(body_nc):
            t = resolve_link(pg["path"], m.group(1))
            if t is None:
                continue
            if t.is_dir():
                ok = (t / "README.md").exists()
            else:
                ok = t.exists()
            if not ok:
                errors.append(f"docs/{name}: битая ссылка «{m.group(1)}»")
            elif t.suffix == ".md" and DOCS in t.parents:
                inbound.add(str(t.relative_to(DOCS)).replace("\\", "/"))
            elif t.is_dir() and DOCS in t.parents:
                inbound.add(str((t / "README.md").relative_to(DOCS)).replace("\\", "/"))

    for name in pages:
        if name == "README.md" or name.startswith(META_EXEMPT):
            continue
        if name not in inbound:
            errors.append(f"docs/{name}: страница-сирота, на неё нет ссылок (добавь в оглавление)")

    # покрытие конфига и реестра
    cfg_doc = pages.get("06-reference/config-reference.md", {}).get("text", "")
    for k in sorted(code_keys(CFG_RE)):
        if f"`{k}`" not in cfg_doc:
            errors.append(f"ключ конфига «{k}» есть в коде, но не описан в 06-reference/config-reference.md")
    reg_doc = pages.get("06-reference/registry-reference.md", {}).get("text", "")
    for k in sorted(code_keys(REG_RE)):
        if k not in reg_doc:
            warns.append(f"идентификатор «{k}» зарегистрирован в коде, но не упомянут в 06-reference/registry-reference.md")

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
