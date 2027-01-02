package net.omnessempire.skyblock.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Settings.Crop;
import net.omnessempire.skyblock.config.Settings.Mission;
import net.omnessempire.skyblock.config.Settings.Order;
import net.omnessempire.skyblock.config.Settings.ToolStep;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Member;
import net.omnessempire.skyblock.data.IslandState.Plot;
import net.omnessempire.skyblock.data.IslandState.PlotState;
import net.omnessempire.skyblock.data.IslandState.Role;
import net.omnessempire.skyblock.data.IslandState.Tool;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.PlayerRow;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Game.Price;
import net.omnessempire.skyblock.game.Game.Status;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.msg.Messages;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.world.HarvestService;
import net.omnessempire.skyblock.world.Transfers;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/** All player windows. Every action is checked again by the rules when it is confirmed. */
public final class Menus implements Listener {
    private record Ask(Consumer<String> then, long until) {}
    private final OmnessSkyBlock pl;
    private final Map<UUID, Ask> asks = new ConcurrentHashMap<>();
    private final Set<UUID> tracked = new HashSet<>();

    public Menus(OmnessSkyBlock pl) { this.pl = pl; }

    // ------------------------------------------------------------------ window basics

    Menu menu(Player p, String id, Object... kv) { return new Menu(p, id, pl.layout.size(id), pl.msg.title(pl.lang(p), "menu." + id + ".title", kv)); }

    static Component plain(Component c) { return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE); }

    /** First line of the text is the item name, the others are its description. A line "~" marks the place for more. */
    ItemStack item(Player p, Material icon, String key, List<Component> more, Object... kv) { return item(p, icon, key, more, false, kv); }

    ItemStack item(Player p, Material icon, String key, List<Component> more, boolean question, Object... kv) {
        ItemStack i = new ItemStack(icon.isItem() ? icon : Material.PAPER);
        List<Component> t = pl.msg.lines(pl.lang(p), key, kv), l = new ArrayList<>();
        int cut = 0;
        while (cut < t.size() && !Messages.plain(t.get(cut)).equals("~")) cut++;
        l.addAll(t.subList(0, cut)); l.addAll(more);
        // The last line is the only action, in a question it always points to the confirmation.
        if (question) l.addAll(end(p, "confirm.ask")); else if (cut < t.size()) l.addAll(t.subList(cut + 1, t.size()));
        for (int k = l.size() - 1; k >= 0; k--) if (Messages.plain(l.get(k)).isEmpty() && (k == l.size() - 1 || Messages.plain(l.get(k + 1)).isEmpty())) l.remove(k);
        i.editMeta(m -> {
            if (!l.isEmpty()) m.displayName(plain(l.removeFirst()).decorate(TextDecoration.BOLD));
            m.lore(l.stream().map(Menus::plain).toList());
            m.addItemFlags(ItemFlag.values());
        });
        return i;
    }

    void set(Menu m, int slot, ItemStack i, Consumer<ClickType> act) { m.getInventory().setItem(slot, i); if (act != null) m.actions.put(slot, act); else m.actions.remove(slot); }

    void put(Menu m, String item, List<Component> more, Consumer<ClickType> act, Object... kv) {
        MenuLayout.Spot s = pl.layout.spot(m.id, item);
        if (s == null) throw new IllegalStateException("menus.yml misses " + m.id + "." + item);
        set(m, s.slot(), item(m.player, Material.valueOf(s.icon()), "menu." + m.id + "." + item, more, kv), act);
    }
    void put(Menu m, String item, Consumer<ClickType> act, Object... kv) { put(m, item, List.of(), act, kv); }

    /** Lower row: back, previous, close, next and help. */
    void nav(Menu m, Runnable back, int page, int pages, Consumer<Integer> turn) {
        int size = m.getInventory().getSize();
        String n = "nav" + size;
        for (String k : List.of("back", "previous", "close", "next", "help")) {
            Runnable r = switch (k) {
                case "back" -> back; case "close" -> m.player::closeInventory; case "help" -> () -> help(m.player, m.id, back);
                case "previous" -> page > 0 ? () -> turn.accept(page - 1) : null;
                default -> page + 1 < pages ? () -> turn.accept(page + 1) : null;
            };
            MenuLayout.Spot s = pl.layout.spot(n, k);
            if (r == null || s == null || m.actions.containsKey(s.slot())) continue;
            set(m, s.slot(), item(m.player, Material.valueOf(s.icon()), "menu.nav." + k, List.of(), "page", page + 1, "pages", Math.max(1, pages)), c -> r.run());
        }
    }
    void nav(Menu m, Runnable back) { nav(m, back, 0, 1, null); }

    void open(Menu m) { m.player.openInventory(m.getInventory()); }

    interface View { void show(IslandState s); }
    /** Opens a view for a member or answers with the reason. */
    void view(Player p, String feature, View v) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            if (!s.status.equals("READY")) throw new Reject("island-busy");
            if (feature != null && !pl.cfg.on(feature)) throw new Reject("feature-off");
            v.show(s);
        } catch (Reject e) { pl.fail(p, e); }
    }

    List<Component> price(Player p, long coins, long xp, Map<String, Long> items) {
        String lang = pl.lang(p);
        List<Component> l = pl.rows(lang, coins, xp, items);
        return section(p, "price", l.isEmpty() ? List.of(pl.msg.line(lang, "menu.free")) : l);
    }
    /** Empty line, bold heading and its rows. */
    List<Component> section(Player p, String key, List<Component> rows) {
        List<Component> l = new ArrayList<>(List.of(Component.empty(), pl.line(p, "menu." + key)));
        l.addAll(rows);
        return l;
    }
    /** Last line of a description: one action or one condition. */
    List<Component> end(Player p, String key, Object... kv) { return List.of(Component.empty(), pl.line(p, "menu." + key, kv)); }
    static String afford(IslandState s, long coins, long xp, String then) { return s.coinsFree() < coins ? "need-coins" : s.xpFree() < xp ? "need-xp" : then; }
    List<Component> value(Player p, String label, String k, Object v) { return List.of(Component.textOfChildren(pl.line(p, "menu." + label), pl.line(p, "menu.value-" + k, "value", v))); }
    static List<Component> both(List<Component> a, List<Component> b) { List<Component> l = new ArrayList<>(a); l.addAll(b); return l; }

    /** Neutral question with the exact summary. yes receives an operation id that works once. */
    public void confirm(Player p, Material icon, String key, List<Component> more, Consumer<String> yes, Runnable no, Object... kv) {
        Menu m = menu(p, "confirm");
        put(m, "decline", c -> { if (no == null) p.closeInventory(); else no.run(); });
        set(m, pl.layout.spot("confirm", "summary").slot(), item(p, icon, key, more, true, kv), null);
        put(m, "accept", c -> { if (m.busy) return; m.busy = true; Bukkit.getScheduler().runTaskLater(pl, () -> m.busy = false, 20); yes.accept(m.op("yes")); });
        open(m);
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.LOWEST) public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (m.own != null && e.getClickedInventory() == e.getView().getBottomInventory() && e.getClick() == ClickType.LEFT && e.getWhoClicked().equals(m.player)) {
            int k = e.getSlot();
            Bukkit.getScheduler().runTask(pl, () -> { if (m.player.isOnline() && showing(m.player, m)) m.own.accept(k); });
            return;
        }
        if (e.getClickedInventory() != e.getView().getTopInventory() || !e.getWhoClicked().equals(m.player) || Bukkit.getCurrentTick() - m.openedTick < 2) return;
        if (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT && e.getClick() != ClickType.SHIFT_LEFT) return;
        Consumer<ClickType> a = m.actions.get(e.getSlot());
        if (a == null) return;
        // Opening another window inside the click event is not safe, so the action runs right after it.
        Bukkit.getScheduler().runTask(pl, () -> { if (m.player.isOnline() && m.player.getOpenInventory().getTopInventory().getHolder(false) == m) a.accept(e.getClick()); });
    }
    @EventHandler(priority = EventPriority.LOWEST) public void onDrag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }
    @EventHandler public void onClose(InventoryCloseEvent e) { if (e.getInventory().getHolder(false) instanceof Menu m) m.getInventory().clear(); }

    public void close(Player p) { asks.remove(p.getUniqueId()); if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) p.closeInventory(); }
    public void closeAll() { Bukkit.getOnlinePlayers().forEach(this::close); }
    public void quit(Player p) { asks.remove(p.getUniqueId()); tracked.remove(p.getUniqueId()); }
    boolean showing(Player p, Menu m) { return p.getOpenInventory().getTopInventory().getHolder(false) == m; }
    /** Shows a view after a change only when the player still looks at this plugin. */
    Runnable after(Player p, Runnable r) { return () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) r.run(); }; }

    // ------------------------------------------------------------------ typed answers and chat

    public void ask(Player p, String key, Consumer<String> then) {
        p.closeInventory();
        asks.put(p.getUniqueId(), new Ask(then, System.currentTimeMillis() + 30_000));
        pl.say(p, key, "seconds", 30L, "cancel", "x");
    }

    /** Called from the chat thread. True when the text was an answer and must not reach the chat. */
    public boolean input(Player p, String text) {
        Ask a = asks.remove(p.getUniqueId());
        if (a == null) return false;
        if (a.until < System.currentTimeMillis()) { pl.say(p, "ask.expired"); return true; }
        if (text.equalsIgnoreCase("x")) { pl.say(p, "ask.cancelled"); return true; }
        pl.sync(() -> { if (p.isOnline()) a.then.accept(text.trim()); });
        return true;
    }

    /** Reaches exactly the members at the moment of sending. */
    public void teamChat(Player p, String text) {
        try {
            if (!pl.cfg.on("team-chat") || !pl.cfg.on("teams")) throw new Reject("chat-off");
            IslandState s = pl.own(p.getUniqueId());
            if (text.isBlank()) throw new Reject("empty-message");
            for (Player m : pl.members(s)) m.sendMessage(pl.msg.chat(pl.lang(m), "team", "sender", pl.msg.name(pl.lang(m), role(s.role(p.getUniqueId()))) + " " + p.getName(), "message", new Raw(text)));
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void toggleChat(Player p) {
        try {
            if (!pl.cfg.on("team-chat") || !pl.cfg.on("teams")) throw new Reject("chat-off");
            pl.own(p.getUniqueId());
            PlayerRow r = pl.store.player(p.getUniqueId());
            pl.savePlayer(new PlayerRow(p.getUniqueId(), p.getName(), r.lang(), !r.teamChat(), r.track())).whenComplete((v, e) -> pl.sync(() -> { if (e != null) pl.fail(p, e); else pl.say(p, r.teamChat() ? "members.chat-public" : "members.chat-team"); }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void language(Player p, String lang, Runnable then) {
        if (!pl.cfg.playerLang) { pl.fail(p, new Reject("feature-off")); return; }
        if (!pl.ready) { pl.fail(p, new Reject("storage")); return; }
        PlayerRow r = pl.store.player(p.getUniqueId());
        String n = lang != null ? lang : pl.lang(p).equals("hr") ? "en" : "hr";
        pl.savePlayer(new PlayerRow(p.getUniqueId(), p.getName(), n, r.teamChat(), r.track())).whenComplete((v, e) -> pl.sync(() -> { if (e != null) { pl.fail(p, e); return; } pl.say(p, "language", "language", "lang-" + n); pl.harvest.checkTools(p); then.run(); }));
    }

    /** Progress of the followed mission, at most about once a second. */
    public void track(Player p, IslandState s) {
        if (p == null || !pl.cfg.on("mission-system")) return;
        String id = pl.store.player(p.getUniqueId()).track();
        if (id == null || !pl.cfg.missions.containsKey(id) || !tracked.add(p.getUniqueId())) return;
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            tracked.remove(p.getUniqueId());
            IslandState n = pl.store.ofPlayer(p.getUniqueId());
            Mission m = pl.cfg.missions.get(id);
            if (n == null || m == null || !p.isOnline()) return;
            long[] t = totals(m, Game.view(n, pl.cfg, m, p.getUniqueId(), System.currentTimeMillis()).progress());
            pl.bar(p, "progress", "mission", new Raw(m.name().get(pl.lang(p))), "done", t[0], "total", t[1]);
        }, 30);
    }
    private static long[] totals(Mission m, long[] progress) { return new long[]{Arrays.stream(progress).sum(), m.objectives().stream().mapToLong(o -> o.amount()).sum()}; }

    // ------------------------------------------------------------------ island

    private static String role(Role r) { return "role-" + (r == null ? "visitor" : r.name().toLowerCase(java.util.Locale.ROOT)); }

    public void main(Player p) {
        if (!pl.ready) { pl.fail(p, new Reject("storage")); return; }
        if (pl.store.ofPlayer(p.getUniqueId()) == null) { select(p, null); return; }
        view(p, null, s -> {
            Menu m = menu(p, "main");
            put(m, "summary", null, "island", new Raw(s.name), "role", role(s.role(p.getUniqueId())), "members", s.members.size(), "coins", s.coinsFree(), "money", new Unit("money", s.coinsFree()), "size", Game.radius(s, pl.cfg) * 2 + 1);
            put(m, "home", c -> { p.closeInventory(); pl.islands.home(p); });
            put(m, "team", c -> team(p));
            if (pl.cfg.on("garden")) put(m, "garden", c -> garden(p), "xp", s.xpFree());
            if (pl.cfg.on("mission-system")) put(m, "missions", c -> missions(p), "ready", ready(p, s));
            if (pl.cfg.on("island-upgrades")) put(m, "upgrades", c -> upgrades(p, false));
            put(m, "bank", c -> bank(p), "mail", mail(p, s).size());
            if (pl.cfg.on("visits")) put(m, "visits", c -> visits(p, 0));
            if (pl.cfg.on("ranking")) put(m, "rank", c -> rank(p));
            if (pl.worlds.nether != null) put(m, "nether", c -> { p.closeInventory(); pl.islands.dimension(p, pl.worlds.nether); });
            if (pl.worlds.end != null) put(m, "end", c -> { p.closeInventory(); pl.islands.dimension(p, pl.worlds.end); });
            put(m, "settings", c -> settings(p));
            pl.play.main(m, p, s);
            nav(m, null);
            open(m);
        });
    }

    private long ready(Player p, IslandState s) { return pl.cfg.missions.values().stream().filter(x -> pl.cfg.available(x) && Game.view(s, pl.cfg, x, p.getUniqueId(), System.currentTimeMillis()).status() == Status.READY).count(); }

    /** reset is the kind of a running reset or null for a new island. */
    public void select(Player p, String reset) {
        Menu m = menu(p, "select");
        pl.cfg.templates.forEach((k, on) -> { if (on) put(m, k, c -> chosen(p, k, reset)); });
        if (pl.cfg.playerLang) put(m, "language", c -> language(p, null, () -> select(p, reset)));
        open(m);
    }

    private void chosen(Player p, String type, String reset) {
        List<Component> l = section(p, "chest", pl.rows(pl.lang(p), 0, 0, pl.cfg.starterItems));
        confirm(p, Material.valueOf(pl.layout.spot("select", type).icon()), "menu.select." + type, l, op -> { p.closeInventory(); if (reset != null) pl.islands.askCode(p, "reset", type); else pl.islands.create(p, type); }, () -> select(p, reset));
    }

    /** First steps, each reachable without finishing another. */
    public void guide(Player p) {
        view(p, null, s -> {
            Menu m = menu(p, "guide");
            put(m, "chest", c -> { p.closeInventory(); pl.islands.home(p); });
            put(m, "generator", c -> { p.closeInventory(); steps(p, "guide.generator", null); });
            put(m, "friend", c -> askInvite(p));
            if (pl.cfg.on("garden")) put(m, "harvest", c -> { p.closeInventory(); pl.garden.enter(p); });
            nav(m, () -> main(p));
            open(m);
        });
    }

    public void help(Player p, String id, Runnable back) {
        p.closeInventory();
        String key = "help-text." + id;
        pl.say(p, pl.msg.has(key) ? key : "help-text.general", "command", "/is help");
        if (id.equals("garden")) pl.say(p, "help", "command", "/garden");
    }
    private void steps(Player p, String key, Component last) {
        List<Component> l = new ArrayList<>(List.of(pl.line(p, key + "-title")));
        for (int i = 1; i <= 4; i++) l.add(pl.line(p, key + i));
        if (last != null) l.add(last);
        p.sendMessage(pl.msg.block(l));
    }

    public void settings(Player p) {
        view(p, null, s -> {
            Menu m = menu(p, "settings");
            if (s.owner.equals(p.getUniqueId())) put(m, "permissions", c -> permissions(p, Role.MEMBER, 0));
            if (pl.cfg.on("visits")) put(m, "lock", c -> lock(p, !s.locked, () -> settings(p)), "state", s.locked ? "state-locked" : "state-open");
            put(m, "sethome", c -> { p.closeInventory(); pl.islands.setHome(p); });
            if (pl.cfg.playerLang) put(m, "language", c -> language(p, null, () -> settings(p)));
            if (pl.cfg.on("teams") && pl.cfg.on("team-chat")) put(m, "chat", c -> { p.closeInventory(); toggleChat(p); }, "state", pl.store.player(p.getUniqueId()).teamChat() ? "state-on" : "state-off");
            put(m, "guide", c -> guide(p));
            if (s.owner.equals(p.getUniqueId())) put(m, "danger", c -> danger(p)); else put(m, "leave", c -> leave(p));
            nav(m, () -> main(p));
            open(m);
        });
    }

    private void danger(Player p) {
        Menu m = menu(p, "danger");
        put(m, "disband", c -> { p.closeInventory(); pl.islands.askCode(p, "disband", null); });
        if (pl.cfg.on("reset")) put(m, "reset", c -> select(p, "reset"));
        nav(m, () -> settings(p));
        open(m);
    }

    public void leave(Player p) {
        confirm(p, Material.OAK_DOOR, "menu.leave-question", List.of(), op -> { p.closeInventory(); pl.act(p, op, "leave", t -> { Game.leave(t); return t.s; }, s -> { pl.say(p, "members.left"); for (Player m : pl.members(s)) pl.say(m, "members.left-other", "player", p.getName()); }); }, () -> settings(p));
    }

    public void lock(Player p, boolean locked, Runnable then) {
        if (!pl.cfg.on("visits")) { pl.fail(p, new Reject("feature-off")); return; }
        pl.act(p, "lock", t -> { Game.need(t, Perm.LOCK); t.s.locked = locked; return t.s; }, s -> { pl.say(p, locked ? "island.locked" : "island.unlocked"); if (locked) pl.islands.sweep(s); then.run(); });
    }

    // ------------------------------------------------------------------ team

    ItemStack head(Player p, UUID id, String key, List<Component> more, Object... kv) {
        ItemStack i = item(p, Material.PLAYER_HEAD, key, more, kv);
        com.destroystokyo.paper.profile.PlayerProfile f = face(id);
        if (f != null) i.editMeta(SkullMeta.class, m -> m.setPlayerProfile(f));
        return i;
    }

    private record Face(com.destroystokyo.paper.profile.PlayerProfile profile, long at) {}
    private final Map<UUID, Face> faces = new HashMap<>();

    /** Skin of a player, asked at most once an hour. A head without a known skin would be looked up again in every menu. */
    private com.destroystokyo.paper.profile.PlayerProfile face(UUID id) {
        Player on = Bukkit.getPlayer(id);
        if (on != null && on.getPlayerProfile().hasTextures()) return on.getPlayerProfile();
        Face f = faces.get(id);
        if (f == null || System.currentTimeMillis() - f.at > 3_600_000) {
            faces.put(id, new Face(f == null ? null : f.profile, System.currentTimeMillis()));
            // Accounts of servers without Mojang sign-in have no skin to ask for.
            if (id.version() == 4) Bukkit.createProfile(id).update().whenComplete((q, e) -> pl.sync(() -> { if (q != null && q.hasTextures()) faces.put(id, new Face(q, System.currentTimeMillis())); }));
        }
        return f == null ? null : f.profile;
    }

    public void team(Player p) {
        view(p, null, s -> {
            Menu m = menu(p, "team", "members", s.members.size(), "limit", Game.teamLimit(s, pl.cfg));
            int slot = 0;
            for (var e : s.members.entrySet().stream().sorted((a, b) -> b.getValue().role().compareTo(a.getValue().role())).limit(27).toList()) {
                UUID u = e.getKey();
                set(m, slot++, head(p, u, "menu.team.member", both(seen(p, u, e.getValue()), end(p, "do-open")), "player", e.getValue().name(), "role", role(e.getValue().role()), "harvests", s.tool(u).harvests()), c -> member(p, u));
            }
            if (pl.cfg.on("teams")) put(m, "invite", c -> askInvite(p));
            if (pl.cfg.on("teams") && pl.cfg.on("team-chat")) put(m, "chat", c -> { p.closeInventory(); toggleChat(p); });
            put(m, "bans", c -> bans(p, 0), "count", s.bans.size());
            nav(m, () -> main(p));
            open(m);
        });
    }

    private List<Component> seen(Player p, UUID u, Member m) {
        if (Bukkit.getPlayer(u) != null) return List.of(pl.line(p, "menu.online"));
        long h = Math.max(0, System.currentTimeMillis() - m.seen()) / 3_600_000;
        return List.of(pl.line(p, "menu.seen", "days", h / 24, "hours", h % 24));
    }

    public void askInvite(Player p) { ask(p, "ask.player", n -> inviteName(p, n)); }
    public void inviteName(Player p, String name) { Player t = Bukkit.getPlayerExact(name); if (t == null || !p.canSee(t)) pl.fail(p, new Reject("player-offline")); else pl.islands.invite(p, t); }

    private void member(Player p, UUID u) {
        view(p, null, s -> {
            Member b = s.members.get(u);
            if (b == null) { team(p); return; }
            Menu m = menu(p, "member");
            Role mine = s.role(p.getUniqueId());
            Tool t = s.tool(u);
            set(m, pl.layout.spot("member", "head").slot(), head(p, u, "menu.team.member", seen(p, u, b), "player", b.name(), "role", role(b.role()), "harvests", t.harvests()), null);
            if (mine == Role.OWNER && b.role() == Role.MEMBER) put(m, "promote", c -> setRole(p, u, Role.MANAGER, after(p, () -> member(p, u))));
            if (mine == Role.OWNER && b.role() == Role.MANAGER) put(m, "demote", c -> setRole(p, u, Role.MEMBER, after(p, () -> member(p, u))));
            if (mine.compareTo(b.role()) > 0 && Perm.can(s, p.getUniqueId(), Perm.KICK)) put(m, "kick", c -> kick(p, u, b.name()));
            if (mine == Role.OWNER && b.role() != Role.OWNER) put(m, "transfer", c -> { p.closeInventory(); pl.islands.offerTransfer(p, u); });
            if (pl.cfg.on("omnitool") && pl.cfg.on("garden") && Perm.can(s, p.getUniqueId(), Perm.TOOL_UPGRADE)) put(m, "tool", c -> tool(p, u));
            nav(m, () -> team(p));
            open(m);
        });
    }

    public void setRole(Player p, UUID u, Role r, Runnable then) {
        pl.act(p, "role", t -> { Game.setRole(t, u, r); return t.s; }, s -> { for (Player m : pl.members(s)) pl.say(m, "members.role", "player", s.members.get(u).name(), "role", role(r)); then.run(); });
    }
    public void kick(Player p, UUID u, String name) {
        confirm(p, Material.IRON_BOOTS, "menu.kick-question", List.of(), op -> { p.closeInventory(); pl.act(p, op, "kick", t -> { Game.kick(t, u); return t.s; }, s -> { for (Player m : pl.members(s)) pl.say(m, "members.kicked", "player", name); pl.say(Bukkit.getPlayer(u), "members.kicked-you"); }); }, () -> member(p, u), "player", name);
    }

    public void permissions(Player p, Role r, int page) {
        view(p, null, s -> {
            if (!s.owner.equals(p.getUniqueId())) throw new Reject("no-permission");
            Menu m = menu(p, "permissions", "role", role(r));
            int i = 0;
            for (Perm x : Perm.values()) {
                boolean on = Perm.allowed(s, r, x);
                set(m, i++, item(p, on ? Material.LIME_DYE : Material.GRAY_DYE, "menu.permissions.card", List.of(), "permission", permission(x), "state", on ? "state-on" : "state-off"),
                        c -> pl.act(p, m.op("perm:" + x.key), "perm", t -> { Game.setPerm(t, r, x, !on); return null; }, v -> after(p, () -> permissions(p, r, page)).run()));
            }
            put(m, "role", c -> permissions(p, r == Role.MEMBER ? Role.MANAGER : Role.MEMBER, 0), "role", role(r));
            nav(m, () -> settings(p));
            open(m);
        });
    }
    public static String permission(Perm x) { return "perm-" + x.key.replace('.', '-'); }

    public void bans(Player p, int page) {
        view(p, null, s -> {
            Menu m = menu(p, "bans");
            List<Map.Entry<UUID, String>> l = List.copyOf(s.bans.entrySet());
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) { var e = l.get(page * 45 + i); set(m, i, head(p, e.getKey(), "menu.bans.card", List.of(), "player", e.getValue()), c -> unban(p, e.getValue(), after(p, () -> bans(p, 0)))); }
            put(m, "add", c -> ask(p, "ask.player", n -> ban(p, n)));
            nav(m, () -> team(p), page, (l.size() + 44) / 45, n -> bans(p, n));
            open(m);
        });
    }

    /** Known player by exact name, online or seen before. */
    public PlayerRow known(String name) {
        Player o = Bukkit.getPlayerExact(name);
        if (o != null) return new PlayerRow(o.getUniqueId(), o.getName(), null, false, null);
        return pl.store.players().stream().filter(r -> r.name().equalsIgnoreCase(name)).findFirst().orElseThrow(() -> new Reject("player-unknown"));
    }
    public void ban(Player p, String name) {
        try { PlayerRow r = known(name); pl.act(p, "ban", t -> { Game.ban(t, r.id(), r.name()); return t.s; }, s -> { pl.say(p, "members.banned", "player", r.name()); pl.islands.sweep(s); }); } catch (Reject e) { pl.fail(p, e); }
    }
    public void unban(Player p, String name, Runnable then) {
        pl.act(p, "unban", t -> { Game.need(t, Perm.BAN); if (!t.s.bans.values().removeIf(v -> v.equalsIgnoreCase(name))) throw new Reject("player-unknown"); return null; }, v -> { pl.say(p, "members.unbanned", "player", name); then.run(); });
    }

    // ------------------------------------------------------------------ visits, warps and ranking

    public void visits(Player p, int page) {
        view(p, "visits", s -> {
            Menu m = menu(p, "visits");
            List<IslandState> l = pl.store.all().stream().filter(o -> !o.id.equals(s.id) && pl.islands.mayVisit(p, o)).sorted(java.util.Comparator.comparingLong(pl.ranking::worth).reversed()).toList();
            for (int i = 0; i < 36 && page * 36 + i < l.size(); i++) { IslandState o = l.get(page * 36 + i); set(m, i, head(p, o.owner, "menu.visits.card", List.of(), "island", new Raw(o.name), "player", o.members.get(o.owner).name(), "warps", o.warps.values().stream().filter(IslandState.Warp::open).count()), c -> { if (c == ClickType.RIGHT && pl.cfg.on("warps")) warps(p, o, 0); else { p.closeInventory(); pl.islands.visit(p, o, null); } }); }
            put(m, "lock", c -> lock(p, !s.locked, after(p, () -> visits(p, page))), "state", s.locked ? "state-locked" : "state-open");
            if (pl.cfg.on("warps")) put(m, "warps", c -> warps(p, s, 0), "count", s.warps.size());
            nav(m, () -> main(p), page, (l.size() + 35) / 36, n -> visits(p, n));
            open(m);
        });
    }

    private void warps(Player p, IslandState o, int page) {
        Menu m = menu(p, "warps");
        boolean own = o.members.containsKey(p.getUniqueId());
        int i = 0;
        for (var e : o.warps.entrySet()) {
            if (!own && !e.getValue().open()) continue;
            set(m, i++, item(p, e.getValue().open() ? Material.ENDER_EYE : Material.ENDER_PEARL, "menu.warps.card", List.of(), "warp", new Raw(e.getKey()), "state", e.getValue().open() ? "state-public" : "state-private"), c -> {
                if (own && c == ClickType.SHIFT_LEFT) deleteWarp(p, e.getKey(), after(p, () -> warps(p, pl.store.island(o.id), 0)));
                else { p.closeInventory(); pl.islands.visit(p, pl.store.island(o.id), e.getKey()); }
            });
        }
        if (own) { put(m, "add-public", c -> ask(p, "ask.warp", n -> pl.islands.setWarp(p, n, true))); put(m, "add-private", c -> ask(p, "ask.warp", n -> pl.islands.setWarp(p, n, false))); }
        nav(m, () -> visits(p, 0));
        open(m);
    }
    public void deleteWarp(Player p, String name, Runnable then) {
        pl.act(p, "delwarp", t -> { Game.need(t, Perm.WARPS); if (t.s.warps.remove(name) == null) throw new Reject("warp-unknown"); return null; }, v -> { pl.say(p, "island.warp-deleted", "warp", new Raw(name)); then.run(); });
    }

    public void rank(Player p) {
        view(p, "ranking", s -> {
            Menu m = menu(p, "rank");
            List<IslandState> l = pl.ranking.top();
            for (int i = 0; i < Math.min(10, l.size()); i++) { IslandState o = l.get(i); set(m, i < 5 ? 11 + i : 15 + i, head(p, o.owner, "menu.rank.card", List.of(), "place", i + 1, "island", new Raw(o.name), "worth", pl.ranking.worth(o)), null); }
            put(m, "own", c -> { pl.ranking.recount(s.id); pl.say(p, "island.recount"); }, "place", pl.ranking.place(s), "worth", pl.ranking.worth(s));
            put(m, "about", null);
            nav(m, () -> main(p));
            open(m);
        });
    }

    // ------------------------------------------------------------------ missions

    public void missions(Player p) {
        view(p, "mission-system", s -> {
            Menu m = menu(p, "missions");
            Map<String, long[]> n = new java.util.LinkedHashMap<>();
            for (Mission x : pl.cfg.missions.values()) if (pl.cfg.available(x)) { long[] a = n.computeIfAbsent(x.category(), k -> new long[2]); a[0]++; if (Game.view(s, pl.cfg, x, p.getUniqueId(), System.currentTimeMillis()).status() == Status.READY) a[1]++; }
            int i = 0;
            for (var e : n.entrySet()) { if (i >= 14) break; set(m, i < 7 ? 10 + i : 12 + i, item(p, category(e.getKey()), "menu.missions.category", List.of(), "category", "category-" + e.getKey(), "count", e.getValue()[0], "ready", e.getValue()[1]), c -> missionList(p, e.getKey(), false, 0)); i++; }
            put(m, "repeating", c -> missionList(p, null, true, 0));
            nav(m, () -> main(p));
            open(m);
        });
    }
    private static Material category(String c) { return switch (c) { case "island" -> Material.GRASS_BLOCK; case "garden" -> Material.WHEAT; case "daily" -> Material.CLOCK; case "adventure" -> Material.IRON_SWORD; case "personal" -> Material.PLAYER_HEAD; default -> Material.BOOK; }; }

    private void missionList(Player p, String category, boolean repeating, int page) {
        view(p, "mission-system", s -> {
            Menu m = menu(p, "mission-list");
            List<Mission> l = pl.cfg.missions.values().stream().filter(pl.cfg::available).filter(x -> repeating ? !x.repeat().equals("ONCE") : x.category().equals(category)).sorted(java.util.Comparator.comparing((Mission x) -> !x.repeat().equals("ONCE"))).toList();
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) { Mission x = l.get(page * 45 + i); set(m, i, missionItem(p, s, x, false), c -> mission(p, x.id(), () -> missionList(p, category, repeating, page))); }
            nav(m, () -> missions(p), page, (l.size() + 44) / 45, n -> missionList(p, category, repeating, n));
            open(m);
        });
    }

    private ItemStack missionItem(Player p, IslandState s, Mission x, boolean full) {
        String lang = pl.lang(p);
        Game.View v = Game.view(s, pl.cfg, x, p.getUniqueId(), System.currentTimeMillis());
        List<Component> l = new ArrayList<>();
        if (full && !x.requires().isEmpty()) l.addAll(section(p, "first", List.of()));
        if (full) for (String r : x.requires()) l.add(pl.line(p, "menu.requires", "mission", new Raw(pl.cfg.missions.get(r).name().get(lang))));
        l.addAll(section(p, "goal", List.of()));
        for (int i = 0; i < x.objectives().size(); i++) { var o = x.objectives().get(i); l.add(pl.line(p, "goal." + o.type().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), "target", o.key().equals("*") ? "any" : o.type().equals("ORDER_COMPLETE") ? new Raw(pl.cfg.orders.get(o.key()).name().get(lang)) : o.key(), "done", v.progress()[i], "total", o.amount())); }
        if (full) {
            List<Component> r = pl.rows(lang, pl.cfg.on("coins") ? x.coins() : 0, pl.cfg.on("garden-farming-xp") && pl.cfg.on("garden") ? x.xp() : 0, x.stock());
            r.addAll(pl.rows(lang, 0, 0, x.items()));
            if (!r.isEmpty()) l.addAll(section(p, "reward", r));
        }
        l.addAll(!full && v.status() == Status.ACTIVE ? end(p, "do-details") : end(p, "status." + v.status().name().toLowerCase(java.util.Locale.ROOT), "minutes", Math.ceilDiv(v.waitMillis(), 60_000L)));
        return item(p, Material.valueOf(x.icon()), full ? "menu.mission.about" : "menu.mission-list.card", l, "mission", new Raw(x.name().get(lang)), "description", new Raw(x.description().get(lang)), "repeat", "repeat-" + x.repeat().toLowerCase(java.util.Locale.ROOT));
    }

    public void mission(Player p, String id, Runnable back) {
        view(p, "mission-system", s -> {
            Mission x = pl.cfg.missions.get(id);
            if (x == null || !pl.cfg.available(x)) throw new Reject("mission-gone");
            Game.View v = Game.view(s, pl.cfg, x, p.getUniqueId(), System.currentTimeMillis());
            Menu m = menu(p, "mission");
            set(m, pl.layout.spot("mission", "about").slot(), missionItem(p, s, x, true), null);
            Runnable again = after(p, () -> mission(p, id, back));
            Map<String, Long> need = new java.util.LinkedHashMap<>();
            for (int i = 0; i < x.objectives().size(); i++) { var o = x.objectives().get(i); if (o.type().equals("DELIVER_STOCK") && v.progress()[i] < o.amount()) need.merge(o.key(), o.amount(), Long::sum); }
            if (v.status() == Status.ACTIVE && !need.isEmpty()) put(m, "deliver", both(lack(p, s, need), end(p, lack(p, s, need).isEmpty() ? "order-ready" : "need-items")), c -> confirm(p, Material.CHEST, "menu.deliver-question", section(p, "needs", pl.rows(pl.lang(p), 0, 0, need)),
                    op -> pl.act(p, op, "deliver", t -> Game.deliver(t, pl.cfg, id), r -> { pl.report(p, "mission.delivered", 0, 0, r, 0, 0, Map.of(), "mission", new Raw(x.name().get(pl.lang(p)))); pl.sound(p, true); again.run(); }), () -> mission(p, id, back)));
            if (v.status() == Status.READY) put(m, "claim", c -> pl.act(p, m.op("claim"), "claim", t -> Game.claim(t, pl.cfg, id), r -> {
                Map<String, Long> g = new java.util.LinkedHashMap<>(r.stock());
                r.items().forEach((k, n) -> g.merge(k, n, Long::sum));
                pl.report(p, "mission.claimed", 0, 0, Map.of(), pl.cfg.on("coins") ? r.coins() : 0, pl.cfg.on("garden-farming-xp") && pl.cfg.on("garden") ? r.xp() : 0, g, "mission", new Raw(r.name().get(pl.lang(p))));
                if (!r.items().isEmpty()) pl.say(p, "mail-waiting", "command", "/is bank");
                pl.sound(p, true); again.run();
            }));
            boolean on = id.equals(pl.store.player(p.getUniqueId()).track());
            put(m, "track", c -> { PlayerRow r = pl.store.player(p.getUniqueId()); pl.savePlayer(new PlayerRow(p.getUniqueId(), p.getName(), r.lang(), r.teamChat(), on ? null : id)).whenComplete((a, e) -> pl.sync(() -> { if (e != null) pl.fail(p, e); else again.run(); })); }, "state", on ? "state-on" : "state-off");
            nav(m, back);
            open(m);
        });
    }

    /** What the stock still misses for a delivery, together with the direct way to add it. */
    private List<Component> lack(Player p, IslandState s, Map<String, Long> need) {
        Map<String, Long> m = new java.util.LinkedHashMap<>();
        need.forEach((k, n) -> { long d = n - s.stockFree(k); if (d > 0) m.put(k, d); });
        return m.isEmpty() ? List.of() : section(p, "lack", pl.rows(pl.lang(p), 0, 0, m));
    }

    // ------------------------------------------------------------------ upgrades

    private Object value(String k, int lv) {
        return switch (k) {
            case "radius" -> pl.cfg.radius.values()[lv] * 2 + 1; case "team-size" -> pl.cfg.teamSize.values()[lv]; case "spawners" -> Game.spawnerLimits(pl.cfg)[Math.min(lv, Game.spawnerLimits(pl.cfg).length - 1)];
            case "granary" -> pl.cfg.granary.values()[lv]; case "sales" -> pl.cfg.sales.values()[lv]; case "workshop" -> pl.cfg.workshop.values()[lv]; default -> (long) lv;
        };
    }

    public void upgrades(Player p, boolean garden) {
        view(p, garden ? "garden-upgrades" : "island-upgrades", s -> {
            Menu m = menu(p, garden ? "garden-upgrades" : "upgrades");
            for (String k : garden ? Game.GARDEN_UPGRADES : Game.ISLAND_UPGRADES) {
                if (!Game.upgradeEnabled(pl.cfg, k)) continue;
                int lv = Math.min(s.upgrade(k), Game.maxLevel(pl.cfg, k)), max = Game.maxLevel(pl.cfg, k);
                Price c = Game.upgradePrice(pl.cfg, k, lv);
                long coins = c == null || !pl.cfg.on("coins") ? 0 : c.coins(), xp = c == null || !pl.cfg.on("garden-farming-xp") ? 0 : c.xp();
                List<Component> l = section(p, "stats", List.of(pl.line(p, "menu.level", "level", lv, "max", max)));
                l.addAll(value(p, "now", k, value(k, lv)));
                if (c != null) {
                    l.addAll(value(p, "then", k, value(k, lv + 1)));
                    if (k.equals("generator")) for (var w : pl.cfg.generator.weights().get(lv + 1).entrySet()) l.add(pl.line(p, "menu.weight", "percent", w.getValue(), "block", w.getKey()));
                    l.addAll(price(p, coins, xp, Map.of()));
                }
                put(m, k, both(l, end(p, c == null ? "maximum" : afford(s, coins, xp, "do-upgrade"))), c == null ? null : x -> confirm(p, Material.valueOf(pl.layout.spot(m.id, k).icon()), "menu." + m.id + "." + k, l, op -> pl.act(p, op, "upgrade", t -> { Game.upgrade(t, pl.cfg, k, lv); return t.s; }, r -> {
                    pl.report(p, "upgraded", coins, xp, Map.of(), 0, 0, Map.of(), "upgrade", "upgrade-" + k, "level", lv + 1);
                    pl.sound(p, true);
                    if (k.equals("radius")) for (Player o : Bukkit.getOnlinePlayers()) pl.islands.border(o, o.getLocation());
                    after(p, () -> upgrades(p, garden)).run();
                }), () -> upgrades(p, garden)));
            }
            nav(m, () -> { if (garden) garden(p); else main(p); });
            open(m);
        });
    }

    // ------------------------------------------------------------------ bank, stock and mailbox

    private static List<Map.Entry<String, IslandState.Mail>> mail(Player p, IslandState s) { return s.mail.entrySet().stream().filter(e -> e.getValue().player() == null || e.getValue().player().equals(p.getUniqueId().toString())).toList(); }

    public void bank(Player p) {
        view(p, null, s -> {
            Menu m = menu(p, "bank");
            if (pl.cfg.on("coins")) { put(m, "balance", null, "coins", s.coinsFree(), "money", new Unit("money", s.coinsFree()), "reserved", s.coinsReserved); put(m, "history", c -> history(p, Game.COINS, 0, () -> bank(p))); }
            put(m, "stock", c -> stock(p, 0, () -> bank(p)), "kinds", s.stock.size());
            put(m, "deposit", c -> depositList(p, () -> bank(p)));
            put(m, "mail", c -> mailbox(p, 0), "count", mail(p, s).size());
            if (pl.vault.available()) put(m, "vault", c -> ask(p, "ask.amount", n -> { long v = number(p, n); if (v > 0) confirm(p, Material.GOLD_INGOT, "menu.vault-question", List.of(), op -> pl.vault.deposit(p, v, after(p, () -> bank(p))), () -> bank(p), "amount", v); }));
            nav(m, () -> main(p));
            open(m);
        });
    }

    long number(Player p, String t) {
        // Separators are accepted only between groups of three digits, so 1.5 is refused and never read as 15.
        if (t.trim().matches("\\d{1,10}|\\d{1,3}([ .,]\\d{3}){1,3}")) { long n = Long.parseLong(t.replaceAll("[ .,]", "")); if (n > 0 && n <= 1_000_000_000L) return n; }
        pl.fail(p, new Reject("bad-number"));
        return -1;
    }

    public void history(Player p, String currency, int page, Runnable back) {
        view(p, null, s -> pl.store.ledger(s.id, currency, currency.equals(Game.XP) ? 10 : 90).whenComplete((l, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(p, e); return; }
            Menu m = menu(p, "history");
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) {
                Object[] r = l.get(page * 45 + i);
                long n = ((Number) r[5]).longValue(), min = Math.max(0, System.currentTimeMillis() - ((Number) r[7]).longValue()) / 60_000;
                String why = String.valueOf(r[6]).split(":")[0], who = r[3] == null ? pl.msg.name(pl.lang(p), "system") : pl.store.player(UUID.fromString((String) r[3])).name();
                set(m, i, item(p, n > 0 ? Material.LIME_DYE : Material.RED_DYE, n > 0 ? "menu.history.in" : "menu.history.out", List.of(), "amount", Math.abs(n), "unit", new Unit(currency.equals(Game.XP) ? "xp" : "money", Math.abs(n)), "reason", "reason-" + why, "player", who, "hours", min / 60, "minutes", min % 60), null);
            }
            nav(m, back, page, (l.size() + 44) / 45, n -> history(p, currency, n, back));
            open(m);
        })));
    }

    public void stock(Player p, int page, Runnable back) {
        view(p, null, s -> {
            Menu m = menu(p, "stock");
            List<String> l = s.stock.keySet().stream().toList();
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) { String k = l.get(page * 45 + i); set(m, i, item(p, Material.valueOf(k), "menu.stock.card", end(p, "do-open"), "item", pl.msg.label(pl.lang(p), k), "amount", s.stockFree(k), "reserved", s.reserved.getOrDefault(k, 0L), "capacity", Game.capacity(s, pl.cfg)), c -> stockItem(p, k, () -> stock(p, page, back))); }
            put(m, "deposit", c -> depositList(p, () -> stock(p, page, back)));
            nav(m, back, page, (l.size() + 44) / 45, n -> stock(p, n, back));
            open(m);
        });
    }

    private void depositList(Player p, Runnable back) {
        view(p, null, s -> {
            Menu m = menu(p, "deposit");
            int i = 0;
            for (String k : pl.cfg.stockItems()) { int n = Transfers.count(p, Material.valueOf(k)); if (n > 0 && i < 45) set(m, i++, item(p, Material.valueOf(k), "menu.deposit.card", List.of(), "item", pl.msg.label(pl.lang(p), k), "amount", n), c -> stockItem(p, k, () -> depositList(p, back))); }
            if (i == 0) put(m, "empty", null);
            nav(m, back);
            open(m);
        });
    }

    public void stockItem(Player p, String k, Runnable back) {
        view(p, null, s -> {
            Menu m = menu(p, "stock-item");
            long[] amounts = {1, 16, 64, -1};
            Crop crop = pl.cfg.on("garden-selling") && pl.cfg.on("coins") ? pl.cfg.crops.values().stream().filter(c -> c.product().equals(k)).findFirst().orElse(null) : null;
            set(m, pl.layout.spot("stock-item", "about").slot(), item(p, Material.valueOf(k), "menu.stock.card", crop == null ? List.of() : List.of(pl.line(p, "menu.sells", "amount", crop.sell(), "unit", new Unit("money", crop.sell()))), "item", pl.msg.label(pl.lang(p), k), "amount", s.stockFree(k), "reserved", s.reserved.getOrDefault(k, 0L), "capacity", Game.capacity(s, pl.cfg)), null);
            Runnable again = after(p, () -> stockItem(p, k, back));
            for (int i = 0; i < 4; i++) {
                long n = amounts[i];
                Consumer<ClickType> d = c -> { if (!m.busy) { m.busy = true; pl.transfers.deposit(p, k, n, again); Bukkit.getScheduler().runTaskLater(pl, () -> m.busy = false, 10); } }, w = c -> { if (!m.busy) { m.busy = true; pl.transfers.withdraw(p, k, n, again); Bukkit.getScheduler().runTaskLater(pl, () -> m.busy = false, 10); } };
                if (pl.cfg.stockItems().contains(k)) step(m, "deposit", i, n, d);
                step(m, "withdraw", i, n, w);
                if (crop != null) step(m, "sell", i, n, c -> {
                    long all = n == -1 ? s.stockFree(k) : n, money = Game.price(s, pl.cfg, crop, all);
                    confirm(p, Material.valueOf(k), "menu.sell-question", List.of(), op -> pl.act(p, op, "sell", t -> Game.sell(t, pl.cfg, k, n), r -> { pl.report(p, "stock.sold", 0, 0, Map.of(k, r[0]), r[1], 0, Map.of()); pl.sound(p, true); again.run(); }), () -> stockItem(p, k, back), "amount", all, "item", k, "coins", money, "money", new Unit("money", money));
                });
            }
            nav(m, back);
            open(m);
        });
    }
    private void step(Menu m, String what, int i, long n, Consumer<ClickType> a) {
        MenuLayout.Spot s = pl.layout.spot("stock-item", what);
        ItemStack it = item(m.player, Material.valueOf(s.icon()), n == -1 ? "menu.stock-item." + what + "-all" : "menu.stock-item." + what, List.of(), "amount", n);
        if (n > 0) it.setAmount((int) n);
        set(m, s.slot() + i, it, a);
    }

    private void mailbox(Player p, int page) {
        view(p, null, s -> {
            Menu m = menu(p, "mailbox");
            var l = mail(p, s);
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) { var e = l.get(page * 45 + i); set(m, i, item(p, Material.valueOf(e.getValue().item()), "menu.mailbox.card", List.of(), "item", pl.msg.label(pl.lang(p), e.getValue().item()), "amount", e.getValue().amount(), "owner", e.getValue().player() == null ? "mail-island" : "mail-personal"), c -> { if (!m.busy) { m.busy = true; pl.transfers.mail(p, e.getKey(), after(p, () -> mailbox(p, 0))); Bukkit.getScheduler().runTaskLater(pl, () -> m.busy = false, 10); } }); }
            nav(m, () -> bank(p), page, (l.size() + 44) / 45, n -> mailbox(p, n));
            open(m);
        });
    }

    // ------------------------------------------------------------------ garden map and farms

    private static final int[] MAP = {12, 13, 14, 21, 22, 23, 30, 31, 32};
    private static final List<String> CELLS = List.of("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3", "C3");

    private Object[] xpArgs(IslandState s) { int lv = pl.cfg.level(s.xpTotal); return new Object[]{"level", lv, "total", s.xpTotal, "available", s.xpFree(), "missing", lv < pl.cfg.levels.length ? pl.cfg.levels[lv] - s.xpTotal : 0, "next", Math.min(lv + 1, pl.cfg.levels.length)}; }

    public void garden(Player p) {
        view(p, "garden", s -> {
            Menu m = menu(p, "garden");
            boolean xp = pl.cfg.on("garden-farming-xp");
            if (xp) put(m, "xp", c -> xp(p, 0), xpArgs(s));
            for (int i = 0; i < 9; i++) {
                String c = CELLS.get(i);
                if (c.equals(GardenGrid.HUB)) { put(m, "hub", x -> { p.closeInventory(); pl.garden.enter(p); }); continue; }
                set(m, MAP[i], plotItem(p, s, c, true), x -> plot(p, c));
            }
            put(m, "back", c -> main(p));
            if (pl.cfg.on("garden-orders")) put(m, "orders", c -> orders(p));
            put(m, "stock", c -> stock(p, 0, () -> garden(p)));
            put(m, "licenses", c -> crops(p, null, 0));
            put(m, "close", c -> p.closeInventory());
            if (pl.cfg.on("garden-upgrades")) put(m, "upgrades", c -> upgrades(p, true));
            if (pl.cfg.on("cottage-skins")) put(m, "skins", c -> skins(p));
            put(m, "help", c -> gardenHelp(p));
            put(m, "island", c -> { p.closeInventory(); pl.islands.home(p); });
            if (pl.cfg.on("omnitool")) put(m, "tool", c -> tool(p));
            open(m);
        });
    }

    private ItemStack plotItem(Player p, IslandState s, String plot, boolean button) {
        Plot b = s.plot(plot);
        List<Component> l = new ArrayList<>();
        String key = "menu.plot-card." + b.state().name().toLowerCase(java.util.Locale.ROOT);
        Material icon = switch (b.state()) { case LOCKED -> Material.GRASS_BLOCK; case EMPTY -> Material.DIRT; case ACTIVE -> Material.valueOf(pl.cfg.crops.get(b.crop()).product()); case BUILDING -> Material.SCAFFOLDING; default -> Material.BARRIER; };
        int percent = 0;
        if (b.state() == PlotState.LOCKED) { if (GardenGrid.reachable(plot, s.unlocked())) { long xp = pl.cfg.on("garden-farming-xp") ? Game.plotPrice(s, pl.cfg) : 0; l.addAll(price(p, 0, xp, Map.of())); if (button) l.addAll(end(p, afford(s, 0, xp, "do-unlock"))); } else l.addAll(end(p, "not-adjacent")); }
        else if (button && b.state() == PlotState.EMPTY) l.addAll(end(p, "do-build"));
        else if (button && b.state() == PlotState.ACTIVE) l.addAll(end(p, "do-open"));
        if (b.state() == PlotState.BUILDING) { var t = pl.jobs.task(b.job()); percent = t == null ? 0 : t.percent(); }
        return item(p, icon, key, l, "plot", plot, "crop", b.crop() == null ? "" : b.crop(), "percent", percent);
    }

    public void plot(Player p, String plot) {
        view(p, "garden", s -> {
            Plot b = s.plot(plot);
            Menu m = menu(p, "plot", "plot", plot);
            set(m, pl.layout.spot("plot", "about").slot(), plotItem(p, s, plot, false), null);
            put(m, "visit", c -> { p.closeInventory(); pl.garden.toPlot(p, s, plot); });
            if (b.state() == PlotState.LOCKED) {
                long price = Game.plotPrice(s, pl.cfg), shown = pl.cfg.on("garden-farming-xp") ? price : 0;
                put(m, "unlock", both(price(p, 0, shown, Map.of()), end(p, !GardenGrid.reachable(plot, s.unlocked()) ? "not-adjacent" : afford(s, 0, shown, "do-unlock"))), c -> confirm(p, Material.OAK_FENCE_GATE, "menu.unlock-question", price(p, 0, shown, Map.of()), op -> pl.act(p, op, "unlock", t -> Game.unlockPlot(t, pl.cfg, plot, price), r -> {
                    if (shown > 0) pl.say(p, "plot", "plot", plot, "price", shown, "xp", new Unit("xp", shown)); else pl.say(p, "garden.plot-free", "plot", plot);
                    pl.sound(p, true); after(p, () -> plot(p, plot)).run();
                }), () -> plot(p, plot), "plot", plot));
            } else if (b.state() == PlotState.EMPTY || b.state() == PlotState.ACTIVE) put(m, b.state() == PlotState.EMPTY ? "build" : "replace", c -> crops(p, plot, 0));
            if (plot.equals(GardenGrid.STARTER) && b.state() == PlotState.ACTIVE) put(m, "restore", c -> confirm(p, Material.WHEAT_SEEDS, "menu.restore-question", List.of(), op -> { p.closeInventory(); pl.garden.restoreStarter(p, op); }, () -> plot(p, plot), "crop", pl.cfg.starterCrop));
            nav(m, () -> garden(p));
            open(m);
        });
    }

    /** Choice of crop. Without a plot only licences are offered. */
    public void crops(Player p, String plot, int page) {
        view(p, "garden", s -> {
            Menu m = menu(p, plot == null ? "licenses" : "crops", "plot", plot == null ? "" : plot);
            int i = 0;
            for (Crop k : pl.cfg.crops.values()) {
                if (!k.enabled() || i >= 45) continue;
                boolean own = s.licenses.contains(k.id());
                long xp = pl.cfg.on("garden-farming-xp") ? k.license() : 0;
                List<Component> l = section(p, "info", List.of(pl.line(p, own ? "menu.licensed" : "menu.unlicensed")));
                if (pl.cfg.on("garden-selling") && pl.cfg.on("coins")) l.add(pl.line(p, "menu.sells", "amount", k.sell(), "unit", new Unit("money", k.sell())));
                if (!own) l.addAll(price(p, 0, xp, Map.of()));
                List<Component> r = pl.rows(pl.lang(p), Game.buildCoins(s, pl.cfg, k), 0, Game.buildMaterials(pl.cfg, k));
                l.addAll(section(p, "build-price", r.isEmpty() ? List.of(pl.line(p, "menu.free")) : r));
                l.addAll(end(p, !own ? afford(s, 0, xp, "do-license") : plot == null ? "unlocked" : "do-build"));
                set(m, i++, item(p, Material.valueOf(k.product()), "menu.crop-card", l, "crop", k.id()), c -> { if (!own) license(p, k, plot); else if (plot != null) build(p, plot, k); });
            }
            nav(m, () -> { if (plot == null) garden(p); else plot(p, plot); });
            open(m);
        });
    }

    private void license(Player p, Crop k, String plot) {
        long xp = pl.cfg.on("garden-farming-xp") ? k.license() : 0;
        confirm(p, Material.valueOf(k.product()), "menu.license-question", price(p, 0, xp, Map.of()), op -> pl.act(p, op, "license", t -> Game.license(t, pl.cfg, k.id()), r -> {
            pl.report(p, "garden.licensed", 0, xp, Map.of(), 0, 0, Map.of(), "crop", k.id());
            pl.sound(p, true); after(p, () -> { if (plot != null) build(p, plot, k); else crops(p, null, 0); }).run();
        }), () -> crops(p, plot, 0), "crop", k.id());
    }

    private void build(Player p, String plot, Crop k) {
        view(p, "garden", s -> {
            Plot b = s.plot(plot);
            long coins = Game.buildCoins(s, pl.cfg, k);
            Map<String, Long> mats = Game.buildMaterials(pl.cfg, k);
            List<Component> l = new ArrayList<>(price(p, coins, 0, mats));
            long miss = coins - s.coinsFree();
            Map<String, Long> gap = new java.util.LinkedHashMap<>();
            mats.forEach((i, n) -> { if (n > s.stockFree(i)) gap.put(i, n - s.stockFree(i)); });
            if (miss > 0 || !gap.isEmpty()) l.addAll(section(p, "lack", pl.rows(pl.lang(p), Math.max(0, miss), 0, gap)));
            boolean replace = b.state() == PlotState.ACTIVE;
            if (replace) l.addAll(end(p, "crop-lost", "crop", b.crop()));
            confirm(p, Material.valueOf(k.product()), replace ? "menu.replace-question" : "menu.build-question", l, op -> pl.garden.build(p, op, plot, k.id(), b.revision(), coins, p::closeInventory), () -> crops(p, plot, 0), "crop", k.id(), "plot", plot);
        });
    }

    public void gardenHelp(Player p) { p.closeInventory(); steps(p, "guide.garden", pl.line(p, "help", "command", "/garden")); }

    // ------------------------------------------------------------------ orders, Farming XP and cottages

    public void orders(Player p) {
        view(p, "garden-orders", s -> {
            Menu m = menu(p, "orders");
            int i = 0;
            String lang = pl.lang(p);
            for (Game.Offer f : Game.offers(s, pl.cfg, System.currentTimeMillis())) {
                if (i >= 27) break;
                Order o = f.order();
                long coins = pl.cfg.on("coins") ? o.coins() : 0, xp = pl.cfg.on("garden-farming-xp") ? o.xp() : 0;
                List<Component> l = section(p, "needs", pl.rows(lang, 0, 0, o.needs()));
                l.addAll(lack(p, s, o.needs()));
                List<Component> r = pl.rows(lang, coins, xp, Map.of());
                if (!r.isEmpty()) l.addAll(section(p, "reward", r));
                List<Component> last = f.ready() ? end(p, lack(p, s, o.needs()).isEmpty() ? "order-ready" : "need-items") : end(p, "order-wait", "minutes", f.waitMillis() / 60_000, "seconds", f.waitMillis() / 1000 % 60);
                Raw name = new Raw(o.name().get(lang));
                set(m, i++, item(p, Material.valueOf(o.needs().keySet().iterator().next()), "menu.orders.card", both(l, last), "order", name), !f.ready() ? null : c -> confirm(p, Material.WRITABLE_BOOK, "menu.order-question", l, op -> pl.act(p, op, "order", t -> Game.order(t, pl.cfg, o.id()), d -> {
                    var n = d.needs().entrySet().iterator().next();
                    if (d.needs().size() == 1 && coins > 0 && xp > 0) pl.say(p, "order", "quantity", n.getValue(), "product", new Unit(n.getKey(), n.getValue()), "coins", coins, "money", new Unit("money", coins), "xpAmount", xp, "xp", new Unit("xp", xp));
                    else pl.report(p, "garden.order-done", 0, 0, d.needs(), coins, xp, Map.of(), "order", name);
                    pl.sound(p, true); after(p, () -> orders(p)).run();
                }), () -> orders(p), "order", name));
            }
            put(m, "stock", c -> stock(p, 0, () -> orders(p)));
            nav(m, () -> garden(p));
            open(m);
        });
    }

    public void xp(Player p, int page) {
        view(p, "garden", s -> {
            Menu m = menu(p, "xp");
            if (pl.cfg.on("garden-farming-xp")) {
                put(m, "level", null, xpArgs(s));
                if (pl.cfg.on("garden-harvest-xp")) {
                    boolean today = s.counters.getOrDefault("harvest.day", 0L) >= Game.today(System.currentTimeMillis(), pl.cfg.zone);
                    put(m, "daily", null, "earned", today ? s.counters.getOrDefault("harvest.earned", 0L) : 0L, "cap", (long) pl.cfg.harvestCap, "units", (long) pl.cfg.harvestUnits, "reward", (long) pl.cfg.harvestReward);
                }
                put(m, "history", c -> history(p, Game.XP, 0, () -> xp(p, 0)));
            }
            if (pl.cfg.on("garden-upgrades")) put(m, "upgrades", c -> upgrades(p, true));
            if (pl.cfg.on("omnitool")) put(m, "tool", c -> tool(p));
            nav(m, () -> garden(p));
            open(m);
        });
    }

    public void skins(Player p) {
        view(p, "cottage-skins", s -> {
            Menu m = menu(p, "skins");
            for (var st : pl.cfg.styles.values()) {
                if (!st.enabled() || pl.layout.spot("skins", st.id()) == null) continue;
                boolean own = Game.ownsSkin(s, pl.cfg, st.id()), now = st.id().equals(s.skin);
                Component state = now ? pl.line(p, "menu.skin-used") : own ? pl.line(p, "menu.skin-owned") : pl.line(p, "menu.skin-missing", "skin", "skin-to-" + st.id(), "quantity", st.minXp() - s.xpTotal);
                put(m, st.id(), List.of(Component.empty(), state), !own || now ? null : c -> confirm(p, Material.valueOf(pl.layout.spot("skins", st.id()).icon()), "menu.skin-question", List.of(), op -> { p.closeInventory(); pl.garden.skin(p, op, st.id()); }, () -> skins(p), "skin", "skin-" + st.id()));
            }
            nav(m, () -> garden(p));
            open(m);
        });
    }

    // ------------------------------------------------------------------ OmniTool workshop

    public void tool(Player p) { tool(p, p.getUniqueId()); }

    private void tool(Player p, UUID u) {
        view(p, "omnitool", s -> {
            if (!pl.cfg.on("garden")) throw new Reject("feature-off");
            Tool t = s.tool(u);
            Member who = s.members.get(u);
            if (who == null) throw new Reject("not-member");
            boolean mine = u.equals(p.getUniqueId());
            Menu m = menu(p, "tool");
            if (mine && !(t.issued() && pl.harvest.hasTool(p))) put(m, "take", c -> { if (m.busy) return; m.busy = true; pl.harvest.issue(p, m.op("issue")); p.closeInventory(); });
            else put(m, "tool", null, "player", who.name());
            for (String k : Game.TOOL_BRANCHES) {
                if (!Game.branchEnabled(pl.cfg, k)) continue;
                int lv = Game.branchLevel(t, k);
                List<ToolStep> steps = Game.branch(pl.cfg, k).steps();
                long[] v = Game.branch(pl.cfg, k).values();
                List<Component> l = section(p, "stats", List.of(pl.line(p, "menu.level", "level", lv, "max", steps.size())));
                l.addAll(value(p, "now", k, v[Math.min(lv, v.length - 1)]));
                if (lv >= steps.size()) { put(m, k, both(l, end(p, "maximum")), null); continue; }
                ToolStep st = steps.get(lv);
                long coins = pl.cfg.on("coins") ? st.coins() : 0, xp = pl.cfg.on("garden-farming-xp") ? st.xp() : 0;
                l.addAll(value(p, "then", k, v[lv + 1]));
                l.add(pl.line(p, "menu.tool-harvests", "done", Math.min(t.harvests(), st.harvests()), "total", st.harvests()));
                l.addAll(price(p, coins, xp, Map.of()));
                put(m, k, both(l, end(p, t.harvests() < st.harvests() ? "need-harvests" : afford(s, coins, xp, "do-upgrade"))), c -> {
                    if (mine && !(Perm.can(s, u, Perm.SPEND) && Perm.can(s, u, Perm.TOOL_UPGRADE))) { request(p, s, k); return; }
                    confirm(p, Material.valueOf(pl.layout.spot("tool", k).icon()), "menu.tool-question", l, op -> pl.act(p, op, "tool-upgrade", x -> { Game.upgradeTool(x, pl.cfg, u, k, lv); return null; }, r -> {
                        if (coins > 0 && xp > 0) pl.say(p, "upgrade", "upgrade", "upgrade-" + k, "level", lv + 1, "price", coins, "money", new Unit("money", coins), "xpCost", xp, "xp", new Unit("xp", xp));
                        else pl.report(p, "upgraded", coins, xp, Map.of(), 0, 0, Map.of(), "upgrade", "upgrade-" + k, "level", lv + 1);
                        pl.sound(p, true);
                        Player o = Bukkit.getPlayer(u);
                        if (o != null) { pl.harvest.checkTools(o); if (!mine) pl.say(o, "tool.approved", "player", p.getName(), "upgrade", "upgrade-" + k, "level", lv + 1); }
                        after(p, () -> tool(p, u)).run();
                    }), () -> tool(p, u), "upgrade", "upgrade-" + k, "player", who.name(), "level", lv + 1);
                });
            }
            if (mine) put(m, "mode", c -> { pl.harvest.nextMode(p); Bukkit.getScheduler().runTaskLater(pl, () -> after(p, () -> tool(p)).run(), 4); }, "mode", HarvestService.mode(t.mode()));
            put(m, "stats", null, "harvests", t.harvests());
            if (mine && t.issued()) put(m, "return", c -> confirm(p, Material.ENDER_CHEST, "menu.tool-return-question", List.of(), op -> { p.closeInventory(); pl.harvest.issue(p, op); }, () -> tool(p)));
            nav(m, () -> { if (mine) garden(p); else member(p, u); });
            open(m);
        });
    }

    private final Map<UUID, Long> requested = new HashMap<>();
    /** A member without spending rights asks the online managers. */
    private void request(Player p, IslandState s, String k) {
        long now = System.currentTimeMillis(), wait = requested.getOrDefault(p.getUniqueId(), 0L) + 60_000 - now;
        if (wait > 0) { pl.fail(p, new Reject("cooldown", "seconds", Math.ceilDiv(wait, 1000L))); return; }
        requested.put(p.getUniqueId(), now);
        int n = 0;
        for (Player o : pl.members(s)) if (Perm.can(s, o.getUniqueId(), Perm.SPEND) && Perm.can(s, o.getUniqueId(), Perm.TOOL_UPGRADE)) { pl.say(o, "tool.request", "player", p.getName(), "upgrade", "upgrade-" + k, "command", "/is team"); n++; }
        pl.say(p, n > 0 ? "tool.request-sent" : "tool.request-nobody");
    }
}
