package net.omnessempire.skyblock.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

/** Typed view of a YAML file. Every problem is reported with file, key and line. */
public final class Yml {
    public final String file;
    private final Map<String, Object> root;
    private final Map<String, Integer> lines;
    private final String prefix;
    private final Consumer<String> errors;

    private Yml(String file, Map<String, Object> root, Map<String, Integer> lines, String prefix, Consumer<String> errors) {
        this.file = file; this.root = root; this.lines = lines; this.prefix = prefix; this.errors = errors;
    }

    @SuppressWarnings("unchecked")
    public static Yml parse(String file, String text, Consumer<String> errors) {
        Map<String, Integer> lines = new HashMap<>();
        try {
            LoaderOptions o = new LoaderOptions();
            o.setAllowDuplicateKeys(false);
            Yaml y = new Yaml(new SafeConstructor(o));
            Node n = y.compose(new java.io.StringReader(text));
            index(n, "", lines);
            Object v = y.load(text);
            if (v instanceof Map<?, ?> m) return new Yml(file, (Map<String, Object>) m, lines, "", errors);
            errors.accept(file + ": the file must contain keys and values");
        } catch (MarkedYAMLException e) {
            errors.accept(file + ":" + (e.getProblemMark() == null ? 0 : e.getProblemMark().getLine() + 1) + ": " + e.getProblem());
        } catch (RuntimeException e) {
            errors.accept(file + ": " + e.getMessage());
        }
        return new Yml(file, new LinkedHashMap<>(), lines, "", errors);
    }

    private static void index(Node n, String path, Map<String, Integer> lines) {
        if (n instanceof MappingNode m) for (var t : m.getValue()) {
            String k = path + (t.getKeyNode() instanceof ScalarNode s ? s.getValue() : "?");
            lines.put(k, t.getKeyNode().getStartMark().getLine() + 1);
            index(t.getValueNode(), k + ".", lines);
        }
        else if (n instanceof SequenceNode s) for (int i = 0; i < s.getValue().size(); i++) {
            String k = path + i;
            lines.put(k, s.getValue().get(i).getStartMark().getLine() + 1);
            index(s.getValue().get(i), k + ".", lines);
        }
    }

    public void error(String key, String problem) {
        String k = prefix + key;
        Integer line = lines.get(k);
        for (String p = k; line == null && p.contains("."); ) { p = p.substring(0, p.lastIndexOf('.')); line = lines.get(p); }
        errors.accept(file + (line == null ? "" : ":" + line) + ": " + k + ": " + problem);
    }

    public Object raw(String path) {
        Object o = root;
        for (String p : path.split("\\.")) {
            if (!(o instanceof Map<?, ?> m)) return null;
            o = m.get(p);
        }
        return o;
    }

    public boolean has(String path) { return raw(path) != null; }

    @SuppressWarnings("unchecked")
    public Yml sub(String path) {
        Object o = raw(path);
        if (o == null) return new Yml(file, new LinkedHashMap<>(), lines, prefix + path + ".", errors);
        if (!(o instanceof Map<?, ?>)) { error(path, "expected a section"); return new Yml(file, new LinkedHashMap<>(), lines, prefix + path + ".", errors); }
        return new Yml(file, (Map<String, Object>) o, lines, prefix + path + ".", errors);
    }

    @SuppressWarnings("unchecked")
    public List<Yml> list(String path) {
        List<Yml> l = new ArrayList<>();
        if (raw(path) instanceof List<?> r) for (int i = 0; i < r.size(); i++) {
            if (r.get(i) instanceof Map<?, ?> m) l.add(new Yml(file, (Map<String, Object>) m, lines, prefix + path + "." + i + ".", errors));
            else error(path + "." + i, "expected a section");
        }
        else if (has(path)) error(path, "expected a list");
        return l;
    }

    public List<String> keys() { return root.keySet().stream().map(String::valueOf).toList(); }

    public String str(String path, String def) {
        Object o = raw(path);
        if (o == null) return def;
        if (o instanceof Map || o instanceof List) { error(path, "expected text"); return def; }
        return o.toString();
    }

    public String need(String path) {
        String s = str(path, null);
        if (s == null || s.isBlank()) { error(path, "required value is missing"); return ""; }
        return s;
    }

    public boolean bool(String path, boolean def) {
        Object o = raw(path);
        if (o == null) return def;
        if (o instanceof Boolean b) return b;
        error(path, "expected true or false");
        return def;
    }

    public long num(String path, long def, long min, long max) {
        Object o = raw(path);
        if (o == null) return def;
        if (!(o instanceof Integer || o instanceof Long)) { error(path, "expected a whole number"); return def; }
        long v = ((Number) o).longValue();
        if (v < min || v > max) { error(path, "must be between " + min + " and " + max); return def; }
        return v;
    }

    public int integer(String path, int def, int min, int max) { return (int) num(path, def, min, max); }

    public long[] nums(String path, long[] def, boolean ascending) {
        Object o = raw(path);
        if (o == null) return def;
        if (!(o instanceof List<?> l)) { error(path, "expected a list of numbers"); return def; }
        long[] a = new long[l.size()];
        for (int i = 0; i < a.length; i++) {
            if (!(l.get(i) instanceof Number n) || n.longValue() < 0 || n instanceof Double) { error(path + "." + i, "expected a non-negative whole number"); return def; }
            a[i] = n.longValue();
            if (ascending && i > 0 && a[i] <= a[i - 1]) error(path + "." + i, "values must increase");
        }
        return a;
    }

    public List<String> strings(String path) {
        Object o = raw(path);
        if (o == null) return List.of();
        if (!(o instanceof List<?> l)) { error(path, "expected a list"); return List.of(); }
        return l.stream().map(String::valueOf).toList();
    }

    /** Material to amount map. */
    public Map<String, Long> amounts(String path) {
        Map<String, Long> m = new LinkedHashMap<>();
        Yml s = sub(path);
        for (String k : s.keys()) {
            if (!Settings.isMaterial(k)) { s.error(k, "unknown material"); continue; }
            long v = s.num(k, 0, 1, 1_000_000_000L);
            if (v > 0) m.put(k, v);
        }
        return m;
    }
}
