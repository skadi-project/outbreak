package com.skadiproject.outbreak;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import com.google.gson.JsonParser;
import com.skadiproject.outbreak.entity.InfectedZombie;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class InfectedNameGameTest {
    private static final String BASE_KEY = "entity.outbreak.infected_zombie";

    @GameTest(template = "empty_test", batch = "s551Names")
    public static void namesFollowSyncedOriginAndVariant(GameTestHelper helper) {
        var zombie = new InfectedZombie(helper.getLevel());
        helper.assertTrue(key(zombie.getName()).equals(BASE_KEY), "Default zombie name");
        zombie.setOrigin(MobOrigins.ZOMBIE);
        zombie.setVariantId("runner");
        helper.assertTrue(key(zombie.getName()).equals(BASE_KEY + ".runner"), "Known zombie variant name");
        zombie.setOrigin(MobOrigins.CREEPER);

        var clientCopy = new InfectedZombie(helper.getLevel());
        clientCopy.getEntityData().assignValues(Objects.requireNonNull(zombie.getEntityData().getNonDefaultValues()));
        helper.assertTrue(key(clientCopy.getName()).equals(BASE_KEY + ".origin.creeper"),
                "Synced origin takes precedence over a wave variant");

        zombie.setOrigin(999);
        zombie.setVariantId("unknown_variant");
        helper.assertTrue(key(zombie.getName()).equals(BASE_KEY), "Unknown data uses the base name");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s551Names")
    public static void deathsUseTheInfectedOrCustomName(GameTestHelper helper) {
        var level = helper.getLevel();
        var victim = helper.makeMockPlayer(GameType.SURVIVAL);
        var zombie = new InfectedZombie(level);
        zombie.setOrigin(MobOrigins.WITCH);
        var attack = level.damageSources().mobAttack(zombie);
        var message = attack.getLocalizedDeathMessage(victim);
        helper.assertTrue(key(killerName(message)).equals(BASE_KEY + ".origin.witch"), "Death message names the carrier");

        var trauma = LimbDamageHandler.headTraumaSource(victim, attack);
        var traumaMessage = trauma.getLocalizedDeathMessage(victim);
        helper.assertTrue(trauma.is(LimbDamageHandler.HEAD_TRAUMA) && trauma.getEntity() == null,
                "Head trauma keeps its damage type without firing another infected attack");
        helper.assertTrue(key(killerName(traumaMessage)).equals(BASE_KEY + ".origin.witch"),
                "Fatal head trauma names the infected attacker");

        zombie.setCustomName(Component.literal("Named attacker"));
        helper.assertTrue(zombie.getName().getString().equals("Named attacker")
                && killerName(attack.getLocalizedDeathMessage(victim)).getString().equals("Named attacker"),
                "A name tag takes precedence in both places");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s551Names")
    public static void infectedNamesExistInBothLocales(GameTestHelper helper) throws Exception {
        for (String locale : new String[] { "en_us", "ru_ru" }) {
            String path = "/assets/outbreak/lang/" + locale + ".json";
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    InfectedNameGameTest.class.getResourceAsStream(path)), StandardCharsets.UTF_8)) {
                var translations = JsonParser.parseReader(reader).getAsJsonObject();
                var zombie = new InfectedZombie(helper.getLevel());
                for (String origin : MobOrigins.idsInRange(1, 40)) {
                    zombie.setOrigin(MobOrigins.codeForId(origin));
                    helper.assertTrue(translations.has(key(zombie.getName())), locale + ": missing origin " + origin);
                }
                zombie.setOrigin(MobOrigins.ZOMBIE);
                for (var variant : ZombieVariants.all()) {
                    zombie.setVariantId(variant.id());
                    String expected = BASE_KEY + "." + variant.id();
                    helper.assertTrue(expected.equals(key(zombie.getName())) && translations.has(expected),
                            locale + ": missing built-in variant " + variant.id());
                }
            }
        }
        helper.succeed();
    }

    private static String key(Component component) {
        return ((TranslatableContents) component.getContents()).getKey();
    }

    private static Component killerName(Component message) {
        return (Component) ((TranslatableContents) message.getContents()).getArgs()[1];
    }
}
