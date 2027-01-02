package net.omnessempire.skyblock.play;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.game.PlayRules;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.rules.DungeonScale;
import net.omnessempire.skyblock.world.Jobs;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractCubeMob;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.entity.Trident;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Parties, arenas and runs. Everything here happens on the main thread, only a win reaches the storage. */
public final class Dungeons {
    /** Arena floor in the world, and half of the side of every arena. */
    public static final int Y = 64, HALF = 24, TOP = 22;
    private static final int STEP = 512, VERSION = 1;
    private static final int[][] POINTS = {{-12, -10}, {12, -10}, {0, -14}, {-14, 2}, {14, 2}, {-7, -13}, {7, -13}};

    public static final class Party {
        public final UUID island, owner;
        public String challenge;
        /** True once the member accepted. The owner always takes part. */
        public final Map<UUID, Boolean> members = new LinkedHashMap<>();
        final Map<UUID, Long> until = new HashMap<>();
        Party(UUID island, UUID owner) { this.island = island; this.owner = owner; members.put(owner, true); }
    }

    static final class Fighter {
        final UUID id; final String name; boolean down, left; long offline; double score; Location last; BossBar bar;
        Fighter(UUID id, String name) { this.id = id; this.name = name; }
        Player player() { return Bukkit.getPlayer(id); }
        boolean standing() { return !left && !down; }
    }
    static final class Target {
        final String species; final boolean boss; final double health; LivingEntity e; Location last, point; double lastHealth; int idle; boolean dying;
        Target(String species, boolean boss, double health) { this.species = species; this.boss = boss; this.health = health; }
    }
    private record Waiting(String species, String rider, boolean boss) {}
    public static final class Arena {
        public final String theme; public final int copy, x, z; public boolean ready; Run run;
        Arena(String theme, int copy, int x, int z) { this.theme = theme; this.copy = copy; this.x = x; this.z = z; }
        boolean holds(Location l) { return Math.abs(l.getX() - x - 0.5) <= HALF && Math.abs(l.getZ() - z - 0.5) <= HALF && l.getY() >= Y - 1 && l.getY() <= Y + TOP; }
        public boolean busy() { return run != null; }
    }
    public enum Phase { LOCKED, ENTER, COUNTDOWN, WAVE, PAUSE, END }

    public final class Run {
        public final String id = UUID.randomUUID().toString().substring(0, 13);
        public final UUID island, owner; public final Play.Challenge ch; final Play.Tier tier; final Play cfg; public final Arena arena;
        final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
        final Map<UUID, Target> targets = new LinkedHashMap<>();
        final Set<LivingEntity> helpers = new HashSet<>(), friends = new HashSet<>();
        final Deque<Waiting> queue = new ArrayDeque<>();
        final int players;
        public Phase phase = Phase.LOCKED;
        public int wave = -1;
        int timer, hold, turn; long until; boolean won;
        private final List<Chunk> chunks = new ArrayList<>();
        Run(IslandState s, Play.Challenge ch, Arena arena, Collection<UUID> who) {
            island = s.id; owner = s.owner; this.ch = ch; this.arena = arena; cfg = pl.cfg.play; tier = cfg.tiers.get(ch.tier()); players = who.size(); timer = cfg.countdown;
            for (UUID u : who) fighters.put(u, new Fighter(u, s.members.get(u).name()));
        }
        public int waves() { return ch.waves().size() + (ch.fin() == null ? 0 : 1); }
        public int left() { return targets.size() + queue.size(); }
        public long seconds() { return until == 0 ? tier.seconds() : Math.max(0, (until - System.currentTimeMillis()) / 1000); }
        public List<String> names() { return fighters.values().stream().filter(f -> !f.left).map(f -> f.name).toList(); }
        /** Players still inside, standing or watching. */
        List<Player> inside() { return fighters.values().stream().filter(f -> !f.left).map(Fighter::player).filter(java.util.Objects::nonNull).toList(); }
        List<Player> standing() { return fighters.values().stream().filter(Fighter::standing).map(Fighter::player).filter(p -> p != null && !p.isDead() && arena.holds(p.getLocation())).toList(); }
    }

    private final OmnessSkyBlock pl;
    private final NamespacedKey back, mark, tag;
    private final Map<UUID, Party> parties = new HashMap<>();
    private final List<Arena> arenas = new ArrayList<>();
    final Map<UUID, Run> runs = new HashMap<>();
    /** Every living thing that belongs to a run. */
    final Map<UUID, Run> mobs = new HashMap<>();
    /** Players this class teleports right now. */
    final Set<UUID> moving = new HashSet<>();
    boolean mounting;
    private int ticks;

    public Dungeons(OmnessSkyBlock pl) {
        this.pl = pl;
        back = new NamespacedKey(pl, "dungeon_return"); mark = new NamespacedKey(pl, "arena"); tag = new NamespacedKey(pl, "dungeon_mob");
        for (int t = 0; t < Play.ARENAS.size(); t++) for (int c = 0; c < pl.cfg.play.copies; c++) arenas.add(new Arena(Play.ARENAS.get(t), c, t * STEP, c * STEP));
    }

    public World world() { return pl.worlds.dungeons; }
    public boolean here(World w) { return w != null && w.equals(world()); }

    // ------------------------------------------------------------------ arenas

    /** Checks every arena once after the start and builds the missing ones with the usual job system. */
    public void prepare(boolean again) {
        if (world() == null) return;
        for (Arena a : arenas) {
            if (a.run != null) continue;
            world().getChunkAtAsync(a.x >> 4, a.z >> 4, true).thenAccept(c -> pl.sync(() -> {
                String want = a.theme + ":" + VERSION;
                if (!again && want.equals(c.getPersistentDataContainer().get(mark, PersistentDataType.STRING))) { a.ready = true; return; }
                if (a.run != null || pl.jobs.task("arena:" + a.theme + ":" + a.copy) != null) return;
                a.ready = false;
                try {
                    Jobs.Task t = pl.jobs.create("arena:" + a.theme + ":" + a.copy, UUID.nameUUIDFromBytes((a.theme + a.copy).getBytes()), "ARENA").later()
                            .paste(world(), pl.templates.get("arenas/" + a.theme), a.x, Y, a.z, true, TOP, true, null, null);
                    pl.jobs.submit(t);
                    t.done().whenComplete((v, e) -> pl.sync(() -> {
                        if (e != null) { pl.getLogger().severe("Arena " + a.theme + " " + a.copy + " could not be built: " + e); return; }
                        world().getChunkAt(a.x >> 4, a.z >> 4).getPersistentDataContainer().set(mark, PersistentDataType.STRING, want);
                        a.ready = true;
                    }));
                } catch (IOException e) { pl.getLogger().severe("Arena " + a.theme + ": " + e.getMessage()); }
            }));
        }
    }
    public List<Arena> arenas() { return arenas; }
    public List<Run> active() { return arenas.stream().map(a -> a.run).filter(java.util.Objects::nonNull).toList(); }
    /** 0 free, 1 busy, 2 still in preparation. */
    public int state(Play.Challenge ch) {
        if (active().size() >= pl.cfg.play.maxActive) return 1;
        List<Arena> l = arenas.stream().filter(a -> a.theme.equals(ch.arena())).toList();
        return l.stream().anyMatch(a -> a.ready && a.run == null) ? 0 : l.stream().anyMatch(a -> a.ready) ? 1 : 2;
    }

    private void clean(Arena a) {
        for (int cx = a.x - HALF - 16 >> 4; cx <= a.x + HALF + 16 >> 4; cx++) for (int cz = a.z - HALF - 16 >> 4; cz <= a.z + HALF + 16 >> 4; cz++)
            if (world().isChunkLoaded(cx, cz)) for (Entity e : world().getChunkAt(cx, cz).getEntities()) if (!(e instanceof Player)) { mobs.remove(e.getUniqueId()); e.remove(); }
    }

    // ------------------------------------------------------------------ questions

    public Run run(UUID p) { return runs.get(p); }
    public boolean in(Player p) { return runs.containsKey(p.getUniqueId()) && runs.get(p.getUniqueId()).phase != Phase.LOCKED || moving.contains(p.getUniqueId()) || p.getPersistentDataContainer().has(back); }
    public Run ofIsland(UUID island) { return active().stream().filter(r -> r.island.equals(island)).findFirst().orElse(null); }
    public Party party(UUID island) { return parties.get(island); }
    /** Party that asked this player and still waits, or that the player accepted. */
    public Party asked(UUID p) { return parties.values().stream().filter(x -> x.members.containsKey(p) && !x.owner.equals(p)).findFirst().orElse(null); }
    Raw name(String lang, Play.Challenge c) { return new Raw(c.name().get(lang)); }

    /** Why this member cannot take part now, or null. */
    public String unavailable(IslandState s, UUID u) {
        Player p = Bukkit.getPlayer(u);
        if (!s.members.containsKey(u)) return "gone";
        if (p == null) return "offline";
        if (p.isDead()) return "dead";
        if (runs.containsKey(u) || in(p)) return "fighting";
        return null;
    }

    // ------------------------------------------------------------------ party, only for the owner

    private IslandState owner(Player p) {
        if (!pl.cfg.on("dungeons") || world() == null) throw new Reject("feature-off");
        IslandState s = pl.own(p.getUniqueId());
        if (!s.owner.equals(p.getUniqueId())) throw new Reject("owner-only");
        if (ofIsland(s.id) != null) throw new Reject("dungeon-running");
        if (!s.status.equals("READY")) throw new Reject("island-busy");
        return s;
    }

    public Party choose(Player p, String challenge) {
        IslandState s = owner(p);
        Play.Challenge c = pl.cfg.play.challenges.get(challenge);
        if (c == null) throw new Reject("changed");
        if (!PlayRules.open(s, c)) throw new Reject("dungeon-locked");
        Party y = parties.computeIfAbsent(s.id, k -> new Party(s.id, s.owner));
        if (!challenge.equals(y.challenge)) {
            y.challenge = challenge;
            // Whoever agreed to another challenge is asked again.
            for (UUID u : List.copyOf(y.members.keySet())) if (!u.equals(y.owner)) ask(p, y, u);
        }
        return y;
    }

    private void ask(Player p, Party y, UUID u) {
        y.members.put(u, false);
        y.until.put(u, System.currentTimeMillis() + pl.cfg.play.inviteSeconds * 1000L);
        Player t = Bukkit.getPlayer(u);
        pl.say(t, "dungeon.invited", "player", p.getName(), "challenge", name(pl.lang(u), pl.cfg.play.challenges.get(y.challenge)), "command", "/is dungeon ready", "seconds", (long) pl.cfg.play.inviteSeconds);
    }

    public void toggle(Player p, UUID u) {
        IslandState s = owner(p);
        Party y = parties.get(s.id);
        if (y == null || y.challenge == null) throw new Reject("changed");
        if (u.equals(y.owner)) throw new Reject("party-owner");
        if (y.members.remove(u) != null) { y.until.remove(u); pl.say(Bukkit.getPlayer(u), "dungeon.uninvited"); return; }
        if (y.members.size() >= pl.cfg.play.maxPlayers) throw new Reject("party-full", "limit", pl.cfg.play.maxPlayers);
        if (unavailable(s, u) != null) throw new Reject("party-missing", "player", s.members.containsKey(u) ? s.members.get(u).name() : "?");
        ask(p, y, u);
    }

    public void cancel(Player p) {
        IslandState s = owner(p);
        Party y = parties.remove(s.id);
        if (y != null) for (UUID u : y.members.keySet()) if (!u.equals(p.getUniqueId())) pl.say(Bukkit.getPlayer(u), "dungeon.uninvited");
    }

    public void answer(Player p, boolean yes) {
        Party y = asked(p.getUniqueId());
        if (y == null) throw new Reject("party-none");
        if (ofIsland(y.island) != null) throw new Reject("dungeon-running");
        Player o = Bukkit.getPlayer(y.owner);
        if (yes) { y.members.put(p.getUniqueId(), true); y.until.remove(p.getUniqueId()); } else { y.members.remove(p.getUniqueId()); y.until.remove(p.getUniqueId()); }
        pl.say(p, yes ? "dungeon.accepted" : "dungeon.declined");
        pl.say(o, yes ? "dungeon.member-ready" : "dungeon.member-declined", "player", p.getName());
    }

    /** Everything that has to be true to start. Asked again at the end of the countdown. */
    private void check(IslandState s, Play.Challenge c, Collection<UUID> who, boolean locked) {
        if (!s.status.equals("READY")) throw new Reject("island-busy");
        if (!PlayRules.open(s, c)) throw new Reject("dungeon-locked");
        long wait = PlayRules.wait(s, pl.cfg, c, System.currentTimeMillis());
        if (wait > 0) throw new Reject("cooldown", "seconds", Math.ceilDiv(wait, 1000L));
        for (UUID u : who) {
            String bad = s.members.containsKey(u) ? Bukkit.getPlayer(u) == null ? "offline" : Bukkit.getPlayer(u).isDead() ? "dead" : locked ? null : unavailable(s, u) : "gone";
            if (bad != null) throw new Reject("party-missing", "player", s.members.containsKey(u) ? s.members.get(u).name() : "?");
        }
    }

    public void start(Player p) {
        IslandState s = owner(p);
        Party y = parties.get(s.id);
        Play.Challenge c = y == null ? null : pl.cfg.play.challenges.get(y.challenge);
        if (c == null) throw new Reject("changed");
        if (pl.frozen) throw new Reject("maintenance");
        if (!pl.store.available()) throw new Reject("storage");
        check(s, c, y.members.keySet(), false);
        if (y.members.size() > pl.cfg.play.maxPlayers) throw new Reject("party-full", "limit", pl.cfg.play.maxPlayers);
        if (y.members.containsValue(false)) throw new Reject("party-wait");
        int st = state(c);
        if (st != 0) throw new Reject(st == 1 ? "dungeon-busy" : "dungeon-preparing");
        Arena a = arenas.stream().filter(x -> x.theme.equals(c.arena()) && x.ready && x.run == null).findFirst().orElseThrow();
        Run r = new Run(s, c, a, y.members.keySet());
        a.run = r;
        for (UUID u : r.fighters.keySet()) runs.put(u, r);
        parties.remove(s.id);
        load(r);
        pl.getLogger().info("Dungeon " + r.id + ": " + c.id() + ", island " + s.id + ", players " + r.names());
        for (Player x : r.inside()) { x.closeInventory(); pl.say(x, "dungeon.starting", "challenge", name(pl.lang(x), c), "seconds", (long) r.timer); }
    }

    private void load(Run r) {
        for (int cx = r.arena.x - HALF >> 4; cx <= r.arena.x + HALF >> 4; cx++) for (int cz = r.arena.z - HALF >> 4; cz <= r.arena.z + HALF >> 4; cz++)
            world().getChunkAtAsync(cx, cz, true).thenAccept(c -> pl.sync(() -> { if (r.arena.run == r) { c.addPluginChunkTicket(pl); r.chunks.add(c); } }));
    }

    // ------------------------------------------------------------------ entry and return

    private Location entry(Run r, int i) {
        double x = r.arena.x + 0.5 + (i % 3 - 1) * 1.5, z = r.arena.z + 0.5;
        return r.arena.theme.equals("water") ? new Location(world(), x, Y + 7, z + 18 + i / 3, 180, 0) : new Location(world(), x, Y + 1, z + 14 + i / 3, 180, 0);
    }

    private void enter(Run r) {
        IslandState s = pl.store.island(r.island);
        try {
            if (s == null || !s.owner.equals(r.owner)) throw new Reject("changed");
            check(s, r.ch, r.fighters.keySet(), true);
        } catch (Reject e) {
            for (Player p : r.inside()) pl.fail(p, e);
            free(r);
            return;
        }
        clean(r.arena);
        r.phase = Phase.ENTER;
        r.timer = 15;
        int i = 0;
        for (Player p : r.inside()) {
            Location l = p.getLocation();
            p.closeInventory();
            p.leaveVehicle();
            p.eject();
            p.getPersistentDataContainer().set(back, PersistentDataType.STRING, String.join("|", l.getWorld().getName(), "" + l.getX(), "" + l.getY(), "" + l.getZ(), "" + l.getYaw(), "" + l.getPitch(), p.getGameMode().name(), p.getAllowFlight() ? "1" : "0"));
            p.saveData();
            moving.add(p.getUniqueId());
            Fighter f = r.fighters.get(p.getUniqueId());
            p.teleportAsync(entry(r, i++)).whenComplete((ok, e) -> pl.sync(() -> {
                moving.remove(f.id);
                if (r.phase == Phase.END || f.left || !p.isOnline()) { if (p.isOnline()) giveBack(p); return; }
                if (!Boolean.TRUE.equals(ok)) { pl.fail(p, new Reject("unsafe")); out(r, f, null); return; }
                p.setGameMode(GameMode.SURVIVAL);
                p.setAllowFlight(false);
                p.setFallDistance(0);
            }));
        }
    }

    /** Sends a player back where the run began. The note on the player also works after a crash. */
    public void giveBack(Player p) {
        UUID u = p.getUniqueId();
        runs.remove(u);
        String t = p.getPersistentDataContainer().get(back, PersistentDataType.STRING);
        if (t == null || !moving.add(u)) return;
        collect(p);
        p.setFallDistance(0);
        p.setFireTicks(0);
        p.removePotionEffect(PotionEffectType.CONDUIT_POWER);
        Location l = null;
        GameMode mode = GameMode.SURVIVAL;
        boolean fly = false;
        try {
            String[] c = t.split("\\|");
            World w = Bukkit.getWorld(c[0]);
            if (w != null && !here(w)) l = new Location(w, Double.parseDouble(c[1]), Double.parseDouble(c[2]), Double.parseDouble(c[3]), Float.parseFloat(c[4]), Float.parseFloat(c[5]));
            mode = GameMode.valueOf(c[6]);
            fly = c[7].equals("1");
        } catch (RuntimeException e) { pl.getLogger().warning("Return note of " + p.getName() + " is damaged: " + t); }
        if (l != null && pl.worlds.ours(l.getWorld())) {
            IslandState s = pl.ready ? pl.worlds.zone(l) : null;
            if (s == null || !s.status.equals("READY") || !pl.islands.mayVisit(p, s)) l = null;
        }
        GameMode m = mode;
        boolean f = fly;
        Location wish = l;
        CompletableFuture<Boolean> go = l == null ? CompletableFuture.completedFuture(false) : l.getWorld().getChunkAtAsync(l.getBlockX() >> 4, l.getBlockZ() >> 4, true).thenCompose(c -> {
            Location safe = pl.worlds.safe(wish, null);
            return safe == null ? CompletableFuture.completedFuture(false) : p.teleportAsync(safe);
        });
        go.whenComplete((ok, e) -> pl.sync(() -> {
            if (!p.isOnline()) { moving.remove(u); return; }
            p.setGameMode(m);
            p.setAllowFlight(f || m == GameMode.CREATIVE);
            p.setFallDistance(0);
            p.getPersistentDataContainer().remove(back);
            if (!Boolean.TRUE.equals(ok)) {
                IslandState own = pl.ready ? pl.store.ofPlayer(u) : null;
                if (own != null && own.status.equals("READY")) pl.islands.home(p); else pl.islands.leaveWorlds(p);
            }
            pl.islands.border(p, p.getLocation());
            // The travel home loads chunks first, the guard stays open a little longer.
            Bukkit.getScheduler().runTaskLater(pl, () -> { moving.remove(u); if (p.isOnline() && pl.ready) { pl.gear.check(p); pl.payouts.deliver(p, false); } }, 60);
        }));
    }

    /** Thrown tridents go back to their owner, nothing is left in an arena. */
    void collect(Player p) {
        if (!here(p.getWorld())) return;
        for (Trident t : p.getWorld().getEntitiesByClass(Trident.class)) if (p.getUniqueId().equals(t.getOwnerUniqueId()) && t.getPickupStatus() == org.bukkit.entity.AbstractArrow.PickupStatus.ALLOWED) {
            ItemStack i = t.getItemStack();
            t.remove();
            for (ItemStack x : p.getInventory().addItem(i).values()) { ItemStack o = p.getInventory().getItemInOffHand(); if (o.getType().isAir()) p.getInventory().setItemInOffHand(x); else p.getEnderChest().addItem(x); }
        }
    }

    /** Called for every joining player. */
    public void joined(Player p) {
        Run r = runs.get(p.getUniqueId());
        Fighter f = r == null ? null : r.fighters.get(p.getUniqueId());
        if (f != null && !f.left && r.phase != Phase.LOCKED && r.phase != Phase.END && here(p.getWorld())) { f.offline = 0; pl.say(p, "dungeon.back"); if (f.down) watch(p); return; }
        if (p.getPersistentDataContainer().has(back)) { Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline()) giveBack(p); }); return; }
        if (here(p.getWorld()) && !p.hasPermission("omnessskyblock.admin.dungeon")) pl.islands.leaveWorlds(p);
    }

    public void quit(Player p) {
        UUID u = p.getUniqueId();
        for (Party y : List.copyOf(parties.values())) if (y.owner.equals(u)) { parties.remove(y.island); y.members.keySet().stream().filter(x -> !x.equals(u)).forEach(x -> pl.say(Bukkit.getPlayer(x), "dungeon.uninvited")); } else if (y.members.remove(u) != null) pl.say(Bukkit.getPlayer(y.owner), "dungeon.member-declined", "player", p.getName());
        Run r = runs.get(u);
        if (r == null) return;
        Fighter f = r.fighters.get(u);
        collect(p);
        f.offline = System.currentTimeMillis();
        f.bar = null;
    }

    // ------------------------------------------------------------------ course of a run

    void watch(Player p) { p.setGameMode(GameMode.SPECTATOR); p.setSpectatorTarget(null); }

    /** The player fell: nothing is lost, the run goes on without the player. */
    void fell(Player p) {
        Run r = runs.get(p.getUniqueId());
        if (r == null) return;
        Fighter f = r.fighters.get(p.getUniqueId());
        f.down = true;
        Bukkit.getScheduler().runTask(pl, () -> { if (!p.isOnline() || runs.get(f.id) != r) return; p.setFireTicks(0); p.setFallDistance(0); watch(p); if (!r.arena.holds(p.getLocation())) move(p, entry(r, 0)); });
        for (Player x : r.inside()) pl.say(x, "dungeon.fell", "player", p.getName());
    }

    private void move(Player p, Location l) { if (!moving.add(p.getUniqueId())) return; p.teleportAsync(l).whenComplete((v, e) -> pl.sync(() -> moving.remove(p.getUniqueId()))); }

    /** One player leaves for good. */
    private void out(Run r, Fighter f, String why) {
        if (f.left) return;
        f.left = true;
        runs.remove(f.id);
        Player p = f.player();
        if (p != null) { if (f.bar != null) p.hideBossBar(f.bar); giveBack(p); }
        if (why != null) for (Player x : r.inside()) pl.say(x, why, "player", f.name);
    }

    public void leave(Player p) {
        Run r = runs.get(p.getUniqueId());
        if (r == null) { if (asked(p.getUniqueId()) != null) { answer(p, false); return; } throw new Reject("dungeon-none"); }
        if (r.phase == Phase.LOCKED) { for (Player x : r.inside()) pl.say(x, "dungeon.stopped", "player", p.getName()); free(r); return; }
        out(r, r.fighters.get(p.getUniqueId()), "dungeon.gave-up");
    }

    /** Administrator: ends one run without a reward. */
    public boolean stop(String id) {
        Run r = active().stream().filter(x -> x.id.equals(id)).findFirst().orElse(null);
        if (r == null) return false;
        abort(r, "dungeon.admin-stopped");
        return true;
    }

    private void abort(Run r, String why) { for (Player p : r.inside()) pl.say(p, why); pl.getLogger().info("Dungeon " + r.id + " stopped: " + why); free(r); }

    /** Everybody goes back and only this arena is emptied. */
    private void free(Run r) {
        boolean entered = r.phase != Phase.LOCKED;
        r.phase = Phase.END;
        for (Fighter f : r.fighters.values()) {
            Player p = f.player();
            if (p != null && f.bar != null) p.hideBossBar(f.bar);
            if (runs.remove(f.id, r) && p != null && entered) giveBack(p);
        }
        r.targets.clear(); r.queue.clear(); r.helpers.clear(); r.friends.clear();
        if (entered) clean(r.arena);
        r.chunks.forEach(c -> c.removePluginChunkTicket(pl));
        r.chunks.clear();
        r.arena.run = null;
    }

    private void remove(Collection<? extends LivingEntity> l) { for (LivingEntity e : List.copyOf(l)) { mobs.remove(e.getUniqueId()); e.remove(); } }

    private void end(Run r, boolean won, String why) {
        r.phase = Phase.END;
        r.won = won;
        r.timer = r.cfg.leave;
        remove(r.targets.values().stream().map(t -> t.e).toList()); remove(r.helpers); remove(r.friends);
        r.targets.clear(); r.helpers.clear(); r.queue.clear(); r.friends.clear();
        pl.getLogger().info("Dungeon " + r.id + (won ? " won" : " lost: " + why));
        if (!won) { for (Player p : r.inside()) { pl.say(p, why); pl.sound(p, false); } return; }
        List<Fighter> paid = r.fighters.values().stream().filter(f -> !f.left && f.score >= r.cfg.minPoints).toList();
        List<String> species = r.cfg.unlocks(r.ch.id()).stream().map(Play.Species::id).toList();
        IslandState s = pl.store.island(r.island);
        List<String> fresh = s == null ? List.of() : species.stream().filter(x -> !s.unlocks.containsKey(x)).toList();
        CompletableFuture<Map<UUID, Long>> win;
        try { win = pl.payouts.win(r.id, r.island, r.ch, r.tier, species, paid.stream().map(f -> f.id).toList()); }
        catch (Reject e) { win = CompletableFuture.failedFuture(e); }
        win.whenComplete((m, e) -> pl.sync(() -> {
            if (e != null) { pl.getLogger().severe("Dungeon win " + r.id + " was not stored: " + e); for (Fighter f : r.fighters.values()) pl.fail(f.player(), e); return; }
            for (Fighter f : r.fighters.values()) {
                Player p = f.player();
                if (p == null || f.left) continue;
                Long n = m.get(f.id);
                pl.sound(p, true);
                if (n == null) { pl.say(p, "dungeon.won-idle", "challenge", name(pl.lang(p), r.ch), "points", (long) f.score, "needed", (long) r.cfg.minPoints); continue; }
                if (r.tier.xp() > 0) p.giveExp(r.tier.xp(), false);
                pl.say(p, "dungeon.won", "challenge", name(pl.lang(p), r.ch), "amount", n, "points", (long) r.tier.xp());
            }
            if (!fresh.isEmpty()) for (Player p : pl.members(pl.store.island(r.island))) for (String x : fresh) pl.say(p, "dungeon.unlocked", "mob", pl.spawners.name(pl.lang(p), x), "command", "/is spawners");
        }));
    }

    private void next(Run r) {
        remove(r.helpers);
        r.helpers.clear();
        if (++r.wave >= r.waves()) { end(r, true, null); return; }
        r.phase = Phase.WAVE;
        if (r.until == 0) r.until = System.currentTimeMillis() + r.tier.seconds() * 1000L;
        boolean fin = r.wave == r.ch.waves().size();
        if (fin) for (int i = 0; i < r.ch.fin().count(); i++) r.queue.add(new Waiting(r.ch.fin().species(), r.ch.fin().rider(), true));
        else {
            List<Waiting> l = new ArrayList<>();
            for (Play.Group g : r.ch.waves().get(r.wave)) for (int i = 0; i < DungeonScale.count(g.count(), r.players, r.cfg.countPercent); i++) l.add(new Waiting(g.species(), g.rider(), false));
            java.util.Collections.shuffle(l);
            r.queue.addAll(l);
        }
        r.hold = r.ch.mode().equals("SURVIVE") && !fin ? r.ch.hold() : 0;
        for (Player p : r.inside()) { pl.say(p, fin ? "dungeon.final" : "dungeon.wave", "number", (long) r.wave + 1, "total", (long) r.waves()); pl.sound(p, true); }
    }

    // ------------------------------------------------------------------ enemies

    private Location spot(Run r, String species, int i) {
        Play.Species sp = r.cfg.species.get(species);
        boolean water = r.arena.theme.equals("water"), air = !water && sp != null && sp.environment().equals("AIR");
        int[] q = POINTS[i % POINTS.length];
        var d = ThreadLocalRandom.current();
        for (int n = 0; n < 24; n++) {
            var b = world().getBlockAt(r.arena.x + q[0] + d.nextInt(-3, 4), Y + (water ? 2 : air ? 7 : 1 + n % 2), r.arena.z + q[1] + d.nextInt(-3, 4));
            if (Mobs.fits(b, species, water ? "WATER" : air ? "AIR" : "GROUND")) return b.getLocation().add(0.5, 0, 0.5);
        }
        return new Location(world(), r.arena.x + q[0] + 0.5, Y + (water ? 3 : air ? 7 : 1), r.arena.z + q[1] + 0.5);
    }

    private LivingEntity create(Run r, String species, boolean boss, boolean friend, Location l, double health) {
        LivingEntity e = Mobs.spawn(l, species, boss ? 3 : 2, CreatureSpawnEvent.SpawnReason.CUSTOM, x -> {
            mobs.put(x.getUniqueId(), r);
            x.getPersistentDataContainer().set(tag, PersistentDataType.STRING, r.id);
            x.setPersistent(false);
            x.setRemoveWhenFarAway(false);
            if (x instanceof AbstractHorse h) h.setTamed(true);
        });
        double base = e.getAttribute(Attribute.MAX_HEALTH) == null ? 20 : e.getAttribute(Attribute.MAX_HEALTH).getBaseValue();
        Mobs.health(e, health > 0 ? health : friend ? r.cfg.protectHealth : boss ? DungeonScale.health(base * r.ch.finalHealth() / 100.0, r.players, r.cfg.finalPercent) : DungeonScale.health(base, r.players, r.cfg.healthPercent));
        if (boss || friend) { e.customName(pl.msg.line(pl.cfg.defaultLang, boss ? "dungeon.boss-name" : "dungeon.friend-name", "mob", pl.spawners.name(pl.cfg.defaultLang, species))); e.setCustomNameVisible(true); }
        if (boss) e.setGlowing(true);
        return e;
    }

    private Target target(Run r, String species, boolean boss, Location l, double health) {
        LivingEntity e = create(r, species, boss, false, l, health);
        Target t = new Target(species, boss, e.getHealth());
        t.e = e; t.point = l; t.last = l; t.lastHealth = e.getHealth();
        r.targets.put(e.getUniqueId(), t);
        return t;
    }

    private void spawn(Run r) {
        for (int i = 0; i < 2 && !r.queue.isEmpty() && r.targets.size() < r.cfg.maxAlive; i++) {
            Waiting w = r.queue.poll();
            Location l = spot(r, w.species, r.turn++);
            Target t = target(r, w.species, w.boss, l, 0);
            if (w.rider != null) { Target k = target(r, w.rider, w.boss, l, 0); mounting = true; try { t.e.addPassenger(k.e); } finally { mounting = false; } }
        }
    }

    /** Children of a split cube belong to the same wave. */
    void split(Run r, LivingEntity e) {
        mobs.put(e.getUniqueId(), r);
        e.getPersistentDataContainer().set(tag, PersistentDataType.STRING, r.id);
        e.setPersistent(false);
        e.setRemoveWhenFarAway(false);
        Target t = new Target(e.getType().name(), false, e.getHealth());
        t.e = e; t.last = e.getLocation(); t.lastHealth = e.getHealth();
        t.point = new Location(world(), r.arena.x + 0.5, Y + 1, r.arena.z + 0.5);
        r.targets.put(e.getUniqueId(), t);
    }
    boolean helper(Run r, LivingEntity e) {
        if (r.phase != Phase.WAVE || r.helpers.stream().filter(Entity::isValid).count() >= 8) return false;
        mobs.put(e.getUniqueId(), r);
        e.setPersistent(false);
        r.helpers.add(e);
        return true;
    }

    /** A cube stays in the list until the server removed it, because its children appear only then. */
    void died(Run r, LivingEntity e) {
        Target t = r.targets.get(e.getUniqueId());
        if (t == null) { mobs.remove(e.getUniqueId()); r.helpers.remove(e); r.friends.remove(e); return; }
        if (e instanceof AbstractCubeMob c && c.getSize() > 1) { t.dying = true; t.idle = 0; } else { mobs.remove(e.getUniqueId()); r.targets.remove(e.getUniqueId()); }
    }
    /** A creeper that exploded did its part. */
    void exploded(Entity e) { Run r = mobs.remove(e.getUniqueId()); if (r != null) r.targets.remove(e.getUniqueId()); }

    private void targets(Run r, boolean steer) {
        List<Player> up = r.standing();
        for (var x : List.copyOf(r.targets.entrySet())) {
            Target t = x.getValue();
            if (t.dying) { if (!t.e.isValid() && !t.e.isDead() || ++t.idle > 3) { r.targets.remove(x.getKey()); mobs.remove(x.getKey()); } continue; }
            if (!t.e.isValid()) {
                if (t.e.isDead() && t.e.getHealth() <= 0) { r.targets.remove(x.getKey()); mobs.remove(x.getKey()); continue; }
                r.targets.remove(x.getKey()); mobs.remove(x.getKey());
                if (r.hold == 0) { pl.getLogger().warning("Dungeon " + r.id + ": " + t.species + " disappeared and was replaced"); target(r, t.species, t.boss, spot(r, t.species, r.turn++), t.health); }
                continue;
            }
            Location l = t.e.getLocation();
            if (!r.arena.holds(l)) { back(r, t, "left the arena"); continue; }
            if (l.getY() > Y + 13 && !up.isEmpty()) t.e.setVelocity(t.e.getVelocity().setY(-0.25));
            boolean still = l.distanceSquared(t.last) < 1 && t.e.getHealth() == t.lastHealth;
            t.idle = still && !up.isEmpty() && up.stream().noneMatch(p -> p.getLocation().distanceSquared(l) < 16 || t.e.hasLineOfSight(p)) ? t.idle + 1 : 0;
            if (!still) { t.last = l; t.lastHealth = t.e.getHealth(); }
            if (t.idle >= r.cfg.stuck && !(t.e instanceof Shulker)) back(r, t, "was stuck");
            if (steer) steer(r, t.e, up);
        }
        if (steer) for (LivingEntity h : r.helpers) if (h.isValid()) { if (!r.arena.holds(h.getLocation())) h.teleport(entry(r, 0).add(0, 3, -14)); steer(r, h, up); }
        for (LivingEntity f : List.copyOf(r.friends)) if (!f.isValid()) { r.friends.remove(f); mobs.remove(f.getUniqueId()); } else if (!r.arena.holds(f.getLocation())) f.teleport(friendSpot(r, 0));
    }
    private void back(Run r, Target t, String why) {
        t.idle = 0;
        pl.getLogger().info("Dungeon " + r.id + ": " + t.species + " " + why + " and was returned");
        if (t.e.getVehicle() != null) t.e.leaveVehicle();
        t.e.eject();
        t.e.setFallDistance(0);
        t.e.teleport(t.point);
        t.last = t.point;
    }

    private void steer(Run r, LivingEntity e, List<Player> up) {
        if (!(e instanceof Mob m)) return;
        List<LivingEntity> l = new ArrayList<>(up);
        if (!r.friends.isEmpty() && (l.isEmpty() || (e.getEntityId() & 1) == 0)) { l.clear(); l.addAll(r.friends); }
        LivingEntity best = l.stream().filter(x -> x.isValid() && x.getWorld().equals(e.getWorld())).min(java.util.Comparator.comparingDouble(x -> x.getLocation().distanceSquared(e.getLocation()))).orElse(null);
        if (best == null) return;
        if (e instanceof PigZombie z) z.setAngry(true);
        if (e instanceof PiglinAbstract) e.setMemory(MemoryKey.ANGRY_AT, best.getUniqueId());
        if (m.getTarget() == null || !m.getTarget().isValid() || m.getTarget() instanceof Player p && !up.contains(p)) m.setTarget(best);
    }

    private Location friendSpot(Run r, int i) {
        boolean water = r.arena.theme.equals("water");
        return new Location(world(), r.arena.x + 0.5 + (i % 3 - 1) * 2, Y + (water ? 3 : 1), r.arena.z + 0.5 + (i / 3) * 2);
    }

    // ------------------------------------------------------------------ clock

    public void tick() { if (++ticks % 5 == 0) for (Arena a : arenas) if (a.run != null && a.run.phase == Phase.WAVE) spawn(a.run); }

    public void second() {
        long now = System.currentTimeMillis();
        for (Party y : List.copyOf(parties.values())) {
            IslandState s = pl.store.island(y.island);
            if (s == null || !s.owner.equals(y.owner) || Bukkit.getPlayer(y.owner) == null) { parties.remove(y.island); continue; }
            for (UUID u : List.copyOf(y.members.keySet())) if (!s.members.containsKey(u) || y.until.getOrDefault(u, Long.MAX_VALUE) < now) { y.members.remove(u); y.until.remove(u); pl.say(Bukkit.getPlayer(y.owner), "dungeon.member-declined", "player", pl.store.player(u).name()); }
        }
        if (world() == null) return;
        for (Arena a : arenas) if (a.run != null) try { second(a.run, now); } catch (RuntimeException e) { pl.getLogger().log(java.util.logging.Level.SEVERE, "Dungeon " + a.run.id + " failed", e); abort(a.run, "dungeon.broken"); }
        for (Player p : world().getPlayers()) if (!runs.containsKey(p.getUniqueId()) && !moving.contains(p.getUniqueId())) {
            if (p.getPersistentDataContainer().has(back)) giveBack(p); else if (!p.hasPermission("omnessskyblock.admin.dungeon")) pl.islands.leaveWorlds(p);
        }
    }

    private void second(Run r, long now) {
        if (r.phase == Phase.LOCKED) {
            for (Fighter f : r.fighters.values()) { Player p = f.player(); if (p == null) { for (Player x : r.inside()) pl.say(x, "dungeon.stopped", "player", f.name); free(r); return; } pl.bar(p, "dungeon.count", "seconds", (long) r.timer); }
            if (--r.timer <= 0) enter(r);
            return;
        }
        IslandState s = pl.store.island(r.island);
        if (r.phase != Phase.END) {
            if (s == null || !s.status.equals("READY") || !s.owner.equals(r.owner)) { abort(r, "dungeon.island-changed"); return; }
            for (Fighter f : r.fighters.values()) {
                if (f.left) continue;
                if (!s.members.containsKey(f.id)) out(r, f, "dungeon.gave-up");
                else if (f.offline > 0 && now - f.offline > r.cfg.reconnect * 1000L) out(r, f, "dungeon.lost-connection");
            }
        }
        if (r.phase == Phase.ENTER) {
            if (r.fighters.values().stream().filter(f -> !f.left).allMatch(f -> f.player() == null || here(f.player().getWorld()) && !moving.contains(f.id))) {
                r.phase = Phase.COUNTDOWN;
                r.timer = r.cfg.arenaCountdown;
                if (r.ch.mode().equals("DEFEND")) { int i = 0; for (int n = 0; n < Math.ceilDiv(3, r.ch.protect().size()); n++) for (String x : r.ch.protect()) r.friends.add(create(r, x, false, true, friendSpot(r, i++), 0)); }
                for (Player p : r.inside()) pl.say(p, "dungeon.goal-" + r.ch.mode().toLowerCase(java.util.Locale.ROOT), "seconds", (long) r.ch.hold(), "command", "/is dungeon leave");
            } else if (--r.timer <= 0) { abort(r, "dungeon.broken"); return; }
        }
        for (Player p : r.inside()) {
            Fighter f = r.fighters.get(p.getUniqueId());
            if (moving.contains(f.id)) continue;
            if (!r.arena.holds(p.getLocation())) move(p, entry(r, 0));
            if (f.down && p.getGameMode() != GameMode.SPECTATOR) watch(p);
            if (!f.down && p.getGameMode() != GameMode.SURVIVAL) p.setGameMode(GameMode.SURVIVAL);
            if (!f.down && p.getAllowFlight()) { p.setFlying(false); p.setAllowFlight(false); }
            if (!f.down && r.arena.theme.equals("water")) p.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 100, 0, true, false));
            if (r.phase == Phase.WAVE && !r.ch.mode().equals("SLAY") && r.seconds() % 5 == 0) { if (f.last != null && f.standing() && f.last.distanceSquared(p.getLocation()) > 4) f.score++; f.last = p.getLocation(); }
            bar(r, f, p);
        }
        if (r.phase == Phase.END) { if (--r.timer <= 0) free(r); return; }
        if (r.fighters.values().stream().noneMatch(Fighter::standing)) { end(r, false, "dungeon.lost"); return; }
        if (r.until > 0 && now > r.until) { end(r, false, "dungeon.timeout"); return; }
        switch (r.phase) {
            case COUNTDOWN, PAUSE -> { for (Player p : r.inside()) pl.bar(p, "dungeon.next", "seconds", (long) r.timer); if (--r.timer <= 0) next(r); }
            case WAVE -> {
                targets(r, ticks % 40 < 20);
                if (r.ch.mode().equals("DEFEND") && r.friends.isEmpty()) { end(r, false, "dungeon.animals-lost"); return; }
                if (r.hold > 0) {
                    if (--r.hold == 0) { remove(r.targets.values().stream().map(t -> t.e).toList()); r.targets.clear(); r.queue.clear(); }
                    else if (r.left() == 0 || r.left() < r.ch.waves().get(r.wave).getFirst().count()) { Play.Group g = r.ch.waves().get(r.wave).getFirst(); r.queue.add(new Waiting(g.species(), g.rider(), false)); }
                }
                if (r.hold == 0 && r.left() == 0) { if (r.wave + 1 >= r.waves()) next(r); else { r.phase = Phase.PAUSE; r.timer = r.cfg.pause; } }
            }
            default -> { }
        }
    }

    private void bar(Run r, Fighter f, Player p) {
        String lang = pl.lang(p);
        String key = r.phase == Phase.END ? r.won ? "dungeon.bar-won" : "dungeon.bar-lost" : r.hold > 0 ? "dungeon.bar-hold" : "dungeon.bar";
        long sec = r.seconds();
        var t = pl.msg.line(lang, key, "challenge", name(lang, r.ch), "number", (long) Math.max(1, r.wave + 1), "total", (long) r.waves(), "amount", r.hold > 0 ? (long) r.hold : (long) r.left(), "time", new Raw(sec / 60 + ":" + (sec % 60 < 10 ? "0" : "") + sec % 60));
        float part = Math.clamp(sec / (float) r.tier.seconds(), 0f, 1f);
        if (f.bar == null) { f.bar = BossBar.bossBar(t, part, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS); p.showBossBar(f.bar); } else { f.bar.name(t); f.bar.progress(part); }
    }

    /** Server stop: everybody is brought back at once. Who cannot be moved goes back at the next join. */
    public void close() {
        for (Run r : active()) for (Fighter f : r.fighters.values()) {
            Player p = f.player();
            String t = p == null ? null : p.getPersistentDataContainer().get(back, PersistentDataType.STRING);
            if (t == null) continue;
            collect(p);
            try {
                String[] c = t.split("\\|");
                moving.add(p.getUniqueId());
                if (Bukkit.getWorld(c[0]) == null || !p.teleport(new Location(Bukkit.getWorld(c[0]), Double.parseDouble(c[1]), Double.parseDouble(c[2]), Double.parseDouble(c[3]), Float.parseFloat(c[4]), Float.parseFloat(c[5])))) continue;
                p.setGameMode(GameMode.valueOf(c[6]));
                p.setAllowFlight(c[7].equals("1"));
                p.removePotionEffect(PotionEffectType.CONDUIT_POWER);
                if (f.bar != null) p.hideBossBar(f.bar);
                p.getPersistentDataContainer().remove(back);
            } catch (RuntimeException e) { pl.getLogger().warning("Return of " + p.getName() + " waits for the next join: " + e); }
        }
        if (world() != null) for (Entity e : world().getEntities()) if (!(e instanceof Player)) e.remove();
    }
}
