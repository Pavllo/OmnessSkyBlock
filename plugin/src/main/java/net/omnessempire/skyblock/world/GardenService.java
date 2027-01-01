package net.omnessempire.skyblock.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Settings.Npc;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Plot;
import net.omnessempire.skyblock.data.IslandState.PlotState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Job;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.rules.FarmLayout.Edit;
import net.omnessempire.skyblock.rules.FarmLayout.Pos;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import net.omnessempire.skyblock.world.Templates.Template;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataType;

/** The shared garden: building it, farms, cottages, gardeners and growth of special crops. */
public final class GardenService {
    /** Highest layer a farm or an old farm can use. */
    public static final int FARM_TOP = 12;
    private final OmnessSkyBlock pl;
    private final Map<UUID, Set<UUID>> waiting = new HashMap<>();
    private final Map<String, BlockData> data = new HashMap<>();
    private final Map<String, List<Pos>> roots = new HashMap<>();
    private final NamespacedKey npcKey, gardenKey;
    private final Random random = new Random();
    /** Last failed job per island and plot, shown to administrators. */
    public final Map<String, String> failures = new HashMap<>();

    public GardenService(OmnessSkyBlock pl) {
        this.pl = pl;
        npcKey = new NamespacedKey(pl, "npc"); gardenKey = new NamespacedKey(pl, "garden");
    }

    public World world() { return pl.worlds.garden; }
    public int ox(IslandState s) { return pl.worlds.centerX(world(), s.grid); }
    public int oz(IslandState s) { return pl.worlds.centerZ(world(), s.grid); }
    public BlockData data(String state) { return data.computeIfAbsent(state, Bukkit::createBlockData); }
    public Location arrival(IslandState s) { return pl.worlds.at(world(), s, 0.5, 1, 14.5, 180); }

    // ------------------------------------------------------------------ entering

    public void enter(Player p) {
        try {
            if (!pl.cfg.on("garden")) throw new Reject("feature-off");
            IslandState s = pl.own(p.getUniqueId());
            if (!s.status.equals("READY")) throw new Reject("island-busy");
            if (!Perm.can(s, p.getUniqueId(), Perm.GARDEN_ENTER)) throw new Reject("no-permission");
            switch (s.garden) {
                case "NONE" -> { waiting.computeIfAbsent(s.id, k -> new HashSet<>()).add(p.getUniqueId()); provision(p); }
                case "BUILDING" -> { waiting.computeIfAbsent(s.id, k -> new HashSet<>()).add(p.getUniqueId()); progress(p, s); }
                default -> arrive(p, s);
            }
        } catch (Reject e) { pl.fail(p, e); }
    }

    private void progress(Player p, IslandState s) {
        Jobs.Task t = pl.jobs.task("garden:" + s.id);
        pl.say(p, "garden.progress", "percent", t == null ? 0 : t.percent());
    }

    private final Map<UUID, net.kyori.adventure.bossbar.BossBar> bars = new HashMap<>();
    /** Progress above the screen, for players who wait for the garden and for members inside while the rest is built. */
    public void showProgress() {
        Map<UUID, Jobs.Task> now = new HashMap<>();
        for (Jobs.Task t : pl.jobs.tasks()) {
            IslandState s = t.label.equals("GARDEN") ? pl.store.island(t.island) : null;
            if (s == null || s.garden.equals("READY")) continue;
            for (Player p : pl.members(s)) if (waiting.getOrDefault(s.id, Set.of()).contains(p.getUniqueId()) || pl.worlds.zone(p.getLocation()) == s && p.getWorld().equals(world())) now.put(p.getUniqueId(), t);
        }
        bars.entrySet().removeIf(e -> { if (now.containsKey(e.getKey())) return false; Player p = Bukkit.getPlayer(e.getKey()); if (p != null) p.hideBossBar(e.getValue()); return true; });
        now.forEach((u, t) -> {
            Player p = Bukkit.getPlayer(u);
            boolean first = pl.store.island(t.island).garden.equals("BUILDING");
            int n = first ? t.stagePercent() : t.percent();
            var bar = bars.computeIfAbsent(u, k -> net.kyori.adventure.bossbar.BossBar.bossBar(net.kyori.adventure.text.Component.empty(), 0, net.kyori.adventure.bossbar.BossBar.Color.YELLOW, net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS));
            bar.name(pl.line(p, first ? "garden.progress-enter" : "garden.progress", "percent", n)).progress(n / 100f);
            p.showBossBar(bar);
        });
    }

    private void arrive(Player p, IslandState s) { pl.islands.travel(p, arrival(s), s, false, () -> { pl.bar(p, "garden.arrived"); }); }

    public void toPlot(Player p, IslandState s, String plot) {
        if (s.garden.equals("NONE") || s.garden.equals("BUILDING") || s.garden.equals("STARTER") && !plot.equals(GardenGrid.STARTER)) { enter(p); return; }
        if (!pl.cfg.on("garden") || !Perm.can(s, p.getUniqueId(), Perm.GARDEN_ENTER)) { pl.fail(p, new Reject("no-permission")); return; }
        double[] e = GardenGrid.entrance(plot);
        pl.islands.travel(p, pl.worlds.at(world(), s, e[0], 1, e[1], (float) e[2]), s, false, () -> { });
    }

    /** The unfinished part of a new garden stays closed. */
    public boolean open(IslandState s, int lx, int lz) {
        return s.garden.equals("READY") || s.garden.equals("STARTER") && lx >= -52 && lx <= 51 && lz >= -156 && lz <= 51;
    }

    /** Players inside a plot that is being rebuilt are moved to its entrance. */
    private void clearPlot(IslandState s, String plot) {
        int x = ox(s) + GardenGrid.minX(plot), z = oz(s) + GardenGrid.minZ(plot);
        for (Player p : world().getPlayers()) {
            Location l = p.getLocation();
            if (l.getBlockX() < x || l.getBlockX() >= x + 100 || l.getBlockZ() < z || l.getBlockZ() >= z + 100) continue;
            double[] e = GardenGrid.entrance(plot);
            p.teleportAsync(pl.worlds.at(world(), s, e[0], 1, e[1], (float) e[2]));
        }
    }

    public void evacuate() {
        for (Player p : world().getPlayers()) { IslandState s = pl.store.ofPlayer(p.getUniqueId()); if (s != null && s.status.equals("READY")) pl.islands.home(p); else pl.islands.leaveWorlds(p); }
        for (Chunk c : world().getLoadedChunks()) for (Entity e : c.getEntities()) if (role(e) != null) e.remove();
    }

    // ------------------------------------------------------------------ first build

    private void provision(Player p) {
        if (!pl.jobs.hasRoom()) { pl.fail(p, new Reject("queue-full")); return; }
        pl.act(p, "garden", t -> {
            if (!t.s.garden.equals("NONE")) throw new Reject("duplicate");
            t.s.garden = "BUILDING";
            Job j = new Job("garden:" + t.s.id, t.s.id, "GARDEN", "base", null, "RESERVED", 0, "", t.now);
            t.job(j);
            return j;
        }, j -> { IslandState s = pl.store.island(j.island()); for (Player m : pl.members(s)) pl.say(m, "garden.building"); buildGarden(s, j, false); });
    }

    /**
     * A finished job stays PLACED until its blocks are surely on the disk: after a clean stop, or when a check after a
     * crash finds nothing to repair. A repaired build could be lost again by the next crash, so it is checked again.
     */
    private static String checked(boolean check, long changes) { return check && changes == 0 ? "DONE" : "PLACED"; }

    private Template load(String id) { try { return pl.templates.get(id); } catch (IOException e) { throw new Reject("template-broken"); } }

    /** The wheat template with all plants ripe, used once per garden. */
    private static Template ripe(Template t, FarmLayout f) {
        Schematic s = new Schematic(t.s().offX, t.s().offY, t.s().offZ, t.s().maxX(), t.s().maxY(), t.s().maxZ());
        f.build((x, y, z, st) -> s.set(x, y, z, st), true);
        try { return Templates.check("farms/" + f.id, s); } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private void buildGarden(IslandState s, Job j, boolean check) {
        int x = ox(s), y = pl.worlds.ground, z = oz(s);
        String crop = pl.cfg.starterCrop;
        boolean starter = s.garden.equals("BUILDING");
        CompletableFuture.supplyAsync(() -> {
            Template base = load("garden/base"), house = load("garden/cottages/" + s.skin);
            return new Template[]{base, house, starter ? ripe(load("farms/" + crop), FarmLayout.of(crop)) : null};
        }).whenComplete((t, e) -> pl.sync(() -> {
            if (e != null) { gardenFailed(s, j, e); return; }
            // Farm volumes above the soil belong to the farm jobs. Only untouched plots receive their meadow.
            Jobs.Filter f = (bx, by, bz, phase) -> {
                String p = GardenGrid.plotAt(bx, bz);
                if (p == null || p.equals(GardenGrid.HUB) || by < 0) return true;
                PlotState st = pl.store.island(s.id) == null ? PlotState.LOCKED : pl.store.island(s.id).plot(p).state();
                return !p.equals(GardenGrid.STARTER) && (st == PlotState.LOCKED || st == PlotState.EMPTY);
            };
            Jobs.Comparable2 near = (cx, cz) -> { int a = cx * 16 + 8 - x, b = cz * 16 + 8 - z; return a >= -64 && a < 64 && b >= -168 && b < 64 ? Math.hypot(a, b) : -1; };
            Jobs.Task task = pl.jobs.create(j.id(), s.id, "GARDEN");
            if (check) task.later();
            if (starter) {
                task.paste(world(), t[0], x, y, z, false, 0, true, f, near);
                task.paste(world(), t[1], x, y, z, false, 0, true, null, null);
                task.paste(world(), t[2], x - 50, y, z - 154, false, 0, true, null, null).stage();
                task.then(() -> pl.store.change(s.id, j.id() + ":starter", "garden-starter", null, tx -> {
                    tx.s.garden = "STARTER";
                    tx.s.plots.put(GardenGrid.STARTER, new Plot(PlotState.ACTIVE, crop, null, 1, null));
                    return tx.s;
                }).thenAccept(n -> pl.sync(() -> opened(n))));
            }
            task.paste(world(), t[0], x, y, z, false, 0, true, f, (cx, cz) -> near.rank(cx, cz) >= 0 && starter ? -1 : Math.hypot(cx * 16 + 8 - x, cz * 16 + 8 - z));
            if (check) task.paste(world(), t[1], x, y, z, true, 17, true, null, null);
            task.then(() -> pl.store.change(s.id, j.id() + ":ready:" + (check ? UUID.randomUUID() : ""), "garden-ready", null, tx -> { tx.s.garden = "READY"; tx.job(j.with(checked(check, task.changes))); return tx.s; }));
            pl.jobs.submit(task);
            task.done().whenComplete((v, x2) -> pl.sync(() -> {
                if (x2 != null) gardenFailed(s, j, x2);
                else if (!check) for (Player p : pl.members(pl.store.island(s.id))) pl.say(p, "garden.complete");
            }));
        }));
    }

    private void opened(IslandState s) {
        ensureNpcs(s);
        for (UUID u : waiting.getOrDefault(s.id, Set.of())) { Player p = Bukkit.getPlayer(u); if (p != null && s.members.containsKey(u)) arrive(p, s); }
        waiting.remove(s.id);
        for (Player p : pl.members(s)) pl.say(p, "garden.open", "command", "/garden");
    }

    private void gardenFailed(IslandState s, Job j, Throwable e) {
        failures.put(j.id(), String.valueOf(e));
        pl.getLogger().log(java.util.logging.Level.SEVERE, "Garden of island " + s.id + " is not finished. Use /osb retry " + j.id(), e);
        for (Player p : pl.members(pl.store.island(s.id))) pl.say(p, "garden.failed");
    }

    // ------------------------------------------------------------------ farms

    private Path snapshot(Job j) { return pl.dataPath("data/recovery/" + j.id().replaceAll("[^A-Za-z0-9-]", "_") + ".schem"); }

    /** Pays by reservation, then builds. The double click protection is the operation id of the confirmation. */
    public void build(Player p, String op, String plot, String crop, int revision, long coins, Runnable started) {
        if (!pl.jobs.hasRoom()) { pl.fail(p, new Reject("queue-full")); return; }
        String id = "farm:" + UUID.randomUUID();
        pl.act(p, op, "build", t -> Game.reserveBuild(t, pl.cfg, plot, crop, id, revision, coins), j -> { pl.say(p, "garden.farm-started", "crop", crop, "plot", plot); startFarm(j, p.getUniqueId()); started.run(); });
    }

    public void restoreStarter(Player p, String op) {
        String id = "farm:" + UUID.randomUUID();
        pl.act(p, op, "starter", t -> Game.restoreStarter(t, pl.cfg, id), j -> { pl.say(p, "garden.farm-started", "crop", j.detail(), "plot", j.target()); startFarm(j, p.getUniqueId()); });
    }

    private void startFarm(Job j, UUID actor) {
        IslandState s = pl.store.island(j.island());
        clearPlot(s, j.target());
        int x = ox(s) + GardenGrid.minX(j.target()), y = pl.worlds.ground, z = oz(s) + GardenGrid.minZ(j.target());
        Path snap = snapshot(j);
        pl.harvest.flush();
        CompletableFuture<Template> template = CompletableFuture.supplyAsync(() -> load("farms/" + j.detail()));
        CompletableFuture<?> before = Files.exists(snap) ? CompletableFuture.completedFuture(null)
                : pl.jobs.capture(world(), x, y, z, x + 99, y + FARM_TOP, z + 99).thenAcceptAsync(c -> write(c, snap));
        before.thenCombine(template, (a, t) -> t).whenComplete((t, e) -> pl.sync(() -> {
            if (e != null) { cancelFarm(j, e, actor); return; }
            Jobs.Task task = pl.jobs.create(j.id(), j.island(), "FARM");
            task.paste(world(), t, x, y, z, true, FARM_TOP, true, null, null);
            task.then(() -> pl.store.change(j.island(), j.id() + ":done", "build-done", actor, tx -> { Game.finishBuild(tx, j); return tx.s; }));
            pl.jobs.submit(task);
            task.done().whenComplete((v, x2) -> pl.sync(() -> {
                if (x2 != null) { cancelFarm(j, x2, actor); return; }
                deleteLater(snap);
                for (Player p : pl.members(pl.store.island(j.island()))) built(p, j);
            }));
        }));
    }

    private void built(Player p, Job j) {
        pl.report(p, "garden.built", j.coins(), 0, Game.decode(j.materials()), 0, 0, Map.of(), "crop", j.detail(), "plot", j.target());
        pl.sound(p, true);
    }

    private static void write(Schematic c, Path file) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream o = Files.newOutputStream(tmp)) { SpongeV3.write(c, "recovery", o); }
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private void deleteLater(Path f) { CompletableFuture.runAsync(() -> { try { Files.deleteIfExists(f); } catch (IOException ignored) { } }); }

    /** Puts the previous blocks back and releases the reservation once. */
    private void cancelFarm(Job j, Throwable why, UUID actor) {
        pl.getLogger().log(java.util.logging.Level.WARNING, "Farm job " + j.id() + " is rolled back", why);
        failures.put(j.id(), String.valueOf(why));
        IslandState s = pl.store.island(j.island());
        Path snap = snapshot(j);
        CompletableFuture<Template> old = CompletableFuture.supplyAsync(() -> {
            if (!Files.exists(snap)) return null;
            try (InputStream in = Files.newInputStream(snap)) { return Templates.check("recovery", SpongeV3.read(in)); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        old.whenComplete((t, e) -> pl.sync(() -> {
            if (e != null) { recovery(j, e); return; }
            Jobs.Task task = pl.jobs.create(j.id() + ":undo", j.island(), "FARM");
            if (t != null) task.paste(world(), t, ox(s) + GardenGrid.minX(j.target()), pl.worlds.ground, oz(s) + GardenGrid.minZ(j.target()), true, FARM_TOP, true, null, null);
            task.then(() -> pl.store.change(j.island(), j.id() + ":cancel", "build-cancel", null, tx -> { Game.cancelBuild(tx, j); return null; }));
            pl.jobs.submit(task);
            task.done().whenComplete((v, x) -> pl.sync(() -> {
                if (x != null) { recovery(j, x); return; }
                deleteLater(snap);
                Player p = actor == null ? null : Bukkit.getPlayer(actor);
                if (p == null) return;
                pl.say(p, "garden.farm-failed", "crop", j.detail(), "plot", j.target());
                if (j.coins() > 0) pl.say(p, "refund", "amount", j.coins(), "unit", new Unit("money", j.coins()));
                Game.decode(j.materials()).forEach((k, n) -> pl.say(p, "refund", "amount", n, "unit", new Unit(k, n)));
            }));
        }));
    }

    private void recovery(Job j, Throwable e) {
        pl.getLogger().log(java.util.logging.Level.SEVERE, "Plot " + j.target() + " of island " + j.island() + " needs recovery. Use /osb retry " + j.id(), e);
        pl.store.change(j.island(), "recovery:" + UUID.randomUUID(), "recovery", null, t -> { Plot p = t.s.plot(j.target()); if (j.id().equals(p.job())) t.s.plots.put(j.target(), new Plot(PlotState.RECOVERY, p.crop(), p.previous(), p.revision(), p.job())); return null; });
    }

    // ------------------------------------------------------------------ cottages

    private void moveFromCottage(IslandState s) {
        for (Player p : world().getPlayers()) {
            int x = p.getLocation().getBlockX() - ox(s), z = p.getLocation().getBlockZ() - oz(s);
            if (Math.abs(x) <= 10 && Math.abs(z) <= 9) p.teleportAsync(arrival(s));
        }
    }

    public void skin(Player p, String op, String id) {
        try { load("garden/cottages/" + id); } catch (Reject e) { pl.fail(p, e); return; }
        pl.act(p, op, "skin", t -> Game.skin(t, pl.cfg, id, "skin:" + UUID.randomUUID()), j -> startSkin(j, false));
    }

    private void startSkin(Job j, boolean check) {
        IslandState s = pl.store.island(j.island());
        moveFromCottage(s);
        Jobs.Task task = pl.jobs.create(j.id(), j.island(), "SKIN");
        if (check) task.later();
        try { task.then(() -> { moveFromCottage(s); return CompletableFuture.completedFuture(null); }).paste(world(), load("garden/cottages/" + (check ? s.skin : j.target())), ox(s), pl.worlds.ground, oz(s), true, 17, true, null, null); }
        catch (Reject e) { pl.getLogger().severe("Cottage template " + j.target() + " cannot be used"); return; }
        task.then(() -> pl.store.job(j.with(checked(check, task.changes))));
        pl.jobs.submit(task);
        task.done().whenComplete((v, e) -> pl.sync(() -> {
            if (e == null) { if (!check) for (Player p : pl.members(pl.store.island(j.island()))) { pl.say(p, "garden.skin-changed", "skin", "skin-" + j.target()); pl.sound(p, true); } return; }
            pl.getLogger().log(java.util.logging.Level.WARNING, "Cottage change " + j.id() + " is rolled back", e);
            pl.store.change(j.island(), j.id() + ":undo", "skin-undo", null, t -> { t.s.skin = j.detail(); t.job(j.with("CANCELLED")); return null; }).thenAccept(v2 -> pl.sync(() -> {
                Jobs.Task undo = pl.jobs.create(j.id() + ":undo", j.island(), "SKIN");
                undo.paste(world(), load("garden/cottages/" + j.detail()), ox(s), pl.worlds.ground, oz(s), true, 17, true, null, null);
                pl.jobs.submit(undo);
                for (Player p : pl.members(pl.store.island(j.island()))) pl.fail(p, new Reject("build-failed"));
            }));
        }));
    }

    /** Continues a stored job. check repeats a finished one whose chunks may not have been saved. */
    public void resume(Job j, boolean check) {
        IslandState s = pl.store.island(j.island());
        if (s == null || !s.status.equals("READY")) { pl.store.job(j.with("DONE")); return; }
        switch (j.kind()) {
            case "GARDEN" -> buildGarden(s, j, check);
            case "SKIN" -> startSkin(j, check);
            default -> {
                Plot p = s.plot(j.target());
                if (check) { if (p.state() == PlotState.ACTIVE && j.detail().equals(p.crop())) repairFarm(s, j.target()).whenComplete((v, e) -> { if (e == null) pl.store.job(j.with(checked(true, v))); else { failures.put(j.id(), String.valueOf(e)); pl.getLogger().log(java.util.logging.Level.SEVERE, "Farm check " + j.id() + " is not finished. Use /osb repair <player> " + j.target(), e); } }); else pl.store.job(j.with("DONE")); }
                else if (j.id().equals(p.job())) startFarm(j, null);
                else pl.store.job(j.with("DONE"));
            }
        }
    }

    /** Restores soil, water and supports of an active farm and replants only cells without their crop. */
    public CompletableFuture<Long> repairFarm(IslandState s, String plot) {
        String crop = s.plot(plot).crop();
        int x = ox(s) + GardenGrid.minX(plot), y = pl.worlds.ground, z = oz(s) + GardenGrid.minZ(plot);
        FarmLayout f = FarmLayout.of(crop);
        CompletableFuture<Long> done = new CompletableFuture<>();
        pl.jobs.capture(world(), x, y, z, x + 99, y + FARM_TOP, z + 99).thenCombineAsync(CompletableFuture.supplyAsync(() -> load("farms/" + crop)), (now, t) -> {
            // Living plants of this crop stay, everything else follows the plan, also what an earlier meadow or crop left behind.
            Set<String> plants = new HashSet<>(Set.of(crop + "_stem"));
            for (Pos r : roots(f)) { for (Edit e : f.young(r)) plants.add(Schematic.typeOf(e.state())); for (Edit e : f.mature(r)) plants.add(Schematic.typeOf(e.state())); }
            if (crop.equals("cactus")) plants.add("cactus_flower");
            plants.removeAll(Set.of("air", "water"));
            Set<Integer> keep = new HashSet<>();
            for (int k = 1; k <= FARM_TOP; k++) for (int cz = 0; cz < 100; cz++) for (int cx = 0; cx < 100; cx++) {
                String want = t.s().type(cx, k, cz);
                if (plants.contains(now.type(cx, k, cz)) && (want.equals("air") || want.equals("water") || plants.contains(want))) keep.add(cx | cz << 7 | k << 14);
            }
            return Map.entry(t, keep);
        }).whenComplete((r, e) -> pl.sync(() -> {
            if (e != null) { done.completeExceptionally(e); return; }
            Jobs.Task task = pl.jobs.create("repair:" + UUID.randomUUID(), s.id, "REPAIR").later();
            task.paste(world(), r.getKey(), x, y, z, true, FARM_TOP, true, (bx, by, bz, ph) -> by == 0 || !r.getValue().contains(bx | bz << 7 | by << 14), null);
            pl.jobs.submit(task);
            task.done().whenComplete((v, x2) -> { if (x2 != null) done.completeExceptionally(x2); else done.complete(task.changes); });
        }));
        return done;
    }

    public void repairBase(IslandState s) { resume(new Job("garden:" + s.id, s.id, "GARDEN", "base", null, "PLACED", 0, "", System.currentTimeMillis()), true); }

    // ------------------------------------------------------------------ gardeners

    public String role(Entity e) { return e instanceof Villager v ? v.getPersistentDataContainer().get(npcKey, PersistentDataType.STRING) : null; }

    public void ensureLoaded() {
        if (!pl.ready) return;
        for (IslandState s : pl.store.all()) if (s.garden.equals("STARTER") || s.garden.equals("READY")) ensureNpcs(s);
    }

    public void entitiesLoaded(Chunk c) {
        IslandState s = pl.store == null ? null : pl.worlds.zone(world(), c.getX() * 16 + 8, c.getZ() * 16 + 8);
        if (s != null && (s.garden.equals("STARTER") || s.garden.equals("READY"))) ensureNpcs(s);
        else if (pl.ready) for (Entity e : c.getEntities()) if (role(e) != null) e.remove();
    }

    /** Creates only missing gardeners and removes only own duplicates, and never loads a chunk for that. */
    public void ensureNpcs(IslandState s) {
        boolean on = pl.cfg.on("garden") && pl.cfg.on("garden-npcs");
        for (Npc n : pl.cfg.npcs.values()) {
            Location l = pl.worlds.at(world(), s, n.x() + 0.5, 1, n.z() + 0.5, n.x() < 0 ? -90 : 90);
            if (!world().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            Chunk c = l.getChunk();
            if (!c.isEntitiesLoaded()) continue;
            Villager keep = null;
            for (Entity e : c.getEntities()) if (n.id().equals(role(e))) {
                if (keep == null && on && n.enabled() && s.id.toString().equals(e.getPersistentDataContainer().get(gardenKey, PersistentDataType.STRING))) keep = (Villager) e; else e.remove();
            }
            if (!on || !n.enabled()) continue;
            if (keep == null) keep = world().spawn(l, Villager.class, CreatureSpawnEvent.SpawnReason.CUSTOM, v -> {
                v.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, n.id());
                v.getPersistentDataContainer().set(gardenKey, PersistentDataType.STRING, s.id.toString());
            });
            keep.setAI(false); keep.setInvulnerable(true); keep.setSilent(true); keep.setCollidable(false); keep.setPersistent(true); keep.setCanPickupItems(false); keep.setRemoveWhenFarAway(false); keep.setGravity(false);
            keep.setVillagerType(Villager.Type.PLAINS);
            keep.setProfession(switch (n.role()) { case "ORDERS" -> Villager.Profession.BUTCHER; case "PROGRESS" -> Villager.Profession.FARMER; case "BUILDER" -> Villager.Profession.MASON; default -> Villager.Profession.SHEPHERD; });
            keep.setVillagerLevel(5);
            keep.setRecipes(List.of());
            keep.customName(pl.msg.line(pl.cfg.defaultLang, "npc." + n.role().toLowerCase(java.util.Locale.ROOT), "name", Character.toUpperCase(n.id().charAt(0)) + n.id().substring(1)));
            keep.setCustomNameVisible(true);
            if (keep.getLocation().distanceSquared(l) > 0.01) keep.teleport(l);
        }
    }

    public int npcCount(IslandState s) { return (int) world().getEntitiesByClass(Villager.class).stream().filter(v -> s.id.toString().equals(v.getPersistentDataContainer().get(gardenKey, PersistentDataType.STRING))).count(); }

    // ------------------------------------------------------------------ growth

    public List<Pos> roots(FarmLayout f) { synchronized (roots) { return roots.computeIfAbsent(f.id, k -> f.roots()); } }

    public FarmLayout.Blocks blocks(int x, int z) { World w = world(); int y = pl.worlds.ground; return (bx, by, bz) -> w.getBlockAt(x + bx, y + by, z + bz).getBlockData().getAsString(); }

    public void apply(int x, int z, List<Edit> l) {
        for (Edit e : l) world().getBlockAt(x + e.x(), pl.worlds.ground + e.y(), z + e.z()).setBlockData(data(e.state()), false);
    }

    /** What a garden block belongs to. */
    public record Spot(IslandState s, String plot, Plot state, FarmLayout layout, int x, int y, int z) {}

    public Spot spot(Block b) {
        IslandState s = pl.store == null ? null : pl.worlds.zone(world(), b.getX(), b.getZ());
        if (s == null) return null;
        int lx = b.getX() - ox(s), lz = b.getZ() - oz(s);
        String p = GardenGrid.plotAt(lx, lz);
        if (p == null || p.equals(GardenGrid.HUB)) return null;
        Plot st = s.plot(p);
        return new Spot(s, p, st, st.state() == PlotState.ACTIVE ? FarmLayout.of(st.crop()) : null, lx - GardenGrid.minX(p), b.getY() - pl.worlds.ground, lz - GardenGrid.minZ(p));
    }

    /** Natural growth is accepted only where the plan of an active farm expects it. */
    public boolean growthAllowed(Block b, String type) {
        Spot a = spot(b);
        return a != null && a.layout != null && !pl.frozen && a.layout.allowsGrowth(a.x, a.y, a.z, type);
    }

    /** Crops without natural regrowth ripen by a bounded random sample in loaded chunks near players. */
    private void ripenManaged() {
        Set<UUID> done = new HashSet<>();
        for (Player p : world().getPlayers()) {
            IslandState s = pl.worlds.zone(p.getLocation());
            if (s == null || !done.add(s.id)) continue;
            int x0 = ox(s), z0 = oz(s);
            for (var e : s.plots.entrySet()) {
                if (e.getValue().state() != PlotState.ACTIVE) continue;
                FarmLayout f = FarmLayout.of(e.getValue().crop());
                if (f == null || !f.managedGrowth()) continue;
                List<Pos> l = roots(f);
                int n = Math.min(200, Math.max(1, l.size() / pl.cfg.regrowSeconds)), x = x0 + GardenGrid.minX(e.getKey()), z = z0 + GardenGrid.minZ(e.getKey());
                FarmLayout.Blocks b = blocks(x, z);
                for (int i = 0; i < n; i++) {
                    Pos r = l.get(random.nextInt(l.size()));
                    if (!world().isChunkLoaded(x + r.x() >> 4, z + r.z() >> 4)) continue;
                    if (!pl.cfg.on("garden-auto-replant") && f.bare(r) != null && Schematic.isAir(b.get(r.x(), r.y(), r.z()))) continue;
                    apply(x, z, f.regrow(b, r));
                }
            }
        }
    }

    public void second() { if (pl.cfg.on("garden") && !pl.frozen) ripenManaged(); }
    public void shutdown() { waiting.clear(); }
}
