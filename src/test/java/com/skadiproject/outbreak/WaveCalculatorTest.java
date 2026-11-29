package com.skadiproject.outbreak;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for WaveCalculator.
 * Tests formula: wave = max(0, day / 10) for day >= 10
 * and madness = day >= 100
 */
class WaveCalculatorTest {

    @Test
    void testDay0() {
        int wave = WaveCalculator.calculateWave(0);
        boolean madness = WaveCalculator.calculateMadness(0);
        assertEquals(0, wave);
        assertFalse(madness);
    }

    @Test
    void testDay9() {
        int wave = WaveCalculator.calculateWave(9);
        boolean madness = WaveCalculator.calculateMadness(9);
        assertEquals(0, wave);
        assertFalse(madness);
    }

    @Test
    void testDay10() {
        int wave = WaveCalculator.calculateWave(10);
        boolean madness = WaveCalculator.calculateMadness(10);
        assertEquals(1, wave);
        assertFalse(madness);
    }

    @Test
    void testDay29() {
        int wave = WaveCalculator.calculateWave(29);
        boolean madness = WaveCalculator.calculateMadness(29);
        assertEquals(2, wave);
        assertFalse(madness);
    }

    @Test
    void testDay30() {
        int wave = WaveCalculator.calculateWave(30);
        boolean madness = WaveCalculator.calculateMadness(30);
        assertEquals(3, wave);
        assertFalse(madness);
    }

    @Test
    void testDay99() {
        int wave = WaveCalculator.calculateWave(99);
        boolean madness = WaveCalculator.calculateMadness(99);
        assertEquals(9, wave);
        assertFalse(madness);
    }

    @Test
    void testDay100() {
        int wave = WaveCalculator.calculateWave(100);
        boolean madness = WaveCalculator.calculateMadness(100);
        assertEquals(10, wave);
        assertTrue(madness);
    }

    @Test
    void testDay110() {
        int wave = WaveCalculator.calculateWave(110);
        boolean madness = WaveCalculator.calculateMadness(110);
        assertEquals(11, wave);
        assertTrue(madness);
    }

    @Test
    void testCalculateWaveAndMadness() {
        int[] result = WaveCalculator.calculateWaveAndMadness(29);
        assertEquals(2, result[0]);
        assertEquals(0, result[1]);
    }

    @Test
    void testCalculateWaveAndMadnessWithMadness() {
        int[] result = WaveCalculator.calculateWaveAndMadness(100);
        assertEquals(10, result[0]);
        assertEquals(1, result[1]);
    }
}
