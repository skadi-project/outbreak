package com.skadiproject.outbreak;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Basic structural tests for the Outbreak mod.
 * These tests verify that the mod structure is correct and basic components exist.
 */
class OutbreakTest {

    @Test
    void testModIdIsDefined() {
        // Verify that the mod id is defined
        assertNotNull(Outbreak.MODID, "Mod ID should be defined");
        assertEquals("outbreak", Outbreak.MODID, "Mod ID should be 'outbreak'");
    }

    @Test
    void testConfigClassExists() {
        // Verify that the config class exists
        assertNotNull(Config.class, "Config class should exist");
    }

    @Test
    void testConfigHasSpecField() {
        // Verify that the config class has the SPEC field
        try {
            Config.class.getDeclaredField("SPEC");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a SPEC field");
        }
    }

    @Test
    void testConfigHasSpawnInfectedField() {
        // Verify that the config class has the SPAWN_INFECTED field
        try {
            Config.class.getDeclaredField("SPAWN_INFECTED");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a SPAWN_INFECTED field");
        }
    }

    @Test
    void testConfigHasSpawnChanceField() {
        // Verify that the config class has the SPAWN_CHANCE field
        try {
            Config.class.getDeclaredField("SPAWN_CHANCE");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a SPAWN_CHANCE field");
        }
    }

    @Test
    void testConfigHasViralPropagationField() {
        // Verify that the config class has the VIRAL_PROPAGATION field
        try {
            Config.class.getDeclaredField("VIRAL_PROPAGATION");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a VIRAL_PROPAGATION field");
        }
    }

    @Test
    void testConfigHasViralRadiusField() {
        // Verify that the config class has the VIRAL_RADIUS field
        try {
            Config.class.getDeclaredField("VIRAL_RADIUS");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a VIRAL_RADIUS field");
        }
    }

    @Test
    void testConfigHasViralChanceField() {
        // Verify that the config class has the VIRAL_CHANCE field
        try {
            Config.class.getDeclaredField("VIRAL_CHANCE");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a VIRAL_CHANCE field");
        }
    }

    @Test
    void testConfigHasPlayerImmunityField() {
        // Verify that the config class has the PLAYER_IMMUNITY field
        try {
            Config.class.getDeclaredField("PLAYER_IMMUNITY");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a PLAYER_IMMUNITY field");
        }
    }

    @Test
    void testConfigHasInfectionDisplayField() {
        // Verify that the config class has the INFECTION_DISPLAY field
        try {
            Config.class.getDeclaredField("INFECTION_DISPLAY");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a INFECTION_DISPLAY field");
        }
    }

    @Test
    void testConfigHasInfectionDecayField() {
        // Verify that the config class has the INFECTION_DECAY field
        try {
            Config.class.getDeclaredField("INFECTION_DECAY");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a INFECTION_DECAY field");
        }
    }

    @Test
    void testConfigHasMaxInfectionField() {
        // Verify that the config class has the MAX_INFECTION field
        try {
            Config.class.getDeclaredField("MAX_INFECTION");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a MAX_INFECTION field");
        }
    }

    @Test
    void testConfigHasInfectedDropItemsField() {
        // Verify that the config class has the INFECTED_DROP_ITEMS field
        try {
            Config.class.getDeclaredField("INFECTED_DROP_ITEMS");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a INFECTED_DROP_ITEMS field");
        }
    }

    @Test
    void testConfigHasInfectedLootChanceField() {
        // Verify that the config class has the INFECTED_LOOT_CHANCE field
        try {
            Config.class.getDeclaredField("INFECTED_LOOT_CHANCE");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a INFECTED_LOOT_CHANCE field");
        }
    }

    @Test
    void testConfigHasWeatherAffectedField() {
        // Verify that the config class has the WEATHER_AFFECTED field
        try {
            Config.class.getDeclaredField("WEATHER_AFFECTED");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a WEATHER_AFFECTED field");
        }
    }

    @Test
    void testConfigHasNightOnlyField() {
        // Verify that the config class has the NIGHT_ONLY field
        try {
            Config.class.getDeclaredField("NIGHT_ONLY");
        } catch (NoSuchFieldException e) {
            fail("Config class should have a NIGHT_ONLY field");
        }
    }
}
