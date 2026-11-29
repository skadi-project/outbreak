package com.skadiproject.outbreak;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Simple test to check if JUnit is working.
 */
class SimpleTest {

    @Test
    void testAddition() {
        int a = 2 + 2;
        assertEquals(4, a, "2 + 2 should equal 4");
    }

    @Test
    void testBoolean() {
        assertTrue(true, "This should be true");
    }
}
