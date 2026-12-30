package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.rules.FarmLayout.Pos;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.rules.SpiralGrid;
import org.junit.jupiter.api.Test;

/** UNIT-01, the plan part of GARDEN-01 and TOOL-03. */
class RulesTest {
    @Test void locationsAreUniqueAndReversible() {
        Set<Long> seen = new HashSet<>();
        boolean negative = false;
        for (int n = 0; n < 200_000; n++) {
            int[] c = SpiralGrid.cell(n);
            assertTrue(seen.add(((long) c[0] << 32) ^ (c[1] & 0xffffffffL)));
            assertEquals(n, SpiralGrid.index(c[0], c[1]));
            negative |= c[0] < 0 && c[1] < 0;
        }
        assertTrue(negative);
    }

    @Test void neighbouringIslandsNeverShareABlock() {
        int spacing = 512, max = 192;
        for (int n = 0; n < 500; n++) {
            int x = SpiralGrid.centerX(n, spacing), z = SpiralGrid.centerZ(n, spacing);
            for (int[] d : new int[][]{{-max, -max}, {max - 1, max - 1}, {-256, -256}, {255, 255}, {0, 0}}) assertEquals(n, SpiralGrid.at(x + d[0], z + d[1], spacing));
            assertNotEquals(n, SpiralGrid.at(x + 256, z, spacing)); assertNotEquals(n, SpiralGrid.at(x, z - 257, spacing));
        }
    }

    @Test void eightPlotsOfExactlyHundredByHundred() {
        Set<Long> cells = new HashSet<>();
        assertEquals(8, GardenGrid.farms().size());
        for (String p : GardenGrid.farms()) {
            int x0 = GardenGrid.minX(p), z0 = GardenGrid.minZ(p), x1 = x0 + 99, z1 = z0 + 99;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) { cells.add((long) x << 32 ^ z & 0xffffffffL); assertEquals(p, GardenGrid.plotAt(x, z)); }
            for (int[] o : new int[][]{{x0 - 1, z0}, {x1 + 1, z1}, {x0, z0 - 1}, {x1, z1 + 1}}) assertNotEquals(p, GardenGrid.plotAt(o[0], o[1]));
        }
        assertEquals(80_000, cells.size());
        assertEquals("B2", GardenGrid.plotAt(0, 0));
        assertFalse(GardenGrid.farms().contains("B2"));
        assertTrue(GardenGrid.reachable("B3", List.of("B1", "A3")) && !GardenGrid.reachable("C3", List.of("B1")));
    }

    @Test void swingTargets() {
        FarmLayout f = FarmLayout.of("carrot");
        Pos mid = new Pos(8, 1, 50);
        assertEquals(List.of(1, 3, 9), List.of(f.targets(mid, 0).size(), f.targets(mid, 1).size(), f.targets(mid, 2).size()));
        assertEquals(4, f.targets(new Pos(0, 1, 0), 2).size());
        for (String id : FarmLayout.ids()) {
            FarmLayout l = FarmLayout.of(id);
            for (Pos r : l.roots()) for (int m = 0; m < 3; m++) {
                List<Pos> t = l.targets(r, m);
                assertTrue(t.size() <= new int[]{1, 3, 9}[m] && new HashSet<>(t).size() == t.size(), id + r);
                for (Pos p : t) assertTrue(p.x() >= 0 && p.x() < 100 && p.z() >= 0 && p.z() < 100 && p.equals(l.plant(p.x(), p.y(), p.z())), id + p);
            }
        }
    }
}
