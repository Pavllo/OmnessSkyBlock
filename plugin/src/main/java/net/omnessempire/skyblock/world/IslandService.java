package net.omnessempire.skyblock.world;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.data.Store.Job;
import net.omnessempire.skyblock.data.Store.PlayerRow;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import net.omnessempire.skyblock.world.Templates.Anchor;
import net.omnessempire.skyblock.world.Templates.Template;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Creating, visiting and removing islands, plus everything that depends on who belongs to one. */
public final class IslandService {
    private record Invite(UUID island, UUID from, long until) {}
    private record Code(String kind, String code, UUID island, long until, String type) {}
    private final OmnessSkyBlock pl;
    private final Set<UUID> creating = new HashSet<>();
    private final Map<UUID, Map<UUID, Invite>> invites = new HashMap<>();
    private final Map<UUID, Invite> transfers = new HashMap<>();
    private final Map<UUID, Code> codes = new HashMap<>();
    private final Map<UUID, UUID> shown = new HashMap<>();
    private final Map<UUID, long[]> falls = new HashMap<>();
    /** Islands counting down to removal. */
    private final Map<UUID, Long> deleting = new HashMap<>();
    private final Set<UUID> clearing = new HashSet<>();
    private final Map<UUID, String> recreate = new HashMap<>();

    public IslandService(OmnessSkyBlock pl) { this.pl = pl; }

    // ------------------------------------------------------------------ creation

    public void create(Player p, String type) {
        UUID u = p.getUniqueId();
        try {
            if (!pl.ready || !pl.store.available()) throw new Reject("storage");
            if (pl.frozen) throw new Reject("maintenance");
            if (!pl.cfg.templates.getOrDefault(type, false)) throw new Reject("feature-off");
            if (pl.store.ofPlayer(u) != null) throw new Reject("already-has-island");
            if (!pl.jobs.hasRoom()) throw new Reject("queue-full");
            pl.templates.get("islands/" + type); pl.templates.anchor(type);
        } catch (Reject e) { pl.fail(p, e); return; }
        catch (IOException e) { pl.getLogger().severe("Island template " + type + ": " + e.getMessage()); pl.fail(p, new Reject("template-broken")); return; }
        if (!creating.add(u)) return;
        pl.say(p, "island.creating");
        IslandState s = new IslandState();
        s.id = UUID.randomUUID(); s.owner = u; s.name = p.getName(); s.type = type;
        Job j = new Job("island:" + s.id, s.id, "ISLAND", type, null, "RESERVED", 0, "", System.currentTimeMillis());
        pl.store.lastHistory(u, "create").thenCompose(last -> {
            long wait = recreateWait(last);
            if (wait > 0) throw new Reject("recreate", "minutes", Math.ceilDiv(wait, 60_000L));
            return pl.store.create("create:" + s.id, s, t -> { Game.setup(t, pl.cfg, p.getName()); t.job(j); });
        }).whenComplete((v, e) -> pl.sync(() -> {
            if (e == null) { build(v, j, false); return; }
            if (!(OmnessSkyBlock.cause(e) instanceof Store.Unavailable)) { creating.remove(u); pl.fail(p, e); return; }
            // The island may have been stored although the answer was lost. Then its building goes on after the outage.
            pl.unsure(p);
            pl.insist(() -> pl.store.known("create:" + s.id)).thenAccept(kept -> pl.sync(() -> { if (kept) build(pl.store.island(s.id), j, false); else creating.remove(u); }));
        }));
    }

    private void build(IslandState s, Job j, boolean onlyLost) {
        World w = pl.worlds.islands;
        int x = pl.worlds.centerX(w, s.grid), y = pl.worlds.islandGround, z = pl.worlds.centerZ(w, s.grid);
        Template t; Anchor a;
        try { t = pl.templates.get("islands/" + j.target()); a = pl.templates.anchor(j.target()); }
        catch (IOException e) { pl.getLogger().severe("Island template " + j.target() + ": " + e.getMessage()); rollback(s, j, new Reject("template-broken")); return; }
        Jobs.Task task = pl.jobs.create(j.id(), s.id, "ISLAND");
        if (onlyLost) {
            // After a crash a finished island is repaired only where a whole chunk never reached the disk.
            CompletableFuture<Schematic> now = pl.jobs.capture(w, x + t.s().offX, y + t.s().offY, z + t.s().offZ, x + t.s().maxX(), y + t.s().maxY(), z + t.s().maxZ());
            now.whenComplete((c, e) -> pl.sync(() -> {
                if (e != null) { pl.getLogger().warning("Island " + s.id + " could not be checked: " + e); return; }
                Set<Long> lost = lostChunks(t.s(), c, x, z);
                if (lost.isEmpty()) { pl.store.job(j.with("DONE")); return; }
                pl.getLogger().warning("Island " + s.id + ": restoring " + lost.size() + " chunks that were not saved before the crash");
                task.later().paste(w, t, x, y, z, false, 0, true, null, (cx, cz) -> lost.contains(key(cx, cz)) ? 1 : -1);
                if (lost.contains(key(x + a.chestX() >> 4, z + a.chestZ() >> 4))) task.then(() -> { fillChest(w, x + a.chestX(), y + a.chestY(), z + a.chestZ()); return CompletableFuture.completedFuture(null); });
                // The job stays PLACED, so a second crash before the next save is noticed too.
                pl.jobs.submit(task);
            }));
            return;
        }
        task.paste(w, t, x, y, z, false, 0, true, null, null).store(() -> {
            fillChest(w, x + a.chestX(), y + a.chestY(), z + a.chestZ());
            long worth = 0;
            for (short b : t.s().blocks) worth += pl.cfg.worth.getOrDefault(t.data()[b].getMaterial().name(), 0L);
            long base = worth;
            return pl.settle(s.id, j.id() + ":ready", "island-ready", null, tx -> {
                tx.s.status = "READY";
                tx.s.counters.put("worth.base", base);
                tx.history("create");
                tx.job(j.with("PLACED"));
            });
        });
        pl.jobs.submit(task);
        task.done().whenComplete((v, e) -> pl.sync(() -> {
            creating.remove(s.owner);
            if (e != null) { rollback(s, j, e); return; }
            Player p = Bukkit.getPlayer(s.owner);
            if (p == null) return;
            pl.say(p, "island.ready", "command", "/is");
            pl.sound(p, true);
            home(p);
        }));
    }

    private static long key(int cx, int cz) { return (long) cx << 32 | cz & 0xffffffffL; }

    private static Set<Long> lostChunks(Schematic want, Schematic is, int ox, int oz) {
        Map<Long, int[]> n = new HashMap<>();
        for (int y = 0; y < want.height; y++) for (int z = 0; z < want.length; z++) for (int x = 0; x < want.width; x++) {
            int i = x + z * want.width + y * want.width * want.length;
            int[] c = n.computeIfAbsent(key(x + want.offX + ox >> 4, z + want.offZ + oz >> 4), k -> new int[2]);
            if (!Schematic.isAir(want.palette.get(want.blocks[i]))) c[0]++;
            if (!Schematic.isAir(is.palette.get(is.blocks[i]))) c[1]++;
        }
        Set<Long> l = new HashSet<>();
        n.forEach((k, c) -> { if (c[0] > 0 && c[1] == 0) l.add(k); });
        return l;
    }

    private void fillChest(World w, int x, int y, int z) {
        if (!(w.getBlockAt(x, y, z).getState() instanceof Chest c)) throw new IllegalStateException("The starter chest is missing at " + x + "," + y + "," + z);
        c.getBlockInventory().clear();
        pl.cfg.starterItems.forEach((k, n) -> c.getBlockInventory().addItem(new ItemStack(Material.valueOf(k), n.intValue())));
    }

    /** Failed creation: nothing stays behind, the location is reused only after it was cleaned. */
    private void rollback(IslandState s, Job j, Throwable e) {
        creating.remove(s.owner);
        pl.getLogger().warning("Island " + s.id + " could not be built: " + e);
        Player p = Bukkit.getPlayer(s.owner);
        if (p != null) pl.fail(p, e instanceof Reject ? e : new Reject("build-failed"));
        clear(s, j);
    }

    // ------------------------------------------------------------------ removal

    private void clear(IslandState s, Job j) {
        if (!clearing.add(s.id)) return;
        int r = pl.cfg.maxRadius;
        List<Jobs.Task> l = new ArrayList<>();
        for (World w : new World[]{pl.worlds.islands, pl.worlds.garden, pl.worlds.nether, pl.worlds.end}) {
            if (w == null || w.equals(pl.worlds.garden) && s.garden.equals("NONE")) continue;
            for (Player p : w.getPlayers()) if (s.equals(pl.worlds.cellOwner(w, p.getLocation().getBlockX(), p.getLocation().getBlockZ())) || same(s, w, p)) leaveWorlds(p);
            int radius = w.equals(pl.worlds.garden) ? 161 : r;
            l.add(pl.jobs.clear("clear:" + w.getName() + ":" + s.id, s.id, w, pl.worlds.centerX(w, s.grid), pl.worlds.centerZ(w, s.grid), radius, c -> {
                for (Entity e : c.getEntities()) if (!(e instanceof Player)) e.remove();
                c.getPersistentDataContainer().getKeys().stream().filter(k -> k.getNamespace().equals("omnessskyblock")).toList().forEach(c.getPersistentDataContainer()::remove);
            }));
        }
        l.forEach(pl.jobs::submit);
        CompletableFuture.allOf(l.stream().map(Jobs.Task::done).toArray(CompletableFuture[]::new))
                .thenCompose(v -> pl.store.island(s.id) == null ? CompletableFuture.completedFuture(null) : pl.settle(s.id, "delete:" + s.id, "delete", null, t -> { t.deleteIsland(); t.job(j.with("DONE")); }))
                .thenCompose(v -> pl.insist(() -> pl.store.freeLocation(s.grid)))
                .whenComplete((v, e) -> pl.sync(() -> {
                    clearing.remove(s.id); deleting.remove(s.id);
                    if (e != null) { pl.getLogger().log(java.util.logging.Level.SEVERE, "Island " + s.id + " could not be removed, the location stays reserved", e); return; }
                    pl.getLogger().info("Island " + s.id + " removed, location " + s.grid + " is free");
                    String type = recreate.remove(s.owner);
                    Player p = Bukkit.getPlayer(s.owner);
                    if (p != null && type != null) create(p, type);
                }));
    }

    private boolean same(IslandState s, World w, Player p) { IslandState o = pl.worlds.cellOwner(w, p.getLocation().getBlockX(), p.getLocation().getBlockZ()); return o != null && o.id.equals(s.id); }

    /** First step of disband or reset: a short lived code must be typed. */
    public void askCode(Player p, String kind, String type) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            if (!s.owner.equals(p.getUniqueId())) throw new Reject("no-permission");
            if (kind.equals("reset") && !pl.cfg.on("reset")) throw new Reject("feature-off");
            calm(s);
            // A new island has a waiting time. It is checked before anything is deleted, not after.
            pl.store.lastHistory(p.getUniqueId(), "create").whenComplete((last, e) -> pl.sync(() -> {
                if (e != null) { pl.fail(p, e); return; }
                long wait = kind.equals("reset") ? recreateWait(last) : 0;
                if (wait > 0) pl.fail(p, new Reject("recreate", "minutes", Math.ceilDiv(wait, 60_000L))); else giveCode(p, kind, type, s);
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** No removal and no new owner while the team fights or blocks of the island are being changed. */
    private void calm(IslandState s) {
        if (pl.dungeons.ofIsland(s.id) != null) throw new Reject("dungeon-running");
        if (pl.jobs.busy(s.id)) throw new Reject("island-busy");
    }

    private long recreateWait(long last) { return last <= 0 ? 0 : Math.max(0, last + pl.cfg.recreateHours * 3_600_000L - System.currentTimeMillis()); }

    private void giveCode(Player p, String kind, String type, IslandState s) {
        String code = String.valueOf(1000 + new java.security.SecureRandom().nextInt(9000));
        codes.put(p.getUniqueId(), new Code(kind, code, s.id, System.currentTimeMillis() + 60_000, type));
        if (kind.equals("reset")) pl.say(p, "island.reset-preview", "amount", s.coins, "count", s.unlocks.size(), "total", s.spawnerUnits(), "number", s.cubes.size());
        pl.say(p, "island.code", "code", code, "command", "/is confirm " + code, "seconds", 60L);
    }

    public void confirmCode(Player p, String code) {
        Code c = codes.remove(p.getUniqueId());
        if (c == null || c.until < System.currentTimeMillis() || !c.code.equals(code)) { pl.fail(p, new Reject("code-wrong")); return; }
        try { IslandState s = pl.store.island(c.island); if (s != null) calm(s); } catch (Reject e) { pl.fail(p, e); return; }
        long at = System.currentTimeMillis() + pl.cfg.deleteDelay * 1000L;
        pl.change(p, c.island, "disband:" + UUID.randomUUID(), c.kind, p.getUniqueId(), t -> {
            if (!t.s.owner.equals(t.actor)) throw new Reject("no-permission");
            if (t.s.plots.values().stream().anyMatch(x -> x.state() == IslandState.PlotState.BUILDING) || t.s.garden.equals("BUILDING") || t.s.garden.equals("STARTER")) throw new Reject("island-busy");
            t.s.status = "DELETING";
            t.s.counters.put("delete.at", at);
            t.history(c.kind);
            t.job(new Job("delete:" + t.s.id, t.s.id, "DELETE", c.kind, c.type, "RESERVED", 0, "", t.now));
            return t.s;
        }, s -> {
            deleting.put(s.id, at);
            if (c.kind.equals("reset")) recreate.put(s.owner, c.type);
            for (Player m : pl.members(s)) pl.say(m, "island.deleting", "seconds", (long) pl.cfg.deleteDelay, "command", "/is cancel");
        });
    }

    public void cancelDelete(Player p) {
        IslandState s = pl.store == null ? null : pl.store.ofPlayer(p.getUniqueId());
        if (s == null || !s.owner.equals(p.getUniqueId()) || deleting.getOrDefault(s.id, Long.MAX_VALUE) == Long.MAX_VALUE) { pl.fail(p, new Reject("nothing-to-cancel")); return; }
        deleting.remove(s.id); recreate.remove(s.owner);
        pl.settle(s.id, "cancel:" + UUID.randomUUID(), "cancel-delete", null, t -> { t.s.status = "READY"; t.s.counters.remove("delete.at"); t.job(new Job("delete:" + t.s.id, t.s.id, "DELETE", "cancel", null, "CANCELLED", 0, "", t.now)); })
                .whenComplete((v, e) -> pl.sync(() -> { if (e != null) pl.fail(p, e); else pl.say(p, "island.delete-cancelled"); }));
    }

    /** Safety copy of the building zone and all rows, then removal. */
    private void removeNow(IslandState s) {
        int r = Game.radius(s, pl.cfg), x = pl.worlds.centerX(pl.worlds.islands, s.grid), z = pl.worlds.centerZ(pl.worlds.islands, s.grid);
        Job j = new Job("delete:" + s.id, s.id, "DELETE", "delete", null, "RESERVED", 0, "", System.currentTimeMillis());
        for (Player p : pl.members(s)) { pl.menus.close(p); leaveWorlds(p); }
        Path dir = pl.dataPath("backups/islands");
        String name = s.id + "-" + System.currentTimeMillis();
        pl.jobs.capture(pl.worlds.islands, x - r, Math.max(pl.worlds.islands.getMinHeight(), pl.worlds.islandGround - 60), z - r, x + r, pl.worlds.islandGround + 90, z + r).thenAcceptAsync(c -> {
            try {
                Files.createDirectories(dir);
                try (OutputStream o = Files.newOutputStream(dir.resolve(name + ".schem"))) { SpongeV3.write(c, "island " + s.id, o); }
                StringBuilder b = new StringBuilder();
                s.rows().forEach((t, rows) -> rows.forEach((k, v) -> b.append(t.sql()).append('\t').append(k).append('\t').append(v).append('\n')));
                Files.writeString(dir.resolve(name + ".rows.txt"), b);
            } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        }).whenComplete((v, e) -> pl.sync(() -> {
            if (e != null) { pl.getLogger().log(java.util.logging.Level.SEVERE, "Safety copy of island " + s.id + " failed, nothing was removed", e); return; }
            clear(s, j);
        }));
    }

    public void resume(Job j, boolean check) {
        IslandState s = pl.store.island(j.island());
        if (s == null) { pl.store.job(j.with("DONE")); return; }
        if (j.kind().equals("DELETE")) {
            if (s.status.equals("DELETING")) { deleting.put(s.id, s.counters.getOrDefault("delete.at", 0L)); if (j.target().equals("reset")) recreate.put(s.owner, j.detail()); }
            else pl.store.job(j.with("DONE"));
        } else { if (!check) creating.add(s.owner); build(s, j, check); }
    }

    // ------------------------------------------------------------------ travel

    public Location spawn(IslandState s) {
        try { Anchor a = pl.templates.anchor(s.type); return pl.worlds.at(pl.worlds.islands, s, a.x(), a.y(), a.z(), a.yaw()); }
        catch (IOException e) { return pl.worlds.at(pl.worlds.islands, s, 0.5, 1, 2.5, 180); }
    }

    public void home(Player p) {
        IslandState s;
        try { s = pl.own(p.getUniqueId()); if (s.status.equals("BUILDING") || clearing.contains(s.id)) throw new Reject("island-busy"); } catch (Reject e) { pl.fail(p, e); return; }
        Location l = s.homeSet ? pl.worlds.at(pl.worlds.islands, s, s.homeX, s.homeY, s.homeZ, s.homeYaw) : spawn(s);
        l.setPitch(s.homePitch);
        travel(p, l, s, true, () -> pl.bar(p, "island.home"));
    }

    /** Loads the target, looks for a safe spot and teleports. A lost home is replaced with a small worthless platform. */
    public void travel(Player p, Location l, IslandState s, boolean rescue, Runnable done) {
        l.getWorld().getChunkAtAsync(l.getBlockX() >> 4, l.getBlockZ() >> 4, true).whenComplete((c, e) -> pl.sync(() -> {
            if (e != null || !p.isOnline()) return;
            Location safe = pl.worlds.safe(l, s);
            if (safe == null && rescue) {
                Location sp = l.getWorld().equals(pl.worlds.islands) ? spawn(s) : l;
                sp.getWorld().getChunkAt(sp);
                safe = pl.worlds.safe(sp, s);
                if (safe == null) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { Block b = sp.getBlock().getRelative(dx, -1, dz); if (b.getType().isAir() || b.isLiquid()) b.setType(Material.GLASS, false); }
                    safe = pl.worlds.safe(sp, s);
                }
            }
            if (safe == null) { pl.fail(p, new Reject("unsafe")); return; }
            p.setFallDistance(0);
            p.teleportAsync(safe).thenAccept(ok -> { if (ok) pl.sync(() -> { p.setFallDistance(0); border(p, p.getLocation()); done.run(); }); });
        }));
    }

    public void leaveWorlds(Player p) { p.setFallDistance(0); p.teleportAsync(Bukkit.getWorlds().getFirst().getSpawnLocation().toCenterLocation()); }

    public boolean mayVisit(Player p, IslandState s) {
        if (s.members.containsKey(p.getUniqueId())) return true;
        return s.status.equals("READY") && pl.cfg.on("visits") && !s.locked && !s.bans.containsKey(p.getUniqueId());
    }

    public void visit(Player p, IslandState s, String warp) {
        try {
            if (s == null) throw new Reject("island-unknown");
            boolean member = s.members.containsKey(p.getUniqueId());
            if (!member && !pl.cfg.on("visits")) throw new Reject("feature-off");
            if (s.bans.containsKey(p.getUniqueId())) throw new Reject("banned-here");
            if (!mayVisit(p, s)) throw new Reject("island-locked");
            Location l = spawn(s);
            if (warp != null) {
                if (!pl.cfg.on("warps")) throw new Reject("feature-off");
                IslandState.Warp w = s.warps.get(warp);
                if (w == null || !member && !w.open()) throw new Reject("warp-unknown");
                l = pl.worlds.at(pl.worlds.islands, s, w.x(), w.y(), w.z(), w.yaw());
                l.setPitch(w.pitch());
            }
            travel(p, l, s, false, () -> pl.say(p, "island.visiting", "island", new net.omnessempire.skyblock.msg.Messages.Raw(s.name)));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Position relative to the island centre, only on solid ground inside the own border. */
    private double[] relative(Player p, IslandState s) {
        Location l = p.getLocation();
        IslandState z = pl.worlds.islands.equals(l.getWorld()) ? pl.worlds.zone(l) : null;
        if (z == null || !z.id.equals(s.id)) throw new Reject("not-here");
        if (!Worlds.standable(l.getBlock())) throw new Reject("unsafe");
        return new double[]{l.getX() - pl.worlds.centerX(l.getWorld(), s.grid), l.getY() - pl.worlds.islandGround, l.getZ() - pl.worlds.centerZ(l.getWorld(), s.grid)};
    }

    public void setHome(Player p) {
        try {
            double[] r = relative(p, pl.own(p.getUniqueId()));
            float yaw = p.getLocation().getYaw(), pitch = p.getLocation().getPitch();
            pl.act(p, "sethome", t -> { Game.need(t, Perm.SETHOME); t.s.homeX = r[0]; t.s.homeY = r[1]; t.s.homeZ = r[2]; t.s.homeYaw = yaw; t.s.homePitch = pitch; t.s.homeSet = true; return null; }, v -> pl.say(p, "island.home-set"));
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void setWarp(Player p, String name, boolean open) {
        try {
            if (!pl.cfg.on("warps")) throw new Reject("feature-off");
            if (!name.matches("[a-zA-Z0-9_-]{1,16}")) throw new Reject("bad-name");
            double[] r = relative(p, pl.own(p.getUniqueId()));
            float yaw = p.getLocation().getYaw(), pitch = p.getLocation().getPitch();
            pl.act(p, "setwarp", t -> {
                Game.need(t, Perm.WARPS);
                if (t.s.warps.size() >= 10 && !t.s.warps.containsKey(name)) throw new Reject("warps-full");
                t.s.warps.put(name, new IslandState.Warp(r[0], r[1], r[2], yaw, pitch, open));
                return null;
            }, v -> pl.say(p, "island.warp-set", "warp", new net.omnessempire.skyblock.msg.Messages.Raw(name)));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Entry into an optional dimension, mapped to the same island. */
    public void dimension(Player p, World w) {
        try {
            if (w == null) throw new Reject("feature-off");
            IslandState s = pl.own(p.getUniqueId());
            Location l = pl.worlds.at(w, s, 0.5, 1, 0.5, 180);
            w.getChunkAtAsync(l.getBlockX() >> 4, l.getBlockZ() >> 4, true).thenAccept(c -> pl.sync(() -> {
                Material m = w.equals(pl.worlds.nether) ? Material.POLISHED_BLACKSTONE : Material.END_STONE_BRICKS;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) { Block b = l.getBlock().getRelative(dx, -1, dz); if (b.getType().isAir() || b.isLiquid()) b.setType(m, false); }
                travel(p, l, s, true, () -> { });
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Falling into the void. More than three rescues in ten seconds end in the main world. */
    public void rescue(Player p) {
        long now = System.currentTimeMillis();
        long[] f = falls.computeIfAbsent(p.getUniqueId(), k -> new long[2]);
        if (now - f[0] > 10_000) { f[0] = now; f[1] = 0; }
        p.setFallDistance(0);
        p.setVelocity(new org.bukkit.util.Vector());
        IslandState own = pl.store == null ? null : pl.store.ofPlayer(p.getUniqueId());
        if (++f[1] > 3 || own == null || !own.status.equals("READY")) { leaveWorlds(p); return; }
        if (p.getWorld().equals(pl.worlds.garden)) pl.garden.enter(p); else home(p);
    }

    // ------------------------------------------------------------------ team requests

    public void invite(Player from, Player to) {
        try {
            IslandState s = pl.own(from.getUniqueId());
            if (!pl.cfg.on("teams")) throw new Reject("feature-off");
            if (!Perm.can(s, from.getUniqueId(), Perm.INVITE)) throw new Reject("no-permission");
            if (s.bans.containsKey(to.getUniqueId())) throw new Reject("banned");
            if (pl.store.ofPlayer(to.getUniqueId()) != null) throw new Reject("already-member");
            if (s.members.size() >= Game.teamLimit(s, pl.cfg)) throw new Reject("team-full");
            invites.computeIfAbsent(to.getUniqueId(), k -> new HashMap<>()).put(s.id, new Invite(s.id, from.getUniqueId(), System.currentTimeMillis() + 120_000));
            pl.say(from, "members.invited", "player", to.getName(), "seconds", 120L);
            pl.say(to, "members.invitation", "player", from.getName(), "command", "/is accept " + from.getName(), "seconds", 120L);
        } catch (Reject e) { pl.fail(from, e); }
    }

    private Invite invite(Player p, String from) {
        Map<UUID, Invite> m = invites.getOrDefault(p.getUniqueId(), new HashMap<>());
        m.values().removeIf(i -> i.until < System.currentTimeMillis());
        return m.values().stream().filter(i -> { IslandState s = pl.store.island(i.island); return s != null && (from == null || s.members.containsKey(i.from) && s.members.get(i.from).name().equalsIgnoreCase(from) || s.name.equalsIgnoreCase(from)); })
                .max(java.util.Comparator.comparingLong(Invite::until)).orElseThrow(() -> new Reject("invite-invalid"));
    }

    public List<String> invitations(Player p) { return invites.getOrDefault(p.getUniqueId(), Map.of()).values().stream().map(i -> pl.store.player(i.from).name()).toList(); }

    public void accept(Player p, String from) {
        try {
            if (!pl.ready) throw new Reject("storage");
            Invite i = invite(p, from);
            if (pl.store.ofPlayer(p.getUniqueId()) != null) throw new Reject("already-has-island");
            invites.remove(p.getUniqueId());
            pl.change(p, i.island, "join:" + UUID.randomUUID(), "join", null, t -> {
                if (!t.s.status.equals("READY")) throw new Reject("island-busy");
                if (pl.store.ofPlayer(p.getUniqueId()) != null) throw new Reject("already-has-island");
                Game.join(t, pl.cfg, i.from, p.getUniqueId(), p.getName());
                return t.s;
            }, s -> {
                for (Player m : pl.members(s)) pl.say(m, "members.joined", "player", p.getName());
                home(p);
            });
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void decline(Player p, String from) {
        try { Invite i = invite(p, from); invites.get(p.getUniqueId()).remove(i.island); pl.say(p, "members.declined"); } catch (Reject e) { pl.fail(p, e); }
    }

    public void offerTransfer(Player from, UUID to) {
        try {
            IslandState s = pl.own(from.getUniqueId());
            if (!s.owner.equals(from.getUniqueId())) throw new Reject("no-permission");
            if (s.role(to) == null || to.equals(s.owner)) throw new Reject("not-member");
            if (pl.dungeons.ofIsland(s.id) != null) throw new Reject("dungeon-running");
            Player p = Bukkit.getPlayer(to);
            if (p == null) throw new Reject("player-offline");
            transfers.put(to, new Invite(s.id, from.getUniqueId(), System.currentTimeMillis() + 120_000));
            pl.say(from, "members.transfer-sent", "player", p.getName(), "seconds", 120L);
            pl.say(p, "members.transfer-offer", "player", from.getName(), "command", "/is transfer accept", "seconds", 120L);
        } catch (Reject e) { pl.fail(from, e); }
    }

    public void acceptTransfer(Player p) {
        Invite i = transfers.remove(p.getUniqueId());
        if (i == null || i.until < System.currentTimeMillis()) { pl.fail(p, new Reject("invite-invalid")); return; }
        if (pl.dungeons.ofIsland(i.island) != null) { pl.fail(p, new Reject("dungeon-running")); return; }
        pl.act(p, "transfer", t -> { if (!t.s.id.equals(i.island)) throw new Reject("invite-invalid"); Game.transfer(t, i.from, p.getUniqueId()); return t.s; },
                s -> { for (Player m : pl.members(s)) pl.say(m, "members.transferred", "player", p.getName()); });
    }

    /** Called for a player who just stopped being a member. */
    public void membershipEnded(Player p) {
        PlayerRow r = pl.store.player(p.getUniqueId());
        if (r.teamChat()) pl.store.savePlayer(new PlayerRow(r.id(), r.name(), r.lang(), false, null));
        pl.harvest.removeTools(p);
        if (pl.worlds.ours(p.getWorld())) leaveWorlds(p);
    }

    public void expel(Player by, Player target) {
        try {
            IslandState s = pl.own(by.getUniqueId());
            if (!Perm.can(s, by.getUniqueId(), Perm.BAN)) throw new Reject("no-permission");
            if (s.members.containsKey(target.getUniqueId())) throw new Reject("already-member");
            if (!inCell(target, s)) throw new Reject("not-here");
            leaveWorlds(target);
            pl.say(target, "island.expelled");
            pl.say(by, "island.expelled-other", "player", target.getName());
        } catch (Reject e) { pl.fail(by, e); }
    }

    private boolean inCell(Player p, IslandState s) { return pl.worlds.ours(p.getWorld()) && same(s, p.getWorld(), p); }

    /** Moves visitors out after a lock or ban. */
    public void sweep(IslandState s) {
        for (Player p : Bukkit.getOnlinePlayers()) if (inCell(p, s) && !mayVisit(p, s) && !pl.protection.bypass(p)) { leaveWorlds(p); pl.say(p, "island.expelled"); }
    }

    // ------------------------------------------------------------------ presence

    public void joined(Player p) {
        if (!pl.ready) return;
        PlayerRow r = pl.store.player(p.getUniqueId());
        if (!r.name().equals(p.getName())) pl.store.savePlayer(new PlayerRow(p.getUniqueId(), p.getName(), r.lang(), r.teamChat(), r.track()));
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        if (s == null) { pl.say(p, "welcome", "command", "/is"); if (pl.worlds.ours(p.getWorld())) leaveWorlds(p); }
        else {
            pl.store.change(s.id, UUID.randomUUID().toString(), "seen", null, t -> { var m = t.s.members.get(p.getUniqueId()); if (m != null) t.s.members.put(p.getUniqueId(), new IslandState.Member(p.getName(), m.role(), t.now)); return null; });
            if (s.mail.values().stream().anyMatch(m -> m.player() == null || m.player().equals(p.getUniqueId().toString()))) pl.say(p, "mail-waiting", "command", "/is bank");
        }
        pl.harvest.checkTools(p);
        border(p, p.getLocation());
    }

    public void quit(Player p) { shown.remove(p.getUniqueId()); codes.remove(p.getUniqueId()); falls.remove(p.getUniqueId()); }

    /** Personal border of the zone the player stands in. Only a picture, protection does not depend on it. */
    public void border(Player p, Location at) {
        IslandState s = pl.cfg.on("border-display") && pl.worlds.ours(at.getWorld()) ? pl.worlds.zone(at) : null;
        if (s == null) { if (shown.remove(p.getUniqueId()) != null) p.setWorldBorder(null); return; }
        World w = at.getWorld();
        boolean g = w.equals(pl.worlds.garden);
        double size = g ? 320 : Game.radius(s, pl.cfg) * 2 + 1;
        UUID id = new UUID(s.id.getMostSignificantBits() + (long) size, s.id.getLeastSignificantBits() + w.getUID().hashCode());
        if (id.equals(shown.put(p.getUniqueId(), id))) return;
        var b = Bukkit.createWorldBorder();
        b.setCenter(pl.worlds.centerX(w, s.grid) + (g ? 0 : 0.5), pl.worlds.centerZ(w, s.grid) + (g ? 0 : 0.5));
        b.setSize(size);
        b.setWarningDistance(0);
        p.setWorldBorder(b);
    }

    public void second() {
        long now = System.currentTimeMillis();
        for (var e : List.copyOf(deleting.entrySet())) {
            IslandState s = pl.store.island(e.getKey());
            if (s == null) { deleting.remove(e.getKey()); continue; }
            if (e.getValue() <= now && !clearing.contains(s.id) && !pl.frozen && pl.store.available()) { deleting.put(s.id, Long.MAX_VALUE); removeNow(s); }
        }
        invites.values().removeIf(m -> { m.values().removeIf(i -> i.until < now); return m.isEmpty(); });
        transfers.values().removeIf(i -> i.until < now);
    }
}
