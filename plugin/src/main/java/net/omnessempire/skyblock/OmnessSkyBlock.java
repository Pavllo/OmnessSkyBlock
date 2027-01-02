package net.omnessempire.skyblock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.omnessempire.skyblock.admin.Backups;
import net.omnessempire.skyblock.command.AdminCommand;
import net.omnessempire.skyblock.command.PlayerCommands;
import net.omnessempire.skyblock.config.ConfigFiles;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.Database;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.data.Store.Tx;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.listener.GardenListener;
import net.omnessempire.skyblock.listener.PlayListener;
import net.omnessempire.skyblock.listener.ProtectionListener;
import net.omnessempire.skyblock.msg.Messages;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.ui.MenuLayout;
import net.omnessempire.skyblock.ui.Menus;
import net.omnessempire.skyblock.world.GardenService;
import net.omnessempire.skyblock.world.HarvestService;
import net.omnessempire.skyblock.world.IslandService;
import net.omnessempire.skyblock.world.Jobs;
import net.omnessempire.skyblock.world.Ranking;
import net.omnessempire.skyblock.world.Templates;
import net.omnessempire.skyblock.world.Transfers;
import net.omnessempire.skyblock.world.Vault;
import net.omnessempire.skyblock.world.Worlds;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Wires the services together and owns their life cycle. */
public final class OmnessSkyBlock extends JavaPlugin {
    public volatile Settings cfg;
    public volatile Messages msg;
    public volatile MenuLayout layout;
    public Store store;
    public Templates templates;
    public Jobs jobs;
    public Worlds worlds;
    public IslandService islands;
    public GardenService garden;
    public HarvestService harvest;
    public Transfers transfers;
    public Ranking ranking;
    public Menus menus;
    public net.omnessempire.skyblock.play.Payouts payouts;
    public net.omnessempire.skyblock.play.Gear gear;
    public net.omnessempire.skyblock.play.Stacks stacks;
    public net.omnessempire.skyblock.play.Spawners spawners;
    public net.omnessempire.skyblock.play.Dungeons dungeons;
    public net.omnessempire.skyblock.play.Cubes cubes;
    public net.omnessempire.skyblock.ui.PlayMenus play;
    public Vault vault;
    public Backups backups;
    public ProtectionListener protection;
    public ConfigFiles files;
    /** Storage is open and unfinished work was resumed. */
    public volatile boolean ready;
    /** Maintenance: no change is accepted, protection stays on. */
    public volatile boolean frozen;
    /** Settings that differ from the shipped defaults only because an older file misses them. */
    public List<String> differences = List.of();
    private boolean cleanStart;
    private int storageTries;

    @Override public void onEnable() {
        Settings.materialCheck = s -> { Material m = Material.getMaterial(s); return m != null && !m.isLegacy() && m.isItem(); };
        Settings.entityCheck = s -> { try { var t = org.bukkit.entity.EntityType.valueOf(s); return t.isAlive() && t.isSpawnable(); } catch (IllegalArgumentException e) { return false; } };
        files = new ConfigFiles(getDataFolder().toPath(), getFile().toPath());
        List<String> errors;
        try { files.install(); errors = loadConfig(false); }
        catch (IOException e) { errors = List.of(e.toString()); }
        if (!errors.isEmpty()) {
            errors.forEach(e -> getLogger().severe(e));
            getLogger().severe("The configuration is not valid. Nothing was started and no data was changed.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        differences.forEach(d -> getLogger().info(d));
        worlds = new Worlds(() -> cfg, () -> store);
        templates = new Templates(this);
        jobs = new Jobs(this, () -> cfg);
        islands = new IslandService(this);
        garden = new GardenService(this);
        try { harvest = new HarvestService(this); } catch (IOException e) { throw new IllegalStateException(e); }
        transfers = new Transfers(this);
        ranking = new Ranking(this);
        menus = new Menus(this);
        try { payouts = new net.omnessempire.skyblock.play.Payouts(this); } catch (IOException e) { throw new IllegalStateException(e); }
        gear = new net.omnessempire.skyblock.play.Gear(this);
        stacks = new net.omnessempire.skyblock.play.Stacks(this);
        spawners = new net.omnessempire.skyblock.play.Spawners(this);
        dungeons = new net.omnessempire.skyblock.play.Dungeons(this);
        cubes = new net.omnessempire.skyblock.play.Cubes(this);
        play = new net.omnessempire.skyblock.ui.PlayMenus(this, menus);
        vault = new Vault(this);
        backups = new Backups(this);
        protection = new ProtectionListener(this);
        for (var l : List.of(protection, new GardenListener(this), new PlayListener(this), menus, gear, stacks, spawners, cubes, new net.omnessempire.skyblock.play.DungeonGuard(this))) getServer().getPluginManager().registerEvents(l, this);
        new PlayerCommands(this).register();
        new AdminCommand(this).register();
        Path running = dataPath("data/running");
        cleanStart = !Files.exists(running);
        try { Files.createDirectories(running.getParent()); Files.writeString(running, "1"); } catch (IOException e) { getLogger().warning("Cannot write " + running); }
        openStorage();
        Bukkit.getScheduler().runTaskTimer(this, this::second, 20, 20);
        Bukkit.getScheduler().runTaskTimer(this, () -> { if (ready) { spawners.tick(); dungeons.tick(); cubes.tick(); } }, 1, 1);
    }

    public Path dataPath(String s) { return getDataFolder().toPath().resolve(s); }

    /** Opens the configured backend. There is no silent switch to another one. */
    private void openStorage() {
        Store s;
        try {
            s = new Store(database(cfg.storageType), System::currentTimeMillis);
        } catch (Exception e) { storageFailed(e); return; }
        Runnable open = () -> {
            try { s.open(); sync(() -> opened(s)); } catch (Exception e) { s.close(); sync(() -> storageFailed(e)); }
        };
        if (storageTries == 0) { try { s.open(); opened(s); } catch (Exception e) { s.close(); storageFailed(e); } }
        else Bukkit.getScheduler().runTaskAsynchronously(this, open);
    }

    public Database database(String type) throws java.sql.SQLException {
        if (type.equals("sqlite")) return Database.sqlite(dataPath(cfg.sqliteFile));
        String user = System.getenv(cfg.mysqlUserEnv), password = System.getenv(cfg.mysqlPasswordEnv);
        if (user == null || password == null) throw new java.sql.SQLException("Environment variables " + cfg.mysqlUserEnv + " and " + cfg.mysqlPasswordEnv + " are not set");
        return Database.mysql(cfg.mysqlHost, cfg.mysqlPort, cfg.mysqlDatabase, user, password, cfg.mysqlTls);
    }

    private void storageFailed(Exception e) {
        if (storageTries++ == 0) getLogger().log(Level.SEVERE, "Storage (" + cfg.storageType + ") is not available. Islands stay protected, changes are refused, next try in 30 s.", e);
        Bukkit.getScheduler().runTaskLater(this, this::openStorage, 600);
    }

    private void opened(Store s) {
        store = s;
        s.onFailure = e -> getLogger().log(Level.SEVERE, "Storage operation failed", e);
        s.onRecovery = () -> getLogger().info("Storage works again");
        s.observer = (before, after, actor) -> {
            List<Settings.Mission> done = actor == null ? List.of() : Game.newlyReady(before, after, cfg, actor, System.currentTimeMillis());
            boolean left = before != null && !before.members.keySet().equals(after.members.keySet()), perms = before != null && (!before.perms.equals(after.perms) || !before.owner.equals(after.owner));
            if (!done.isEmpty() || left || perms || before != null && !before.progress.equals(after.progress)) sync(() -> {
                for (Settings.Mission m : done) for (Player p : members(after)) say(p, "mission-ready", "mission", new Messages.Raw(m.name().get(lang(p))), "command", "/is missions");
                if (left) before.members.keySet().stream().filter(u -> !after.members.containsKey(u)).map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).forEach(p -> { menus.close(p); islands.membershipEnded(p); });
                if (actor != null) menus.track(Bukkit.getPlayer(actor), after);
            });
        };
        storageTries = 0;
        ready = true;
        harvest.recover();
        payouts.recover();
        stacks.rescan();
        spawners.repairLoaded();
        cubes.repairLoaded();
        dungeons.prepare(false);
        CompletableFuture<?> first = cleanStart ? insist(s::settlePlacedJobs) : CompletableFuture.completedFuture(null);
        first.thenCompose(v -> insist(() -> s.jobs("RESERVED", "PLACED"))).whenComplete((l, e) -> sync(() -> {
            if (e != null) { getLogger().log(Level.SEVERE, "Unfinished jobs could not be read", e); return; }
            for (Store.Job j : l) {
                boolean check = j.state().equals("PLACED");
                switch (j.kind()) {
                    case "ISLAND", "DELETE" -> islands.resume(j, check);
                    case "GARDEN", "FARM", "SKIN" -> garden.resume(j, check);
                    case "VAULT" -> getLogger().warning("Vault transfer " + j.id() + " needs a manual check: /osb jobs");
                    default -> getLogger().warning("Unknown job kind " + j.kind());
                }
            }
            if (!l.isEmpty()) getLogger().info("Resumed " + l.size() + " unfinished or unverified jobs");
            garden.ensureLoaded();
        }));
        getLogger().info("Storage " + cfg.storageType + " is ready, " + s.all().size() + " islands loaded");
        for (Player p : Bukkit.getOnlinePlayers()) { islands.joined(p); arrived(p); }
    }

    /** Everything of a player that waited for the storage. */
    public void arrived(Player p) { if (!ready) return; gear.check(p); payouts.deliver(p, false); }

    @Override public void onDisable() {
        if (dungeons != null) dungeons.close();
        if (spawners != null) spawners.close();
        if (payouts != null) payouts.flush();
        if (jobs != null) jobs.close();
        if (menus != null) menus.closeAll();
        if (harvest != null && store != null) harvest.shutdown();
        if (garden != null) garden.shutdown();
        if (ranking != null && store != null) ranking.save();
        if (store != null) { store.flush(); store.close(); }
        if (worlds != null) try { Files.deleteIfExists(dataPath("data/running")); } catch (IOException ignored) { }
    }

    private void second() {
        if (!ready) return;
        if (!store.available() && Bukkit.getCurrentTick() / 20 % 5 == 0) store.probe();
        islands.second();
        garden.second();
        garden.showProgress();
        harvest.second();
        ranking.second();
        protection.second();
        payouts.second();
        spawners.second();
        cubes.second();
        dungeons.second();
    }

    // ------------------------------------------------------------------ configuration

    /** Reads everything and switches only when all files are valid. Returns the problems. */
    public List<String> loadConfig(boolean reload) throws IOException {
        Map<String, String> def = files.defaults(), all = files.read();
        for (String f : ConfigFiles.FILES) if (!all.containsKey(f)) all.put(f, def.get(f));
        Settings s = new Settings(all);
        Messages m = new Messages("poruke.yml", all.get("poruke.yml"), def.get("poruke.yml"), s);
        MenuLayout l = new MenuLayout(all.get("menus.yml"), def.get("menus.yml"));
        List<String> errors = new ArrayList<>(s.errors);
        errors.addAll(m.errors);
        errors.addAll(l.errors);
        if (reload && errors.isEmpty() && !s.geometry().equals(cfg.geometry())) errors.add("config.yml: storage, worlds and geometry can only change with a restart or migration");
        if (!errors.isEmpty()) return errors;
        differences = ConfigFiles.differences(def, all);
        if (reload) before(s);
        cfg = s; msg = m; layout = l;
        if (reload) after();
        return List.of();
    }

    private void before(Settings next) {
        menus.closeAll();
        if (cfg.on("garden") && !next.on("garden")) garden.evacuate();
    }

    private void after() {
        worlds.apply(cfg);
        templates.reload();
        garden.ensureLoaded();
        for (Player p : Bukkit.getOnlinePlayers()) islands.border(p, p.getLocation());
    }

    // ------------------------------------------------------------------ messages

    public String lang(UUID id) {
        String l = store == null ? null : store.player(id).lang();
        return l != null && cfg.playerLang ? l : cfg.defaultLang;
    }
    public String lang(CommandSender s) { return s instanceof Player p ? lang(p.getUniqueId()) : cfg.defaultLang; }
    public void say(CommandSender to, String key, Object... kv) { if (to != null) to.sendMessage(msg.chat(lang(to), key, kv)); }
    public void bar(Player to, String key, Object... kv) { if (to != null) to.sendActionBar(msg.line(lang(to), key, kv)); }
    public Component line(CommandSender to, String key, Object... kv) { return msg.line(lang(to), key, kv); }

    /** "350 coins", "16 oak planks" ... with the sign of the key: cost, gain or price. */
    public List<Component> parts(String lang, String key, long coins, long xp, Map<String, Long> items) {
        List<Component> l = new ArrayList<>();
        if (coins > 0) l.add(msg.line(lang, key, "amount", coins, "unit", new Unit("money", coins)));
        if (xp > 0) l.add(msg.line(lang, key, "amount", xp, "unit", new Unit("xp", xp)));
        items.forEach((k, n) -> l.add(msg.line(lang, key, "amount", n, "unit", new Unit(k, n))));
        return l;
    }

    /** Price rows for an item description, one value in each line. */
    public List<Component> rows(String lang, long coins, long xp, Map<String, Long> items) {
        List<Component> l = new ArrayList<>();
        if (coins > 0) l.add(msg.line(lang, "row.coins", "amount", coins));
        if (xp > 0) l.add(msg.line(lang, "row.xp", "amount", xp));
        items.forEach((k, n) -> l.add(msg.line(lang, "row.item", "name", msg.label(lang, k), "amount", n)));
        return l;
    }

    /** One message about a finished action. Only what really was paid or received is listed. */
    public void report(CommandSender to, String key, long coins, long xp, Map<String, Long> paid, long coinsIn, long xpIn, Map<String, Long> gained, Object... kv) {
        if (to == null) return;
        String lang = lang(to);
        List<Component> l = new java.util.ArrayList<>(List.of(msg.line(lang, key, kv)));
        List<Component> out = parts(lang, "cost", coins, xp, paid), in = parts(lang, "gain", coinsIn, xpIn, gained);
        for (Component c : out) l.add(Component.textOfChildren(msg.line(lang, "spent"), c));
        for (Component c : in) l.add(Component.textOfChildren(msg.line(lang, "earned"), c));
        to.sendMessage(msg.block(l));
    }

    public List<Player> members(IslandState s) { return s == null ? List.of() : s.members.keySet().stream().map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).toList(); }

    public static final Map<String, String> TOP = Map.of("missing", "missing", "cooldown", "cooldown", "locked", "locked");

    public static Throwable cause(Throwable e) { while (e instanceof CompletionException && e.getCause() != null) e = e.getCause(); return e; }

    /** One private message for every refused action. */
    public void fail(CommandSender to, Throwable error) {
        Throwable e = cause(error);
        if (e instanceof Reject r) {
            if (r.key.equals("duplicate")) return;
            Map<String, Object> a = new HashMap<>(r.args);
            if (a.get("unit") != null) a.put("unit", new Unit(a.get("unit").toString(), ((Number) a.get("quantity")).longValue()));
            if (r.key.equals("usage")) a.put("command", java.util.regex.Pattern.compile("(?<=[<\\[])(player|name|code|job|item|amount|reason)(?=[>\\]])").matcher(r.args.get("command").toString()).replaceAll(x -> msg.name(lang(to), "arg-" + x.group())));
            if (to != null) to.sendMessage(msg.chat(lang(to), TOP.getOrDefault(r.key, "reject." + r.key), a));
        } else if (e instanceof Store.Unavailable) say(to, "reject.storage");
        else { getLogger().log(Level.SEVERE, "Action failed", e); say(to, "reject.internal"); }
        if (to instanceof Player p) sound(p, false);
    }

    /** The storage broke while it was storing. Whether it kept the change is only known after the outage. */
    public void unsure(CommandSender to) { say(to, "reject.unsure"); if (to instanceof Player p) sound(p, false); }

    public void sound(Player p, boolean good) { if (cfg.on("sounds")) p.playSound(p.getLocation(), good ? Sound.ENTITY_EXPERIENCE_ORB_PICKUP : Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 1f); }

    // ------------------------------------------------------------------ changes

    public void sync(Runnable r) { if (Bukkit.isPrimaryThread()) r.run(); else if (isEnabled()) Bukkit.getScheduler().runTask(this, r); }

    /** Island of the player for a normal action. */
    public IslandState own(UUID p) {
        if (!ready) throw new Reject("storage");
        IslandState s = store.ofPlayer(p);
        if (s == null) throw new Reject("no-island");
        return s;
    }

    public <T> CompletableFuture<T> change(UUID island, String op, String kind, UUID actor, Function<Tx, T> f) {
        if (!ready || !store.available()) return CompletableFuture.failedFuture(new Reject("storage"));
        if (frozen) return CompletableFuture.failedFuture(new Reject("maintenance"));
        return store.change(island, op, kind, actor, t -> {
            if (actor != null && !t.s.status.equals("READY")) throw new Reject("island-busy");
            return f.apply(t);
        });
    }

    /**
     * Runs a change and its consequences on the main thread. When the storage breaks during the commit nobody knows
     * whether the change was kept. The person hears about the error at once, and a kept change goes on after the outage.
     */
    public <T> void change(CommandSender who, UUID island, String op, String kind, UUID actor, Function<Tx, T> f, Consumer<T> done) {
        java.util.concurrent.atomic.AtomicReference<Runnable> late = new java.util.concurrent.atomic.AtomicReference<>();
        change(island, op, kind, actor, t -> { T v = f.apply(t); late.set(() -> done.accept(v)); return v; }).whenComplete((v, e) -> sync(() -> {
            if (e == null) { done.accept(v); return; }
            if (!(e instanceof Store.Unavailable) || late.get() == null) { fail(who, e); return; }
            unsure(who);
            insist(() -> store.known(op)).thenAccept(kept -> { if (kept) sync(late.get()); });
        }));
    }

    public CompletableFuture<Void> savePlayer(Store.PlayerRow r) { return frozen ? CompletableFuture.failedFuture(new Reject("maintenance")) : store.savePlayer(r); }

    /** For what already happened in the world or an inventory: while the storage is down the call waits and is repeated. */
    public <T> CompletableFuture<T> insist(Supplier<CompletableFuture<T>> call) { CompletableFuture<T> r = new CompletableFuture<>(); insist(call, r); return r; }

    private <T> void insist(Supplier<CompletableFuture<T>> call, CompletableFuture<T> r) {
        Runnable again = () -> { if (isEnabled()) Bukkit.getScheduler().runTaskLater(this, () -> insist(call, r), 20); }; // otherwise the next start continues
        if (frozen || !store.available()) { sync(again); return; }
        call.get().whenComplete((v, e) -> { if (e == null) r.complete(v); else if (cause(e) instanceof Store.Unavailable) sync(again); else r.completeExceptionally(cause(e)); });
    }

    /** Stores a finished piece of work exactly once. False when an earlier attempt, whose answer was lost, had already stored it. */
    public CompletableFuture<Boolean> settle(UUID island, String op, String kind, UUID actor, Consumer<Tx> f) {
        return insist(() -> store.change(island, op, kind, actor, t -> { f.accept(t); return true; }).exceptionally(e -> { if (e instanceof Reject r && r.key.equals("duplicate")) return false; throw new CompletionException(e); }));
    }

    /** Runs a player action once and answers on the main thread. */
    public <T> void act(Player p, String op, String kind, Function<Tx, T> f, Consumer<T> done) {
        IslandState s;
        try { s = own(p.getUniqueId()); } catch (Reject e) { fail(p, e); return; }
        change(p, s.id, op, kind, p.getUniqueId(), f, done);
    }
    public <T> void act(Player p, String kind, Function<Tx, T> f, Consumer<T> done) { act(p, UUID.randomUUID().toString(), kind, f, done); }
}
