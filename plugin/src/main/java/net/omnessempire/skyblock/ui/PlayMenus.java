package net.omnessempire.skyblock.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Cube;
import net.omnessempire.skyblock.data.IslandState.Spawner;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Weapon;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.PlayRules;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.play.Dungeons;
import net.omnessempire.skyblock.play.Gear;
import net.omnessempire.skyblock.rules.XpMath;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** Windows of dungeons, spawners, mining cubes, MobCoins, weapons and enchants. Same look and helpers as {@link Menus}. */
public final class PlayMenus {
    private final OmnessSkyBlock pl;
    private final Menus ui;
    public PlayMenus(OmnessSkyBlock pl, Menus ui) { this.pl = pl; this.ui = ui; }

    private Raw name(Player p, Play.Challenge c) { return new Raw(c.name().get(pl.lang(p))); }
    private Raw mob(Player p, String species) { return pl.spawners.name(pl.lang(p), species); }
    private Raw word(Player p, String key) { return new Raw(pl.msg.name(pl.lang(p), key)); }
    private static Material egg(String species) { Material m = Material.getMaterial(species + "_SPAWN_EGG"); return m == null ? Material.SPAWNER : m; }
    private static Material icon(Play.Challenge c) { return egg(c.fin() != null ? c.fin().species() : !c.protect().isEmpty() ? c.protect().getFirst() : c.waves().getFirst().getFirst().species()); }
    private List<Component> rows(Component... c) { return new ArrayList<>(List.of(c)); }
    private static List<Component> join(List<Component> a, List<Component> b) { return Menus.both(a, b); }
    /** One click at a time, so a double click is never two actions. */
    private void once(Menu m, Runnable r) { if (m.busy) return; m.busy = true; Bukkit.getScheduler().runTaskLater(pl, () -> m.busy = false, 10); r.run(); }
    private void tried(Player p, Runnable r, Runnable then) { try { r.run(); then.run(); } catch (Reject e) { pl.fail(p, e); then.run(); } }

    /** Buttons of the main menu. */
    void main(Menu m, Player p, IslandState s) {
        if (pl.cfg.on("dungeons")) ui.put(m, "dungeons", c -> dungeons(p), "count", pl.cfg.play.challenges.values().stream().filter(x -> PlayRules.wins(s, x.id()) > 0).count(), "total", (long) pl.cfg.play.challenges.size());
        if (pl.cfg.on("spawner-stacks")) ui.put(m, "spawners", c -> shop(p, 0), "amount", s.spawnerUnits(), "limit", Game.spawnerLimit(s, pl.cfg));
        if (pl.cfg.on("mobcoins")) ui.put(m, "mobcoins", c -> mobcoins(p), "amount", pl.store.wallet(p.getUniqueId()) + pl.payouts.pending(p.getUniqueId()));
        if (pl.cfg.on("mining-cubes")) ui.put(m, "cubes", c -> cubes(p), "amount", s.cubes.size(), "limit", pl.cfg.play.cubesPerIsland);
        if (pl.cfg.on("weapons")) ui.put(m, "weapons", c -> weapons(p));
        if (pl.cfg.on("xp-enchants")) ui.put(m, "enchants", c -> enchants(p, -1));
    }

    // ------------------------------------------------------------------ dungeons

    public void dungeons(Player p) {
        ui.view(p, "dungeons", s -> {
            Menu m = ui.menu(p, "dungeons");
            for (String b : Play.BRANCHES) {
                var l = pl.cfg.play.challenges.values().stream().filter(c -> c.branch().equals(b)).toList();
                if (!l.isEmpty()) ui.put(m, b, c -> branch(p, b), "done", l.stream().filter(c -> PlayRules.wins(s, c.id()) > 0).count(), "total", (long) l.size());
            }
            var r = pl.dungeons.ofIsland(s.id);
            var y = pl.dungeons.party(s.id);
            if (r != null) ui.put(m, "run", null, "challenge", name(p, r.ch), "number", Math.max(1, r.wave + 1), "total", r.waves(), "amount", r.left(), "count", r.names().size());
            else if (y != null && y.challenge != null && (y.owner.equals(p.getUniqueId()) || y.members.containsKey(p.getUniqueId()))) ui.put(m, "party", c -> { if (y.owner.equals(p.getUniqueId())) party(p); else invite(p); }, "challenge", name(p, pl.cfg.play.challenges.get(y.challenge)), "count", y.members.size());
            ui.nav(m, () -> ui.main(p));
            ui.open(m);
        });
    }

    private List<Component> about(Player p, IslandState s, Play.Challenge c) {
        var t = pl.cfg.play.tiers.get(c.tier());
        List<Component> l = rows(pl.line(p, "menu.dungeon-goal", "goal", "goal-" + c.mode().toLowerCase(java.util.Locale.ROOT)), pl.line(p, "menu.dungeon-waves", "count", c.waves().size() + (c.fin() == null ? 0 : 1), "level", c.tier()), pl.line(p, "menu.dungeon-time", "minutes", t.seconds() / 60),
                pl.line(p, "menu.dungeon-wins", "count", PlayRules.wins(s, c.id())), pl.line(p, "menu.dungeon-coins", "amount", pl.store.hasFirst(p.getUniqueId(), c.id()) ? t.repeat() : t.first()));
        if (c.ranged()) l.add(pl.line(p, "menu.dungeon-ranged"));
        var u = pl.cfg.play.unlocks(c.id());
        if (!u.isEmpty()) { l.addAll(ui.section(p, "dungeon-unlocks", List.of())); for (var x : u.subList(0, Math.min(6, u.size()))) l.add(pl.line(p, s.unlocks.containsKey(x.id()) ? "menu.dungeon-have" : "menu.dungeon-mob", "mob", mob(p, x.id()))); if (u.size() > 6) l.add(pl.line(p, "menu.dungeon-more", "count", u.size() - 6)); }
        return l;
    }

    private void branch(Player p, String b) {
        ui.view(p, "dungeons", s -> {
            Menu m = ui.menu(p, "dungeon-list");
            int i = 0;
            boolean owner = s.owner.equals(p.getUniqueId());
            for (Play.Challenge c : pl.cfg.play.challenges.values()) {
                if (!c.branch().equals(b) || i >= 45) continue;
                long wait = PlayRules.wait(s, pl.cfg, c, System.currentTimeMillis());
                boolean open = PlayRules.open(s, c);
                int st = pl.dungeons.state(c);
                List<Component> l = about(p, s, c);
                if (!open) { l.addAll(ui.section(p, "dungeon-first", List.of())); for (String q : c.requires()) if (PlayRules.wins(s, q) == 0) l.add(pl.line(p, "menu.dungeon-need", "challenge", name(p, pl.cfg.play.challenges.get(q)))); l.addAll(ui.end(p, "dungeon-closed")); }
                else if (wait > 0) l.addAll(ui.end(p, "dungeon-wait", "minutes", wait / 60_000, "seconds", wait / 1000 % 60));
                else if (st != 0) l.addAll(ui.end(p, st == 1 ? "dungeon-busy" : "dungeon-preparing"));
                else l.addAll(ui.end(p, owner ? "do-choose" : "dungeon-owner"));
                ui.set(m, i++, ui.item(p, icon(c), "menu.dungeon-list.card", l, "challenge", name(p, c), "branch", word(p, "branch-" + b)), !owner || !open ? null : x -> { try { pl.dungeons.choose(p, c.id()); party(p); } catch (Reject e) { pl.fail(p, e); } });
            }
            ui.nav(m, () -> dungeons(p));
            ui.open(m);
        });
    }

    /** Window of the owner: who goes along and the start. */
    public void party(Player p) {
        ui.view(p, "dungeons", s -> {
            var y = pl.dungeons.party(s.id);
            if (y == null || y.challenge == null || !y.owner.equals(p.getUniqueId())) { dungeons(p); return; }
            Play.Challenge ch = pl.cfg.play.challenges.get(y.challenge);
            Menu m = ui.menu(p, "party", "count", y.members.size(), "limit", pl.cfg.play.maxPlayers);
            ui.set(m, pl.layout.spot("party", "about").slot(), ui.item(p, icon(ch), "menu.dungeon-list.card", about(p, s, ch), "challenge", name(p, ch), "branch", word(p, "branch-" + ch.branch())), null);
            int i = 9;
            var order = s.members.entrySet().stream().sorted(java.util.Comparator.comparing((Map.Entry<UUID, IslandState.Member> e) -> !e.getKey().equals(y.owner)).thenComparing(e -> Bukkit.getPlayer(e.getKey()) == null)).limit(27).toList();
            for (var e : order) {
                UUID u = e.getKey();
                boolean in = y.members.containsKey(u);
                String bad = pl.dungeons.unavailable(s, u);
                String state = u.equals(y.owner) ? "party-you" : bad != null ? "party-" + bad : !in ? "party-out" : y.members.get(u) ? "party-ready" : "party-asked";
                String act = u.equals(y.owner) ? "party-fixed" : in ? "do-uncheck" : bad != null ? "party-cannot" : "do-check";
                List<Component> l = new ArrayList<>(ui.end(p, act));
                Consumer<ClickType> click = act.startsWith("do-") ? c -> once(m, () -> tried(p, () -> pl.dungeons.toggle(p, u), () -> party(p))) : null;
                Object[] kv = {"player", e.getValue().name(), "state", state};
                ui.set(m, i++, bad != null && bad.equals("offline") ? ui.item(p, Material.SKELETON_SKULL, "menu.party.member", l, kv) : ui.head(p, u, "menu.party.member", l, kv), click);
            }
            long ready = y.members.values().stream().filter(x -> x).count();
            ui.put(m, "start", c -> once(m, () -> { try { pl.dungeons.start(p); } catch (Reject e) { pl.fail(p, e); party(p); } }), "count", ready, "total", (long) y.members.size());
            ui.put(m, "refresh", c -> party(p));
            ui.put(m, "cancel", c -> tried(p, () -> pl.dungeons.cancel(p), () -> dungeons(p)));
            ui.nav(m, () -> branch(p, ch.branch()));
            ui.open(m);
        });
    }

    /** Window of an invited member: only yes or no. */
    public void invite(Player p) {
        ui.view(p, "dungeons", s -> {
            var y = pl.dungeons.asked(p.getUniqueId());
            if (y == null) { pl.fail(p, new Reject("party-none")); return; }
            Play.Challenge ch = pl.cfg.play.challenges.get(y.challenge);
            Menu m = ui.menu(p, "party-invite");
            ui.set(m, pl.layout.spot("party-invite", "about").slot(), ui.item(p, icon(ch), "menu.dungeon-list.card", about(p, s, ch), "challenge", name(p, ch), "branch", word(p, "branch-" + ch.branch())), null);
            ui.put(m, "ready", c -> { p.closeInventory(); tried(p, () -> pl.dungeons.answer(p, true), () -> { }); });
            ui.put(m, "decline", c -> { p.closeInventory(); tried(p, () -> pl.dungeons.answer(p, false), () -> { }); });
            ui.nav(m, () -> dungeons(p));
            ui.open(m);
        });
    }

    public void giveUp(Player p) {
        var r = pl.dungeons.run(p.getUniqueId());
        if (r == null) { tried(p, () -> pl.dungeons.leave(p), () -> { }); return; }
        ui.confirm(p, Material.OAK_DOOR, "menu.give-up-question", List.of(), op -> { p.closeInventory(); tried(p, () -> pl.dungeons.leave(p), () -> { }); }, null, "challenge", name(p, r.ch));
    }

    // ------------------------------------------------------------------ spawner shop

    public void shop(Player p, int page) {
        ui.view(p, "spawner-stacks", s -> {
            Menu m = ui.menu(p, "spawner-shop");
            var l = pl.cfg.play.species.values().stream().filter(Play.Species::enabled).sorted(java.util.Comparator.comparing((Play.Species x) -> !s.unlocks.containsKey(x.id())).thenComparingLong(Play.Species::price)).toList();
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) {
                Play.Species x = l.get(page * 45 + i);
                boolean open = s.unlocks.containsKey(x.id());
                List<Component> d = rows(pl.line(p, "menu.spawner-price", "amount", x.price()), pl.line(p, "menu.spawner-challenge", "challenge", name(p, pl.cfg.play.challenges.get(x.challenge()))), pl.line(p, "menu.spawner-place", "environment", "environment-" + x.environment().toLowerCase(java.util.Locale.ROOT)));
                if (x.mobcoins() > 0) d.add(pl.line(p, "menu.spawner-coins", "amount", x.mobcoins()));
                d.addAll(ui.end(p, !open ? s.owner.equals(p.getUniqueId()) ? "do-dungeon" : "spawner-locked" : "do-buy"));
                ui.set(m, i, ui.item(p, open ? egg(x.id()) : Material.GRAY_DYE, "menu.spawner-shop.card", d, "mob", mob(p, x.id()), "state", word(p, open ? "state-unlocked" : "state-locked")), open ? c -> buy(p, x.id(), page) : c -> branch(p, pl.cfg.play.challenges.get(x.challenge()).branch()));
            }
            ui.put(m, "limit", null, "amount", s.spawnerUnits(), "limit", Game.spawnerLimit(s, pl.cfg));
            int wait = pl.store.deliveries(p.getUniqueId()).stream().mapToInt(d -> d.amount()).sum();
            if (wait > 0) ui.put(m, "waiting", c -> once(m, () -> { p.closeInventory(); pl.payouts.deliver(p, true); }), "amount", wait);
            ui.nav(m, () -> ui.main(p), page, (l.size() + 44) / 45, n -> shop(p, n));
            ui.open(m);
        });
    }

    private void buy(Player p, String id, int page) {
        ui.view(p, "spawner-stacks", s -> {
            Play.Species x = pl.cfg.play.sale(id);
            if (x == null) { shop(p, page); return; }
            Menu m = ui.menu(p, "spawner-buy");
            int[] n = {1, 8, 16, 64};
            MenuLayout.Spot at = pl.layout.spot("spawner-buy", "amount");
            for (int i = 0; i < n.length; i++) {
                int k = n[i];
                long price = Math.multiplyExact(x.price(), (long) k);
                if (k > pl.cfg.play.maxSpawnerStack) continue;
                List<Component> l = ui.price(p, price, 0, Map.of());
                ItemStack it = ui.item(p, egg(id), "menu.spawner-buy.amount", join(l, ui.end(p, Menus.afford(s, price, 0, "do-buy"))), "amount", k, "mob", mob(p, id));
                it.setAmount(k);
                ui.set(m, at.slot() + i, it, c -> ui.confirm(p, egg(id), "menu.spawner-question", l, op -> pl.spawners.buy(p, op, id, k, ui.after(p, () -> shop(p, page))), () -> buy(p, id, page), "amount", k, "mob", mob(p, id)));
            }
            ui.nav(m, () -> shop(p, page));
            ui.open(m);
        });
    }

    /** Window of one placed spawner. */
    public void spawner(Player p, String spot) {
        ui.view(p, "spawner-stacks", s -> {
            Spawner r = s.spawners.get(spot);
            if (r == null) { pl.fail(p, new Reject("changed")); return; }
            Menu m = ui.menu(p, "spawner");
            ui.set(m, pl.layout.spot("spawner", "about").slot(), ui.item(p, egg(r.species()), "menu.spawner.about", List.of(), "mob", mob(p, r.species()), "amount", r.amount(), "limit", pl.cfg.play.maxSpawnerStack, "seconds", pl.cfg.play.interval, "state", "spawner-" + pl.spawners.state(spot)), null);
            Runnable again = ui.after(p, () -> { IslandState n = pl.store.ofPlayer(p.getUniqueId()); if (n != null && n.spawners.containsKey(spot)) spawner(p, spot); else p.closeInventory(); });
            ui.put(m, "add-one", c -> once(m, () -> pl.spawners.add(p, spot, 1, again)));
            ui.put(m, "add-all", c -> once(m, () -> pl.spawners.add(p, spot, Integer.MAX_VALUE, again)));
            ui.put(m, "take-one", c -> once(m, () -> pl.spawners.take(p, spot, 1, again)));
            ui.put(m, "take-number", c -> ui.ask(p, "ask.amount", t -> { try { int n = Integer.parseInt(t); if (n < 1) throw new NumberFormatException(); pl.spawners.take(p, spot, n, () -> { }); } catch (NumberFormatException e) { pl.fail(p, new Reject("bad-number")); } }));
            ui.put(m, "take-all", c -> once(m, () -> pl.spawners.take(p, spot, Integer.MAX_VALUE, again)));
            ui.nav(m, null);
            ui.open(m);
        });
    }

    // ------------------------------------------------------------------ mining cubes

    public void cubes(Player p) {
        ui.view(p, "mining-cubes", s -> {
            Menu m = ui.menu(p, "cubes");
            int i = pl.layout.spot("cubes", "first").slot();
            for (var e : s.cubes.entrySet()) {
                Cube c = e.getValue();
                ui.set(m, i++, ui.item(p, c.side() == 3 ? Material.IRON_ORE : Material.DIAMOND_ORE, "menu.cubes.card", ui.end(p, "do-open"), "side", c.side(), "state", word(p, c.placed() ? "cube-placed" : "cube-stored"), "level", c.quality() + 1, "next", c.tempo() + 1, "amount", c.stored(), "capacity", pl.cfg.play.sides.get(c.side()).storage()), x -> cube(p, e.getKey()));
            }
            if (s.cubes.isEmpty()) ui.put(m, "first", null);
            for (int side : new int[]{3, 5}) {
                long coins = pl.cfg.play.sides.get(side).coins();
                boolean full = s.cubes.size() >= pl.cfg.play.cubesPerIsland;
                List<Component> l = ui.price(p, coins, 0, Map.of());
                ui.put(m, "buy-" + side, join(l, ui.end(p, full ? "cubes-full" : Menus.afford(s, coins, 0, "do-buy"))), full ? null : x -> ui.confirm(p, side == 3 ? Material.IRON_ORE : Material.DIAMOND_ORE, "menu.cubes.buy-" + side, l, op -> pl.act(p, op, "cube-buy", t -> PlayRules.buyCube(t, pl.cfg, side), id -> {
                    pl.report(p, "cube.bought", coins, 0, Map.of(), 0, 0, Map.of(), "side", side);
                    pl.sound(p, true);
                    ui.after(p, () -> cube(p, id)).run();
                }), () -> cubes(p), "storage", pl.cfg.play.sides.get(side).storage()), "storage", pl.cfg.play.sides.get(side).storage());
            }
            ui.nav(m, () -> ui.main(p));
            ui.open(m);
        });
    }

    private void cube(Player p, String id) {
        ui.view(p, "mining-cubes", s -> {
            Cube c = s.cubes.get(id);
            if (c == null) { cubes(p); return; }
            Menu m = ui.menu(p, "cube");
            if (c.placed()) ui.put(m, "lift", x -> ui.confirm(p, Material.PISTON, "menu.cube-lift-question", List.of(), op -> pl.cubes.lift(p, op, id, ui.after(p, () -> cube(p, id))), () -> cube(p, id), "side", c.side()));
            else ui.put(m, "place", x -> pl.cubes.preview(p, id), "side", c.side());
            for (boolean q : new boolean[]{true, false}) {
                int lv = q ? c.quality() : c.tempo();
                long[] coins = q ? pl.cfg.play.qualityCoins : pl.cfg.play.tempoCoins;
                boolean max = lv >= coins.length;
                List<Component> l = ui.section(p, "stats", List.of(pl.line(p, "menu.level", "level", lv + 1, "max", coins.length + 1)));
                if (q) for (var w : pl.cfg.play.quality.get(Math.min(max ? lv : lv + 1, pl.cfg.play.quality.size() - 1)).entrySet()) l.add(pl.line(p, "menu.weight", "percent", w.getValue(), "block", w.getKey()));
                else { l.add(pl.line(p, "menu.cube-now", "seconds", pl.cfg.play.tempoSeconds[Math.min(lv, pl.cfg.play.tempoSeconds.length - 1)])); if (!max) l.add(pl.line(p, "menu.cube-then", "seconds", pl.cfg.play.tempoSeconds[lv + 1])); }
                if (!max) l.addAll(ui.price(p, coins[lv], 0, Map.of()));
                String k = q ? "quality" : "tempo";
                ui.put(m, k, join(l, ui.end(p, max ? "maximum" : Menus.afford(s, coins[lv], 0, "do-upgrade"))), max ? null : x -> ui.confirm(p, Material.valueOf(pl.layout.spot("cube", k).icon()), "menu.cube." + k, l, op -> pl.act(p, op, "cube-upgrade", t -> { PlayRules.upgradeCube(t, pl.cfg, id, q, lv); return null; }, v -> {
                    pl.report(p, "upgraded", coins[lv], 0, Map.of(), 0, 0, Map.of(), "upgrade", "upgrade-cube-" + k, "level", lv + 2);
                    pl.sound(p, true);
                    ui.after(p, () -> cube(p, id)).run();
                }), () -> cube(p, id)));
            }
            ui.put(m, "storage", x -> storage(p, id), "amount", c.stored(), "capacity", pl.cfg.play.sides.get(c.side()).storage());
            ui.nav(m, () -> cubes(p));
            ui.open(m);
        });
    }

    private void storage(Player p, String id) {
        pl.payouts.flush();
        ui.view(p, "mining-cubes", s -> {
            Cube c = s.cubes.get(id);
            if (c == null) { cubes(p); return; }
            Menu m = ui.menu(p, "cube-storage");
            Map<String, Long> sell = new TreeMap<>();
            pl.cfg.play.ores.values().forEach(o -> sell.put(o.item(), o.sell()));
            int i = 0;
            long sum = 0;
            Runnable again = ui.after(p, () -> storage(p, id));
            for (var e : c.items().entrySet()) {
                String k = e.getKey();
                long each = sell.getOrDefault(k, 0L);
                sum += each * e.getValue();
                ui.set(m, i++, ui.item(p, Material.valueOf(k), "menu.cube-storage.card", List.of(), "item", pl.msg.label(pl.lang(p), k), "amount", e.getValue(), "coins", each, "money", new Unit("money", each)), x -> {
                    if (x == ClickType.SHIFT_LEFT) sell(p, id, k, each * e.getValue(), e.getValue()); else once(m, () -> pl.cubes.withdraw(p, id, k, x == ClickType.RIGHT ? e.getValue() : 64, again));
                });
            }
            if (i == 0) ui.put(m, "empty", null);
            long all = sum;
            if (all > 0) ui.put(m, "sell-all", x -> sell(p, id, null, all, c.stored()), "coins", all, "money", new Unit("money", all));
            ui.nav(m, () -> cube(p, id));
            ui.open(m);
        });
    }
    private void sell(Player p, String id, String item, long coins, long n) {
        ui.confirm(p, item == null ? Material.GOLD_INGOT : Material.valueOf(item), "menu.cube-sell-question", List.of(), op -> pl.cubes.sell(p, op, id, item, ui.after(p, () -> storage(p, id))), () -> storage(p, id), "amount", n, "coins", coins, "money", new Unit("money", coins));
    }

    // ------------------------------------------------------------------ MobCoins and weapons

    public void mobcoins(Player p) {
        if (!pl.cfg.on("mobcoins")) { pl.fail(p, new Reject("feature-off")); return; }
        UUID u = p.getUniqueId();
        Menu m = ui.menu(p, "mobcoins");
        ui.put(m, "balance", null, "amount", pl.store.wallet(u) + pl.payouts.pending(u), "total", pl.store.walletEarned(u) + pl.payouts.pending(u));
        if (pl.cfg.on("weapons")) ui.put(m, "weapons", c -> weapons(p));
        ui.put(m, "history", c -> history(p, 0));
        ui.put(m, "about", null);
        ui.nav(m, () -> ui.main(p));
        ui.open(m);
    }

    private void history(Player p, int page) {
        pl.payouts.flush();
        pl.store.walletLog(p.getUniqueId(), 90).whenComplete((l, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(p, e); return; }
            Menu m = ui.menu(p, "mobcoin-history");
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) {
                Object[] r = l.get(page * 45 + i);
                long n = ((Number) r[3]).longValue(), min = Math.max(0, System.currentTimeMillis() - ((Number) r[6]).longValue()) / 60_000;
                ui.set(m, i, ui.item(p, n > 0 ? Material.LIME_DYE : Material.RED_DYE, n > 0 ? "menu.mobcoin-history.in" : "menu.mobcoin-history.out", List.of(), "amount", Math.abs(n), "unit", new Unit("mobcoins", Math.abs(n)), "reason", reason(p, String.valueOf(r[5])), "balance", ((Number) r[4]).longValue(), "hours", min / 60, "minutes", min % 60), null);
            }
            ui.nav(m, () -> mobcoins(p), page, (l.size() + 44) / 45, n -> history(p, n));
            ui.open(m);
        }));
    }
    private Raw reason(Player p, String t) {
        String[] k = t.split(":", 2);
        if (k[0].equals("dungeon") && k.length > 1 && pl.cfg.play.challenges.containsKey(k[1])) return name(p, pl.cfg.play.challenges.get(k[1]));
        if (k[0].equals("weapon") && k.length > 1 && pl.cfg.play.weapons.containsKey(k[1])) return new Raw(pl.cfg.play.weapons.get(k[1]).name().get(pl.lang(p)));
        return new Raw(pl.msg.name(pl.lang(p), "reason-" + k[0]));
    }

    public void weapons(Player p) {
        if (!pl.cfg.on("weapons")) { pl.fail(p, new Reject("feature-off")); return; }
        UUID u = p.getUniqueId();
        long have = pl.store.wallet(u) + pl.payouts.pending(u);
        Menu m = ui.menu(p, "weapons");
        int i = pl.layout.spot("weapons", "first").slot();
        for (Play.Weapon w : pl.cfg.play.weapons.values()) {
            Weapon r = pl.store.weapon(u, w.id());
            int g = r == null ? 0 : Math.min(r.grade(), w.max());
            List<Component> l = new ArrayList<>();
            for (int k = Math.max(1, g); k <= Math.min(w.max(), g + 1); k++) {
                l.addAll(ui.section(p, k == g ? "weapon-now" : "weapon-next", List.of(pl.line(p, "menu.weapon-level", "level", k, "max", w.max()), pl.line(p, "menu.weapon-bonus", "percent", w.bonus()[k - 1]), pl.line(p, "weapon.ability." + w.ability().toLowerCase(java.util.Locale.ROOT), "value", w.power()[k - 1]))));
            }
            boolean max = g >= w.max();
            long price = max ? 0 : w.coins()[g];
            if (!max) l.addAll(ui.section(p, "price", List.of(pl.line(p, "menu.mobcoins-price", "amount", price), pl.line(p, "menu.mobcoins-have", "amount", have))));
            boolean lost = g > 0 && !pl.gear.has(p, w.id());
            List<Component> q = new ArrayList<>(l);
            l.addAll(ui.end(p, lost ? "do-weapon-again" : max ? "maximum" : have < price ? "need-mobcoins" : g == 0 ? "do-buy" : "do-upgrade"));
            Object[] kv = {"weapon", new Raw(w.name().get(pl.lang(p))), "target", word(p, "target-" + w.target().toLowerCase(java.util.Locale.ROOT))};
            ui.set(m, i++, ui.item(p, Material.valueOf(w.item()), "menu.weapons.card", l, kv), lost ? c -> once(m, () -> pl.gear.issue(p, w.id(), ui.after(p, () -> weapons(p)))) : max ? null
                    : c -> ui.confirm(p, Material.valueOf(w.item()), "menu.weapons.card", q, op -> pl.gear.buy(p, op, w.id(), g, ui.after(p, () -> weapons(p))), () -> weapons(p), kv));
        }
        ui.nav(m, () -> mobcoins(p));
        ui.open(m);
    }

    // ------------------------------------------------------------------ enchants

    /** slot is the chosen inventory slot, -1 takes the main hand. */
    public void enchants(Player p, int chosen) {
        if (!pl.cfg.on("xp-enchants")) { pl.fail(p, new Reject("feature-off")); return; }
        int slot = chosen < 0 ? p.getInventory().getHeldItemSlot() : chosen;
        ItemStack i = p.getInventory().getItem(slot);
        Menu m = ui.menu(p, "enchants");
        m.own = k -> enchants(p, k);
        int have = p.calculateTotalExperiencePoints();
        String g = Gear.group(i);
        boolean fits = !g.isEmpty() && i.getAmount() == 1;
        if (fits) m.getInventory().setItem(pl.layout.spot("enchants", "item").slot(), i.clone()); else ui.put(m, "item", null);
        ui.put(m, "points", null, "amount", have, "level", p.getLevel());
        int at = pl.layout.spot("enchants", "first").slot();
        for (Play.Enchant x : pl.cfg.play.enchants.values()) {
            int lv = fits ? Math.min(x.max(), pl.gear.enchants(i).getOrDefault(x.id(), 0)) : 0;
            boolean max = lv >= x.max(), on = fits && x.on().contains(g);
            String effect = "enchant.effect." + x.id().replace('_', '-');
            List<Component> l = ui.section(p, "stats", new ArrayList<>(List.of(pl.line(p, "menu.level", "level", lv, "max", x.max()))));
            if (lv > 0) { l.add(pl.line(p, "menu.enchant-now")); l.add(pl.line(p, effect, "value", x.value(lv))); }
            if (!max) { l.add(pl.line(p, "menu.enchant-then")); l.add(pl.line(p, effect, "value", x.value(lv + 1))); }
            long price = max ? 0 : x.xp()[lv];
            if (!max) {
                List<Component> c = new ArrayList<>(List.of(pl.line(p, "menu.points-price", "amount", price), pl.line(p, "menu.points-have", "amount", have, "level", p.getLevel())));
                if (have >= price) c.add(pl.line(p, "menu.points-after", "amount", have - price, "level", XpMath.level((int) (have - price))));
                l.addAll(ui.section(p, "price", c));
            }
            Object[] kv = {"enchant", new Raw(x.name().get(pl.lang(p)))};
            List<Component> q = new ArrayList<>(l);
            l.addAll(ui.end(p, !fits ? "enchant-none" : !on ? "enchant-not-this" : max ? "maximum" : have < price ? "need-points" : "do-enchant"));
            ui.set(m, at++, ui.item(p, Material.valueOf(x.icon()), "menu.enchants.card", l, kv), !on || max || have < price ? null : c -> { ItemStack seen = i.clone(); ui.confirm(p, Material.valueOf(x.icon()), "menu.enchants.card", q, op -> pl.gear.enchant(p, slot, seen, x.id(), lv, ui.after(p, () -> enchants(p, slot))), () -> enchants(p, slot), kv); });
        }
        ui.nav(m, () -> ui.main(p));
        ui.open(m);
    }
}
