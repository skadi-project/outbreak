package com.skadiproject.outbreak;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.InflaterInputStream;

import org.junit.jupiter.api.Test;

/**
 * S29.2: текстуры предметов мода — самостоятельные файлы, а не копии.
 *
 * <p>Дефект 1.2.0: {@code boss_serum.png} и {@code antidote_syringe.png} были
 * побайтно одним файлом, поэтому сыворотку нельзя было отличить от шприца
 * даже после включения перелива. Тест читает сами PNG из дерева исходников.
 */
class ItemTextureTest {

    private static final Path ITEM_TEXTURES =
            Path.of("src/main/resources/assets/outbreak/textures/item");

    private static byte[] read(String name) throws IOException {
        return Files.readAllBytes(ITEM_TEXTURES.resolve(name));
    }

    private static boolean identical(byte[] a, byte[] b) {
        if (a.length != b.length) {
            return false;
        }
        CRC32 ca = new CRC32();
        CRC32 cb = new CRC32();
        ca.update(a);
        cb.update(b);
        return ca.getValue() == cb.getValue();
    }

    private static int readInt(byte[] data, int at) {
        return ((data[at] & 0xFF) << 24) | ((data[at + 1] & 0xFF) << 16)
                | ((data[at + 2] & 0xFF) << 8) | (data[at + 3] & 0xFF);
    }

    @Test
    void serumAndAntidoteTexturesDiffer() throws IOException {
        assertFalse(identical(read("boss_serum.png"), read("antidote_syringe.png")),
                "Текстуры сыворотки и шприца антидота не должны совпадать");
    }

    @Test
    void serumTextureIsSixteenBySixteen() throws IOException {
        byte[] png = read("boss_serum.png");
        assertEquals(0x89, png[0] & 0xFF, "Это должен быть PNG");
        assertEquals(16, readInt(png, 16), "Ширина текстуры сыворотки — 16");
        assertEquals(16, readInt(png, 20), "Высота текстуры сыворотки — 16");
    }

    @Test
    void serumTextureUsesSmallPalette() throws IOException {
        // Правило 1.2: текстуры 16×16, оригинальный рисунок, до 16 цветов
        Set<Integer> colors = opaqueColors(read("boss_serum.png"));
        assertFalse(colors.isEmpty(), "В текстуре должны быть непрозрачные пиксели");
        assertTrue(colors.size() <= 16,
                "Текстура должна быть палитровой (до 16 цветов), а не градиентной: " + colors.size());
        assertTrue(colors.size() >= 3,
                "Текстура должна иметь контур, стекло и жидкость, а не один цвет: " + colors.size());
    }

    @Test
    void everyItemModelPointsToExistingTexture() throws IOException {
        Path models = Path.of("src/main/resources/assets/outbreak/models/item");
        Set<String> texturesSeen = new HashSet<>();
        try (var files = Files.list(models)) {
            for (Path model : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String json = Files.readString(model);
                int idx = json.indexOf("outbreak:item/");
                if (idx < 0) {
                    continue;
                }
                String name = json.substring(idx + "outbreak:item/".length());
                name = name.substring(0, name.indexOf('"'));
                texturesSeen.add(name);
                assertTrue(Files.exists(ITEM_TEXTURES.resolve(name + ".png")),
                        "Нет текстуры outbreak:item/" + name + " для модели " + model.getFileName());
            }
        }
        assertFalse(texturesSeen.isEmpty(), "Модели предметов должны находиться");
    }

    /**
     * Мини-декодер PNG без интерлейса (наши текстуры пишутся с фильтрацией
     * по строкам). Возвращает множество непрозрачных цветов RGB.
     */
    private static Set<Integer> opaqueColors(byte[] png) throws IOException {
        int pos = 8;
        int width = 0;
        int height = 0;
        byte[] idat = new byte[0];
        while (pos < png.length) {
            int len = readInt(png, pos);
            String type = new String(png, pos + 4, 4, StandardCharsets.US_ASCII);
            if ("IHDR".equals(type)) {
                width = readInt(png, pos + 8);
                height = readInt(png, pos + 12);
            } else if ("IDAT".equals(type)) {
                byte[] next = new byte[idat.length + len];
                System.arraycopy(idat, 0, next, 0, idat.length);
                System.arraycopy(png, pos + 8, next, idat.length, len);
                idat = next;
            }
            pos += 12 + len;
        }
        byte[] raw;
        try (InputStream in = new InflaterInputStream(new ByteArrayInputStream(idat))) {
            raw = in.readAllBytes();
        }
        int stride = width * 4;
        byte[] prev = new byte[stride];
        Set<Integer> colors = new HashSet<>();
        for (int y = 0; y < height; y++) {
            int filter = raw[y * (stride + 1)] & 0xFF;
            byte[] line = new byte[stride];
            System.arraycopy(raw, y * (stride + 1) + 1, line, 0, stride);
            for (int x = 0; x < stride; x++) {
                int a = x >= 4 ? line[x - 4] & 0xFF : 0;
                int b = prev[x] & 0xFF;
                int c = x >= 4 ? prev[x - 4] & 0xFF : 0;
                int value = line[x] & 0xFF;
                switch (filter) {
                    case 1 -> value += a;
                    case 2 -> value += b;
                    case 3 -> value += (a + b) / 2;
                    case 4 -> {
                        int p = a + b - c;
                        int pa = Math.abs(p - a);
                        int pb = Math.abs(p - b);
                        int pc = Math.abs(p - c);
                        value += (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c);
                    }
                    default -> { }
                }
                line[x] = (byte) value;
            }
            for (int x = 0; x < width; x++) {
                if ((line[x * 4 + 3] & 0xFF) > 0) {
                    colors.add(((line[x * 4] & 0xFF) << 16) | ((line[x * 4 + 1] & 0xFF) << 8)
                            | (line[x * 4 + 2] & 0xFF));
                }
            }
            prev = line;
        }
        return colors;
    }
}
