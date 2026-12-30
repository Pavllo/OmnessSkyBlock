package net.omnessempire.skyblock.rules;

import java.util.ArrayList;
import java.util.List;

/** Fixed geometry of one garden. All coordinates are relative to the garden centre. */
public final class GardenGrid {
    public static final int MIN = -160, MAX = 159, PLOT = 100;
    private static final int[] START = {-154, -50, 54};
    public static final String HUB = "B2", STARTER = "B1";
    public static final List<String> PLOTS =
            List.of("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3", "C3");

    private GardenGrid() {}

    public static boolean isPlot(String id) { return PLOTS.contains(id); }

    public static int minX(String plot) { return START[plot.charAt(0) - 'A']; }

    public static int minZ(String plot) { return START[plot.charAt(1) - '1']; }

    public static boolean inside(int x, int z) { return x >= MIN && x <= MAX && z >= MIN && z <= MAX; }

    private static int band(int v) {
        for (int i = 0; i < 3; i++) if (v >= START[i] && v < START[i] + PLOT) return i;
        return -1;
    }

    /** Plot at a horizontal position, or null on paths and outside. */
    public static String plotAt(int x, int z) {
        int c = band(x), r = band(z);
        return c < 0 || r < 0 ? null : "" + (char) ('A' + c) + (char) ('1' + r);
    }

    public static boolean adjacent(String a, String b) {
        return Math.abs(a.charAt(0) - b.charAt(0)) + Math.abs(a.charAt(1) - b.charAt(1)) == 1;
    }

    /** A plot can be bought when it shares an edge with the hub or an already unlocked plot. */
    public static boolean reachable(String plot, Iterable<String> unlocked) {
        if (plot.equals(HUB) || !isPlot(plot)) return false;
        if (adjacent(plot, HUB)) return true;
        for (String u : unlocked) if (adjacent(plot, u)) return true;
        return false;
    }

    public static List<String> farms() {
        List<String> l = new ArrayList<>(PLOTS);
        l.remove(HUB);
        return l;
    }

    /** Safe standing position on the path or square closest to the plot, facing it: x, z, yaw. */
    public static double[] entrance(String plot) {
        int c = plot.charAt(0) - 'A', r = plot.charAt(1) - '1';
        double x = minX(plot) + 50.5, z = minZ(plot) + 50.5;
        if (r == 0) return new double[]{x, -52.5, 180};
        if (r == 2) return new double[]{x, 52.5, 0};
        return c == 0 ? new double[]{-52.5, z, 90} : new double[]{52.5, z, -90};
    }
}
