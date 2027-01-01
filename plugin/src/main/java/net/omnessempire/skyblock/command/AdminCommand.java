package net.omnessempire.skyblock.command;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Job;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.rules.GardenGrid;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** /osb. Every subcommand has its own permission, every change is stored with who, how much and why. */
public final class AdminCommand implements TabExecutor {
    public static final List<String> SUBS = List.of("validate", "reload", "inspect", "jobs", "retry", "repair", "stock", "coins", "farming-xp", "mission", "schematic", "backup", "migrate", "audit", "bypass");
    private final OmnessSkyBlock pl;
    public AdminCommand(OmnessSkyBlock pl) { this.pl = pl; }
    public void register() { var c = pl.getCommand("osb"); c.setExecutor(this); c.setTabCompleter(this); }

    private static boolean may(CommandSender s, String sub) { return s.hasPermission("omnessskyblock.admin." + sub); }
    private static String arg(String[] a, int i, String usage) { if (a.length <= i) throw new Reject("usage", "command", usage); return a[i]; }

    @Override public boolean onCommand(CommandSender to, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        try {
            if (sub.isEmpty()) { if (SUBS.stream().noneMatch(s -> may(to, s))) throw new Reject("no-permission"); overview(to); return true; }
            if (!SUBS.contains(sub)) throw new Reject("unknown-command", "command", "/osb");
            if (!may(to, sub)) throw new Reject("no-permission");
            if (!pl.ready && !Set.of("validate", "schematic", "mission").contains(sub)) throw new Reject("storage");
            switch (sub) {
                case "validate" -> validate(to);
                case "reload" -> reload(to);
                case "inspect" -> inspect(to, island(arg(a, 1, "/osb inspect <player>")));
                case "jobs" -> jobs(to);
                case "retry" -> retry(to, arg(a, 1, "/osb retry <job> [paid|refused]"), a.length > 2 ? a[2] : "");
                case "repair" -> repair(to, a);
                case "stock" -> { String u = "/osb stock <player> <item> <amount> <reason>"; arg(a, 4, u); balance(to, a[1], a[2].toUpperCase(Locale.ROOT), a[3], reason(a, 4)); }
                case "coins" -> { arg(a, 3, "/osb coins <player> <amount> <reason>"); balance(to, a[1], Game.COINS, a[2], reason(a, 3)); }
                case "farming-xp" -> { arg(a, 3, "/osb farming-xp <player> <amount> <reason>"); balance(to, a[1], Game.XP, a[2], reason(a, 3)); }
                case "mission" -> { if (!arg(a, 2, "/osb mission create <id>").isEmpty() && a[1].equalsIgnoreCase("create")) mission(to, a[2]); else throw new Reject("usage", "command", "/osb mission create <id>"); }
                case "schematic" -> { if (!arg(a, 1, "/osb schematic check [id]").equalsIgnoreCase("check")) throw new Reject("usage", "command", "/osb schematic check [id]"); schematics(to, a.length > 2 ? a[2] : null); }
                case "backup" -> { audit(to, "backup"); pl.say(to, "admin.backup-start"); pl.backups.backup(false).whenComplete((p, e) -> pl.sync(() -> { if (e != null) pl.fail(to, e); else pl.say(to, "admin.backup-done", "path", new Raw(pl.getDataFolder().toPath().relativize(p).toString())); })); }
                case "migrate" -> migrate(to, arg(a, 1, "/osb migrate <sqlite|mysql> <check|run>").toLowerCase(Locale.ROOT), arg(a, 2, "/osb migrate <sqlite|mysql> <check|run>"));
                case "audit" -> pl.store.auditLog(15).whenComplete((l, e) -> pl.sync(() -> { if (e != null) { pl.fail(to, e); return; } if (l.isEmpty()) pl.say(to, "admin.empty"); else to.sendMessage(pl.msg.block(l.stream().map(r -> pl.line(to, "admin.audit", "player", who((String) r[1]), "text", new Raw((String) r[2]), "minutes", (System.currentTimeMillis() - ((Number) r[3]).longValue()) / 60_000)).toList())); }));
                case "bypass" -> { if (!(to instanceof Player p)) throw new Reject("players-only"); if (!p.hasPermission("omnessskyblock.bypass")) throw new Reject("no-permission"); boolean on = pl.protection.toggleBypass(p); audit(to, on ? "bypass on" : "bypass off"); pl.say(p, on ? "admin.bypass-on" : "admin.bypass-off", "minutes", 10L); }
                default -> { }
            }
        } catch (Reject e) { pl.fail(to, e); }
        return true;
    }

    private String who(String id) { try { return pl.store.player(UUID.fromString(id)).name(); } catch (RuntimeException e) { return id; } }
    private static String reason(String[] a, int from) { String s = String.join(" ", Arrays.copyOfRange(a, from, a.length)); return s.length() > 200 ? s.substring(0, 200) : s; }
    private void audit(CommandSender to, String what) { pl.store.audit(to instanceof Player p ? p.getUniqueId() : null, what); }

    private IslandState island(String who) {
        return pl.store.all().stream().filter(s -> s.id.toString().equals(who) || s.members.values().stream().anyMatch(m -> m.name().equalsIgnoreCase(who))).findFirst().orElseThrow(() -> new Reject("island-unknown"));
    }

    private void overview(CommandSender to) {
        List<net.kyori.adventure.text.Component> l = new java.util.ArrayList<>();
        l.add(pl.line(to, "admin.overview", "version", new Raw(pl.getPluginMeta().getVersion()), "storage", new Raw(pl.cfg.storageType), "state", pl.frozen ? "state-frozen" : pl.ready && pl.store.available() ? "state-ok" : "state-down"));
        if (pl.ready) l.add(pl.line(to, "admin.overview-counts", "islands", pl.store.all().size(), "jobs", pl.jobs.tasks().size(), "failures", pl.garden.failures.size(), "milliseconds", pl.jobs.worstNanos / 1_000_000));
        if (pl.ready) l.add(pl.line(to, "admin.overview-work", "blocks", pl.jobs.peakBlocks, "chunks", pl.jobs.peakChunks));
        l.add(pl.line(to, "admin.commands", "text", new Raw(String.join(", ", SUBS.stream().filter(s -> may(to, s)).toList()))));
        to.sendMessage(pl.msg.block(l));
    }

    // ------------------------------------------------------------------ configuration

    private void errors(CommandSender to, List<String> l) { to.sendMessage(pl.msg.block(Stream.concat(Stream.of(pl.line(to, "admin.invalid", "count", l.size())), l.stream().limit(20).map(e -> pl.line(to, "admin.line", "text", new Raw(e)))).toList())); }

    private void validate(CommandSender to) {
        try {
            var def = pl.files.defaults(); var all = pl.files.read();
            for (String f : net.omnessempire.skyblock.config.ConfigFiles.FILES) if (!all.containsKey(f)) all.put(f, def.get(f));
            Settings s = new Settings(all);
            var m = new net.omnessempire.skyblock.msg.Messages("poruke.yml", all.get("poruke.yml"), def.get("poruke.yml"), s);
            var l = new java.util.ArrayList<>(s.errors);
            l.addAll(m.errors); l.addAll(new net.omnessempire.skyblock.ui.MenuLayout(all.get("menus.yml"), def.get("menus.yml")).errors);
            if (!l.isEmpty()) { errors(to, l); return; }
            pl.say(to, "admin.valid", "missions", s.missions.size(), "crops", s.crops.size(), "orders", s.orders.size());
            differences(to, s);
        } catch (IOException e) { errors(to, List.of(e.toString())); }
    }

    private void differences(CommandSender to, Settings s) {
        Set<String> add = new TreeSet<>(s.missions.keySet()), gone = new TreeSet<>(pl.cfg.missions.keySet());
        add.removeAll(pl.cfg.missions.keySet()); gone.removeAll(s.missions.keySet());
        for (String id : add) pl.say(to, "admin.mission-added", "id", new Raw(id), "text", new Raw(s.missions.get(id).file()));
        for (String id : gone) pl.say(to, "admin.mission-removed", "id", new Raw(id));
    }

    private void reload(CommandSender to) {
        try {
            Settings old = pl.cfg;
            List<String> l = pl.loadConfig(true);
            if (!l.isEmpty()) { errors(to, l); pl.say(to, "admin.kept"); return; }
            audit(to, "reload");
            pl.say(to, "admin.reloaded", "missions", pl.cfg.missions.size());
            Set<String> add = new TreeSet<>(pl.cfg.missions.keySet()), gone = new TreeSet<>(old.missions.keySet());
            add.removeAll(old.missions.keySet()); gone.removeAll(pl.cfg.missions.keySet());
            for (String id : add) pl.say(to, "admin.mission-added", "id", new Raw(id), "text", new Raw(pl.cfg.missions.get(id).file()));
            for (String id : gone) pl.say(to, "admin.mission-removed", "id", new Raw(id));
        } catch (IOException e) { errors(to, List.of(e.toString())); }
    }

    private void mission(CommandSender to, String id) {
        if (!id.matches("[a-z0-9_]{1,48}")) throw new Reject("bad-name");
        Path p = pl.dataPath("misije/" + id + ".yml");
        String t = """
                # Isključeni predložak. Uredi ga, postavi enabled: true, zatim /osb validate i /osb reload missions.
                # Disabled template. Edit it, set enabled: true, then run /osb validate and /osb reload missions.
                id: %s
                enabled: false
                category: garden            # island, garden, adventure, personal ...
                name: {hr: "Naziv", en: "Name"}
                description: {hr: "Kratak cilj", en: "Short goal"}   # najviše oko 35 znakova / about 35 characters
                icon: WHEAT                 # Bukkit Material
                scope: ISLAND               # ISLAND ili PLAYER (PLAYER daje samo rewards.items)
                repeat: ONCE                # ONCE, DAILY, WEEKLY, COOLDOWN (uz cooldown-seconds)
                # cooldown-seconds: 3600
                requires: []                # npr. [stone_mason]
                objectives:
                  # MINE_GENERATED material, HARVEST crop, DELIVER_STOCK material, CRAFT material, FISH [material],
                  # KILL [entity], ORDER_COMPLETE [order], UNLOCK_PLOT, UPGRADE [upgrade]. Svi trebaju amount.
                  - {type: HARVEST, crop: wheat, amount: 64}
                rewards:
                  coins: 100
                  # farming-xp: 20
                  # stock: {OAK_PLANKS: 8}
                  # items: {BREAD: 4}
                """.formatted(id);
        try { Files.writeString(p, t, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW); }
        catch (java.nio.file.FileAlreadyExistsException e) { throw new Reject("file-exists"); }
        catch (IOException e) { errors(to, List.of(e.toString())); return; }
        pl.say(to, "admin.mission-file", "text", new Raw("misije/" + id + ".yml"));
    }

    private void schematics(CommandSender to, String one) {
        List<String> ids = one != null ? List.of(one) : Stream.of(Stream.of("default", "sand", "ice", "bedrock", "nether").map(s -> "islands/" + s), Stream.of("garden/base"), pl.cfg.styles.keySet().stream().map(s -> "garden/cottages/" + s), pl.cfg.crops.keySet().stream().map(s -> "farms/" + s)).flatMap(s -> s).toList();
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            var fresh = new net.omnessempire.skyblock.world.Templates(pl);
            int ok = 0;
            for (String id : ids) try { fresh.get(id); ok++; } catch (IOException | RuntimeException e) { pl.sync(() -> pl.say(to, "admin.line", "text", new Raw(id + ": " + e.getMessage()))); }
            int n = ok;
            pl.sync(() -> pl.say(to, "admin.schematics", "done", n, "total", ids.size()));
        });
    }

    // ------------------------------------------------------------------ islands

    private void inspect(CommandSender to, IslandState s) {
        List<net.kyori.adventure.text.Component> l = new java.util.ArrayList<>();
        l.add(pl.line(to, "admin.inspect", "id", new Raw(s.id.toString()), "player", s.members.get(s.owner).name(), "members", s.members.size(), "status", new Raw(s.status), "garden", new Raw(s.garden)));
        l.add(pl.line(to, "admin.inspect-place", "world", new Raw(pl.worlds.islands.getName()), "x", pl.worlds.centerX(pl.worlds.islands, s.grid), "y", pl.worlds.islandGround + 1, "z", pl.worlds.centerZ(pl.worlds.islands, s.grid), "size", Game.radius(s, pl.cfg) * 2 + 1));
        l.add(pl.line(to, "admin.inspect-money", "coins", s.coins, "reserved", s.coinsReserved, "total", s.xpTotal, "available", s.xpFree(), "worth", pl.ranking.worth(s), "spawners", pl.ranking.spawners(s)));
        for (String p : GardenGrid.farms()) if (s.plots.containsKey(p)) l.add(pl.line(to, "admin.inspect-plot", "plot", p, "status", new Raw(s.plot(p).state().name()), "text", new Raw(s.plot(p).crop() == null ? "-" : s.plot(p).crop())));
        to.sendMessage(pl.msg.block(l));
    }

    private void jobs(CommandSender to) {
        pl.store.jobs("RESERVED", "PLACED", "UNCLEAR").whenComplete((l, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(to, e); return; }
            if (l.isEmpty()) { pl.say(to, "admin.empty"); return; }
            List<net.kyori.adventure.text.Component> rows = new java.util.ArrayList<>();
            for (Job j : l) { var t = pl.jobs.task(j.id()); rows.add(pl.line(to, "admin.job", "id", new Raw(j.id()), "status", new Raw(j.state()), "text", new Raw(j.kind() + " " + j.target()), "percent", t == null ? 0 : t.percent())); }
            to.sendMessage(pl.msg.block(rows));
        }));
    }

    private void retry(CommandSender to, String id, String answer) {
        if (pl.jobs.task(id) != null) throw new Reject("jobs-running");
        pl.store.jobs("RESERVED", "UNCLEAR").whenComplete((l, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(to, e); return; }
            Job j = l.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
            if (j == null) { pl.fail(to, new Reject("job-unknown")); return; }
            audit(to, "retry " + id + " " + answer);
            pl.garden.failures.remove(id);
            switch (j.kind()) {
                case "VAULT" -> {
                    if (answer.equals("paid")) pl.vault.finish(j, Bukkit.getPlayer(UUID.fromString(j.target())), () -> { });
                    else if (answer.equals("refused")) pl.store.job(j.with("CANCELLED"));
                    else { pl.fail(to, new Reject("usage", "command", "/osb retry <job> <paid|refused>")); return; }
                }
                case "ISLAND", "DELETE" -> pl.islands.resume(j, false);
                default -> pl.garden.resume(j, false);
            }
            pl.say(to, "admin.retried", "id", new Raw(id));
        }));
    }

    private void repair(CommandSender to, String[] a) {
        String u = "/osb repair <player> <garden|recount|B3>";
        IslandState s = island(arg(a, 1, u));
        String what = arg(a, 2, u);
        if (what.equalsIgnoreCase("recount")) pl.ranking.recount(s.id);
        else if (what.equalsIgnoreCase("garden")) { if (!s.garden.equals("READY")) throw new Reject("garden-building"); pl.garden.repairBase(s); }
        else {
            String p = what.toUpperCase(Locale.ROOT);
            if (!GardenGrid.isPlot(p) || s.plot(p).state() != IslandState.PlotState.ACTIVE) throw new Reject("plot-busy", "plot", p);
            pl.garden.repairFarm(s, p).whenComplete((v, e) -> pl.sync(() -> { if (e != null) pl.fail(to, e); else pl.say(to, "admin.repaired", "text", new Raw(what)); }));
            audit(to, "repair " + s.id + " " + p);
            return;
        }
        audit(to, "repair " + s.id + " " + what);
        pl.say(to, "admin.repair-started", "text", new Raw(what));
    }

    private void balance(CommandSender to, String who, String currency, String amount, String why) {
        IslandState s = island(who);
        long n;
        try { n = Long.parseLong(amount.replace("+", "")); } catch (NumberFormatException e) { throw new Reject("bad-number"); }
        if (n == 0 || Math.abs(n) > 1_000_000_000L) throw new Reject("bad-number");
        boolean item = !currency.equals(Game.COINS) && !currency.equals(Game.XP);
        if (item && !pl.cfg.stockItems().contains(currency)) throw new Reject("not-stock");
        UUID actor = to instanceof Player p ? p.getUniqueId() : null;
        String op = "admin:" + UUID.randomUUID(), reason = "admin:" + why;
        pl.change(s.id, op, "admin", actor, t -> {
            if (item) {
                if (n < 0 && t.s.stockFree(currency) < -n) throw new Reject("missing", "quantity", -n - t.s.stockFree(currency), "unit", currency);
                if (n > 0 && t.s.stock(currency) + n > Game.capacity(t.s, pl.cfg)) throw new Reject("stock-full");
                t.s.stock.merge(currency, n, Long::sum);
                if (t.s.stock.get(currency) == 0) t.s.stock.remove(currency);
                t.ledger(currency, n, reason);
            } else if (n > 0) { if (currency.equals(Game.COINS)) Game.addCoins(t, n, reason); else Game.addXp(t, pl.cfg, n, reason); }
            else if (currency.equals(Game.COINS)) {
                if (t.s.coinsFree() < -n) throw new Reject("missing", "quantity", -n - t.s.coinsFree(), "unit", "money");
                t.s.coins += n; t.ledger(Game.COINS, n, reason);
            } else {
                if (t.s.xpFree() < -n) throw new Reject("missing", "quantity", -n - t.s.xpFree(), "unit", "xp");
                t.s.xpSaldo += n; t.ledger(Game.XP, n, reason);
            }
            return t.s;
        }).whenComplete((v, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(to, e); return; }
            audit(to, "balance " + s.id + " " + currency + " " + n + " " + why);
            String key = item ? currency : currency.equals(Game.COINS) ? "money" : "xp";
            pl.say(to, n > 0 ? "admin.given" : "admin.taken", "amount", Math.abs(n), "unit", new Unit(key, Math.abs(n)), "player", who, "id", new Raw(op));
            if (currency.equals(Game.XP) && n > 0) for (Player p : pl.members(v)) pl.say(p, "xp", "amount", n, "xp", new Unit("xp", n), "available", v.xpFree());
        }));
    }

    private void migrate(CommandSender to, String target, String mode) {
        if (!target.equals("sqlite") && !target.equals("mysql") || !mode.equals("check") && !mode.equals("run")) throw new Reject("usage", "command", "/osb migrate <sqlite|mysql> <check|run>");
        if (target.equals(pl.cfg.storageType)) throw new Reject("same-storage");
        Consumer<Throwable> bad = e -> pl.sync(() -> {
            Throwable c = e;
            while (c instanceof java.util.concurrent.CompletionException && c.getCause() != null) c = c.getCause();
            if (c instanceof Reject) pl.fail(to, c); else pl.say(to, "admin.migration-failed", "text", new Raw(String.valueOf(c.getMessage())));
        });
        if (mode.equals("check")) { pl.backups.check(target).whenComplete((v, e) -> { if (e != null) bad.accept(e); else pl.sync(() -> pl.say(to, "admin.migration-checked", "text", new Raw(target))); }); return; }
        audit(to, "migrate " + target);
        pl.say(to, "admin.migration-start");
        pl.backups.migrate(target).whenComplete((m, e) -> { if (e != null) bad.accept(e); else pl.sync(() -> pl.say(to, "admin.migration-done", "count", m.values().stream().mapToInt(i -> i).sum(), "tables", m.size(), "text", new Raw("storage.type: " + target))); });
    }

    // ------------------------------------------------------------------ completion

    @Override public List<String> onTabComplete(CommandSender to, Command cmd, String label, String[] a) {
        if (a.length == 1) return PlayerCommands.match(a[0], SUBS.stream().filter(s -> may(to, s)));
        if (a.length < 2 || !may(to, a[0].toLowerCase(Locale.ROOT))) return List.of();
        return switch (a[0].toLowerCase(Locale.ROOT) + a.length) {
            case "inspect2", "repair2", "stock2", "coins2", "farming-xp2" -> pl.ready ? PlayerCommands.match(a[1], pl.store.all().stream().map(s -> s.members.get(s.owner).name())) : List.of();
            case "repair3" -> PlayerCommands.match(a[2], Stream.concat(Stream.of("garden", "recount"), GardenGrid.farms().stream()));
            case "stock3" -> PlayerCommands.match(a[2], pl.cfg.stockItems().stream());
            case "reload2" -> PlayerCommands.match(a[1], Stream.of("missions"));
            case "mission2" -> PlayerCommands.match(a[1], Stream.of("create"));
            case "schematic2" -> PlayerCommands.match(a[1], Stream.of("check"));
            case "migrate2" -> PlayerCommands.match(a[1], Stream.of("sqlite", "mysql"));
            case "migrate3" -> PlayerCommands.match(a[2], Stream.of("check", "run"));
            default -> List.of();
        };
    }
}
