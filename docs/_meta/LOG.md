---
title: Журнал документатора
audience: all
status: draft
source: [DOCS_AGENT.md]
updated: 2026-12-05
commit: 78b583c
---

# Журнал документатора

### 2026-12-05 · сессия 1
- Страницы: созданы все 71 обязательных страниц. Наполнены полностью: `_meta/inventory.md` (инвентаризация кода), `docs/README.md` (оглавление), `06-reference` (7 справочников), `03-configuration` (9), `05-developer` (overview, getting-started, architecture, project-structure, code-map, 8 пакетов, 8 систем, 8 extending, testing, debugging, code-style, build-and-release, known-issues), `01-about` (9), `02-player-guide` (6), `_meta/REVIEW.md`, `_meta/screenshots-needed.md`, `_meta/style-guide.md`.
- Расхождения код/PLAN.md: в Нижнем мире мобы не спавнятся вовсе (PLAN описывал заражение по времени — счётчик есть, но поле боя там запрещено кодом); сон заблокирован полностью с начала эпидемии (PLAN: «ограничение»); `pack_format` для 1.21.1 взят со сноской «проверьте по документации». Все отражены в страницах с фактами кода.
- Не проверено: всё, что требует экрана (HUD, текстуры, звуки, поведение боссов) — список в `docs/_meta/REVIEW.md`; скриншоты — в `docs/_meta/screenshots-needed.md`.
- Проверено сборкой: `./gradlew build` OK; все TOML-примеры пресетов/кукбука валидированы скриптом (145 ключей, диапазоны); JSON-примеры видов прошли диапазоны кодека `ZombieVariant`.
- Проблемы: страницы с `source: docs/...` помечались устаревшими после каждого коммита документации — исправлено на файлы кода; ссылкам-сиротам исправлены относительные пути.
- Следующий шаг: ревью человеком по `docs/_meta/REVIEW.md`, скриншоты, затем статусы `reviewed`.
