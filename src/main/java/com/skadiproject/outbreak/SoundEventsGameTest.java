package com.skadiproject.outbreak;

import com.google.gson.JsonParser;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * GameTest-проверки звуковых событий (S11.1): все события мода
 * зарегистрированы и описаны в sounds.json.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class SoundEventsGameTest {

    /** Все идентификаторы звуковых событий мода. */
    private static final String[] EXPECTED = {
            "wave_siren", "heartbeat", "screamer_shout", "infected_growl",
            "boss_appear", "blood_moon_bell", "blue_moon_chime", "horde_horn",
            "village_raid", "denied", "crate_alert"
    };

    /**
     * Каждое событие зарегистрировано в реестре и существует в sounds.json
     * (фон: ванильные .ogg с изменённым тоном; замена своими .ogg — позже).
     */
    @GameTest(template = "empty_test", batch = "s111Sounds")
    public static void allSoundsRegisteredAndDeclared(GameTestHelper helper) {
        // 1. Реестр: holder.value() не бросает, id корректен
        for (String name : EXPECTED) {
            var holder = switch (name) {
                case "wave_siren" -> OutbreakSounds.WAVE_SIREN;
                case "heartbeat" -> OutbreakSounds.HEARTBEAT;
                case "screamer_shout" -> OutbreakSounds.SCREAMER_SHOUT;
                case "infected_growl" -> OutbreakSounds.INFECTED_GROWL;
                case "boss_appear" -> OutbreakSounds.BOSS_APPEAR;
                case "blood_moon_bell" -> OutbreakSounds.BLOOD_MOON_BELL;
                case "blue_moon_chime" -> OutbreakSounds.BLUE_MOON_CHIME;
                case "horde_horn" -> OutbreakSounds.HORDE_HORN;
                case "village_raid" -> OutbreakSounds.VILLAGE_RAID;
                case "denied" -> OutbreakSounds.DENIED;
                case "crate_alert" -> OutbreakSounds.CRATE_ALERT;
                default -> null;
            };
            helper.assertTrue(holder != null, "Событие " + name + " присутствует в OutbreakSounds");
            if (holder != null) {
                var sound = holder.value();
                helper.assertTrue(sound.getLocation().getNamespace().equals(Outbreak.MODID),
                        "Событие " + name + " в namespace outbreak: " + sound.getLocation());
            }
        }
        helper.succeed();
    }

    /**
     * sounds.json существует и описывает все события (валидный JSON,
     * каждый ключ — с непустым списком sounds).
     */
    @GameTest(template = "empty_test", batch = "s111Sounds")
    public static void soundsJsonComplete(GameTestHelper helper) {
        try (InputStream in = Outbreak.class.getResourceAsStream(
                "/assets/" + Outbreak.MODID + "/sounds.json")) {
            helper.assertTrue(in != null, "sounds.json существует в assets/outbreak/");
            if (in == null) {
                helper.fail("sounds.json отсутствует");
                return;
            }
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            var root = JsonParser.parseString(content).getAsJsonObject();
            for (String name : EXPECTED) {
                helper.assertTrue(root.has(name), "sounds.json описывает " + name);
                if (root.has(name)) {
                    var entry = root.getAsJsonObject(name);
                    helper.assertTrue(entry.has("sounds")
                                    && entry.getAsJsonArray("sounds").size() > 0,
                            "Событие " + name + " имеет непустой список sounds");
                }
            }
        } catch (Exception e) {
            helper.fail("Ошибка чтения sounds.json: " + e.getMessage());
            return;
        }
        helper.succeed();
    }
}
