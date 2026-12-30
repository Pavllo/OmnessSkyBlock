package net.omnessempire.skyblock.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.config.Yml;

/** Sizes, slots and icons of all menus from menus.yml. Missing entries come from the shipped file. */
public final class MenuLayout {
    public record Spot(int slot, String icon) {}
    private final Map<String, Integer> sizes = new HashMap<>();
    private final Map<String, Spot> spots = new HashMap<>();
    public final List<String> errors = new ArrayList<>();

    public MenuLayout(String text, String defaults) {
        read(Yml.parse("menus.yml", defaults, errors::add));
        // Buttons that never appear together may share a slot in the shipped layout.
        Map<String, Spot> shipped = Map.copyOf(spots);
        read(Yml.parse("menus.yml", text, errors::add));
        Map<String, String> used = new HashMap<>();
        spots.forEach((k, s) -> {
            String m = k.substring(0, k.indexOf('.'));
            if (s.slot >= sizes.getOrDefault(m, 54)) errors.add("menus.yml: " + k + ": slot " + s.slot + " is outside the menu");
            String other = used.put(m + ":" + s.slot, k);
            if (other != null && !(shipped.containsKey(k) && shipped.containsKey(other) && shipped.get(k).slot == shipped.get(other).slot)) errors.add("menus.yml: " + k + ": slot " + s.slot + " is already used by " + other);
        });
    }

    private void read(Yml y) {
        for (String m : y.keys()) {
            Yml s = y.sub(m);
            if (s.has("size")) { int n = s.integer("size", 54, 9, 54); if (n % 9 != 0) s.error("size", "must be a multiple of 9"); sizes.put(m, n); }
            Yml items = s.sub("items");
            for (String i : items.keys()) {
                Spot old = spots.get(m + "." + i);
                String icon = items.str(i + ".icon", old == null ? "PAPER" : old.icon);
                if (!Settings.isMaterial(icon)) { items.error(i + ".icon", "unknown material " + icon); icon = "PAPER"; }
                spots.put(m + "." + i, new Spot(items.integer(i + ".slot", old == null ? 0 : old.slot, 0, 53), icon));
            }
        }
    }

    public int size(String menu) { return sizes.getOrDefault(menu, 54); }
    public Spot spot(String menu, String item) { return spots.get(menu + "." + item); }
}
