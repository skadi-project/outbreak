#!/usr/bin/env python3
"""Тест разделения клиента и сервера (S19.3).

Проверяет, что клиентский код не просачивается в общие классы: любой файл,
импортирующий `net.minecraft.client.*`, обязан быть клиентским — то есть
подписаться на шину с `Dist.CLIENT` или быть рендерером/слоем (их грузит
только клиент).

Зачем: на выделенном сервере классов `net.minecraft.client` нет. Если
общий класс (сущность, SavedData, обработчик событий) начнёт их трогать,
сервер упадёт с `NoClassDefFoundError` — и это случится у игроков, а не
на сборке. Тест ловит это заранее.

Запуск: python3 -m unittest discover -s scripts -p "test_*.py"
"""
import re
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/skadiproject/outbreak"

# Клиентские классы мода: рендереры и слои грузит только клиент, подписка
# им не нужна — сам класс загружается через EntityRenderersEvent.
# F05 (S79.2): HUDState (LimbHUDState) — тоже клиентское состояние, не только HUD.java.
CLIENT_BY_NAME = re.compile(r"(Renderer|Layer|Client|HUD(?:State)?|Screen|Overlay)\.java$")


def java_files():
    return sorted(SRC.glob("*.java"))


class TestClientServerSplit(unittest.TestCase):

    def test_no_client_imports_in_common_classes(self):
        """Импорт net.minecraft.client.* допустим только в клиентских классах."""
        offenders = []
        for path in java_files():
            text = path.read_text(encoding="utf-8")
            if "import net.minecraft.client" not in text:
                continue
            is_client = ('Dist.CLIENT' in text
                         or CLIENT_BY_NAME.search(path.name) is not None)
            if not is_client:
                offenders.append(path.name)
        self.assertEqual(offenders, [],
                         "эти общие классы импортируют клиент — сервер упадёт: "
                         + ", ".join(offenders))

    def test_entity_has_no_client_imports(self):
        """Сущность грузится на сервере — клиентских импортов быть не должно."""
        entity = SRC / "entity/InfectedZombie.java"
        text = entity.read_text(encoding="utf-8")
        self.assertNotIn("net.minecraft.client", text,
                         "InfectedZombie импортирует клиентские классы")

    def test_saved_data_has_no_client_imports(self):
        """SavedData мира читается сервером — только серверные пакеты."""
        for name in ("WaveState.java", "EventState.java", "InfectionData.java"):
            path = SRC / name
            if not path.exists():
                continue
            with self.subTest(file=name):
                text = path.read_text(encoding="utf-8")
                self.assertNotIn("net.minecraft.client", text,
                                 f"{name} импортирует клиентские классы")

    def test_texture_paths_match_resource_layout(self):
        """Путь текстуры в реестре совпадает с файлом в assets.

        Это же путь, по которому ресурспак подменяет текстуру: если он
        разойдётся с раскладкой, подмена перестанет работать.
        """
        registry = (SRC / "TextureRegistry.java").read_text(encoding="utf-8")
        self.assertIn('private static final String DIR = "textures/entity/infected_zombie/";',
                      registry, "путь текстур в реестре изменился — проверь ресурспак")
        tex_dir = ROOT / "src/main/resources/assets/outbreak/textures/entity/infected_zombie"
        self.assertTrue(tex_dir.is_dir(), f"нет каталога текстур {tex_dir}")
        # Базовая текстура обязана существовать по этому пути.
        self.assertTrue((tex_dir / "infected_zombie.png").exists(),
                        "базовой текстуры нет по пути из реестра")


if __name__ == "__main__":
    unittest.main()
