package com.goodcontent.seasonalfoliage.scheduler;

import org.junit.jupiter.api.Test;
import static com.goodcontent.seasonalfoliage.scheduler.ArchwoodCalendar.*;
import static org.junit.jupiter.api.Assertions.*;

class ArchwoodCalendarTest {
    @Test void formationBoundaries() {
        window("mendosteen", "001100000000");
        assertFalse(canForm("bombegranate", Math.nextDown(5.0)));
        assertTrue(canForm("bombegranate", 5));
        assertTrue(canForm("bombegranate", Math.nextDown(6.67)));
        assertFalse(canForm("bombegranate", 6.67));
        assertFalse(canForm("bombegranate", 7));
        window("flashpine", "000000110000");
        window("frostaya", "000000000011");
        window("bastion", "001000001000");
        window("other", "111111111111");
    }

    private static void window(String pod, String expected) {
        for (int i = 0; i < 12; i++) {
            assertEquals(expected.charAt(i) == '1', canForm(pod, i), pod + i);
            assertEquals(expected.charAt(i) == '1', canForm(pod, Math.nextDown(i + 1.0)), pod + i);
        }
    }

    @Test void onlyVexingRepeats() {
        assertEquals(1.5, bloomPhase("archwood_purple", 1.5));
        assertEquals(1.5, bloomPhase("archwood_purple", 7.5));
        assertEquals(7.5, bloomPhase("archwood_blue", 7.5));
        assertTrue(seasonalShade("archwood_blue", 9));
        assertFalse(seasonalShade("archwood_blue", 0));
        assertTrue(seasonalShade("archwood_purple", 8));
        assertFalse(seasonalShade("archwood_purple", 9));
        assertFalse(seasonalShade("cherry", 9));
    }
}
