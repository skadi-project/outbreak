package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * 1.3.1 (S40.1, SPEC 2): признак иммунитета к заражению на сущности.
 *
 * <p>Хранится как сериализуемое вложение {@code outbreak:infection_immunity}
 * (Boolean) — переживает сохранение и загрузку чанка (д8: выдаётся при любом
 * лечении антидотом; д9: отсутствие признака = «не иммунен», старые миры
 * открываются без конвертации). Смерть сущности снимает иммунитет сам собой —
 * вложение живёт и умирает вместе с сущностью.
 *
 * <p>Признак только блокирует заражение (все пути в S40.4): не влияет на
 * урон, смерть, лут, враждебность и ванильные механики.
 */
public final class InfectionImmunity {

    private InfectionImmunity() {
    }

    /**
     * Иммунна ли сущность. Отсутствие признака = «не иммунен» (д9).
     * Клиентские и пустые сущности — не иммунны.
     */
    public static boolean has(Entity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return false;
        }
        return entity.hasData(Outbreak.INFECTION_IMMUNITY.get());
    }

    /**
     * Выдать иммунитет (только сервер). Выдача гейтится конфигом
     * {@code cure.immunity} вызывающей стороной (SPEC 2).
     */
    public static void grant(Entity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        entity.setData(Outbreak.INFECTION_IMMUNITY.get(), Boolean.TRUE);
        if (Config.DEBUG.get() && entity.level() instanceof ServerLevel) {
            Outbreak.LOGGER.info("[Outbreak] Immunity granted to {} at ({}, {}, {})",
                    entity.getType(), entity.getX(), entity.getY(), entity.getZ());
        }
    }

    /** Снять иммунитет (только сервер; команда /outbreak immunity clear). */
    public static void revoke(Entity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        entity.removeData(Outbreak.INFECTION_IMMUNITY.get());
    }
}
