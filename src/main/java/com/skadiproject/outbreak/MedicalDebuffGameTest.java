package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MedicalDebuffGameTest {
    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void craftingSuppliesCannotBeUsedAsAntidotes(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        InfectionData.get(player).setStage(1);
        for (var item : java.util.List.of(Outbreak.EMPTY_SYRINGE.get(), Outbreak.ANTISEPTIC.get())) {
            var stack = item.getDefaultInstance();
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, stack);
            var result = item.use(helper.getLevel(), player, hand);
            helper.assertTrue(!result.getResult().consumesAction() && !player.isUsingItem(),
                    "A crafting supply must not start treatment: " + item);
            item.finishUsingItem(stack, helper.getLevel(), player);
            helper.assertTrue(stack.getCount() == 1 && stack.getDamageValue() == 0
                    && InfectionData.get(player).isInfected(), "A crafting supply must not be consumed as a medicine");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void antidoteClearsOnlyAfterSuccess(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var data = InfectionData.get(player);
        data.setStage(1);
        data.setStageTicksLeft(3000);
        data.addNetherTicks(900);
        applyWave(player, "weakness", -1, 1);
        var chance = Config.CURE_CHANCE_STAGE1;
        double old = chance.get();
        try {
            chance.set(0.0);
            helper.assertTrue(!AntidoteHandler.tryCurePlayerEffects(player), "A failed antidote must leave the infection active");
            helper.assertTrue(player.getEffect(MobEffects.WEAKNESS) != null
                            && !player.getEffect(MobEffects.WEAKNESS).isInfiniteDuration()
                            && player.getEffect(MobEffects.WEAKNESS).getDuration() > 0
                            && player.getEffect(MobEffects.WEAKNESS).getDuration() <= Config.DEBUFF_MAX_SECONDS.get() * 20
                            && data.getDebuffs().size() == 1,
                    "S70.1: неудачный антидот оставляет конечный (≤ потолка) эффект и его запись");
            chance.set(100.0);
            helper.assertTrue(AntidoteHandler.tryCurePlayerEffects(player), "Antidote should succeed");
            helper.assertTrue(data.getStage() == 0 && data.getStageTicksLeft() == 0 && data.getNetherTicks() == 0,
                    "Cure must reset the stage and timers");
            helper.assertTrue(data.getDebuffs().isEmpty() && !player.hasEffect(MobEffects.WEAKNESS),
                    "Cure must remove the permanent effect before clearing its record");
        } finally {
            chance.set(old);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void sameEffectSourcesSurviveSaveAndTreatment(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 144000, 0));
        applyWave(player, "weakness", -1, 0);
        applyWave(player, "weakness", -1, 1);
        helper.assertTrue(player.getEffect(MobEffects.WEAKNESS) != null
                        && !player.getEffect(MobEffects.WEAKNESS).isInfiniteDuration()
                        && player.getEffect(MobEffects.WEAKNESS).getDuration() <= Config.DEBUFF_MAX_SECONDS.get() * 20,
                "S70.1: волновая слабость конечна (потолок) и имеет приоритет над независимой (длительность ≠ 144000)");

        var saved = player.saveWithoutId(new CompoundTag());
        var loaded = helper.makeMockPlayer(GameType.SURVIVAL);
        loaded.load(saved);
        MedicalItemEffects.applyBandage(loaded);
        var remaining = loaded.getEffect(MobEffects.WEAKNESS);
        helper.assertTrue(remaining != null && remaining.getAmplifier() == 0 && remaining.getDuration() == 144000,
                "Treatment after reload must reveal the original independent weakness");
        helper.assertTrue(InfectionData.get(loaded).getDebuffs().isEmpty(), "Only the wave debuff record was treated");

        var treated = helper.makeMockPlayer(GameType.SURVIVAL);
        treated.load(loaded.saveWithoutId(new CompoundTag()));
        remaining = treated.getEffect(MobEffects.WEAKNESS);
        helper.assertTrue(remaining != null && !remaining.isInfiniteDuration(), "Wave weakness must not return on reload");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void bandageLeavesTraumaUntilHealed(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var limbs = LimbData.get(player);
        limbs.damage(Limb.ARM_LEFT, Limb.ARM_LEFT.maxHp());
        applyWave(player, "weakness", -1, 0);
        LimbEffectHandler.recalc(player, limbs);
        MedicalItemEffects.applyBandage(player);
        var weakness = player.getEffect(MobEffects.WEAKNESS);
        helper.assertTrue(weakness != null && weakness.getAmplifier() == 1 && !weakness.isInfiniteDuration(),
                "Bandage must leave the independent weakness from a broken arm");
        helper.assertTrue(LimbsMedicalEffects.applySplint(player), "Splint must fix the broken arm");
        int duration = weakness.getDuration();
        for (int tick = 0; tick <= duration; tick++) {
            LimbEffectHandler.recalc(player, limbs);
            player.tick();
        }
        helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS), "Healed arm must stop refreshing weakness");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void pillsLeaveIndependentEffects(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        applyWave(player, "nausea", 120, 0);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 300, 0));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 80, 0));
        applyWave(player, "hunger", -1, 1);
        for (int tick = 0; tick < 100; tick++) {
            player.getEffect(MobEffects.CONFUSION).tick(player, () -> {});
            player.getEffect(MobEffects.HUNGER).tick(player, () -> {});
        }
        var result = MedicalItemEffects.applyPills(player);
        var nausea = player.getEffect(MobEffects.CONFUSION);
        helper.assertTrue(result.debuffsRemoved() == 2 && nausea != null && nausea.getDuration() == 200,
                "Pills must leave longer nausea of the same level from another source");
        helper.assertTrue(!player.hasEffect(MobEffects.HUNGER), "Expired hidden hunger must not be restored");
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
        MedicalItemEffects.applyPills(player);
        helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "Untracked blindness must not be removed");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s521Treatment")
    public static void curePreservesLegacyHiddenEffect(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var data = InfectionData.get(player);
        data.addDebuff(InfectionData.DebuffEntry.permanent("weakness", 0));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, -1, 0));
        MedicalItemEffects.clearInfection(player);
        var remaining = player.getEffect(MobEffects.WEAKNESS);
        helper.assertTrue(remaining != null && remaining.getAmplifier() == 1 && remaining.getDuration() == 60,
                "Treatment of a legacy save must leave the independent active effect");
        helper.succeed();
    }

    private static void applyWave(Player player, String effectId, int duration, int amplifier) {
        PlayerDebuffHandler.applyDebuff(player, InfectionData.get(player),
                new InfectionData.DebuffEntry("minecraft:" + effectId, amplifier, duration));
    }
}
