package net.omnessempire.skyblock.msg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.config.Yml;

/**
 * The only place that builds player visible text. Templates are trusted and may contain colour codes,
 * argument values never are. Every number gets the number colour, also numbers written in a template.
 */
public final class Messages {
    /** A named thing together with the amount that decides its grammatical form. */
    public record Unit(String key, long count) {}
    /** Text that is shown exactly as typed. */
    public record Raw(String text) {}

    private sealed interface Token {}
    private record Lit(String text, Style style) implements Token {}
    /** style is the one written before the argument, used for plain text. */
    private record Arg(String name, String type, Style style) implements Token {}

    private static final Pattern ARG = Pattern.compile("\\{([a-zA-Z]+):([a-z]+)}");
    public static final List<String> TYPES = List.of("number", "gain", "cost", "item", "currency", "player", "action", "id", "plain");
    private final Map<String, Map<String, List<Token>>> texts = new HashMap<>();
    private final Map<String, Map<String, String[]>> names = new HashMap<>();
    private final Map<String, Style> style = new HashMap<>();
    private final Component prefix, plus, minus;
    private final String fallback;
    public final List<String> errors = new ArrayList<>();
    /** key to sorted argument list per language, used by validation. */
    public final Map<String, Map<String, String>> signatures = new TreeMap<>();
    private volatile Settings settings;

    /** defaults fills keys that an older local file does not have yet. */
    public Messages(String file, String yaml, String defaults, Settings s) {
        this(file, yaml, s);
        Messages d = new Messages(file, defaults, s);
        for (String lang : List.of("hr", "en")) {
            for (var e : d.texts.get(lang).entrySet()) if (texts.get(lang).putIfAbsent(e.getKey(), e.getValue()) == null) added.add(lang + "." + e.getKey());
            for (var e : d.names.get(lang).entrySet()) names.get(lang).putIfAbsent(e.getKey(), e.getValue());
        }
        errors.removeIf(x -> x.contains("missing translation"));
        for (var e : signatures.entrySet()) { var o = d.signatures.get(e.getKey()); if (o != null) for (var l : e.getValue().entrySet()) if (!l.getValue().equals(o.get(l.getKey()))) errors.add(file + ": " + l.getKey() + "." + e.getKey() + ": placeholders must be " + o.get(l.getKey())); }
    }
    public final List<String> added = new ArrayList<>();

    public Messages(String file, String yaml, Settings s) {
        this.settings = s;
        this.fallback = s.fallbackLang;
        Yml y = Yml.parse(file, yaml, errors::add);
        Map<String, String> d = Map.of("text", "&f", "number", "&6", "item", "&6", "currency", "&6", "player", "&6", "action", "&6", "separator", "&7", "muted", "&7");
        d.forEach((k, v) -> style.put(k, lastStyle(y.str("style." + k, v))));
        prefix = legacy(y.str("style.prefix", "&6&lOmnessSkyBlock &7| &f"));
        plus = legacy(y.str("style.positive", "&6+"));
        minus = legacy(y.str("style.negative", "&6−"));
        for (String lang : List.of("hr", "en")) {
            Map<String, List<Token>> t = new HashMap<>();
            flatten(y.sub(lang), "", (k, v) -> {
                List<Token> l = tokens(k, v);
                t.put(k, l);
                signatures.computeIfAbsent(k, x -> new TreeMap<>()).put(lang, l.stream().filter(Arg.class::isInstance).map(a -> ((Arg) a).name + ":" + ((Arg) a).type).sorted().toList().toString());
            });
            texts.put(lang, t);
            Map<String, String[]> n = new HashMap<>();
            Yml ny = y.sub("names." + lang);
            for (String k : ny.keys()) {
                Object o = ny.raw(k);
                n.put(k, o instanceof List<?> l && l.size() == 3 ? l.stream().map(String::valueOf).toArray(String[]::new) : new String[]{String.valueOf(o)});
            }
            names.put(lang, n);
        }
        signatures.forEach((k, v) -> {
            if (v.size() < 2) errors.add(file + ": " + k + ": missing translation, only " + v.keySet());
            else if (!v.get("hr").equals(v.get("en"))) errors.add(file + ": " + k + ": placeholders differ, hr " + v.get("hr") + " en " + v.get("en"));
        });
        for (String k : names.get("hr").keySet()) if (!names.get("en").containsKey(k)) errors.add(file + ": names.en." + k + ": missing translation");
        for (String k : names.get("en").keySet()) if (!names.get("hr").containsKey(k)) errors.add(file + ": names.hr." + k + ": missing translation");
    }

    private static void flatten(Yml y, String path, java.util.function.BiConsumer<String, String> out) {
        for (String k : y.keys()) {
            if (y.raw(k) instanceof Map) flatten(y.sub(k), path + k + ".", out);
            else out.accept(path + k, String.valueOf(y.raw(k)));
        }
    }

    // ------------------------------------------------------------------ parsing

    private static Style apply(Style s, char c) {
        NamedTextColor n = switch (Character.toLowerCase(c)) {
            case '0' -> NamedTextColor.BLACK; case '1' -> NamedTextColor.DARK_BLUE; case '2' -> NamedTextColor.DARK_GREEN; case '3' -> NamedTextColor.DARK_AQUA; case '4' -> NamedTextColor.DARK_RED;
            case '5' -> NamedTextColor.DARK_PURPLE; case '6' -> NamedTextColor.GOLD; case '7' -> NamedTextColor.GRAY; case '8' -> NamedTextColor.DARK_GRAY; case '9' -> NamedTextColor.BLUE;
            case 'a' -> NamedTextColor.GREEN; case 'b' -> NamedTextColor.AQUA; case 'c' -> NamedTextColor.RED; case 'd' -> NamedTextColor.LIGHT_PURPLE; case 'e' -> NamedTextColor.YELLOW; case 'f' -> NamedTextColor.WHITE;
            default -> null;
        };
        if (n != null) return Style.style(n);
        return switch (Character.toLowerCase(c)) { case 'l' -> s.decorate(TextDecoration.BOLD); case 'o' -> s.decorate(TextDecoration.ITALIC); case 'n' -> s.decorate(TextDecoration.UNDERLINED); case 'm' -> s.decorate(TextDecoration.STRIKETHROUGH); case 'r' -> Style.style(NamedTextColor.WHITE); default -> null; };
    }

    private static Style lastStyle(String codes) {
        Style s = Style.style(NamedTextColor.WHITE);
        for (int i = 0; i + 1 < codes.length(); i++) if (codes.charAt(i) == '&') { Style n = apply(s, codes.charAt(i + 1)); if (n != null) s = n; }
        return s;
    }

    private static void literal(String text, Style[] s, java.util.function.BiConsumer<String, Style> out) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '&' && i + 1 < text.length()) {
                Style n = apply(s[0], text.charAt(i + 1));
                if (n != null) { if (!b.isEmpty()) out.accept(b.toString(), s[0]); b.setLength(0); s[0] = n; i++; continue; }
            }
            b.append(text.charAt(i));
        }
        if (!b.isEmpty()) out.accept(b.toString(), s[0]);
    }

    private static Component legacy(String text) {
        TextComponent.Builder c = Component.text();
        literal(text, new Style[]{Style.style(NamedTextColor.WHITE)}, (t, s) -> c.append(Component.text(t, s)));
        return c.build();
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)*");

    private List<Token> tokens(String key, String text) {
        List<Token> l = new ArrayList<>();
        Style[] s = {style.get("text")};
        java.util.function.BiConsumer<String, Style> lit = (t, st) -> {
            Matcher n = NUMBER.matcher(t);
            int at = 0;
            while (n.find()) { if (n.start() > at) l.add(new Lit(t.substring(at, n.start()), st)); l.add(new Lit(n.group(), style.get("number"))); at = n.end(); }
            if (at < t.length()) l.add(new Lit(t.substring(at), st));
        };
        Matcher m = ARG.matcher(text);
        int at = 0;
        while (m.find()) {
            literal(text.substring(at, m.start()), s, lit);
            if (!TYPES.contains(m.group(2))) errors.add("poruke.yml: " + key + ": unknown type " + m.group(2));
            l.add(new Arg(m.group(1), m.group(2), s[0]));
            at = m.end();
        }
        literal(text.substring(at), s, lit);
        return l;
    }

    // ------------------------------------------------------------------ output

    public static String number(String lang, long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) { if (i > 0 && (s.length() - i) % 3 == 0) b.append("en".equals(lang) ? ',' : '.'); b.append(s.charAt(i)); }
        return (n < 0 ? "−" : "") + b;
    }

    /** Croatian has three forms: 1 daska, 2 daske, 5 dasaka. */
    public static int form(String lang, long n) {
        n = Math.abs(n);
        if ("en".equals(lang)) return n == 1 ? 0 : 2;
        long a = n % 10, b = n % 100;
        return a == 1 && b != 11 ? 0 : a >= 2 && a <= 4 && (b < 12 || b > 14) ? 1 : 2;
    }

    public String name(String lang, Object v) {
        String key = v instanceof Unit u ? u.key : String.valueOf(v);
        long count = v instanceof Unit u ? u.count : -1;
        String[] n = names.getOrDefault(lang, Map.of()).get(key);
        if (n == null) n = names.get(fallback).get(key);
        if (n != null) return n.length == 1 ? n[0] : n[count < 0 ? 0 : form(lang, count)];
        var crop = settings.crops.get(key);
        if (crop != null) return crop.name().get(lang);
        for (var c : settings.crops.values()) if (c.product().equals(key)) return c.name().get(lang);
        String t = key.toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    /** Name of an item as a label, with a capital first letter. */
    public Raw label(String lang, String key) { String t = name(lang, key); return new Raw(t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1)); }

    private Component digits(String t, Style base) {
        TextComponent.Builder c = Component.text();
        Matcher n = NUMBER.matcher(t);
        int at = 0;
        while (n.find()) { if (n.start() > at) c.append(Component.text(t.substring(at, n.start()), base)); c.append(Component.text(n.group(), style.get("number"))); at = n.end(); }
        if (at < t.length()) c.append(Component.text(t.substring(at), base));
        return c.build();
    }

    private Component value(String lang, Arg arg, Object v) {
        String type = arg.type;
        return switch (type) {
            case "number", "gain", "cost" -> {
                Component n = Component.text(v instanceof Number x ? number(lang, x.longValue()) : String.valueOf(v), style.get("number"));
                yield type.equals("gain") ? Component.textOfChildren(plus, n) : type.equals("cost") ? Component.textOfChildren(minus, n) : n;
            }
            // Player and free text stay literal, digits inside a user name are part of the name.
            case "player", "plain" -> Component.text(v instanceof Raw r ? r.text : String.valueOf(v), type.equals("player") ? style.get("player") : arg.style);
            case "item", "currency" -> v instanceof Raw r ? Component.text(r.text, style.get(type)) : digits(name(lang, v), style.get(type));
            case "id", "action" -> digits(String.valueOf(v), style.get("action"));
            default -> Component.text(String.valueOf(v));
        };
    }

    public boolean has(String key) { return texts.get("hr").containsKey(key) || texts.get("en").containsKey(key); }

    /** Message without prefix, for action bars, titles and item text. */
    public Component line(String lang, String key, Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return line(lang, key, m);
    }

    public Component line(String lang, String key, Map<String, Object> args) {
        List<Token> t = texts.getOrDefault(lang, Map.of()).get(key);
        if (t == null) t = texts.get(fallback).get(key);
        if (t == null) t = texts.get("hr").get(key);
        if (t == null) return Component.text(name(lang, "missing-text"), style.get("text"));
        TextComponent.Builder c = Component.text();
        for (Token x : t) c.append(switch (x) {
            case Lit l -> Component.text(l.text, l.style);
            case Arg a -> value(lang, a, args.getOrDefault(a.name, ""));
        });
        return c.build();
    }

    /** "a", "a and b", "a, b and c" from finished parts. */
    public Component join(String lang, List<Component> parts) {
        TextComponent.Builder c = Component.text();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) c.append(Component.text(i == parts.size() - 1 ? " " + name(lang, "and") + " " : ", ", style.get("text")));
            c.append(parts.get(i));
        }
        return c.build();
    }

    /** Item description: one component per line of the template. */
    public List<Component> lines(String lang, String key, Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        List<Token> t = texts.getOrDefault(lang, Map.of()).get(key);
        if (t == null) t = texts.get(fallback).get(key);
        if (t == null) return List.of();
        List<Component> out = new ArrayList<>();
        TextComponent.Builder c = Component.text();
        for (Token x : t) {
            if (x instanceof Lit l && l.text.indexOf('\n') >= 0) {
                String[] p = l.text.split("\n", -1);
                for (int i = 0; i < p.length; i++) {
                    if (i > 0) { out.add(c.build()); c = Component.text(); }
                    if (!p[i].isEmpty()) c.append(Component.text(p[i], l.style));
                }
            } else c.append(x instanceof Lit l ? Component.text(l.text, l.style) : value(lang, (Arg) x, m.getOrDefault(((Arg) x).name, "")));
        }
        Component last = c.build();
        if (!last.children().isEmpty()) out.add(last);
        return out;
    }

    /** One line gets the prefix, a message of several lines gets an empty line before and after instead. */
    public Component chat(String lang, String key, Object... kv) { return framed(line(lang, key, kv)); }
    public Component chat(String lang, String key, Map<String, Object> args) { return framed(line(lang, key, args)); }
    private Component framed(Component c) { return plain(c).indexOf('\n') >= 0 ? block(List.of(c)) : Component.textOfChildren(prefix, c); }

    /** Lines under each other without a prefix, set apart by empty lines. */
    public Component block(List<Component> lines) {
        TextComponent.Builder c = Component.text().append(Component.newline());
        for (Component l : lines) c.append(l).append(Component.newline());
        return c.build();
    }

    /** Window title in one dark colour, values included, because the window behind it is light. */
    public Component title(String lang, String key, Object... kv) { return Component.text(plain(line(lang, key, kv)), NamedTextColor.DARK_GRAY); }

    public static String plain(Component c) {
        StringBuilder b = new StringBuilder(c instanceof TextComponent t ? t.content() : "");
        for (Component x : c.children()) b.append(plain(x));
        return b.toString();
    }
    public void settings(Settings s) { settings = s; }
}
