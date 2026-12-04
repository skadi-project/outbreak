package com.skadiproject.outbreak;

/**
 * S9.3: клиентское хранилище активных событий.
 * Класс без клиентских зависимостей, чтобы не падать на выделенном сервере.
 * Заполняется из {@link EventSyncPacket}.
 */
public class EventClientState {

    public static boolean bloodMoon = false;
    public static boolean blueMoon = false;
    public static boolean fog = false;
    public static boolean received = false;
}
