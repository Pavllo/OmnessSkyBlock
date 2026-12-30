package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.msg.Messages;
import org.junit.jupiter.api.Test;

/** UNIT-04, UNIT-05, MSG-01. */
class ConfigTest {
    private static final Settings C = Fixture.settings();
    private static Messages messages() throws Exception { return new Messages("poruke.yml", Fixture.files().get("poruke.yml"), C); }
    private static String plain(Component c) { List<TextComponent> l = new ArrayList<>(); walk(c, l); StringBuilder b = new StringBuilder(); l.forEach(t -> b.append(t.content())); return b.toString(); }

    @Test void shippedConfigurationIsValid() throws Exception {
        assertEquals(List.of(), C.errors);
        assertEquals(20, C.crops.size());
        assertTrue(C.missions.size() >= 12);
        Set<String> used = new TreeSet<>();
        C.missions.values().forEach(m -> m.objectives().forEach(o -> used.add(o.type())));
        assertEquals(new TreeSet<>(Settings.OBJECTIVES), used, "every objective type has an example");
        assertFalse(C.on("vault-bridge")); assertFalse(C.on("reset")); assertFalse(C.netherEnabled); assertFalse(C.endEnabled);
    }

    /** Owner's change: players arrive at Y=20 and islands contain no bedrock. */
    @Test void islandsStartAtTwentyWithoutBedrock() throws Exception {
        assertEquals(20, C.islandSpawnY);
        assertEquals(100, C.groundY);
        assertEquals(35, Fixture.with("config.yml", "island-spawn-y: 20", "island-spawn-y: 35").islandSpawnY);
        assertFalse(Fixture.with("config.yml", "island-spawn-y: 20", "island-spawn-y: 999").errors.isEmpty());
        for (var e : Fixture.files().entrySet()) assertFalse(e.getValue().contains("BEDROCK"), e.getKey());
    }

    @Test void customMissionLoadsWithoutCompiling() throws Exception {
        var m = Fixture.files();
        m.put("misije/moja.yml", MISSION);
        Settings s = new Settings(m);
        assertEquals(List.of(), s.errors);
        assertEquals("CRAFT", s.missions.get("mine_own").objectives().getFirst().type());
    }

    private static final String MISSION = """
            id: mine_own
            category: island
            name: {hr: "Moja", en: "Mine"}
            description: {hr: "Opis", en: "Text"}
            icon: TORCH
            objectives:
              - {type: CRAFT, material: TORCH, amount: 4}
            rewards: {coins: 5}
            """;

    @Test void brokenMissionsNameFileAndField() throws Exception {
        Object[][] cases = {
                {"id: mine_own", "id: stone_mason", "id", "duplicate"}, {"type: CRAFT", "type: DANCE", "type", "unknown objective"},
                {"rewards: {coins: 5}", "rewards: {coins: -5}", "rewards.coins", ""}, {"rewards: {coins: 5}", "rewards: {fame: 5}", "rewards.fame", "unknown reward"},
                {"icon: TORCH", "icon: TORCH\nrequires: [mine_own]", "requires", "circle"}, {"icon: TORCH", "icon: TORCH\nrequires: [nope]", "requires", "nope"},
                {"amount: 4", "amount: 0", "amount", ""}, {"material: TORCH", "material: not-a-block", "material", "unknown material"}};
        for (Object[] x : cases) {
            var m = Fixture.files();
            m.put("misije/moja.yml", MISSION.replace((String) x[0], (String) x[1]));
            List<String> e = new Settings(m).errors;
            assertTrue(e.stream().anyMatch(l -> l.contains("moja.yml") && l.contains((String) x[2]) && l.contains((String) x[3])), x[1] + " -> " + e);
        }
    }

    @Test void badNumbersAreRefused() throws Exception {
        assertFalse(Fixture.with("garden.yml", "farming-xp: [80, 200, 500]", "farming-xp: [80, -200, 500]").errors.isEmpty());
        assertFalse(Fixture.with("garden.yml", "farming-xp: [80, 200, 500]", "farming-xp: [80, 200]").errors.isEmpty());
        assertFalse(Fixture.with("config.yml", "{COBBLESTONE: 90, COAL_ORE: 10}", "{COBBLESTONE: 90, COAL_ORE: 20}").errors.isEmpty());
        assertFalse(Fixture.with("config.yml", "max-radius: 192", "max-radius: 300").errors.isEmpty());
        assertEquals(List.of(), Fixture.with("config.yml", "values: [2, 4, 8, 16], coins: [3000, 9000, 24000]", "values: [1, 3], coins: [10]").errors);
    }

    @Test void translationsMatch() throws Exception {
        Messages m = messages();
        assertEquals(List.of(), m.errors);
        String all = Fixture.files().get("poruke.yml");
        for (String c : "č ć ž š đ".split(" ")) assertTrue(all.contains(c), c);
        assertTrue(plain(m.line("hr", "menu.value-spawners", "value", 5L)).contains("5"));
        assertEquals("Tekst nedostaje", plain(m.line("hr", "nema.toga")));
        // A key that exists only in Croatian falls back instead of showing the key.
        String broken = all.replaceFirst("(?s)(\nen:\n.*?)\n  welcome: [^\n]*", "$1");
        Messages f = new Messages("poruke.yml", broken, Fixture.with("config.yml", "fallback: en", "fallback: hr"));
        assertTrue(f.errors.stream().anyMatch(e -> e.contains("welcome")));
        assertEquals(plain(m.line("hr", "welcome", "command", "/is")), plain(f.line("en", "welcome", "command", "/is")));
    }

    /** Counters and the beginnings of keys that are completed at run time. */
    private static final Set<String> NOT_TEXT = Set.of("garden.yml", "harvest.day", "harvest.earned", "harvest.rest", "guide.generator", "guide.garden", "menu.value-");

    /** Every key literal in the code has a text, and every menu button has a name. */
    @Test void everyUsedKeyExists() throws Exception {
        Messages m = messages();
        Set<String> top = new TreeSet<>();
        m.signatures.keySet().forEach(k -> top.add(k.split("\\.")[0]));
        List<String> missing = new ArrayList<>();
        Pattern key = Pattern.compile("\"([a-z][a-z-]*(?:\\.[a-z0-9-]+)+)\""), reject = Pattern.compile("(?:new Reject|refuse)\\(\"([a-z-]+)\"");
        try (var s = Files.walk(Path.of("src/main/java"))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                String t = Files.readString(p);
                var k = key.matcher(t);
                while (k.find()) if (top.contains(k.group(1).split("\\.")[0]) && !NOT_TEXT.contains(k.group(1)) && !p.endsWith("Settings.java") && !m.has(k.group(1))
                        && Arrays.stream(net.omnessempire.skyblock.game.Perm.values()).noneMatch(x -> x.key.equals(k.group(1)))) missing.add(p.getFileName() + " " + k.group(1));
                var r = reject.matcher(t);
                while (r.find()) if (!r.group(1).equals("duplicate") && !m.has("reject." + r.group(1)) && !m.has(r.group(1))) missing.add(p.getFileName() + " reject." + r.group(1));
            }
        }
        for (String b : List.of("radius", "team-size", "spawners", "generator", "granary", "sales", "workshop", "coverage", "bounty", "insight")) if (!m.has("menu.value-" + b)) missing.add("value " + b);
        Object menus = ((Map<?, ?>) new org.yaml.snakeyaml.Yaml().load(Fixture.files().get("menus.yml")));
        ((Map<?, ?>) menus).forEach((n, v) -> {
            if (n.toString().startsWith("nav")) return;
            if (!m.has("menu." + n + ".title")) missing.add("title " + n);
            ((Map<?, ?>) ((Map<?, ?>) v).get("items")).keySet().forEach(i -> { if (!m.has("menu." + n + "." + i) && !Set.of("summary", "head", "about").contains(i.toString()) && !n.equals("stock-item")) missing.add("menu." + n + "." + i); });
        });
        assertEquals(List.of(), missing);
    }

    // ------------------------------------------------------------------ MSG-01

    private static void walk(Component c, List<TextComponent> out) { if (c instanceof TextComponent t && !t.content().isEmpty()) out.add(t); c.children().forEach(x -> walk(x, out)); }

    @Test void everyTemplateKeepsTheColourRules() throws Exception {
        Messages m = messages();
        for (String lang : List.of("hr", "en")) for (String key : m.signatures.keySet()) {
            Map<String, Object> args = new HashMap<>();
            for (String a : m.signatures.get(key).get(lang).replaceAll("[\\[\\] ]", "").split(",")) if (!a.isEmpty()) {
                String[] p = a.split(":");
                args.put(p[0], switch (p[1]) { case "number", "gain", "cost" -> 1000L; case "player" -> "&cIgrač7&l"; case "item", "currency" -> "potato"; case "id" -> "B3"; default -> "/is 3"; });
            }
            boolean title = key.endsWith(".title");
            Component c = title ? m.title(lang, key, args.entrySet().stream().flatMap(e -> java.util.stream.Stream.of(e.getKey(), e.getValue())).toArray()) : m.chat(lang, key, args);
            if (title) { assertFalse(plain(c).contains("{") || plain(c).matches("(?s).*&[0-9a-fk-or].*"), plain(c)); continue; }
            String text = plain(c);
            assertEquals(text.indexOf("OmnessSkyBlock"), text.lastIndexOf("OmnessSkyBlock"), key);
            assertFalse(text.contains("{") || text.contains("}") || text.contains("§"), text);
            assertFalse(text.replace("&cIgrač7&l", "").matches("(?s).*&[0-9a-fk-or].*"), text);
            assertFalse(text.toLowerCase().contains("tko:") || text.contains("—"), text);
            List<TextComponent> parts = new ArrayList<>();
            walk(c, parts);
            for (TextComponent t : parts) {
                if (t.content().matches("[0-9.,]*[0-9]")) assertEquals(NamedTextColor.GOLD, t.color(), key + ": " + t.content());
                else if (!t.content().contains("Igrač7") && !t.content().equals("/is 3")) assertFalse(t.content().matches("(?s).*\\d.*"), key + ": number without its colour in " + t.content());
            }
        }
    }

    @Test void numbersSignsAndNames() throws Exception {
        Messages m = messages();
        assertEquals("1.000", Messages.number("hr", 1000)); assertEquals("1,000", Messages.number("en", 1000));
        assertEquals("0", Messages.number("hr", 0)); assertEquals("−9.223.372.036.854.775.807", Messages.number("hr", -Long.MAX_VALUE));
        assertEquals("+4 Farming XP", plain(m.line("hr", "gain", "amount", 4L, "unit", "xp")));
        assertEquals("−350 novčića", plain(m.line("hr", "cost", "amount", 350L, "unit", new Messages.Unit("money", 350))));
        for (Object[] x : new Object[][]{{1L, "1 hrastova daska"}, {3L, "3 hrastove daske"}, {12L, "12 hrastovih dasaka"}, {21L, "21 hrastova daska"}, {22L, "22 hrastove daske"}, {112L, "112 hrastovih dasaka"}})
            assertEquals(x[1], plain(m.line("hr", "price", "amount", x[0], "unit", new Messages.Unit("OAK_PLANKS", (long) x[0]))));
        Component evil = m.line("hr", "team", "role", "role-member", "player", "&4&lAdmin <red>", "message", "&cbok §4x");
        List<TextComponent> l = new ArrayList<>();
        walk(evil, l);
        assertTrue(plain(evil).contains("&4&lAdmin <red>") || plain(evil).contains("&cbok"), plain(evil));
        assertTrue(l.stream().noneMatch(t -> NamedTextColor.DARK_RED.equals(t.color()) || t.hasDecoration(TextDecoration.BOLD)));
        Component p = m.chat("hr", "protected");
        l.clear(); walk(p, l);
        assertTrue(l.getFirst().hasDecoration(TextDecoration.BOLD));
        assertFalse(l.getLast().hasDecoration(TextDecoration.BOLD));
        assertEquals("OmnessSkyBlock | Ovdje to nije dopušteno", plain(p));
    }

    @Test void rejectionsCarryTheirKey() { assertEquals("missing", new Reject("missing", "quantity", 1L).key); }
}
