package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.msg.Messages;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** MSG-01: the owner's text style over every message in both languages. */
class StyleTest {
    private static final Settings C = Fixture.settings();
    private static final int WIDTH = 35;
    /** Joining pieces without any value, not needed since every value has its own row. */
    private static final Set<String> REMOVED = Set.of("stop", "menu.comma", "menu.arrow");
    private static final Set<TextColor> PALETTE = Set.of(NamedTextColor.GOLD, NamedTextColor.WHITE, NamedTextColor.GRAY, NamedTextColor.GREEN, NamedTextColor.RED);

    private static Messages messages() throws Exception { return new Messages("poruke.yml", Fixture.files().get("poruke.yml"), C); }

    private record Part(String text, TextColor color, boolean italic) {}
    private static void walk(Component c, TextColor above, boolean italic, List<Part> out) {
        TextColor k = c.color() != null ? c.color() : above;
        boolean i = c.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE || italic;
        if (c instanceof TextComponent t && !t.content().isEmpty()) out.add(new Part(t.content(), k, i));
        c.children().forEach(x -> walk(x, k, i, out));
    }

    @SuppressWarnings("unchecked")
    private static Set<String> names(String... prefix) throws Exception {
        Set<String> all = ((Map<String, Map<String, Object>>) ((Map<String, Object>) new Yaml().load(Fixture.files().get("poruke.yml"))).get("names")).get("hr").keySet();
        return all.stream().filter(k -> Arrays.stream(prefix).anyMatch(k::startsWith)).collect(Collectors.toCollection(TreeSet::new));
    }

    /** Every value that can really stand in the argument; the test takes the longest one. */
    private static Collection<?> values(String lang, String key, String name, String type) throws Exception {
        if (type.equals("player")) return List.of("Igrac_Sa_16_Slov");
        if (type.equals("id")) return List.of("B3");
        if (type.equals("action")) return List.of("/is transfer accept");
        if (type.equals("currency")) return List.of(new Messages.Unit(name.contains("xp") ? "xp" : "money", 5));
        if (type.equals("number") || type.equals("gain") || type.equals("cost")) return List.of(switch (name) {
            case "hours" -> 720L; case "minutes", "seconds" -> 59L; case "days" -> 365L; case "percent" -> 100L; case "level", "next", "page", "pages", "place", "count", "members", "limit", "ready", "kinds", "mail", "warps", "units" -> 64L;
            case "done", "total" -> key.startsWith("goal.") ? C.missions.values().stream().flatMap(x -> x.objectives().stream()).filter(o -> key.endsWith("." + o.type().toLowerCase(Locale.ROOT).replace('_', '-'))).mapToLong(o -> o.amount()).max().orElseThrow() : key.contains("xp") ? 100_000L : 5_000L;
            case "max" -> 10L; case "earned", "cap" -> 5_000L;
            default -> 100_000L; });
        Set<String> blocks = new TreeSet<>(C.stockItems());
        C.generator.weights().forEach(w -> blocks.addAll(w.keySet()));
        return switch (name) {
            case "crop" -> C.crops.keySet();
            case "mission" -> C.missions.values().stream().map(m -> new Messages.Raw(m.name().get(lang))).toList();
            case "description" -> C.missions.values().stream().map(m -> new Messages.Raw(m.description().get(lang))).toList();
            case "order" -> C.orders.values().stream().map(m -> new Messages.Raw(m.name().get(lang))).toList();
            case "island", "warp" -> List.of(new Messages.Raw("Igrac_Sa_16_Slov"));
            case "skin" -> key.equals("menu.skin-missing") ? names("skin-to-") : names("skin-").stream().filter(s -> !s.startsWith("skin-to-")).toList();
            case "upgrade" -> names("upgrade-"); case "role" -> names("role-"); case "permission" -> names("perm-"); case "reason" -> names("reason-"); case "category" -> names("category-");
            case "repeat" -> names("repeat-"); case "mode" -> names("mode-"); case "owner" -> names("mail-"); case "language" -> names("lang-");
            case "state" -> key.startsWith("menu.warps") ? names("state-public", "state-private") : key.startsWith("admin") ? names("state-") : names("state-on", "state-off", "state-locked", "state-open");
            case "target" -> key.endsWith("harvest") ? C.crops.keySet() : key.endsWith("order-complete") ? C.orders.values().stream().map(m -> new Messages.Raw(m.name().get(lang))).toList()
                    : C.missions.values().stream().flatMap(m -> m.objectives().stream()).filter(o -> key.endsWith(o.type().toLowerCase(Locale.ROOT).replace('_', '-'))).map(o -> o.key().equals("*") ? "any" : o.key()).toList();
            case "text", "name", "message", "id", "status", "path", "version", "storage", "garden", "world" -> List.of(new Messages.Raw("text"));
            default -> blocks;
        };
    }

    private static Object[] longest(Messages m, String lang, String key) throws Exception {
        List<Object> kv = new ArrayList<>();
        for (String a : m.signatures.get(key).get(lang).replaceAll("[\\[\\] ]", "").split(",")) if (!a.isEmpty()) {
            String[] p = a.split(":");
            Object best = null; int len = -1;
            for (Object v : values(lang, key, p[0], p[1])) { int n = (v instanceof Messages.Raw r ? r.text() : v instanceof Number x ? Messages.number(lang, x.longValue()) : m.name(lang, v)).length(); if (n > len) { len = n; best = v; } }
            assertNotNull(best, key + " " + p[0]);
            kv.add(p[0]); kv.add(best);
        }
        return kv.toArray();
    }

    @Test void keysAndPlaceholdersAreTheSameAsBeforeTheChange() throws Exception {
        Messages m = messages();
        assertEquals(List.of(), m.errors);
        int seen = 0;
        try (var in = StyleTest.class.getResourceAsStream("/kljucevi-prije.txt")) {
            for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
                String[] p = l.split(" ");
                seen++;
                if (REMOVED.contains(p[1])) { assertFalse(m.has(p[1]), p[1]); assertEquals(2, p.length); continue; }
                assertTrue(m.has(p[1]), l);
                assertEquals(Arrays.stream(p).skip(2).sorted().toList().toString(), m.signatures.get(p[1]).get(p[0]), l);
            }
        }
        assertEquals(876, seen);
    }

    @Test void everyMessageKeepsPaletteAndWidth() throws Exception {
        Messages m = messages();
        List<String> bad = new ArrayList<>();
        for (String lang : List.of("hr", "en")) for (String key : m.signatures.keySet()) {
            Object[] kv = longest(m, lang, key);
            boolean title = key.endsWith(".title") && key.startsWith("menu.");
            Component c = title ? m.title(lang, key, kv) : m.chat(lang, key, kv);
            List<Part> l = new ArrayList<>();
            walk(c, null, false, l);
            Set<TextColor> used = l.stream().filter(p -> !p.text.isBlank()).map(Part::color).collect(Collectors.toSet());
            if (l.stream().anyMatch(Part::italic)) bad.add(lang + " " + key + ": italic");
            if (title) {
                if (!used.equals(Set.of(NamedTextColor.DARK_GRAY))) bad.add(lang + " " + key + ": title colour " + used);
                int words = Messages.plain(c).trim().split(" +").length;
                if (words > 3) bad.add(lang + " " + key + ": " + words + " words");
                continue;
            }
            if (used.size() > 4 || !PALETTE.containsAll(used)) bad.add(lang + " " + key + ": colours " + used);
            if (used.contains(NamedTextColor.GREEN) && used.contains(NamedTextColor.RED)) bad.add(lang + " " + key + ": green and red");
            if (key.startsWith("menu.") || key.startsWith("goal.") || key.startsWith("row.") || key.equals("tool.lore"))
                for (String line : Messages.plain(m.line(lang, key, kv)).split("\n")) {
                    // Values are appended to these labels in the code, the composed line is checked in the client test.
                    if (line.length() > WIDTH) bad.add(lang + " " + key + ": " + line.length() + " " + line);
                    if (line.endsWith(".")) bad.add(lang + " " + key + ": sentence " + line);
                }
        }
        assertEquals("", String.join("\n", bad));
    }

    @Test void croatianAddressesOnePlayerInformally() throws Exception {
        String t = Fixture.files().get("poruke.yml");
        String hr = t.substring(t.indexOf("\nhr:"), t.indexOf("\nen:"));
        var f = java.util.regex.Pattern.compile("(?iU)\\b(vi|vas|vam|vaš\\p{L}*|kliknite|upišite|odaberite|nemate|imate|možete|pokušajte|prihvatite|potvrdite|preuzmite|pogledajte|otključajte|kupite|\\p{L}+jte)\\b").matcher(hr);
        assertFalse(f.find(), () -> f.group());
    }

    @Test void oneLineHasPrefixAndLargeMessageHasEmptyLines() throws Exception {
        Messages m = messages();
        assertEquals("OmnessSkyBlock | Ovdje to nije dopušteno", Messages.plain(m.chat("hr", "protected")));
        assertEquals("\nDobro došli\n| Odaberi otok: /is\n", Messages.plain(m.chat("hr", "welcome", "command", "/is")));
        assertEquals("\nNarudžba predana\n| Predano: −32 pšenice\n| Novac: +500 novčića\n| Iskustvo: +100 Farming XP\n", Messages.plain(m.chat("hr", "order",
                "quantity", 32L, "product", new Messages.Unit("WHEAT", 32), "coins", 500L, "money", new Messages.Unit("money", 500), "xpAmount", 100L, "xp", new Messages.Unit("xp", 100))));
    }
}
