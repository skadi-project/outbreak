package com.skadiproject.outbreak;

/**
 * Handles wave sync packets on the client side.
 * Клиентское хранилище последних синхронизированных значений.
 * Класс без клиентских зависимостей, чтобы не падать на выделенном сервере.
 */
public class WaveHUDPacketHandler {

    public static int clientWave = 0;
    public static int clientDay = 0;
    public static int clientTimeToNextWave = 10;
    public static boolean clientMadness = false;
    public static int clientMaxZombies = 10;
    public static boolean received = false;

    /**
     * Get the current wave state from client-side data.
     */
    public static WaveState getCurrentState() {
        return new WaveState(clientDay, clientWave, clientMadness);
    }
}
