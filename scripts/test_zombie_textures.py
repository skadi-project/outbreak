#!/usr/bin/env python3
"""Тесты генератора и проверок текстур (S14.1).

Запуск: python3 -m unittest discover -s scripts -p "test_*.py" -v
   или: python3 scripts/test_zombie_textures.py
"""
import io
import sys
import tempfile
import unittest
import zlib
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import zombie_textures as z


def png_bytes(w, h, fill=(0, 0, 0, 255)):
    c = z.Canvas(w, h, fill)
    return z.render_png(c)


def write_png(path, w, h, fill=(0, 0, 0, 255)):
    Path(path).write_bytes(png_bytes(w, h, fill))


class TestPalette(unittest.TestCase):
    def test_palette_within_budget(self):
        """Каждая палитра вида даёт <= 16 цветов (лимит 32 по PLAN 4.2)."""
        for vid, pal in z.PALETTES.items():
            with self.subTest(vid=vid):
                m = z.palette_map(pal)
                self.assertLessEqual(len(set(m.values())), 16)

    def test_shift_clamps(self):
        self.assertEqual(z.shift((0, 0, 0), -50), (0, 0, 0))
        self.assertEqual(z.shift((250, 250, 250), 50), (255, 255, 255))

    def test_every_entry_has_palette(self):
        """У каждой записи каталога есть палитра — иначе generate молча пропустит."""
        missing = [vid for vid in z.ENTRIES if vid not in z.PALETTES]
        self.assertEqual(missing, [])


class TestBudget(unittest.TestCase):
    """S19.1: бюджеты PLAN 4.2 — кубы на модель и цвета на текстуру."""

    def test_cubes_within_limit(self):
        """Каждая модель-владелец не превышает лимит кубов своей группы."""
        for vid, (model_key, group) in z.ENTRIES.items():
            with self.subTest(vid=vid):
                spec = z.MODELS[model_key]
                limit = z.MAX_CUBES[group]
                self.assertLessEqual(len(spec.boxes), limit,
                        f"{vid}: {len(spec.boxes)} кубов, лимит {limit}")

    def test_humanoid_has_exactly_seven_boxes(self):
        """Гуманоид — 7 кубов, как HumanoidModel (голова, шапка, тело, 2 руки, 2 ноги)."""
        self.assertEqual(len(z.humanoid_boxes()), 7)

    def test_all_variants_use_humanoid(self):
        """Решение 18: все виды, боссы и носители на HUMANOID 64x64.

        Исключение — зомби-житель: у него отдельный рендерер и своя модель.
        """
        for vid, (model_key, _group) in z.ENTRIES.items():
            if vid == "zombie_villager":
                continue
            with self.subTest(vid=vid):
                self.assertEqual(model_key, "humanoid")

    def test_texture_memory_small(self):
        """39 текстур по 64x64 RGBA — меньше 1 МБ видеопамяти на все виды сразу."""
        total = len(z.ENTRIES) * 64 * 64 * 4
        self.assertLess(total, 1024 * 1024)

    def test_humans_format(self):
        self.assertEqual(z._humans(0), "0 Б")
        self.assertEqual(z._humans(1024), "1.0 КБ")
        self.assertEqual(z._humans(1024 * 1024), "1.0 МБ")


class TestBoxUV(unittest.TestCase):
    def test_humanoid_face_rect(self):
        """Передняя грань головы гуманоида — (8,8,8,8), как у скина."""
        head = next(b for b in z.humanoid_boxes() if b.name == "head")
        self.assertEqual(head.rects()["front"], (8, 8, 8, 8))

    def test_rects_cover_cube(self):
        """Сумма площадей шести граней = 2*(w*h + w*d + h*d)."""
        for key, spec in z.MODELS.items():
            for box in spec.boxes:
                with self.subTest(model=key, box=box.name):
                    total = sum(w * h for (_, _, w, h) in box.rects().values())
                    expect = 2 * (box.w * box.h + box.w * box.d + box.h * box.d)
                    self.assertEqual(total, expect)

    def test_zones_inside_canvas(self):
        """Ни одна зона не выходит за полотно модели."""
        for key, spec in z.MODELS.items():
            w, h = spec.png
            for box in spec.boxes:
                for name, (x, y, rw, rh) in box.rects().items():
                    with self.subTest(model=key, box=box.name, face=name):
                        self.assertGreaterEqual(x, 0)
                        self.assertGreaterEqual(y, 0)
                        self.assertLessEqual(x + rw, w, f"{box.name}.{name} шире полотна")
                        self.assertLessEqual(y + rh, h, f"{box.name}.{name} выше полотна")


class TestReproducibility(unittest.TestCase):
    def test_same_id_same_bytes(self):
        """Один id → побайтно одинаковый PNG (seed не зависит от PYTHONHASHSEED)."""
        spec = z.MODELS["humanoid"]
        pal = z.PALETTES["runner"]
        a = z.render_png(z.paint(spec, pal, seed=z.stable_seed("runner")))
        b = z.render_png(z.paint(spec, pal, seed=z.stable_seed("runner")))
        self.assertEqual(a, b)

    def test_stable_seed_not_hash_builtin(self):
        """seed считается от содержимого строки, а не от встроенного hash()."""
        self.assertEqual(z.stable_seed("runner"), z.stable_seed("runner"))
        self.assertNotEqual(z.stable_seed("runner"), z.stable_seed("brute"))

    def test_generated_in_subprocess_matches(self):
        """Дочерний процесс с другим PYTHONHASHSEED даёт тот же PNG."""
        import subprocess
        code = ("import sys; sys.path.insert(0,'scripts'); import zombie_textures as z;"
                "print(z.render_png(z.paint(z.MODELS['humanoid'], z.PALETTES['runner'], "
                "z.stable_seed('runner'))).hex())")
        root = Path(__file__).resolve().parent.parent
        runs = []
        for hs in ("0", "12345"):
            env = {"PYTHONHASHSEED": hs, "PATH": "/usr/bin:/bin"}
            r = subprocess.run([sys.executable, "-c", code], cwd=root,
                               capture_output=True, text=True, env=env)
            self.assertEqual(r.returncode, 0, r.stderr)
            runs.append(r.stdout.strip())
        self.assertEqual(runs[0], runs[1])


class TestPaint(unittest.TestCase):
    def test_background_transparent(self):
        """Пиксель вне зон модели прозрачен, а не чёрный."""
        spec = z.MODELS["humanoid"]
        c = z.paint(spec, z.PALETTES["runner"], seed=1)
        self.assertEqual(c.get(63, 63)[3], 0, "угол полотна должен быть прозрачным")

    def test_head_has_eyes(self):
        """На передней грани головы есть акцентный цвет глаз."""
        spec = z.MODELS["humanoid"]
        pal = z.PALETTES["runner"]
        c = z.paint(spec, pal, seed=1)
        eye = z.palette_map(pal)["eye"]
        head = next(b for b in spec.boxes if b.name == "head")
        x, y, w, h = head.rects()["front"]
        seen = {c.get(x + dx, y + dy)[:3] for dx in range(w) for dy in range(h)}
        self.assertIn(eye, seen, "глаза не нарисованы на передней грани head")

    def test_colors_within_limit(self):
        for vid in ("runner", "brute", "origin_skeleton", "origin_cow"):
            with self.subTest(vid=vid):
                spec = z.MODELS[z.ENTRIES[vid][0]]
                c = z.paint(spec, z.PALETTES[vid], seed=z.stable_seed(vid))
                self.assertLessEqual(len(c.colors()), z.MAX_COLORS)


class TestHatDoesNotHideFace(unittest.TestCase):
    """Второй слой головы (hat) не должен закрывать лицо (замечание человека S15.1).

    В ванили HumanoidModel.hat копирует позу head и накладывается сверху;
    непрозрачный hat закрашивает глаза и рот.
    """

    def test_hat_is_transparent_for_humanoids(self):
        for vid, model in (("runner", "humanoid"), ("brute", "humanoid"),
                           ("origin_skeleton", "skeleton"), ("origin_enderman", "enderman"),
                           ("zombie_villager", "zombie_villager")):
            spec = z.MODELS[model]
            if not any(b.name == "hat" for b in spec.boxes):
                continue
            with self.subTest(vid=vid):
                c = z.paint(spec, z.PALETTES[vid], seed=z.stable_seed(vid))
                hat = next(b for b in spec.boxes if b.name == "hat")
                x, y, w, h = hat.rects()["front"]
                opaque = sum(1 for yy in range(y, y + h) for xx in range(x, x + w)
                             if c.get(xx, yy)[3] > 0)
                self.assertEqual(opaque, 0, f"{vid}: hat закрывает лицо ({opaque} пикселей)")

    def test_eyes_survive_on_head_face(self):
        """Глаза нарисованы на передней грани head у всех видов-гуманоидов."""
        for vid, pal in list(z.PALETTES.items()):
            model = z.ENTRIES.get(vid, ("humanoid", ""))[0]
            spec = z.MODELS[model]
            head = next((b for b in spec.boxes if b.name == "head"), None)
            if head is None:
                continue
            with self.subTest(vid=vid):
                c = z.paint(spec, pal, seed=z.stable_seed(vid))
                eye = z.palette_map(pal)["eye"]
                x, y, w, h = head.rects()["front"]
                seen = {c.get(x + dx, y + dy)[:3] for dx in range(w) for dy in range(h)}
                self.assertIn(eye, seen, f"{vid}: нет глаз на лице")


class TestPhantomTranslucency(unittest.TestCase):
    """Призрак — единственное исключение из запрета полупрозрачности (PLAN 4.3)."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.orig = z.TEXTURES
        z.TEXTURES = self.dir

    def tearDown(self):
        z.TEXTURES = self.orig
        self.tmp.cleanup()

    def test_phantom_allows_translucency(self):
        spec = z.MODELS["humanoid"]
        canvas = z.paint(spec, z.PALETTES["phantom"], seed=z.stable_seed("phantom"),
                         vid="phantom")
        (self.dir / "phantom.png").write_bytes(z.render_png(canvas))
        self.assertEqual(z.check_one("phantom", vanilla={}), [])

    def test_others_still_forbidden(self):
        # Тот же приём у обычного вида — ошибка.
        spec = z.MODELS["humanoid"]
        canvas = z.paint(spec, z.PALETTES["runner"], seed=z.stable_seed("runner"),
                         vid="phantom")
        (self.dir / "runner.png").write_bytes(z.render_png(canvas))
        errors = z.check_one("runner", vanilla={})
        self.assertTrue(any("полупрозрач" in e for e in errors), errors)


class TestZombieVillagerFace(unittest.TestCase):
    """Глаза зомби-жителя ниже, чем у зомби (замечание человека, этап S16).

    У жителя голова 8x10: верхняя часть — высокий лоб под шляпу, глаза
    на 6-м ряду из 10 (проверено по ванильной zombie_villager.png, белки = 255).
    Формула «треть высоты» ставила глаза на лоб, и они оказывались выше шляпы.
    """

    def test_villager_eyes_lower_than_third(self):
        spec = z.MODELS["zombie_villager"]
        head = next(b for b in spec.boxes if b.name == "head")
        x, y, w, h = head.rects()["front"]
        eyes, _ = z.face_layout(spec)
        self.assertTrue(eyes, "у жителя нет глаз в раскладке")
        rel = eyes[0][1] - y
        self.assertGreaterEqual(rel, 5,
                                f"глаза жителя на строке {rel} из {h}, ожидалось не выше 5")
        self.assertLess(rel, h, "глаза вышли за пределы лица")

    def test_plain_zombie_eyes_stay_high(self):
        # У обычного зомби лба нет: глаза на трети, как у пилота.
        spec = z.MODELS["humanoid"]
        head = next(b for b in spec.boxes if b.name == "head")
        x, y, w, h = head.rects()["front"]
        eyes, _ = z.face_layout(spec)
        rel = eyes[0][1] - y
        self.assertEqual(rel, h // 3, f"у зомби глаза на {rel}, ожидалось {h // 3}")


class TestVariantsAreDistinguishable(unittest.TestCase):
    """Виды должны отличаться палитрой: иначе на ванильном силуэте их не узнать."""

    def test_carrier_palettes_differ(self):
        # Животные одного архетипа (все на гуманоиде после решения 18)
        # различаются тоном кожи не меньше чем на 20 по сумме каналов.
        ids = ["origin_cow", "origin_pig", "origin_sheep", "origin_horse",
               "origin_rabbit", "origin_chicken"]
        # Овца и курица обе светлые, но различаются одеждой (серая шерсть
        # против оранжевого оперения), поэтому сравниваем пару «кожа + одежда».
        skins = {vid: tuple(z.PALETTES[vid]["skin"]) + tuple(z.PALETTES[vid]["cloth"])
                 for vid in ids}
        for i, a in enumerate(ids):
            for b in ids[i + 1:]:
                diff = sum(abs(x - y) for x, y in zip(skins[a], skins[b]))
                with self.subTest(a=a, b=b):
                    self.assertGreaterEqual(diff, 20,
                                            f"{a} и {b} слишком похожи по коже (разница {diff})")

    def test_all_variant_palettes_differ(self):
        # 14 видов: пары одного архетипа должны отличаться заметно.
        ids = ["runner", "brute", "digger", "spitter", "screamer", "foreman",
               "climber", "tracker", "bomber", "phantom", "toxic", "armadillo",
               "mutant", "queen"]
        seen = {}
        for vid in ids:
            skin = z.PALETTES[vid]["skin"]
            for other, other_skin in seen.items():
                diff = sum(abs(x - y) for x, y in zip(skin, other_skin))
                with self.subTest(a=vid, b=other):
                    self.assertGreaterEqual(diff, 15,
                                            f"{vid} и {other} слишком похожи (разница {diff})")
            seen[vid] = skin


class TestReadabilityAtDistance(unittest.TestCase):
    """S19.4: узнаваемость с 20 блоков.

    На 20 блоках моб занимает ~24 px по высоте, поэтому видны только крупные
    цветовые пятна — палитра, а не пиксельные детали. Пара видов с близкой
    светимостью и близким цветом сольётся на глаз, даже если пиксельно
    отличается. Проверяем прокси: светимость + цвет кожи и одежды.

    Это не заменяет приёмку человеком (S19.4), но ловит регрессию: если
    поменять палитру и два вида станут неразличимы, тест упадёт.
    """

    @staticmethod
    def lum(c):
        """Воспринимаемая светимость (Rec. 601)."""
        return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]

    def sig(self, vid):
        pal = z.PALETTES[vid]
        return (self.lum(pal["skin"]) + self.lum(pal["cloth"])) / 2, \
               tuple(pal["skin"]) + tuple(pal["cloth"])

    def test_no_pair_merges_at_20_blocks(self):
        """Ни одна пара видов не сливается по светимости и цвету одновременно."""
        ids = ["runner", "brute", "digger", "spitter", "screamer", "foreman",
               "climber", "tracker", "bomber", "phantom", "toxic", "armadillo",
               "mutant", "queen"]
        seen = {v: self.sig(v) for v in ids}
        for i, a in enumerate(ids):
            for b in ids[i + 1:]:
                d_l = abs(seen[a][0] - seen[b][0])
                d_c = sum(abs(x - y) for x, y in zip(seen[a][1], seen[b][1]))
                with self.subTest(a=a, b=b):
                    # Слива только если мало и по светимости, И по цвету.
                    merge = d_l < 12 and d_c < 40
                    self.assertTrue(not merge,
                            f"{a} и {b} сольются с 20 блоков: "
                            f"dL={d_l:.0f}, dcolor={d_c}")

    def test_same_mark_pairs_differ_by_palette(self):
        """Виды с одинаковым узором (скелет/зимогор, паук/пещерный) различаются цветом."""
        from collections import defaultdict
        groups = defaultdict(list)
        for vid, marks in z.ORIGIN_MARKS.items():
            groups[marks].append(vid)
        for marks, ids in groups.items():
            if len(ids) < 2:
                continue
            for i, a in enumerate(ids):
                for b in ids[i + 1:]:
                    pa, pb = z.PALETTES[a], z.PALETTES[b]

                    def allc(p):
                        return tuple(p["skin"]) + tuple(p["cloth"]) + tuple(p["vein"])
                    diff = sum(abs(x - y) for x, y in zip(allc(pa), allc(pb)))
                    with self.subTest(a=a, b=b, marks=marks):
                        self.assertGreaterEqual(diff, 60,
                                f"{a} и {b} одинаковы узором и близки цветом ({diff})")

    def test_bosses_differ_from_each_other(self):
        """Пять боссов обязаны отличаться палитрой: их не спутать на арене."""
        ids = ["patient_zero", "colossus", "hive_queen", "executioner", "necromancer"]

        def allc(p):
            return tuple(p["skin"]) + tuple(p["cloth"]) + tuple(p["eye"])
        for i, a in enumerate(ids):
            for b in ids[i + 1:]:
                diff = sum(abs(x - y) for x, y in zip(allc(z.PALETTES[a]), allc(z.PALETTES[b])))
                with self.subTest(a=a, b=b):
                    self.assertGreaterEqual(diff, 60, f"боссы {a} и {b} слишком похожи ({diff})")


class TestGlowEyesMatchMainEyes(unittest.TestCase):
    """Слой свечения рисует глаза там же, где основная текстура (замечание S15.1).

    Раньше формула глаз была продублирована в paint_glow и расходилась:
    получалось четыре пикселя в ряд — «один широкий глаз» у светящихся видов.
    """

    def glow_eye_pixels(self, spec, pal):
        c = z.paint_glow(spec, pal, z.stable_seed("glow-test"))
        head = next(b for b in spec.boxes if b.name == "head")
        x, y, w, h = head.rects()["front"]
        return {(x + dx, y + dy) for dx in range(w) for dy in range(h)
                if c.get(x + dx, y + dy)[3] > 0}

    def test_glow_eyes_same_as_main_for_humanoids(self):
        for vid in ("digger", "spitter", "screamer", "bomber", "phantom", "toxic",
                    "mutant", "queen", "patient_zero", "colossus", "hive_queen",
                    "executioner", "necromancer"):
            spec = z.MODELS[z.ENTRIES[vid][0]]
            pal = z.PALETTES[vid]
            with self.subTest(vid=vid):
                main = z.paint(spec, pal, z.stable_seed(vid))
                eye = z.palette_map(pal)["eye"]
                x, y, w, h = next(b for b in spec.boxes if b.name == "head").rects()["front"]
                main_eyes = {(x + dx, y + dy) for dx in range(w) for dy in range(h)
                             if main.get(x + dx, y + dy)[:3] == eye}
                glow_eyes = self.glow_eye_pixels(spec, pal)
                self.assertEqual(glow_eyes, main_eyes,
                                 f"{vid}: свечение {sorted(glow_eyes)} не совпадает "
                                 f"с основными глазами {sorted(main_eyes)}")

    def test_glow_has_two_separate_eyes(self):
        """Не один широкий глаз: пиксели глаз не должны идти непрерывной полосой."""
        spec = z.MODELS["humanoid"]
        pal = z.PALETTES["phantom"]
        eyes = self.glow_eye_pixels(spec, pal)
        self.assertLessEqual(len(eyes), 4, f"слишком много пикселей глаз: {sorted(eyes)}")
        xs = sorted(p[0] for p in eyes)
        gaps = [b - a for a, b in zip(xs, xs[1:])]
        self.assertTrue(any(g > 1 for g in gaps),
                        f"глаза идут вплотную — похоже на одну полосу: {sorted(eyes)}")


class TestCheck(unittest.TestCase):
    """Проверки `check` на заведомо неверных файлах."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.orig = z.TEXTURES
        z.TEXTURES = self.dir

    def tearDown(self):
        z.TEXTURES = self.orig
        self.tmp.cleanup()

    def run_check(self, vid, vanilla=None):
        buf = io.StringIO()
        with redirect_stdout(buf):
            code = z.check_one(vid, vanilla)
        return code, buf.getvalue()

    def test_ok_texture_passes(self):
        spec = z.MODELS["humanoid"]
        canvas = z.paint(spec, z.PALETTES["runner"], seed=z.stable_seed("runner"))
        (self.dir / "runner.png").write_bytes(z.render_png(canvas))
        code, out = self.run_check("runner")
        self.assertEqual(code, [], out)

    def test_wrong_size_fails(self):
        write_png(self.dir / "runner.png", 64, 32)
        errors, _ = self.run_check("runner")
        self.assertTrue(any("размер" in e for e in errors), errors)

    def test_missing_file_fails(self):
        errors, _ = self.run_check("runner")
        self.assertTrue(errors)

    def test_blank_head_fails(self):
        """Полотно нужного размера, но голова не закрашена."""
        w, h = z.MODELS["humanoid"].png
        write_png(self.dir / "runner.png", w, h, (0, 0, 0, 0))
        errors, _ = self.run_check("runner")
        self.assertTrue(any("голов" in e.lower() for e in errors), errors)

    def test_too_many_colors_fails(self):
        """Полотно с 40 случайными цветами превышает лимит."""
        w, h = z.MODELS["humanoid"].png
        c = z.Canvas(w, h, (0, 0, 0, 0))
        for i in range(40):
            c.set(i, 0, (i * 6, 255 - i * 6, i * 3, 255))
        for x in range(8):
            for y in range(8):
                c.set(8 + x, 8 + y, (i, i, i, 255))
        (self.dir / "runner.png").write_bytes(z.render_png(c))
        errors, _ = self.run_check("runner")
        self.assertTrue(any("цвет" in e for e in errors), errors)

    def test_vanilla_copy_fails(self):
        """Точная копия ванильного PNG отклоняется по md5."""
        (self.dir / "runner.png").write_bytes(png_bytes(64, 64, (1, 2, 3, 255)))
        fake = {z.hashlib.md5((self.dir / "runner.png").read_bytes()).hexdigest(): "vanilla/test.png"}
        errors, _ = self.run_check("runner", vanilla=fake)
        self.assertTrue(any("ванильн" in e.lower() for e in errors), errors)


class TestFixtures(unittest.TestCase):
    """Фикстуры из models/tests/fixtures отклоняются по своим причинам."""

    FIXTURES = Path(__file__).resolve().parent.parent / "models/tests/fixtures"

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.orig = z.TEXTURES
        z.TEXTURES = self.dir

    def tearDown(self):
        z.TEXTURES = self.orig
        self.tmp.cleanup()

    def place(self, name):
        (self.dir / "runner.png").write_bytes((self.FIXTURES / name).read_bytes())

    def test_bad_size(self):
        self.place("bad_size.png")
        self.assertTrue(any("размер" in e for e in z.check_one("runner")))

    def test_bad_empty(self):
        self.place("bad_empty.png")
        self.assertTrue(any("зона головы" in e for e in z.check_one("runner")))

    def test_bad_colors(self):
        self.place("bad_colors.png")
        self.assertTrue(any("цвет" in e for e in z.check_one("runner")))

    def test_bad_flat(self):
        self.place("bad_flat.png")
        self.assertTrue(any("заглушк" in e for e in z.check_one("runner")))

    def test_bad_magenta(self):
        self.place("bad_magenta.png")
        self.assertTrue(any("фиолетов" in e for e in z.check_one("runner")))

    def test_bad_opaque_background(self):
        self.place("bad_opaque_bg.png")
        self.assertTrue(any("фон" in e for e in z.check_one("runner")))

    def test_bad_alpha(self):
        self.place("bad_alpha.png")
        self.assertTrue(any("полупрозрач" in e for e in z.check_one("runner")))

    def test_bad_empty_zone(self):
        self.place("bad_empty_zone.png")
        self.assertTrue(any("не закрашена" in e for e in z.check_one("runner")))

    def test_bad_hat_painted(self):
        """Ошибка пилота S15.1: непрозрачный hat закрывает лицо."""
        self.place("bad_hat_painted.png")
        self.assertTrue(any("hat" in e for e in z.check_one("runner")))

    def test_bad_headonly_is_stub(self):
        """Закрашена только голова — тоже заглушка по числу цветов."""
        self.place("bad_headonly.png")
        self.assertTrue(any("заглушк" in e for e in z.check_one("runner")))


if __name__ == "__main__":
    unittest.main(verbosity=2)
