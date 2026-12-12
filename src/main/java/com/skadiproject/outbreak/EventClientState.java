package com.skadiproject.outbreak;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * S9.3: клиентское хранилище активных событий.
 * Класс без клиентских зависимостей, чтобы не падать на выделенном сервере.
 * Заполняется из {@link EventSyncPacket}.
 *
 * <p>S28.2: флаги относятся к миру, поэтому при выходе из мира и входе в
 * новый они сбрасываются ({@link #clear()}) — иначе небо и туман прошлого
 * мира остаются на экране.
 */
public class EventClientState {

    public static boolean bloodMoon = false;
    public static boolean blueMoon = false;
    public static boolean fog = false;
    public static boolean received = false;

    /** Apply the tint to the final sky color, after vanilla rain and thunder. */
    public static Vec3 tintBloodMoonSky(Vec3 sky, long dayTime) {
        float tint = moonTintStrength(dayTime) * 0.85F;
        return sky.lerp(new Vec3(0.55, 0.04, 0.05), tint);
    }

    static float moonTintStrength(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        return time >= 13000L && time < 22500L ? 1.0F : 0.35F;
    }

    /** Сброс всех флагов: выход из мира, вход в новый мир. */
    public static void clear() {
        bloodMoon = false;
        blueMoon = false;
        fog = false;
        received = false;
    }
}

