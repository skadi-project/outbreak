package com.skadiproject.outbreak;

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

    /** Сброс всех флагов: выход из мира, вход в новый мир. */
    public static void clear() {
        bloodMoon = false;
        blueMoon = false;
        fog = false;
        received = false;
    }
}

