package com.itmecasey.arc_energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlueprintTest {
    @Test
    void allFacingsAnchorControllerAndProjectBackward() {
        int[][] cases = {
                {Blueprint.NORTH, 0, 1},
                {Blueprint.SOUTH, 0, -1},
                {Blueprint.WEST, 1, 0},
                {Blueprint.EAST, -1, 0},
        };
        for (int[] c : cases) {
            int facing = c[0], bx = c[1], bz = c[2];
            Blueprint.Plan plan = Blueprint.generate(Kind.REACTOR, 10, 64, 20, facing, 5, 5, 5, 1);
            int rx = 10 - plan.minX();
            int ry = 64 - plan.minY();
            int rz = 20 - plan.minZ();
            assertEquals(Blueprint.CONTROLLER, plan.kindAt(rx, ry, rz), "controller must sit at anchor for facing " + facing);
            assertEquals(63, plan.minY(), "yOffset=1 places base layer 1 below controller");
            // Going forward (out of front face) must lie outside the box
            int fx = 10 - bx;
            int fz = 20 - bz;
            assertTrue(fx < plan.minX() || fx >= plan.minX() + plan.w() || fz < plan.minZ() || fz >= plan.minZ() + plan.d());
            // Going backward 4 blocks must still be inside the box
            int endX = 10 + bx * 4;
            int endZ = 20 + bz * 4;
            assertTrue(endX >= plan.minX() && endX < plan.minX() + plan.w() && endZ >= plan.minZ() && endZ < plan.minZ() + plan.d());
        }
    }

    @Test
    void yOffsetAndSubstationSizing() {
        Blueprint.Plan r0 = Blueprint.generate(Kind.REACTOR, 0, 10, 0, Blueprint.NORTH, 5, 5, 5, 0);
        assertEquals(10, r0.minY());
        Blueprint.Plan s2 = Blueprint.generate(Kind.SUBSTATION, 0, 10, 0, Blueprint.NORTH, 2, 2, 2, 1);
        assertEquals(10, s2.minY(), "substation always puts controller on base layer");
        assertEquals(1, s2.counts()[Blueprint.CONTROLLER]);
        assertEquals(1, s2.counts()[Blueprint.BUS]);
        assertEquals(0, s2.counts()[Blueprint.COIL]);
        assertEquals(6, s2.counts()[Blueprint.CASING]);

        Blueprint.Plan s3 = Blueprint.generate(Kind.SUBSTATION, 0, 10, 0, Blueprint.NORTH, 3, 3, 3, 0);
        assertEquals(1, s3.counts()[Blueprint.CONTROLLER]);
        assertEquals(2, s3.counts()[Blueprint.BUS]);
        assertEquals(1, s3.counts()[Blueprint.COIL]);
        assertEquals(4, s3.counts()[Blueprint.GLASS]);

        Blueprint.Plan s4 = Blueprint.generate(Kind.SUBSTATION, 0, 10, 0, Blueprint.NORTH, 4, 4, 4, 0);
        assertEquals(8, s4.counts()[Blueprint.COIL]);
        assertEquals(2, s4.counts()[Blueprint.BUS]);
    }

    @Test
    void clampSizeEnforcesOddReactorAndSubstationBounds() {
        int[] r = Blueprint.clampSize(Kind.REACTOR, 6, 4, 26, 5, 25, 25, 25);
        assertEquals(7, r[0]);
        assertEquals(5, r[1]);
        assertEquals(25, r[2]);
        int[] s = Blueprint.clampSize(Kind.SUBSTATION, 1, 3, 9, 5, 25, 25, 25);
        assertEquals(2, s[0]);
        assertEquals(3, s[1]);
        assertEquals(4, s[2]);
    }

    @Test
    void reactorAndCapacitorShowcaseLayouts() {
        Blueprint.Plan r5 = Blueprint.generate(Kind.REACTOR, 0, 0, 0, Blueprint.NORTH, 5, 5, 5, 0);
        assertEquals(1, r5.counts()[Blueprint.CONTROLLER]);
        assertEquals(2, r5.counts()[Blueprint.BUS]);
        assertEquals(3, r5.counts()[Blueprint.COIL]);
        assertEquals(4, r5.counts()[Blueprint.FRAME]);

        Blueprint.Plan r9 = Blueprint.generate(Kind.REACTOR, 0, 0, 0, Blueprint.NORTH, 9, 7, 9, 1);
        assertTrue(r9.counts()[Blueprint.GLASS] > 0);
        assertTrue(r9.counts()[Blueprint.COIL] > 0);
        assertTrue(r9.counts()[Blueprint.FRAME] > 0);

        Blueprint.Plan c7 = Blueprint.generate(Kind.CAPACITOR, 0, 0, 0, Blueprint.NORTH, 7, 5, 7, 1);
        assertEquals(0, c7.counts()[Blueprint.FRAME]);
        assertTrue(c7.counts()[Blueprint.COIL] > 0);
        assertEquals(2, c7.counts()[Blueprint.BUS]);
    }

    @Test
    void layerProgressionFlexibleSwapsAndWrongBlocks() {
        Blueprint.Plan plan = Blueprint.generate(Kind.REACTOR, 2, 0, 0, Blueprint.NORTH, 5, 5, 5, 0);
        byte[] actual = new byte[plan.kinds().length];
        // Controller already placed
        actual[plan.index(2, 0, 0)] = Blueprint.CONTROLLER;

        Blueprint.Evaluation e0 = Blueprint.evaluate(plan, actual, false, false);
        assertEquals(0, e0.activeLayer());
        assertEquals(24, e0.missingInView());
        assertEquals(0, e0.wrongInView());

        // Complete layer 0 using glass swaps on casing positions + one invalid block on layer 0
        for (int z = 0; z < 5; z++) {
            for (int x = 0; x < 5; x++) {
                if (x == 2 && z == 0) {
                    continue;
                }
                actual[plan.index(x, 0, z)] = (x == 0 && z == 0) ? Blueprint.GLASS : plan.kindAt(x, 0, z);
            }
        }
        Blueprint.Evaluation e1 = Blueprint.evaluate(plan, actual, false, false);
        assertEquals(1, e1.activeLayer(), "layer 0 complete with valid glass swap advances to layer 1");

        // Place a wrong block inside air on layer 0 -> pulls activeLayer back to 0 and flags wrong
        actual[plan.index(0, 0, 0)] = Blueprint.OTHER;
        Blueprint.Evaluation ew = Blueprint.evaluate(plan, actual, false, false);
        assertEquals(0, ew.activeLayer());
        assertEquals(1, ew.wrongInView());
        assertTrue(ew.ghosts().get(0).wrong());

        // Fix layer 0, place coil + a block on layer 2 while leaving frame empty on layer 1 -> advances past optional interior
        actual[plan.index(0, 0, 0)] = Blueprint.CASING;
        for (int z = 0; z < 5; z++) {
            for (int x = 0; x < 5; x++) {
                if (x == 0 || x == 4 || z == 0 || z == 4) {
                    actual[plan.index(x, 1, z)] = Blueprint.CASING;
                }
            }
        }
        actual[plan.index(2, 1, 2)] = Blueprint.COIL;
        actual[plan.index(0, 2, 0)] = Blueprint.CASING;
        Blueprint.Evaluation e2 = Blueprint.evaluate(plan, actual, false, false);
        assertEquals(2, e2.activeLayer());
    }

    @Test
    void repairModeReportsExactSnapshotDiffAcrossAllLayers() {
        Blueprint.Plan plan = Blueprint.generate(Kind.SUBSTATION, 0, 0, 0, Blueprint.NORTH, 3, 3, 3, 0);
        byte[] actual = plan.kinds().clone();
        // Break 1 glass on layer 1 and swap 1 casing on layer 2 for glass (wrong in repair mode!)
        int glassIdx = plan.index(1, 1, 0);
        int casingIdx = plan.index(0, 2, 0);
        actual[glassIdx] = Blueprint.AIR;
        actual[casingIdx] = Blueprint.GLASS;

        Blueprint.Evaluation ev = Blueprint.evaluate(plan, actual, true, false);
        assertEquals(-1, ev.activeLayer());
        assertEquals(1, ev.missingInView());
        assertEquals(1, ev.wrongInView());
        assertEquals(2, ev.ghosts().size());
    }
}
