package net.omnessempire.skyblock.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/** Copies missing default files and reads the current ones. Existing local files are never overwritten. */
public final class ConfigFiles {
    public static final List<String> FILES = List.of("config.yml", "farme.yml", "garden.yml", "narudzbe.yml", "omnitool.yml", "poruke.yml", "menus.yml", "worth.yml",
            "dungeons.yml", "spawners.yml", "stacking.yml", "mobcoins.yml", "weapons.yml", "enchants.yml", "cubes.yml");
    private final Path folder, jar;

    public ConfigFiles(Path folder, Path jar) { this.folder = folder; this.jar = jar; }

    public Map<String, String> defaults() throws IOException {
        Map<String, String> m = new TreeMap<>();
        try (JarFile j = new JarFile(jar.toFile())) {
            for (var e : java.util.Collections.list(j.entries())) if (FILES.contains(e.getName()) || e.getName().matches("misije/[^/]+\\.yml"))
                try (InputStream in = j.getInputStream(e)) { m.put(e.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8)); }
        }
        return m;
    }

    public void install() throws IOException {
        boolean missions = Files.isDirectory(folder.resolve("misije"));
        for (var e : defaults().entrySet()) {
            Path p = folder.resolve(e.getKey());
            if (Files.exists(p) || missions && e.getKey().startsWith("misije/")) continue;
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.getValue());
        }
        Files.createDirectories(folder.resolve("misije"));
    }

    public Map<String, String> read() throws IOException {
        Map<String, String> m = new TreeMap<>();
        for (String f : FILES) if (Files.isRegularFile(folder.resolve(f))) m.put(f, Files.readString(folder.resolve(f)));
        try (Stream<Path> s = Files.list(folder.resolve("misije"))) {
            for (Path p : s.filter(x -> x.getFileName().toString().endsWith(".yml")).sorted().toList()) m.put("misije/" + p.getFileName(), Files.readString(p));
        }
        return m;
    }

    /** Keys that exist in the shipped files but not in the local ones, so an update can be reviewed. */
    public static List<String> differences(Map<String, String> defaults, Map<String, String> local) {
        List<String> l = new ArrayList<>();
        for (String f : FILES) {
            if (!defaults.containsKey(f) || !local.containsKey(f) || f.equals("poruke.yml")) continue;
            Yml a = Yml.parse(f, defaults.get(f), x -> { }), b = Yml.parse(f, local.get(f), x -> { });
            compare(f, a, b, "", l);
        }
        return l;
    }

    private static void compare(String f, Yml a, Yml b, String path, List<String> out) {
        for (String k : a.keys()) {
            if (k.contains(".")) continue;
            if (!b.has(k)) out.add(f + ": " + path + k + " uses the default value");
            else if (a.raw(k) instanceof Map && b.raw(k) instanceof Map) compare(f, a.sub(k), b.sub(k), path + k + ".", out);
        }
    }
}
