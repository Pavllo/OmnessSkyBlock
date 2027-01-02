package net.omnessempire.skyblock.rules;

/**
 * Difficulty by the number of players at the start. It never changes when somebody leaves.
 * count = ceil(base × (1 + (players − 1) × percent / 100)), health = base × (1 + (players − 1) × percent / 100).
 */
public final class DungeonScale {
    private DungeonScale() {}
    public static int count(int base, int players, int percent) { return Math.ceilDiv(base * (100 + (players - 1) * percent), 100); }
    public static double health(double base, int players, int percent) { return base * (100 + (players - 1) * percent) / 100.0; }
}
