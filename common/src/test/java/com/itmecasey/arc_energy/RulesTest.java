package com.itmecasey.arc_energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RulesTest {
    @Test
    void reactorScalesWithSizeAndParts() {
        assertEquals((long) (2500 * (1 + 0.04 * Math.sqrt(27))), Rules.generation(1, 3, 3, 3, false));
        assertTrue(Rules.generation(1, 9, 9, 9, false) > Rules.generation(1, 3, 3, 3, false));
        assertEquals(1.0 / 1.6, Rules.burn(1, 10, false), 1e-9);
        assertEquals(0.7, Rules.burn(1, 0, true), 1e-9);
        assertEquals(220 * 1.45, Rules.heatMade(1, false, true), 1e-9);
    }

    @Test
    void capacityFitsALong() {
        assertTrue(Rules.capacity(62 * 62 * 62, 64, 64, 64) > Integer.MAX_VALUE);
    }

    @Test
    void throttle() {
        assertEquals(1, Rules.throttle(0.4, 1000, 100), 1e-9);
        assertEquals(0.1, Rules.throttle(1, 1000, 100), 1e-9);
        assertEquals(1, Rules.throttle(1, 100, 1000), 1e-9);
    }

    @Test
    void pylonChips() {
        assertEquals(12, Rules.pylonRange(0));
        assertEquals(64, Rules.pylonRange(5));
        assertEquals(250_000, Rules.pylonRate(5));
        assertEquals(100_000_000, Rules.pylonBuffer(5));
        assertEquals(6, Rules.pylonLinks(5));
        assertEquals(1, Rules.pylonArrives(6, 12, 0), 1e-9);
        assertEquals(0.97, Rules.pylonArrives(12, 12, 0), 1e-9);
        assertEquals(1, Rules.pylonArrives(64, 64, 5), 1e-9);
    }

    @Test
    void machines() {
        assertEquals(100, Rules.machineTicks(100, 0));
        assertEquals(16, Rules.machineTicks(100, 5));
        assertEquals(5000, Rules.machineEnergy(10_000, 5));
    }

    @Test
    void substation() {
        assertEquals(1_000_000L, Rules.substationBuffer(0));
        assertEquals(9_000_000L, Rules.substationBuffer(8));
        assertEquals(250_000, Rules.substationRate(0));
        assertEquals(2_250_000, Rules.substationRate(8));
    }
}
