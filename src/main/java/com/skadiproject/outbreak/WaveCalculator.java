package com.skadiproject.outbreak;

/**
 * Calculates wave number and madness flag based on day.
 * Formula: wave = max(0, day / 10) for day >= 10
 * madness = day >= 100
 */
public class WaveCalculator {

    /**
     * Calculate wave number based on day.
     * @param day current day (0-...)
     * @return wave number
     */
    public static int calculateWave(int day) {
        if (day >= 10) {
            return Math.max(0, day / 10);
        }
        return 0;
    }

    /**
     * Calculate madness flag based on day.
     * @param day current day (0-...)
     * @return true if day >= 100
     */
    public static boolean calculateMadness(int day) {
        return day >= 100;
    }

    /**
     * Calculate wave and madness based on day.
     * @param day current day (0-...)
     * @return array [wave, madness]
     */
    public static int[] calculateWaveAndMadness(int day) {
        return new int[]{
            calculateWave(day),
            calculateMadness(day) ? 1 : 0
        };
    }
}
