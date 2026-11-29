#!/usr/bin/env python3
"""Управление PROGRESS.md и ROADMAP.md проекта Outbreak.

Единственный источник правды: таблицы задач в PROGRESS.md.
ROADMAP.md и все сводки пересчитываются отсюда командами этого скрипта.
Править статусы руками не нужно: используйте команды ниже.

Команды (запускать из корня репозитория: python3 scripts/progress.py <команда>):

  status                      Где мы сейчас, что дальше. ЗАПУСКАТЬ В НАЧАЛЕ КАЖДОЙ СЕССИИ.
  next                        Показать следующую задачу.
  start  S3.2 [--force]       Взять задачу в работу (🟦). Повторно начатую или уже выполненную задачу не даёт.
  done   S3.2 --note "..." (--build-ok | --unverified) [--commit HASH]
                              Закрыть задачу: ✅ (или 🟨, если не проверена). Запись в журнал выполненных.
  block  S3.2 --reason "..." --need "..."
                              Пометить задачу заблокированной (🟥) и записать вопрос человеку.
  unblock S3.2 --note "..."   Снять блокировку (🟦).
  stage-done S3 --note "..."  Закрыть этап после сценария «Проверка этапа».
  request-check S3.2 --title "..."
                              Запросить проверку человеком (критерий требует игры). Создаёт checks/CHECK-*.md.
                              Первый вызов создаёт шаблон, заполни его и повтори команду. Задача получает 🟨.
  check-result S3.2 --result ok|fail --note "..." [--error "метка"] [--file путь]
                              Записать ответ человека. fail = неудачная попытка исправления.
  attempt S3.2 --error "метка" --note "..." --result ok|fail
                              Записать попытку исправления ошибки. На 3-й неудаче требуется report-bug.
  report-bug S3.2 --error "метка" [--files a,b] [--force]
                              Создать отчёт об ошибке reports/BUG-*/ для передачи другому ИИ и заблокировать задачу.
  report-pack BUG-S3.2-01     Упаковать заполненный отчёт в zip.
  check                       Проверить согласованность PROGRESS.md, ROADMAP.md и git. Код 1 при ошибках.
  sync                        Пересчитать сводки и ROADMAP.md из таблицы задач PROGRESS.md.
"""
import argparse
import re
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROGRESS = ROOT / "PROGRESS.md"
ROADMAP = ROOT / "ROADMAP.md"

TODO, DOING, PARTIAL, DONE, BLOCKED = "⬜", "🟦", "🟨", "✅", "🟥"
EMOJI = {TODO, DOING, PARTIAL, DONE, BLOCKED}
TASK_ID = re.compile(r"^S\d+\.\d+$")
STAGE_ID = re.compile(r"^S\d+$")
SEC_CHECKS = "## Запросы на проверку человеком"
SEC_ATTEMPTS = "## Попытки исправления ошибок"
SEC_BLOCKERS = "## Блокеры и вопросы к человеку"
MARK = "АГЕНТ:"
MAX_ATTEMPTS = 3
CHECKS_DIR = ROOT / "checks"
REPORTS_DIR = ROOT / "reports"


# ----------------------------------------------------------------- утилиты

def now():
    return datetime.now().strftime("%Y-%m-%d %H:%M")


def today():
    return datetime.now().strftime("%Y-%m-%d")


def read_lines(path):
    if not path.exists():
        die(f"Не найден файл {path.name}. Запускай скрипт из репозитория, где лежат PROGRESS.md и ROADMAP.md.")
    return path.read_text(encoding="utf-8").split("\n")


def write_lines(path, lines):
    path.write_text("\n".join(lines), encoding="utf-8")


def die(msg, code=1):
    print(f"ОШИБКА: {msg}", file=sys.stderr)
    sys.exit(code)


def cells(line):
    s = line.strip()
    if not (s.startswith("|") and s.endswith("|")):
        return None
    return [c.strip() for c in s[1:-1].split("|")]


def row(cs):
    return "| " + " | ".join(cs) + " |"


def clean(text):
    return " ".join(text.replace("|", "/").split())


def git(*args):
    try:
        r = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True)
    except FileNotFoundError:
        return None
    return r.stdout.strip() if r.returncode == 0 else None


def have_git():
    return git("rev-parse", "--is-inside-work-tree") == "true"


def commit_exists(c):
    r = subprocess.run(["git", "cat-file", "-e", f"{c}^{{commit}}"], cwd=ROOT, capture_output=True)
    return r.returncode == 0


# ----------------------------------------------------------------- разбор PROGRESS.md

class State:
    def __init__(self, lines):
        self.lines = lines
        self.tasks = []          # {"id","title","status","commit","note","line"}
        self.stage_status_line = {}   # stage -> line index
        self.stage_heading = {}       # stage -> line index
        self.stage_closed = {}        # stage -> bool
        self.stage_order = []
        cur = None
        for i, l in enumerate(lines):
            m = re.match(r"^### (S\d+)\.", l)
            if m:
                cur = m.group(1)
                self.stage_heading[cur] = i
                if cur not in self.stage_order:
                    self.stage_order.append(cur)
                continue
            if cur and l.startswith("**Статус этапа:**"):
                self.stage_status_line[cur] = i
                self.stage_closed[cur] = DONE in l.split("·")[0]
                continue
            cs = cells(l)
            if cs and len(cs) == 5 and TASK_ID.match(cs[0]) and cs[2] in EMOJI:
                self.tasks.append({"id": cs[0], "title": cs[1], "status": cs[2],
                                   "commit": cs[3], "note": cs[4], "line": i})

    def task(self, tid):
        for t in self.tasks:
            if t["id"] == tid:
                return t
        die(f"Задачи {tid} нет в PROGRESS.md.")

    def stage_tasks(self, sid):
        return [t for t in self.tasks if t["id"].split(".")[0] == sid]

    def stage_derived(self, sid):
        ts = self.stage_tasks(sid)
        if self.stage_closed.get(sid):
            return DONE
        if any(t["status"] == BLOCKED for t in ts):
            return BLOCKED
        if ts and all(t["status"] == DONE for t in ts):
            return PARTIAL      # все задачи готовы, этап ещё не закрыт проверкой
        if any(t["status"] != TODO for t in ts):
            return DOING
        return TODO

    def current(self):
        for t in self.tasks:
            if t["status"] == DOING:
                return t
        for t in self.tasks:
            if t["status"] != DONE:
                return t
        return None

    def done_count(self):
        return sum(1 for t in self.tasks if t["status"] == DONE)

    def blocked_count(self):
        return sum(1 for t in self.tasks if t["status"] == BLOCKED)


def flush_task(state, t):
    state.lines[t["line"]] = row([t["id"], t["title"], t["status"], t["commit"], t["note"]])


# ----------------------------------------------------------------- таблицы-журналы

def table_bounds(lines, heading_prefix):
    for i, l in enumerate(lines):
        if l.startswith(heading_prefix):
            j = i + 1
            while j < len(lines) and not lines[j].startswith("|"):
                j += 1
            start = j
            while j < len(lines) and lines[j].startswith("|"):
                j += 1
            return start, j     # [start, end): шапка, разделитель, строки данных
    return None


def append_table_row(lines, heading_prefix, build):
    """build(n) -> список ячеек; n = номер новой записи."""
    b = table_bounds(lines, heading_prefix)
    if not b:
        die(f"В PROGRESS.md нет раздела «{heading_prefix}». Не удаляй разделы шаблона.")
    start, end = b
    data = list(range(start + 2, end))
    placeholder = [i for i in data if "_пока нет_" in lines[i] or "_записей пока нет_" in lines[i]]
    real = [i for i in data if i not in placeholder]
    new = row(build(len(real) + 1))
    if placeholder:
        lines[placeholder[0]] = new
    else:
        lines.insert(end, new)


# ----------------------------------------------------------------- пересчёт PROGRESS.md

def apply_progress(state, touch):
    L = state.lines
    cur = state.current()
    total = len(state.tasks)
    done = state.done_count()
    head = git("rev-parse", "--short", "HEAD") if have_git() else None

    for i, l in enumerate(L):
        cs = cells(l)
        if cs and len(cs) == 2:
            key = cs[0]
            if key == "Обновлено" and touch:
                L[i] = row([key, now()])
            elif key == "Текущий этап":
                L[i] = row([key, cur["id"].split(".")[0] if cur else "все этапы выполнены"])
            elif key == "Текущая задача":
                L[i] = row([key, cur["id"] if cur else "нет"])
            elif key == "Выполнено задач":
                L[i] = row([key, f"{done} из {total}"])
            elif key == "Последний коммит" and head:
                L[i] = row([key, head])
            elif key == "Открытых блокеров":
                L[i] = row([key, str(state.blocked_count())])
        if l.startswith("**Следующий шаг:**"):
            L[i] = (f"**Следующий шаг:** {cur['id']}, {cur['title']}."
                    if cur else "**Следующий шаг:** все задачи выполнены.")
        if cs and len(cs) == 5 and STAGE_ID.match(cs[0]) and re.match(r"^\d+ / \d+$", cs[2]):
            ts = state.stage_tasks(cs[0])
            d = sum(1 for t in ts if t["status"] == DONE)
            L[i] = row([cs[0], cs[1], f"{d} / {len(ts)}", state.stage_derived(cs[0]), cs[4]])
        if cs and len(cs) == 5 and cs[1] == "**Итого**":
            L[i] = row(["", "**Итого**", f"**{done} / {total}**", "", ""])

    # статусные строки этапов: сохраняем даты, обновляем эмодзи
    for sid, idx in state.stage_status_line.items():
        m = re.search(r"\*\*Начат:\*\* (.*?) · \*\*Закончен:\*\* (.*)$", L[idx])
        started, ended = (m.group(1), m.group(2)) if m else ("—", "—")
        L[idx] = f"**Статус этапа:** {state.stage_derived(sid)} · **Начат:** {started} · **Закончен:** {ended}"


def set_stage_dates(state, sid, started=None, ended=None):
    idx = state.stage_status_line.get(sid)
    if idx is None:
        return
    m = re.search(r"\*\*Начат:\*\* (.*?) · \*\*Закончен:\*\* (.*)$", state.lines[idx])
    s, e = (m.group(1), m.group(2)) if m else ("—", "—")
    if started and s == "—":
        s = started
    if ended:
        e = ended
    st = state.lines[idx].split("·")[0]
    state.lines[idx] = f"{st}· **Начат:** {s} · **Закончен:** {e}"


# ----------------------------------------------------------------- пересчёт ROADMAP.md

def apply_roadmap(state, lines):
    L = lines
    cur = state.current()
    total = len(state.tasks)
    done = state.done_count()
    pct = int(done * 100 / total) if total else 0
    status = {t["id"]: t["status"] for t in state.tasks}
    sec = None
    for i, l in enumerate(L):
        m = re.match(r"^### (S\d+)\. ", l)
        if m:
            sec = m.group(1)
            L[i] = re.sub(r"\s*(⬜|🟦|🟨|✅|🟥)\s*$", "", l) + f" {state.stage_derived(sec)}"
            continue
        m = re.match(r"^- \[[ x]\] \*\*(S\d+\.\d+)\*\*(.*)$", l)
        if m and m.group(1) in status:
            box = "x" if status[m.group(1)] == DONE else " "
            L[i] = f"- [{box}] **{m.group(1)}**{m.group(2)}"
            continue
        m = re.match(r"^- \[[ x]\] \*\*Проверка этапа:\*\*(.*)$", l)
        if m and sec:
            box = "x" if state.stage_closed.get(sec) else " "
            L[i] = f"- [{box}] **Проверка этапа:**{m.group(1)}"
            continue
        if l.startswith("> **Обновлено:**"):
            nxt = f"`{cur['id']}`" if cur else "всё выполнено"
            stg = (cur["id"].split(".")[0] if cur and state.done_count() else
                   ("не начат" if cur else "все этапы"))
            L[i] = f"> **Обновлено:** {today()} · **Текущий этап:** {stg} · **Следующий шаг:** {nxt}"
            continue
        if l.startswith("**Прогресс:"):
            L[i] = f"**Прогресс: {done} / {total} задач ({pct}%)**"
            if i + 2 < len(L) and L[i + 2].startswith("`") and ("░" in L[i + 2] or "█" in L[i + 2]):
                filled = round(pct / 5)
                L[i + 2] = f"`{'█' * filled}{'░' * (20 - filled)}` {pct}%"
            continue
        cs = cells(l)
        if not cs:
            continue
        # сводка по этапам: | S0 | Название | 7 | 0 | ⬜ | 0.1.0 |
        if len(cs) == 6 and STAGE_ID.match(cs[0]) and cs[2].isdigit() and cs[3].isdigit():
            ts = state.stage_tasks(cs[0])
            d = sum(1 for t in ts if t["status"] == DONE)
            L[i] = row([cs[0], cs[1], str(len(ts)), str(d), state.stage_derived(cs[0]), cs[5]])
        elif len(cs) == 6 and cs[1] == "**Итого**":
            L[i] = row(["", "**Итого**", f"**{total}**", f"**{done}**", "", ""])
        # версии: | **0.1.0** | Название | S0–S2 | ... | ⬜ |
        elif len(cs) == 5 and re.match(r"^\*\*\d+\.\d+\.\d+\*\*$", cs[0]):
            rng = re.findall(r"S(\d+)", cs[2])
            if rng:
                a, b = int(rng[0]), int(rng[-1])
                sids = [f"S{n}" for n in range(a, b + 1)]
                sts = [state.stage_derived(s) for s in sids]
                v = DONE if all(x == DONE for x in sts) else (TODO if all(x == TODO for x in sts) else DOING)
                L[i] = row([cs[0], cs[1], cs[2], cs[3], v])
        # матрица функций: | Функция | 3 | S1 | ⬜ |
        elif len(cs) == 4 and STAGE_ID.match(cs[2]) and cs[3] in EMOJI and cs[2] in state.stage_order:
            st = state.stage_derived(cs[2])
            f = DONE if st == DONE else (TODO if st == TODO else DOING)
            L[i] = row([cs[0], cs[1], cs[2], f])


def sync(state, rl, touch=False):
    apply_progress(state, touch)
    apply_roadmap(state, rl)
    write_lines(PROGRESS, state.lines)
    write_lines(ROADMAP, rl)


def load():
    return State(read_lines(PROGRESS)), read_lines(ROADMAP)


# ----------------------------------------------------------------- команды

def cmd_status(a):
    st, _ = load()
    cur = st.current()
    total, done = len(st.tasks), st.done_count()
    print(f"Выполнено: {done} из {total}")
    for sid in st.stage_order:
        ts = st.stage_tasks(sid)
        d = sum(1 for t in ts if t["status"] == DONE)
        print(f"  {sid}: {d}/{len(ts)} {st.stage_derived(sid)}")
    print()
    if not cur:
        print("Все задачи выполнены. Дальше только релиз по плану, если он ещё не закрыт.")
    elif cur["status"] == DOING:
        print(f"В РАБОТЕ: {cur['id']}, {cur['title']}")
        print("  Это продолжение прерванной сессии. Не начинай задачу заново: проверь git status,")
        print("  git log и уже созданные файлы, доделай недостающее и закрой командой done.")
    elif cur["status"] == PARTIAL:
        print(f"ДОДЕЛАТЬ ПРОВЕРКУ: {cur['id']}, {cur['title']} (статус 🟨)")
        print(f"  Последняя заметка: {cur['note']}")
    elif cur["status"] == BLOCKED:
        print(f"ЗАБЛОКИРОВАНО: {cur['id']}, {cur['title']}. Смотри раздел «Блокеры» в PROGRESS.md.")
    else:
        print(f"СЛЕДУЮЩАЯ ЗАДАЧА: {cur['id']}, {cur['title']}")
        print(f"  Начать: python3 scripts/progress.py start {cur['id']}")
    pend = pending_checks(st)
    if pend:
        print("\nЖДУТ ОТВЕТА ЧЕЛОВЕКА:")
        for _, cs in pend:
            print(f"  {cs[2]}: {cs[3]} ({cs[4]})")
        print("  Пока ответа нет, не продолжай задачи. После ответа: check-result.")
    cnt = {}
    for _, cs in data_rows(st.lines, SEC_ATTEMPTS):
        if cs[5] == "fail" and cs[6] == "":
            cnt[(cs[2], cs[3])] = cnt.get((cs[2], cs[3]), 0) + 1
    if cnt:
        print("\nНеудачные попытки без отчёта:")
        for (tk, er), n in cnt.items():
            print(f"  {tk}: «{er}» {n}/{MAX_ATTEMPTS}")
    last = [t for t in st.tasks if t["status"] == DONE]
    if last:
        t = last[-1]
        print(f"\nПоследняя выполненная: {t['id']} (коммит {t['commit']}): {t['note']}")
    if have_git():
        print("\nПоследние коммиты:")
        print(git("log", "--oneline", "-n", "5") or "  (коммитов нет)")
        dirty = git("status", "--porcelain")
        if dirty:
            print("\nВНИМАНИЕ: есть незакоммиченные изменения:")
            print(dirty)
    print("\nВыполненные задачи (✅) повторно не выполняются и не перепроверяются.")


def cmd_next(a):
    st, _ = load()
    cur = st.current()
    print(f"{cur['id']}: {cur['title']}" if cur else "Все задачи выполнены.")


def cmd_start(a):
    st, rl = load()
    t = st.task(a.task)
    if t["status"] == DONE:
        die(f"{a.task} уже выполнена (коммит {t['commit']}). Повторно не выполняй. "
            f"Если нашёл регрессию, исправь её отдельным коммитом «fix:» и опиши в журнале сессий.")
    other = [x for x in st.tasks if x["status"] == DOING and x["id"] != a.task]
    if other:
        die(f"Уже в работе {other[0]['id']}. Сначала закрой её (done) или заблокируй (block).")
    if t["status"] == DOING:
        print(f"{a.task} уже в работе: продолжай, не начинай заново.")
        return
    if not a.force:
        prev = [x for x in st.tasks[:st.tasks.index(t)] if x["status"] != DONE]
        if prev:
            die(f"Нельзя начинать {a.task}: не завершена {prev[0]['id']} (статус {prev[0]['status']}). "
                f"Задачи выполняются строго по порядку.")
    t["status"] = DOING
    flush_task(st, t)
    set_stage_dates(st, a.task.split(".")[0], started=today())
    sync(st, rl, touch=True)
    print(f"{a.task} взята в работу: {t['title']}")


def cmd_done(a):
    st, rl = load()
    t = st.task(a.task)
    if t["status"] == DONE:
        die(f"{a.task} уже закрыта (коммит {t['commit']}).")
    if t["status"] not in (DOING, PARTIAL):
        die(f"{a.task} не в работе (статус {t['status']}). Сначала выполни: start {a.task}")
    pend = [cs for _, cs in pending_checks(st) if cs[2] == a.task]
    if pend:
        die(f"По {a.task} ждёт ответа человека: {pend[0][3]}. Остановись и дождись ответа, "
            f"затем check-result.")
    if a.build_ok == a.unverified:
        die("Укажи ровно одно: --build-ok (сборка прошла и критерий «Готово, когда» проверен) "
            "или --unverified (проверка не выполнена; задача получит 🟨 и останется следующей).")
    note = clean(a.note or "")
    if len(note) < 15:
        die("Заметка слишком короткая. Напиши конкретно: какие команды запускал и что увидел.")
    commit = a.commit
    if have_git():
        commit = commit or git("rev-parse", "--short", "HEAD")
        if not commit or not commit_exists(commit):
            die(f"Коммит {commit} не найден. Сначала закоммить код задачи (сообщение «{a.task}: ...»).")
    else:
        commit = commit or "-"
    t["commit"] = commit
    t["note"] = note
    t["status"] = DONE if a.build_ok else PARTIAL
    flush_task(st, t)
    if t["status"] == DONE:
        append_table_row(st.lines, "## Журнал выполненных задач",
                         lambda n: [str(n), now(), t["id"], commit, note])
    if a.build_ok:
        for i, l in enumerate(st.lines):
            cs = cells(l)
            if cs and len(cs) == 2 and cs[0] == "Последняя успешная сборка":
                st.lines[i] = row([cs[0], now()])
    sync(st, rl, touch=True)
    nxt = st.current()
    print(f"{a.task}: {t['status']}. Коммит {commit}.")
    print(f"Дальше: {nxt['id']}, {nxt['title']}" if nxt else "Все задачи выполнены.")
    print("Не забудь закоммитить обновлённые PROGRESS.md и ROADMAP.md (сообщение «docs: progress " + a.task + "»).")


def cmd_block(a):
    st, rl = load()
    t = st.task(a.task)
    if t["status"] == DONE:
        die(f"{a.task} уже выполнена.")
    t["status"] = BLOCKED
    flush_task(st, t)
    append_table_row(st.lines, "## Блокеры и вопросы к человеку",
                     lambda n: [str(n), today(), a.task, clean(a.reason), clean(a.need), "открыт"])
    sync(st, rl, touch=True)
    print(f"{a.task} заблокирована. Остановись и сообщи человеку: {a.reason}")


def cmd_unblock(a):
    st, rl = load()
    t = st.task(a.task)
    if t["status"] != BLOCKED:
        die(f"{a.task} не заблокирована.")
    t["status"] = DOING
    flush_task(st, t)
    b = table_bounds(st.lines, "## Блокеры и вопросы к человеку")
    if b:
        for i in range(b[0] + 2, b[1]):
            cs = cells(st.lines[i])
            if cs and len(cs) == 6 and cs[2] == a.task and cs[5] == "открыт":
                cs[5] = "закрыт: " + clean(a.note)
                st.lines[i] = row(cs)
    sync(st, rl, touch=True)
    print(f"{a.task} разблокирована и снова в работе.")
    advice = sorted(REPORTS_DIR.glob(f"BUG-{a.task}-*/ADVICE.md")) if REPORTS_DIR.exists() else []
    if advice:
        print(f"Применяй инструкции из {advice[-1].relative_to(ROOT)}. Попытки считаются заново.")
    elif REPORTS_DIR.exists() and list(REPORTS_DIR.glob(f"BUG-{a.task}-*")):
        print("ВНИМАНИЕ: ответ другого агента не сохранён в ADVICE.md рядом с отчётом.")


def cmd_stage_done(a):
    st, rl = load()
    sid = a.stage
    if sid not in st.stage_order:
        die(f"Этапа {sid} нет.")
    if st.stage_closed.get(sid):
        die(f"Этап {sid} уже закрыт.")
    left = [t["id"] for t in st.stage_tasks(sid) if t["status"] != DONE]
    if left:
        die(f"Нельзя закрыть {sid}: не выполнены {', '.join(left)}.")
    pend = [cs[3] for _, cs in pending_checks(st) if cs[2] == sid or cs[2].startswith(sid + ".")]
    if pend:
        die(f"Нельзя закрыть {sid}: ждут ответа человека {', '.join(pend)}.")
    note = clean(a.note or "")
    if len(note) < 15:
        die("Напиши итог этапа: что сделано, что отложено, что важно следующему этапу.")
    st.stage_closed[sid] = True
    set_stage_dates(st, sid, ended=today())
    # итог этапа
    j = st.stage_heading[sid]
    for k in range(j, len(st.lines)):
        if k > j and st.lines[k].startswith("### "):
            break
        if st.lines[k].startswith("> _не заполнено_"):
            st.lines[k] = f"> {note}"
            break
    sync(st, rl, touch=True)
    print(f"Этап {sid} закрыт.")


def cmd_check(a):
    st, rl = load()
    errors, warns = [], []
    status = {t["id"]: t["status"] for t in st.tasks}

    # 1. ROADMAP совпадает с PROGRESS
    boxes = {}
    for l in rl:
        m = re.match(r"^- \[([ x])\] \*\*(S\d+\.\d+)\*\*", l)
        if m:
            boxes[m.group(2)] = (m.group(1) == "x")
    for tid, s in status.items():
        if tid not in boxes:
            errors.append(f"{tid}: нет в ROADMAP.md")
        elif boxes[tid] != (s == DONE):
            errors.append(f"{tid}: PROGRESS={s}, но в ROADMAP чекбокс {'[x]' if boxes[tid] else '[ ]'} (запусти sync)")
    # 2. не больше одной задачи в работе
    doing = [t["id"] for t in st.tasks if t["status"] == DOING]
    if len(doing) > 1:
        errors.append(f"Несколько задач в работе: {', '.join(doing)}")
    # 3. у выполненных есть коммит и заметка; коммит существует
    g = have_git()
    for t in st.tasks:
        if t["status"] == DONE:
            if not t["commit"]:
                errors.append(f"{t['id']}: ✅ без коммита")
            if len(t["note"]) < 15:
                errors.append(f"{t['id']}: ✅ без содержательной заметки о проверке")
            if g and t["commit"] not in ("", "-") and not commit_exists(t["commit"]):
                errors.append(f"{t['id']}: коммит {t['commit']} не найден в git")
            if g:
                found = git("log", "-E", "--oneline", f"--grep=^{re.escape(t['id'])}:")
                if not found:
                    warns.append(f"{t['id']}: нет коммита с сообщением «{t['id']}: ...»")
    # 4. порядок выполнения
    seen_gap = None
    for t in st.tasks:
        if t["status"] != DONE and seen_gap is None:
            seen_gap = t["id"]
        elif t["status"] == DONE and seen_gap:
            warns.append(f"{t['id']} выполнена раньше {seen_gap} (нарушен порядок)")
    # 5. закрытый этап = все задачи готовы
    for sid, closed in st.stage_closed.items():
        if closed and any(t["status"] != DONE for t in st.stage_tasks(sid)):
            errors.append(f"Этап {sid} закрыт, но есть невыполненные задачи")
    # 6. журнал выполненных содержит все ✅
    b = table_bounds(st.lines, "## Журнал выполненных задач")
    logged = set()
    if b:
        for i in range(b[0] + 2, b[1]):
            cs = cells(st.lines[i])
            if cs and len(cs) == 5 and TASK_ID.match(cs[2]):
                logged.add(cs[2])
    for t in st.tasks:
        if t["status"] == DONE and t["id"] not in logged:
            warns.append(f"{t['id']}: нет записи в «Журнале выполненных задач»")
    # 7. сводка совпадает
    for l in st.lines:
        cs = cells(l)
        if cs and len(cs) == 5 and STAGE_ID.match(cs[0]) and re.match(r"^\d+ / \d+$", cs[2]):
            ts = st.stage_tasks(cs[0])
            d = sum(1 for t in ts if t["status"] == DONE)
            if cs[2] != f"{d} / {len(ts)}":
                errors.append(f"Сводка {cs[0]}: записано {cs[2]}, по задачам {d} / {len(ts)} (запусти sync)")
    # 8. лимит попыток и незаполненные отчёты/проверки
    groups = {}
    for _, cs in data_rows(st.lines, SEC_ATTEMPTS):
        if cs[5] == "fail" and cs[6] == "":
            groups[(cs[2], norm(cs[3]))] = groups.get((cs[2], norm(cs[3])), 0) + 1
    for (tk, er), n in groups.items():
        if n >= MAX_ATTEMPTS:
            errors.append(f"{tk}: {n} неудачных попыток по ошибке «{er}» без отчёта (выполни report-bug)")
    if REPORTS_DIR.exists():
        for rep in REPORTS_DIR.glob("BUG-*/REPORT.md"):
            if MARK in rep.read_text(encoding="utf-8"):
                warns.append(f"{rep.parent.name}: в отчёте остались незаполненные места «{MARK}»")
    for _, cs in pending_checks(st):
        warns.append(f"{cs[2]}: запрос {cs[3]} ждёт ответа человека")
    for m in errors:
        print("ОШИБКА:", m)
    for m in warns:
        print("ПРЕДУПРЕЖДЕНИЕ:", m)
    if not errors and not warns:
        print("Документы согласованы.")
    sys.exit(1 if errors else 0)


# ----------------------------------------------------------------- проверки человеком и попытки

def data_rows(lines, heading):
    b = table_bounds(lines, heading)
    if not b:
        die(f"В PROGRESS.md нет раздела «{heading}». Не удаляй разделы шаблона.")
    out = []
    for i in range(b[0] + 2, b[1]):
        if "_пока нет_" in lines[i]:
            continue
        cs = cells(lines[i])
        if cs:
            out.append((i, cs))
    return out


def norm(text):
    return " ".join(text.lower().split())


def pending_checks(st):
    return [(i, cs) for i, cs in data_rows(st.lines, SEC_CHECKS) if cs[5].startswith("ожидает")]


def open_fails(st, task, key):
    return [(i, cs) for i, cs in data_rows(st.lines, SEC_ATTEMPTS)
            if cs[2] == task and norm(cs[3]) == key and cs[5] == "fail" and cs[6] == ""]


def add_attempt(st, task, error, what, result):
    key = norm(error)
    append_table_row(st.lines, SEC_ATTEMPTS,
                     lambda n: [str(n), today(), task, clean(error), clean(what), result,
                                "—" if result == "ok" else ""])
    if result == "ok":
        for i, cs in open_fails(st, task, key):
            cs[6] = "решено"
            st.lines[i] = row(cs)
        return 0
    return len(open_fails(st, task, key))


def limit_message(task, error, n):
    return (f"\nЛИМИТ ПОПЫТОК: ошибка «{error}» не решена за {n} попытки (максимум {MAX_ATTEMPTS}).\n"
            f"Больше не пытайся исправлять её сам. Выполни:\n"
            f'  python3 scripts/progress.py report-bug {task} --error "{error}"\n'
            f"Затем заполни все места «{MARK}» в созданном REPORT.md, выполни report-pack и сообщи человеку.")


CHECK_TEMPLATE = """# Проверка {target}-{n:02d}: {title}

Дата запроса: {date} · Коммит: {commit}
Задача: {task_line}

> Этот файл читает человек. Пиши простыми шагами: что открыть, что нажать, что ввести и что должно получиться. Не используй термины без пояснения.

## Цель проверки
<!-- {mark} что именно проверяем и какой критерий «Готово, когда» закрывает эта проверка -->

## Подготовка
<!-- {mark} что запустить (например, ./gradlew runClient), в каком мире, какие команды ввести для подготовки (например, /outbreak wave set 3) -->

## Шаги и ожидаемый результат

| № | Что сделать | Что должно произойти |
|:---:|---|---|
| 1 | <!-- {mark} действие --> | <!-- {mark} ожидаемый результат --> |

## Если что-то пошло не так
<!-- {mark} какие логи и скриншоты приложить, где лежит latest.log (обычно run/logs/latest.log) -->

## Как ответить агенту

Скопируй шаблон ниже, заполни и отправь агенту в чат (логи и скриншоты приложи при ошибках):

```
РЕЗУЛЬТАТ: ОК / НЕ ОК
Шаги: 1 ок; 2 не ок: что именно произошло; ...
Что наблюдал: своими словами
Лог / скриншоты: приложены / нет
```
"""


def cmd_request_check(a):
    st, rl = load()
    target = a.target
    is_task = bool(TASK_ID.match(target))
    if not is_task and not STAGE_ID.match(target):
        die("Цель проверки: задача (S3.2) или этап (S3).")
    if is_task:
        t = st.task(target)
        if t["status"] not in (DOING, PARTIAL):
            die(f"{target} не в работе (статус {t['status']}). Сначала start {target}.")
    elif target not in st.stage_order:
        die(f"Этапа {target} нет.")
    rows = data_rows(st.lines, SEC_CHECKS)
    mine = [r for r in rows if r[1][2] == target]
    if any(r[1][5].startswith("ожидает") for r in mine):
        die(f"По {target} уже есть запрос без ответа: {[r[1][3] for r in mine if r[1][5].startswith('ожидает')][0]}. "
            f"Остановись и дождись ответа человека.")
    n = len(mine) + 1
    fname = f"CHECK-{target}-{n:02d}.md"
    path = CHECKS_DIR / fname
    if not path.exists():
        CHECKS_DIR.mkdir(exist_ok=True)
        task_line = (f"{target}: {st.task(target)['title']}" if is_task else f"этап {target}")
        commit = (git("rev-parse", "--short", "HEAD") or "-") if have_git() else "-"
        path.write_text(CHECK_TEMPLATE.format(target=target, n=n, title=clean(a.title), date=today(),
                                              commit=commit, task_line=task_line, mark=MARK),
                        encoding="utf-8")
        print(f"Создан шаблон checks/{fname}.")
        print(f"Заполни все места «{MARK}» (цель, подготовка, шаги с ожидаемым результатом, что приложить)")
        print(f"и повтори эту же команду, чтобы зарегистрировать запрос.")
        sys.exit(2)
    if MARK in path.read_text(encoding="utf-8"):
        die(f"В checks/{fname} остались незаполненные места «{MARK}».")
    append_table_row(st.lines, SEC_CHECKS,
                     lambda k: [str(k), today(), target, f"checks/{fname}", clean(a.title), "ожидает ответа", ""])
    if is_task:
        t = st.task(target)
        t["status"] = PARTIAL
        t["note"] = clean(f"ждёт проверки человеком: checks/{fname}")
        flush_task(st, t)
    sync(st, rl, touch=True)
    print(f"Запрос зарегистрирован: checks/{fname}")
    print("ОСТАНОВИСЬ. Сообщи человеку: выполни инструкцию из этого файла и пришли ответ по шаблону.")
    print("До ответа не начинай следующие задачи.")


def cmd_check_result(a):
    st, rl = load()
    pend = [(i, cs) for i, cs in pending_checks(st) if cs[2] == a.target]
    if not pend:
        die(f"Нет запроса на проверку {a.target}, ожидающего ответа.")
    note = clean(a.note)
    if len(note) < 15:
        die("Заметка слишком короткая: перескажи ответ человека (что совпало, что нет, что в логах).")
    if a.file and not (ROOT / a.file).exists():
        die(f"Файл {a.file} не найден. Сохрани ответ человека и укажи путь.")
    ok = a.result == "ok"
    if not ok and not a.error:
        die("Для результата fail укажи --error с короткой меткой ошибки (одинаковой для повторов одной ошибки).")
    i, cs = pend[-1]
    cs[5] = "пройдена" if ok else "не пройдена"
    cs[6] = clean(note + (f" ({a.file})" if a.file else ""))
    st.lines[i] = row(cs)
    msg = []
    if TASK_ID.match(a.target):
        t = st.task(a.target)
        if ok:
            t["note"] = clean("проверка человеком пройдена: " + note)
            flush_task(st, t)
            msg.append(f"Проверка пройдена. Закрой задачу: done {a.target} --build-ok --note \"...\"")
        else:
            t["status"] = DOING
            t["note"] = clean("проверка человеком не пройдена: " + note)
            flush_task(st, t)
            n = add_attempt(st, a.target, a.error, "проверка человеком: " + note, "fail")
            msg.append(f"Записана неудачная попытка {n}/{MAX_ATTEMPTS} по ошибке «{a.error}».")
            if n >= MAX_ATTEMPTS:
                msg.append(limit_message(a.target, a.error, n))
    sync(st, rl, touch=True)
    print("\n".join(msg) if msg else f"Результат проверки {a.target} записан.")
    if not ok and TASK_ID.match(a.target) and n >= MAX_ATTEMPTS:
        sys.exit(3)


def cmd_attempt(a):
    st, rl = load()
    t = st.task(a.task)
    if t["status"] not in (DOING, PARTIAL):
        die(f"{a.task} не в работе (статус {t['status']}).")
    if len(clean(a.note)) < 15:
        die("Опиши конкретно, что изменил и что получилось (минимум пару слов).")
    n = add_attempt(st, a.task, a.error, a.note, a.result)
    sync(st, rl, touch=True)
    if a.result == "ok":
        print(f"Ошибка «{a.error}» решена, счётчик попыток сброшен.")
        return
    print(f"Неудачная попытка {n}/{MAX_ATTEMPTS} по ошибке «{a.error}». Следующая попытка должна использовать другой подход.")
    if n >= MAX_ATTEMPTS:
        print(limit_message(a.task, a.error, n))
        sys.exit(3)


STANDARD_ATTACH = [
    ("PLAN.md", "Требования к моду (источник правды)"),
    ("AGENT_PLAN.md", "Порядок работ, критерии задач, ограничения"),
    ("PROGRESS.md", "Журнал: что сделано, решения, попытки"),
    ("build.gradle", "Настройки сборки"),
    ("gradle.properties", "Версии Minecraft, NeoForge, данные мода"),
    ("settings.gradle", "Настройки проекта Gradle"),
]

BUG_TEMPLATE = """# Отчёт об ошибке {bug_id}

Дата: {date} · Проект: Outbreak (NeoForge, Minecraft 1.21.1) · Задача: {task} — {title}
Метка ошибки: {error}

> Отчёт предназначен для передачи другому ИИ-агенту без доступа к проекту и истории работы. Всё важное либо в этом файле, либо во вложениях из раздела 9. Какой ответ нужен, описано в разделе 10.

## 1. Кратко
<!-- {mark} 2–3 предложения: что не работает и на какой задаче застряли -->

## 2. Что должно получиться
<!-- {mark} ожидаемое поведение и результат, критерий «Готово, когда» задачи, требования из PLAN.md (раздел и пункт) -->

## 3. Что происходит на самом деле
<!-- {mark} точные сообщения об ошибках, ключевые строки стектрейса, поведение в игре; полные логи лежат во вложениях -->

## 4. Как воспроизвести
<!-- {mark} команды и шаги, приводящие к ошибке, начиная с чистого состояния -->

## 5. Почему это происходит (анализ)
<!-- {mark} подтверждённые факты; гипотезы о причине с оценкой вероятности; что уже опровергнуто и чем -->

## 6. Что уже пробовали

{attempts}

## 7. Ограничения
<!-- {mark} что нельзя менять: требования PLAN.md, Minecraft 1.21.1, NeoForge 21.1.x, Java 21, принятые архитектурные решения, производительность -->

## 8. Окружение

{env}

Последние коммиты:

```
{git_log}
```

Незакоммиченные изменения:

```
{git_status}
```

## 9. Вложения

Приложи **все** файлы из списка (папка `attachments` рядом с этим отчётом или zip после `report-pack`).

{manifest}

<!-- {mark} если для полной картины нужны ещё файлы (код связанных классов, ресурсы, скриншоты), добавь их в папку attachments и допиши в таблицу выше -->

## 10. Что нужно от тебя (инструкция получателю)

Ты получаешь отчёт без доступа к проекту. Ответь так, чтобы ИИ-агент-исполнитель смог выполнить ответ без догадок:

1. **Диагноз:** вероятная причина ошибки и почему ты так считаешь.
2. **Пошаговый план исправления:** какие файлы менять, что именно (с фрагментами кода), в каком порядке.
3. **Проверка:** команды и ожидаемый результат, по которым видно, что исправление сработало.
4. **Если информации не хватает:** перечисли, какие именно файлы или данные нужно прислать дополнительно, не делай предположений молча.
5. **Рамки:** не меняй требования проекта и версии Minecraft, NeoForge, Java; решай задачу в этих рамках. Если без отступления не обойтись, объясни почему и предложи альтернативу.
"""


def _copy_attach(src, dst_dir, manifest, why, source_label=None):
    src = Path(src)
    if not src.is_absolute():
        src = ROOT / src
    if not src.exists() or not src.is_file():
        return False
    rel = src.relative_to(ROOT) if ROOT in src.parents else Path(src.name)
    flat = "__".join(rel.parts)
    shutil.copy2(src, dst_dir / flat)
    manifest.append((flat, str(rel).replace("\\", "/"), why))
    return True


def cmd_report_bug(a):
    st, rl = load()
    t = st.task(a.task)
    key = norm(a.error)
    fails = open_fails(st, a.task, key)
    if len(fails) < MAX_ATTEMPTS and not a.force:
        die(f"По ошибке «{a.error}» только {len(fails)} неудачных попыток из {MAX_ATTEMPTS}. "
            f"Сначала запиши попытки командой attempt (или используй --force, если решить заведомо нельзя).")
    REPORTS_DIR.mkdir(exist_ok=True)
    k = 1
    while (REPORTS_DIR / f"BUG-{a.task}-{k:02d}").exists():
        k += 1
    bug_id = f"BUG-{a.task}-{k:02d}"
    folder = REPORTS_DIR / bug_id
    attach = folder / "attachments"
    attach.mkdir(parents=True)
    manifest = []

    for name, why in STANDARD_ATTACH:
        _copy_attach(name, attach, manifest, why)
    for toml in sorted(ROOT.glob("src/**/neoforge.mods.toml"))[:1]:
        _copy_attach(toml, attach, manifest, "Метаданные мода и зависимости")
    logs = ROOT / "run" / "logs" / "latest.log"
    _copy_attach(logs, attach, manifest, "Лог последнего запуска игры или сервера")
    crashes = sorted((ROOT / "run" / "crash-reports").glob("*.txt"), key=lambda x: x.stat().st_mtime) \
        if (ROOT / "run" / "crash-reports").exists() else []
    if crashes:
        _copy_attach(crashes[-1], attach, manifest, "Последний отчёт о вылете")
    missing = []
    for f in (a.files.split(",") if a.files else []):
        f = f.strip()
        if f and not _copy_attach(f, attach, manifest, "Указан агентом как относящийся к ошибке"):
            missing.append(f)

    git_log = git("log", "--oneline", "-n", "15") if have_git() else "git не используется"
    git_status = (git("status", "--short") or "(нет изменений)") if have_git() else "-"
    if have_git():
        patch = git("diff", "HEAD") or ""
        if patch:
            (attach / "uncommitted.patch").write_text(patch[:300000], encoding="utf-8")
            manifest.append(("uncommitted.patch", "git diff HEAD", "Незакоммиченные изменения (где агент пробовал исправить)"))
        (attach / "git-log.txt").write_text(git("log", "--stat", "-n", "10") or "", encoding="utf-8")
        manifest.append(("git-log.txt", "git log --stat -n 10", "Что менялось в последних коммитах"))

    env_rows = []
    b = table_bounds(st.lines, "## Окружение")
    if b:
        for i in range(b[0] + 2, b[1]):
            cs = cells(st.lines[i])
            if cs and len(cs) == 2:
                env_rows.append(f"| {cs[0]} | {cs[1] or '_не заполнено_'} |")
    env = "| Параметр | Значение |\n|---|---|\n" + "\n".join(env_rows)

    att_rows = [(cs[1], cs[4]) for i, cs in data_rows(st.lines, SEC_ATTEMPTS)
                if cs[2] == a.task and norm(cs[3]) == key and cs[5] == "fail" and cs[6] == ""]
    attempts = "| № | Дата | Что сделано | Результат |\n|:---:|:---:|---|---|\n" + \
        "\n".join(f"| {n + 1} | {d} | {w} | не помогло |" for n, (d, w) in enumerate(att_rows)) \
        if att_rows else "_Записей о попытках нет (отчёт создан принудительно)._"

    manif = "| Файл во вложениях | Откуда | Зачем |\n|---|---|---|\n" + \
        "\n".join(f"| `{f}` | `{src}` | {why} |" for f, src, why in manifest)
    (folder / "REPORT.md").write_text(BUG_TEMPLATE.format(
        bug_id=bug_id, date=now(), task=a.task, title=t["title"], error=clean(a.error), mark=MARK,
        attempts=attempts, env=env, git_log=git_log, git_status=git_status, manifest=manif),
        encoding="utf-8")

    # попытки помечаем как попавшие в отчёт, задачу блокируем
    for i, cs in open_fails(st, a.task, key):
        cs[6] = bug_id
        st.lines[i] = row(cs)
    t["status"] = BLOCKED
    t["note"] = clean(f"ошибка «{a.error}» не решена за {MAX_ATTEMPTS} попытки, отчёт reports/{bug_id}/REPORT.md")
    flush_task(st, t)
    append_table_row(st.lines, SEC_BLOCKERS,
                     lambda n: [str(n), today(), a.task, clean(f"Ошибка «{a.error}» не решена за {MAX_ATTEMPTS} попытки. "
                                                              f"Отчёт: reports/{bug_id}/REPORT.md"),
                                "Передать отчёт (zip после report-pack) другому ИИ-агенту и принести его инструкции по исправлению",
                                "открыт"])
    sync(st, rl, touch=True)
    print(f"Создан отчёт reports/{bug_id}/REPORT.md и папка attachments ({len(manifest)} файлов). {a.task} заблокирована.")
    if missing:
        print("Не найдены файлы из --files:", ", ".join(missing))
    print(f"\nДальше:\n 1. Заполни ВСЕ места «{MARK}» в REPORT.md (разделы 1–5, 7 и примечание к вложениям).")
    print(f" 2. Добавь недостающие файлы в reports/{bug_id}/attachments и впиши их в таблицу раздела 9.")
    print(f" 3. python3 scripts/progress.py report-pack {bug_id}")
    print(f" 4. Сообщи человеку: передай reports/{bug_id}.zip другому ИИ-агенту и принеси его ответ.")
    print(f" 5. Ответ сохрани в reports/{bug_id}/ADVICE.md, запиши решение в «Решения и допущения»,")
    print(f"    затем unblock {a.task}, примени инструкции и снова записывай попытки.")


def cmd_report_pack(a):
    folder = REPORTS_DIR / a.bug_id
    rep = folder / "REPORT.md"
    if not rep.exists():
        die(f"Нет {rep}.")
    if MARK in rep.read_text(encoding="utf-8"):
        die(f"В отчёте остались незаполненные места «{MARK}». Заполни их и повтори.")
    if PROGRESS.exists() and (folder / "attachments").exists():
        shutil.copy2(PROGRESS, folder / "attachments" / "PROGRESS.md")   # актуальная версия журнала
    out = shutil.make_archive(str(REPORTS_DIR / a.bug_id), "zip", REPORTS_DIR, a.bug_id)
    print(f"Готово: {Path(out).relative_to(ROOT)}")
    print("Передай этот zip другому ИИ-агенту. В нём REPORT.md и папка attachments со всеми файлами.")


def cmd_sync(a):
    st, rl = load()
    sync(st, rl, touch=False)
    print("Сводки и ROADMAP.md пересчитаны по таблице задач PROGRESS.md.")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)
    sub.add_parser("status").set_defaults(f=cmd_status)
    sub.add_parser("next").set_defaults(f=cmd_next)
    s = sub.add_parser("start"); s.add_argument("task"); s.add_argument("--force", action="store_true"); s.set_defaults(f=cmd_start)
    s = sub.add_parser("done"); s.add_argument("task"); s.add_argument("--note", required=True)
    s.add_argument("--build-ok", action="store_true"); s.add_argument("--unverified", action="store_true")
    s.add_argument("--commit"); s.set_defaults(f=cmd_done)
    s = sub.add_parser("block"); s.add_argument("task"); s.add_argument("--reason", required=True)
    s.add_argument("--need", required=True); s.set_defaults(f=cmd_block)
    s = sub.add_parser("unblock"); s.add_argument("task"); s.add_argument("--note", required=True); s.set_defaults(f=cmd_unblock)
    s = sub.add_parser("stage-done"); s.add_argument("stage"); s.add_argument("--note", required=True); s.set_defaults(f=cmd_stage_done)
    s = sub.add_parser("request-check"); s.add_argument("target"); s.add_argument("--title", required=True); s.set_defaults(f=cmd_request_check)
    s = sub.add_parser("check-result"); s.add_argument("target"); s.add_argument("--result", required=True, choices=["ok", "fail"])
    s.add_argument("--note", required=True); s.add_argument("--error"); s.add_argument("--file"); s.set_defaults(f=cmd_check_result)
    s = sub.add_parser("attempt"); s.add_argument("task"); s.add_argument("--error", required=True); s.add_argument("--note", required=True)
    s.add_argument("--result", required=True, choices=["ok", "fail"]); s.set_defaults(f=cmd_attempt)
    s = sub.add_parser("report-bug"); s.add_argument("task"); s.add_argument("--error", required=True)
    s.add_argument("--files"); s.add_argument("--force", action="store_true"); s.set_defaults(f=cmd_report_bug)
    s = sub.add_parser("report-pack"); s.add_argument("bug_id"); s.set_defaults(f=cmd_report_pack)
    sub.add_parser("check").set_defaults(f=cmd_check)
    sub.add_parser("sync").set_defaults(f=cmd_sync)
    a = p.parse_args()
    if hasattr(a, "task") and not TASK_ID.match(a.task):
        die("Идентификатор задачи должен быть вида S3.2")
    if hasattr(a, "stage") and not STAGE_ID.match(a.stage):
        die("Идентификатор этапа должен быть вида S3")
    a.f(a)


if __name__ == "__main__":
    main()
