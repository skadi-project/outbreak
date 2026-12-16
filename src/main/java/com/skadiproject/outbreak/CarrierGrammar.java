package com.skadiproject.outbreak;

import java.util.Set;

import net.minecraft.resources.ResourceLocation;

/**
 * S31.2: грамматический род названий носителей в русском языке.
 *
 * <p>Яйцо призыва носителя собирается из двух частей: «Заражённый» + название
 * моба. Для коровы, овцы, курицы и свиньи это даёт «Заражённый корова» —
 * неверный род. Для них прилагательное должно быть в женском роде:
 * «Заражённая корова».
 *
 * <p>Решение — на уровне данных, а не в шаблоне перевода: префикс выбирается
 * отдельным ключом перевода, а список «женских» идентификаторов задан здесь.
 * Английский язык не требует согласования, там действует один ключ.
 */
public final class CarrierGrammar {

    /**
     * Носители женского рода в русском. Лошадь, корова, овца, курица, свинья —
     * существительные женского рода; кролик — мужского («Заражённый кролик»).
     */
    private static final Set<String> FEMININE = Set.of("cow", "sheep", "chicken", "pig", "horse",
            "bee", "panda", "fox", "goat", "llama");

    private CarrierGrammar() {
    }

    /** Женский ли род у названия этого носителя. */
    public static boolean isFeminine(String originId) {
        return originId != null && FEMININE.contains(originId);
    }

    /** То же для полного идентификатора ({@code minecraft:cow}). */
    public static boolean isFeminine(ResourceLocation id) {
        return id != null && isFeminine(id.getPath());
    }

    /**
     * Ключ перевода префикса носителя: с «Заражённая» для женского рода,
     * иначе с «Заражённый».
     */
    public static String carrierKey(String originId) {
        return isFeminine(originId)
                ? "item.outbreak.infected_zombie_egg.carrier_f"
                : "item.outbreak.infected_zombie_egg.carrier";
    }
}
