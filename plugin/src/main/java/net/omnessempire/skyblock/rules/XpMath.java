package net.omnessempire.skyblock.rules;

/** Vanilla experience in points. A level costs more the higher it is, so prices are never counted in levels. */
public final class XpMath {
    private XpMath() {}
    /** Points from nothing to the start of this level. */
    public static long points(int level) {
        long l = level;
        return l <= 16 ? l * l + 6 * l : l <= 31 ? (5 * l * l - 81 * l + 720) / 2 : (9 * l * l - 325 * l + 4440) / 2;
    }
    /** Whole level reached with these points. */
    public static int level(long points) {
        int lo = 0, hi = 21863;
        while (lo < hi) { int m = lo + hi + 1 >>> 1; if (points(m) <= points) lo = m; else hi = m - 1; }
        return lo;
    }
}
