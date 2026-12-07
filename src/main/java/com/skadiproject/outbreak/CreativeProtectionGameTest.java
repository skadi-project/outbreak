package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S27.3: игрок в Творческом режиме и Наблюдателе не умирает от урона мода,
 * а Выживание остаётся смертным ({@code PLAN.md} 1.2.1, раздел 2).
 *
 * <p>Мок-игрок не {@code ServerPlayer}, а {@code makeMockServerPlayerInLevel()}
 * регистрирует игрока в {@code PlayerList} и пытается слать пакеты в
 * несуществующее соединение — после него валятся все последующие батчи
 * (проверено: 21 падение прежних тестов). Поэтому проверяются два уровня:
 * {@link PlayerProtection#canModHurt} и чистая функция
 * {@link PlayerInfectionHandler#resolveStageEnd(InfectionData, boolean)},
 * а урон по игроку — через обычный мок-игрок с {@code GameType}.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CreativeProtectionGameTest {

    /** Позиция в начале структуры, вне барьеров (иначе удушье мешает). */
    private static BlockPos startPos() {
        return new BlockPos(1, 0, 1);
    }

    private static ServerLevel level(GameTestHelper helper) {
        return helper.getLevel();
    }

    /**
     * Мок-игрок нужного режима с выставленными способностями: GameTest
     * создаёт {@code Player} с переопределённым {@code isCreative()}, но
     * {@code abilities} ваниль заполняет только через {@code setGameMode}
     * у настоящего {@code ServerPlayer}.
     */
    private static net.minecraft.world.entity.player.Player mock(GameTestHelper helper, GameType type) {
        var player = helper.makeMockPlayer(type);
        type.updatePlayerAbilities(player.getAbilities());
        player.setPos(helper.absolutePos(startPos()).getCenter());
        return player;
    }

    /** Гейт режима: Творческий и Наблюдатель защищены, Выживание и Приключение — нет. */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void canModHurtByGameMode(GameTestHelper helper) {
        helper.assertFalse(PlayerProtection.canModHurt(
                helper.makeMockPlayer(GameType.CREATIVE)), "Творческий защищён от урона мода");
        helper.assertFalse(PlayerProtection.canModHurt(
                helper.makeMockPlayer(GameType.SPECTATOR)), "Наблюдатель защищён от урона мода");
        helper.assertTrue(PlayerProtection.canModHurt(
                helper.makeMockPlayer(GameType.SURVIVAL)), "Выживание смертно для мода");
        helper.assertTrue(PlayerProtection.canModHurt(
                helper.makeMockPlayer(GameType.ADVENTURE)), "Приключение смертно для мода (PLAN 2.5)");
        helper.succeed();
    }

    /**
     * Урон собственного типа заражения: Выживание умирает, Творческий и
     * Наблюдатель переживают.
     */
    @GameTest(template = "empty_test", batch = "s273Creative", timeoutTicks = 200)
    public static void creativeAndSpectatorSurviveInfectionDamage(GameTestHelper helper) {
        ServerLevel level = level(helper);

        var survival = mock(helper, GameType.SURVIVAL);
        survival.hurt(PlayerProtection.infectionSource(level), Float.MAX_VALUE);
        helper.assertTrue(survival.isDeadOrDying(), "Выживание должно умереть от заражения");

        var creative = mock(helper, GameType.CREATIVE);
        creative.hurt(PlayerProtection.infectionSource(level), Float.MAX_VALUE);
        helper.assertTrue(creative.isAlive(), "Творческий должен остаться жив");

        var spectator = mock(helper, GameType.SPECTATOR);
        spectator.hurt(PlayerProtection.infectionSource(level), Float.MAX_VALUE);
        helper.assertTrue(spectator.isAlive(), "Наблюдатель должен остаться жив");

        helper.succeed();
    }

    /** Тип урона мода зарегистрирован, обходит броню и не обходит неуязвимость. */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void infectionDamageTypeRegistered(GameTestHelper helper) {
        var source = PlayerProtection.infectionSource(level(helper));
        helper.assertTrue(PlayerProtection.isInfectionDamage(source),
                "Источник должен опознаваться как урон заражения мода");
        helper.assertFalse(source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL),
                "Урон заражения не должен быть generic_kill");
        helper.assertTrue(source.type().msgId().equals("outbreak.infection"),
                "message_id должен быть outbreak.infection, а не " + source.type().msgId());
        helper.assertTrue(source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),
                "Урон заражения должен обходить броню (bypasses_armor)");
        helper.assertFalse(source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY),
                "Урон заражения не должен обходить неуязвимость");
        helper.succeed();
    }

    /**
     * Чистая логика стадий (S26.2: «в Выживании те же числа»):
     * Выживание умирает, защищённый режим сохраняет третью стадию.
     */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void stageEndOutcomes(GameTestHelper helper) {
        // Выживание: третья стадия кончилась — смерть
        var survival = new InfectionData();
        survival.setStage(InfectionData.MAX_STAGE);
        survival.setStageTicksLeft(1);
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(survival, true)
                        == PlayerInfectionHandler.StageEnd.DIED,
                "Выживание должно умереть на последней стадии");
        helper.assertTrue(survival.getStage() == InfectionData.MAX_STAGE, "Стадия не больше 3");

        // Творческий: состояние сохраняется, таймер в нуле
        var creative = new InfectionData();
        creative.setStage(InfectionData.MAX_STAGE);
        creative.setStageTicksLeft(1);
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(creative, false)
                        == PlayerInfectionHandler.StageEnd.PROTECTED,
                "Творческий не умирает на последней стадии");
        helper.assertTrue(creative.getStage() == InfectionData.MAX_STAGE,
                "Стадия остаётся последней, а не " + creative.getStage());
        helper.assertTrue(creative.getStageTicksLeft() == 0,
                "Таймер последней стадии прижат к нулю");
        helper.assertTrue(creative.isInfected(), "Заражение не сбрасывается");

        // Повторный шаг не трогает данные и не убивает
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(creative, false)
                        == PlayerInfectionHandler.StageEnd.PROTECTED,
                "Повторная проверка в защищённом режиме не убивает");
        helper.assertTrue(creative.getStageTicksLeft() == 0, "Таймер остаётся нулевым");

        // Смена режима: следующая проверка убивает
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(creative, true)
                        == PlayerInfectionHandler.StageEnd.DIED,
                "После смены режима на Выживание заражение продолжается и убивает");

        // Стадия 1 в защищённом режиме идёт как обычно и не убивает
        var early = new InfectionData();
        early.setStage(1);
        early.setStageTicksLeft(40);
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(early, false)
                        == PlayerInfectionHandler.StageEnd.NONE,
                "Первая стадия в Творческом продолжается");
        helper.assertTrue(early.getStage() == 1, "Стадия ещё первая");

        helper.succeed();
    }

    /**
     * Чистая логика дебаффа: смертельным признаётся только «кровотечение»;
     * в защищённом режиме оно не накладывается, симптомы остаются.
     */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void fatalDebuffDetection(GameTestHelper helper) {
        helper.assertTrue(HealthHazard.isFatalDebuff(MobEffects.WITHER.value()),
                "Кровотечение (WITHER) — смертельный дебафф (нет порога здоровья)");
        helper.assertFalse(HealthHazard.isFatalDebuff(MobEffects.POISON.value()),
                "Яд не убивает: тикает только при здоровье > 1");
        helper.assertFalse(HealthHazard.isFatalDebuff(MobEffects.WEAKNESS.value()),
                "Слабость — симптом, не урон");
        helper.succeed();
    }

    /** `/kill` (generic_kill) по-прежнему убивает в Творческом — ванильное поведение. */
    @GameTest(template = "empty_test", batch = "s273Creative", timeoutTicks = 200)
    public static void killStillKillsCreative(GameTestHelper helper) {
        var player = mock(helper, GameType.CREATIVE);
        player.hurt(level(helper).damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(player.isDeadOrDying(), "generic_kill обязан убивать в Творческом");
        helper.succeed();
    }

    /**
     * Взрыв Подрывника (тип урона `explosion`) не убивает Творческого, а
     * Выживание ранит. Тип урона взрыва проверяется напрямую: мок-игрок не
     * зарегистрирован в мире, поэтому {@code level.explode} его не находит.
     */
    @GameTest(template = "empty_test", batch = "s273Creative", timeoutTicks = 200)
    public static void bomberExplosionDoesNotKillCreative(GameTestHelper helper) {
        ServerLevel level = level(helper);

        var bomber = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        bomber.setVariantId("bomber");
        var source = level.damageSources().explosion(bomber, bomber);

        var survivor = helper.makeMockPlayer(GameType.SURVIVAL);
        survivor.setPos(helper.absolutePos(startPos()).getCenter());
        survivor.hurt(source, 20.0F);
        helper.assertTrue(survivor.getHealth() < survivor.getMaxHealth() || survivor.isDeadOrDying(),
                "В Выживании урон взрыва должен наносить урон (здоровье " + survivor.getHealth() + ")");

        var creative = mock(helper, GameType.CREATIVE);
        creative.hurt(source, 40.0F);
        helper.assertTrue(creative.getHealth() == creative.getMaxHealth() && creative.isAlive(),
                "Урон взрыва не должен ранить Творческого");

        helper.succeed();
    }

    /** Удар босса ранит Выживание и не трогает Творческого. */
    @GameTest(template = "empty_test", batch = "s273Creative", timeoutTicks = 200)
    public static void bossAttackHarmsSurvivalOnly(GameTestHelper helper) {
        ServerLevel level = level(helper);

        var survivor = helper.makeMockPlayer(GameType.SURVIVAL);
        survivor.setPos(helper.absolutePos(startPos()).getCenter());
        var boss = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        boss.setVariantId("patient_zero");
        boss.moveTo(survivor.getX(), survivor.getY(), survivor.getZ());
        level.addFreshEntity(boss);
        float before = survivor.getHealth();
        // Проверка через атрибут: ванильная атака моба в GameTest может
        // «промахнуться» из-за пересчёта попадания, поэтому сверяем число
        // урона из JSON вида (patient_zero = 12, S26.2) с тем, что даст hurt
        var source = level.damageSources().mobAttack(boss);
        survivor.hurt(source, (float) boss.getAttributeValue(
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        helper.assertTrue(survivor.getHealth() < before || survivor.isDeadOrDying(),
                "Удар босса должен наносить урон в Выживании (было " + before
                        + ", стало " + survivor.getHealth() + ")");

        var creative = mock(helper, GameType.CREATIVE);
        var second = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        second.setVariantId("colossus");
        second.moveTo(creative.getX(), creative.getY(), creative.getZ());
        level.addFreshEntity(second);
        float creativeBefore = creative.getHealth();
        creative.hurt(level.damageSources().mobAttack(second), (float) second.getAttributeValue(
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        helper.assertTrue(creative.getHealth() == creativeBefore && creative.isAlive(),
                "Урон босса не должен ранить Творческого");

        helper.succeed();
    }

    /** Инфекция в Творческом идёт и показывает симптомы, но не убивает. */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void infectionProgressesInCreativeWithoutDeath(GameTestHelper helper) {
        var data = new InfectionData();
        data.setStage(1);
        data.setStageTicksLeft(20);
        // Стадия 1 → 2: обычное продвижение в защищённом режиме
        helper.assertTrue(PlayerInfectionHandler.resolveStageEnd(data, false)
                        == PlayerInfectionHandler.StageEnd.NONE,
                "Стадия продолжается");
        helper.assertTrue(data.getStage() == 2, "Стадия сменилась на 2, а не " + data.getStage());
        helper.succeed();
    }

    /**
     * Сообщение о смерти заражения переведено на оба языка: в файлах
     * {@code lang/en_us.json} и {@code lang/ru_ru.json} есть оба ключа.
     */
    @GameTest(template = "empty_test", batch = "s273Creative")
    public static void infectionDeathMessageLocalized(GameTestHelper helper) {
        for (String lang : new String[] {"en_us", "ru_ru"}) {
            String path = "assets/outbreak/lang/" + lang + ".json";
            try (var in = CreativeProtectionGameTest.class.getClassLoader().getResourceAsStream(path)) {
                if (in == null) {
                    helper.fail("Нет файла перевода " + path);
                    return;
                }
                var json = new com.google.gson.Gson().fromJson(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8),
                        com.google.gson.JsonObject.class);
                for (String key : new String[] {
                        "death.attack.outbreak.infection",
                        "death.attack.outbreak.infection.player"}) {
                    if (json == null || !json.has(key) || json.get(key).getAsString().isBlank()) {
                        helper.fail("В " + lang + " отсутствует ключ " + key);
                        return;
                    }
                }
            } catch (Exception e) {
                helper.fail("Не удалось прочитать " + path + ": " + e);
                return;
            }
        }
        helper.succeed();
    }
}
