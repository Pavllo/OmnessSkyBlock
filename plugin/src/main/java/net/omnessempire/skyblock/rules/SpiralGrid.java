package net.omnessempire.skyblock.rules;

/** Square spiral of locations. Both directions are computed without loops. */
public final class SpiralGrid {
    private SpiralGrid() {}

    /** Cell of the n-th location, 0 is the centre. */
    public static int[] cell(int n) {
        if (n == 0) return new int[]{0, 0};
        int r = (int) Math.ceil((Math.sqrt(n + 1.0) - 1) / 2);
        while ((2 * r - 1) * (2 * r - 1) > n) r--;
        while ((2 * r + 1) * (2 * r + 1) <= n) r++;
        int side = 2 * r, k = n - (2 * r - 1) * (2 * r - 1);
        return switch (k / side) {
            case 0 -> new int[]{r, -r + 1 + k};
            case 1 -> new int[]{r - 1 - (k - side), r};
            case 2 -> new int[]{-r, r - 1 - (k - 2 * side)};
            default -> new int[]{-r + 1 + (k - 3 * side), -r};
        };
    }

    public static int index(int cx, int cz) {
        int r = Math.max(Math.abs(cx), Math.abs(cz));
        if (r == 0) return 0;
        int base = (2 * r - 1) * (2 * r - 1), side = 2 * r;
        if (cx == r && cz > -r) return base + cz + r - 1;
        if (cz == r) return base + side + (r - 1 - cx);
        if (cx == -r) return base + 2 * side + (r - 1 - cz);
        return base + 3 * side + (cx + r - 1);
    }

    /** Index of the location whose centre is closest to a block coordinate. */
    public static int at(int x, int z, int spacing) {
        return index(Math.floorDiv(x + spacing / 2, spacing), Math.floorDiv(z + spacing / 2, spacing));
    }

    public static int centerX(int n, int spacing) { return cell(n)[0] * spacing; }
    public static int centerZ(int n, int spacing) { return cell(n)[1] * spacing; }
}
