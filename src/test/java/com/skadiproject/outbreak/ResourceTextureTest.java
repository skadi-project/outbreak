package com.skadiproject.outbreak;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * S36.1: тесты ресурсов релиза 1.3.0 (новые текстуры предметов).
 *
 * <p>Границы и правила — {@code docs/textures/TEXTURE_SPEC.md}: PNG,
 * квадрат до 128×128, файл до 64 КБ, полупрозрачность разрешена,
 * чёрно-фиолетовый заполнитель запрещён (правило 17), {@code .mcmeta}
 * анимации разбирается, каждая текстура предметов отражена в
 * {@code docs/textures/MAPPING.md}.
 *
 * <p>Текстуры и модели лежат в репозитории, поэтому проверки читают файлы
 * напрямую (как {@link ItemTextureTest}); папка {@code checks/} не требуется.
 */
class ResourceTextureTest {

    private static final Path ASSETS =
            Path.of("src/main/resources/assets/outbreak");
    private static final Path TEXTURES = ASSETS.resolve("textures");
    private static final Path MAPPING = Path.of("docs/textures/MAPPING.md");

    /** Заполнитель «текстура не найдена» — чистый пурпурный (248,0,248). */
    private static final int MISSING_TEXTURE_RGB = 0xF800F8;

    /** Порог размера текстуры (TEXTURE_SPEC.md, textures.maxSide). */
    private static final int MAX_SIDE = 128;

    /** Порог размера файла (TEXTURE_SPEC.md, textures.maxFileKB). */
    private static final long MAX_FILE_BYTES = 64 * 1024;

    private static List<Path> pngFiles() throws IOException {
        List<Path> result = new ArrayList<>();
        for (String dir : new String[] {"item", "block"}) {
            Path folder = TEXTURES.resolve(dir);
            if (Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.list(folder)) {
                    files.filter(p -> p.toString().endsWith(".png")).forEach(result::add);
                }
            }
        }
        assertFalse(result.isEmpty(), "Текстуры предметов должны находиться");
        return result;
    }

    private static int readInt(byte[] data, int at) {
        return ((data[at] & 0xFF) << 24) | ((data[at + 1] & 0xFF) << 16)
                | ((data[at + 2] & 0xFF) << 8) | (data[at + 3] & 0xFF);
    }

    @Test
    void everyModTextureIsSquarePngWithinBounds() throws IOException {
        for (Path png : pngFiles()) {
            byte[] data = Files.readAllBytes(png);
            assertTrue(data.length > 24 && (data[0] & 0xFF) == 0x89,
                    png + ": не PNG");
            int width = readInt(data, 16);
            int height = readInt(data, 20);
            assertEquals(width, height, png + ": текстура должна быть квадратной");
            assertTrue(width <= MAX_SIDE,
                    png + ": сторона " + width + " больше " + MAX_SIDE);
            assertTrue(data.length <= MAX_FILE_BYTES,
                    png + ": файл " + data.length + " байт больше " + MAX_FILE_BYTES);
        }
    }

    @Test
    void everyModTextureDecodesAndHasNoPlaceholder() throws IOException {
        for (Path png : pngFiles()) {
            BufferedImage image = ImageIO.read(png.toFile());
            assertNotNull(image, png + ": PNG должен декодироваться");
            boolean hasMagenta = false;
            outer:
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = image.getRGB(x, y) & 0x00FFFFFF;
                    if (rgb == MISSING_TEXTURE_RGB) {
                        hasMagenta = true;
                        break outer;
                    }
                }
            }
            assertFalse(hasMagenta,
                    png + ": чистый пурпур (248,0,248) — цвет заполнителя, "
                            + "в собственных текстурах мода его быть не должно");
        }
    }

    @Test
    void everyAnimationMcmetaIsValidJsonWithAnimation() throws IOException {
        List<Path> metas = new ArrayList<>();
        for (String dir : new String[] {"item", "block"}) {
            Path folder = TEXTURES.resolve(dir);
            if (Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.list(folder)) {
                    files.filter(p -> p.toString().endsWith(".png.mcmeta"))
                            .forEach(metas::add);
                }
            }
        }
        for (Path meta : metas) {
            String json = Files.readString(meta);
            // gson недоступен на classpath юнит-тестов: проверяем структурно —
            // раздел animation и баланс фигурных скобок; полный разбор JSON
            // выполняет scripts/texture_swap.py check-files и Minecraft
            assertTrue(json.contains("\"animation\""),
                    meta + ": .mcmeta должен задавать animation");
            long open = json.chars().filter(c -> c == '{').count();
            long close = json.chars().filter(c -> c == '}').count();
            assertEquals(open, close,
                    meta + ": несбалансированные фигурные скобки");
            assertTrue(json.strip().startsWith("{") && json.strip().endsWith("}"),
                    meta + ": .mcmeta должен быть JSON-объектом");
        }
    }

    @Test
    void everyItemTextureIsListedInMappingJournal() throws IOException {
        // 1.3.1: рабочий журнал замены текстур docs/textures/MAPPING.md
        // удалён после релиза (Clear, архив в agent/ и истории git) —
        // сопоставление проверяется по правилу, которое журнал фиксировал:
        // каждая текстура item/*.png соответствует зарегистрированному
        // предмету (имя файла = item id). Если журнал снова появится
        // (следующий обмен текстур), сверка с ним возобновится.
        if (Files.exists(MAPPING)) {
            String mapping = Files.readString(MAPPING);
            Set<String> known = new HashSet<>();
            Matcher m = Pattern.compile("checks/var-1/([\\w-]+\\.png)").matcher(mapping);
            while (m.find()) {
                known.add(m.group(1));
            }
            m = Pattern.compile("textures/(?:item|block)/([\\w-]+\\.png)").matcher(mapping);
            while (m.find()) {
                known.add(m.group(1));
            }
            for (Path png : pngFiles()) {
                String name = png.getFileName().toString();
                assertTrue(known.contains(name),
                        name + " не отражён в docs/textures/MAPPING.md (журнал замены)");
            }
            return;
        }
        // Журнала нет: инвариант «текстура = зарегистрированный предмет
        // или слой яйца призыва» (регистр предметов в Outbreak.java:
        // ITEMS.register...("<id>", ...) — идентично имени текстуры;
        // egg_base/egg_spots — слои яйца, S35.4)
        Pattern itemRegister = Pattern.compile(
                "ITEMS\\.register\\w*\\(\"([\\w-]+)\"");
        String sources = Files.readString(
                Path.of("src/main/java/com/skadiproject/outbreak/Outbreak.java"));
        Set<String> registered = new HashSet<>();
        Matcher r = itemRegister.matcher(sources);
        while (r.find()) {
            registered.add(r.group(1) + ".png");
        }
        registered.add("egg_base.png");
        registered.add("egg_spots.png");
        for (Path png : pngFiles()) {
            String name = png.getFileName().toString();
            assertTrue(registered.contains(name),
                    name + " не соответствует зарегистрированному предмету/слою яйца "
                            + "(журнал MAPPING.md удалён, сверка по реестру)");
        }
    }

    @Test
    void blockModelTexturesResolveToFiles() throws IOException {
        // Модель блока supply_crate ссылается на ванильную barrel_side:
        // замены не было (файла в checks/var-1 нет, утверждено S34.3),
        // blockstates идентификаторы не меняли (правило 8).
        Path blockstate = ASSETS.resolve("blockstates/supply_crate.json");
        assertTrue(Files.exists(blockstate), "blockstate ящика должен существовать");
        String bs = Files.readString(blockstate);
        assertTrue(bs.contains("outbreak:block/supply_crate"),
                "blockstate ящика должен ссылаться на модель блока");
        Path blockModel = ASSETS.resolve("models/block/supply_crate.json");
        String bm = Files.readString(blockModel);
        assertTrue(bm.contains("minecraft:block/barrel_side"),
                "текстура ящика — ванильная barrel_side (замены не было)");
        assertTrue(bm.contains("cube_all"),
                "модель ящика — cube_all, blockstates не менялись");
    }
}
