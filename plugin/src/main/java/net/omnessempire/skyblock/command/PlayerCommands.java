package net.omnessempire.skyblock.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Role;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.msg.Messages.Unit;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** /is, /garden, /tc and /omnitool. */
public final class PlayerCommands implements TabExecutor {
    private final OmnessSkyBlock pl;
    public PlayerCommands(OmnessSkyBlock pl) { this.pl = pl; }

    public void register() { for (String c : List.of("island", "garden", "tc", "omnitool", "mobcoins")) { var x = pl.getCommand(c); x.setExecutor(this); x.setTabCompleter(this); }
        // /mc is popular, so it is only taken when nobody else has it once all plugins are on.
        Bukkit.getScheduler().runTask(pl, () -> {
            if (!pl.cfg.play.mcAlias || !pl.cfg.on("mobcoins") || Bukkit.getCommandMap().getCommand("mc") != null) return;
            Command c = new Command("mc") { @Override public boolean execute(CommandSender to, String label, String[] a) { return onCommand(to, pl.getCommand("mobcoins"), label, a); } };
            c.setPermission("omnessskyblock.use");
            Bukkit.getCommandMap().register("omnessskyblock", c);
            Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        });
    }

    @Override public boolean onCommand(CommandSender to, Command cmd, String label, String[] a) {
        if (!(to instanceof Player p)) { pl.say(to, "reject.players-only"); return true; }
        try {
            if (!pl.ready) throw new Reject("storage");
            switch (cmd.getName()) {
                case "garden" -> garden(p, a);
                case "tc" -> { if (a.length == 0) pl.menus.toggleChat(p); else pl.menus.teamChat(p, String.join(" ", a)); }
                case "omnitool" -> tool(p);
                case "mobcoins" -> pl.play.mobcoins(p);
                default -> island(p, a);
            }
        } catch (Reject e) { pl.fail(p, e); }
        return true;
    }

    private void tool(Player p) { if (!p.hasPermission("omnessskyblock.garden")) throw new Reject("no-permission"); pl.menus.tool(p); }

    private void garden(Player p, String[] a) {
        if (!p.hasPermission("omnessskyblock.garden")) throw new Reject("no-permission");
        if (!pl.cfg.on("garden")) throw new Reject("feature-off");
        switch (a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT)) {
            case "" -> pl.garden.enter(p);
            case "menu", "plots" -> pl.menus.garden(p);
            case "orders" -> pl.menus.orders(p);
            case "xp" -> pl.menus.xp(p, 0);
            case "upgrades" -> pl.menus.upgrades(p, true);
            case "tool" -> pl.menus.tool(p);
            case "skins" -> pl.menus.skins(p);
            case "home" -> pl.islands.home(p);
            case "help" -> pl.menus.gardenHelp(p);
            default -> throw new Reject("unknown-command", "command", "/garden help");
        }
    }

    private static String arg(String[] a, int i, String usage) { if (a.length <= i) throw new Reject("usage", "command", usage); return a[i]; }

    private UUID member(IslandState s, String name) { return s.members.entrySet().stream().filter(e -> e.getValue().name().equalsIgnoreCase(name)).map(java.util.Map.Entry::getKey).findFirst().orElseThrow(() -> new Reject("not-member")); }

    private void need(String feature) { if (!pl.cfg.on(feature)) throw new Reject("feature-off"); }

    private void island(Player p, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> pl.menus.main(p);
            case "help" -> { if (pl.store.ofPlayer(p.getUniqueId()) == null) pl.menus.main(p); else pl.menus.guide(p); }
            case "create" -> { if (pl.store.ofPlayer(p.getUniqueId()) != null) throw new Reject("already-has-island"); if (a.length > 1) pl.islands.create(p, a[1].toLowerCase(Locale.ROOT)); else pl.menus.select(p, null); }
            case "home" -> pl.islands.home(p);
            case "sethome" -> pl.islands.setHome(p);
            case "info" -> info(p, a);
            case "team" -> pl.menus.team(p);
            case "invite" -> { need("teams"); if (a.length < 2) pl.menus.askInvite(p); else pl.menus.inviteName(p, a[1]); }
            case "accept" -> pl.islands.accept(p, a.length > 1 ? a[1] : null);
            case "decline" -> pl.islands.decline(p, a.length > 1 ? a[1] : null);
            case "leave" -> { if (pl.own(p.getUniqueId()).owner.equals(p.getUniqueId())) throw new Reject("owner-cannot-leave"); pl.menus.leave(p); }
            case "kick" -> { IslandState s = pl.own(p.getUniqueId()); UUID u = member(s, arg(a, 1, "/is kick <player>")); pl.menus.kick(p, u, s.members.get(u).name()); }
            case "promote" -> pl.menus.setRole(p, member(pl.own(p.getUniqueId()), arg(a, 1, "/is promote <player>")), Role.MANAGER, () -> { });
            case "demote" -> pl.menus.setRole(p, member(pl.own(p.getUniqueId()), arg(a, 1, "/is demote <player>")), Role.MEMBER, () -> { });
            case "transfer" -> { if (arg(a, 1, "/is transfer <player>").equalsIgnoreCase("accept")) pl.islands.acceptTransfer(p); else pl.islands.offerTransfer(p, member(pl.own(p.getUniqueId()), a[1])); }
            case "permissions" -> pl.menus.permissions(p, Role.MEMBER, 0);
            case "lock" -> pl.menus.lock(p, true, () -> { });
            case "unlock" -> pl.menus.lock(p, false, () -> { });
            case "visit" -> { need("visits"); if (a.length < 2) pl.menus.visits(p, 0); else pl.islands.visit(p, find(a[1]), null); }
            case "ban" -> pl.menus.ban(p, arg(a, 1, "/is ban <player>"));
            case "unban" -> pl.menus.unban(p, arg(a, 1, "/is unban <player>"), () -> { });
            case "expel" -> { Player t = Bukkit.getPlayerExact(arg(a, 1, "/is expel <player>")); if (t == null) throw new Reject("player-offline"); pl.islands.expel(p, t); }
            case "setwarp" -> pl.islands.setWarp(p, arg(a, 1, "/is setwarp <name> [public|private]"), a.length < 3 || !a[2].equalsIgnoreCase("private"));
            case "delwarp" -> { need("warps"); pl.menus.deleteWarp(p, arg(a, 1, "/is delwarp <name>"), () -> { }); }
            case "warp" -> { need("warps"); arg(a, 1, "/is warp [player] <name>"); if (a.length > 2) pl.islands.visit(p, find(a[1]), a[2]); else pl.islands.visit(p, pl.own(p.getUniqueId()), a[1]); }
            case "top" -> pl.menus.rank(p);
            case "bank" -> pl.menus.bank(p);
            case "stock" -> pl.menus.stock(p, 0, () -> pl.menus.bank(p));
            case "missions" -> pl.menus.missions(p);
            case "upgrades" -> pl.menus.upgrades(p, false);
            case "settings" -> pl.menus.settings(p);
            case "lang" -> { String l = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : null; if (l != null && !l.equals("hr") && !l.equals("en")) throw new Reject("usage", "command", "/is lang <hr|en>"); pl.menus.language(p, l, () -> { }); }
            case "chat" -> { if (a.length == 1) pl.menus.toggleChat(p); else pl.menus.teamChat(p, String.join(" ", Arrays.copyOfRange(a, 1, a.length))); }
            case "reset" -> { need("reset"); if (!pl.own(p.getUniqueId()).owner.equals(p.getUniqueId())) throw new Reject("no-permission"); pl.menus.select(p, "reset"); }
            case "disband" -> pl.islands.askCode(p, "disband", null);
            case "confirm" -> pl.islands.confirmCode(p, arg(a, 1, "/is confirm <code>"));
            case "cancel" -> pl.islands.cancelDelete(p);
            case "dungeon", "dungeons" -> {
                switch (a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "") {
                    case "" -> pl.play.dungeons(p);
                    case "ready" -> pl.dungeons.answer(p, true);
                    case "decline" -> pl.dungeons.answer(p, false);
                    case "leave" -> pl.play.giveUp(p);
                    case "party" -> pl.play.party(p);
                    default -> throw new Reject("usage", "command", "/is dungeon [party|ready|decline|leave]");
                }
            }
            case "spawners" -> pl.play.shop(p, 0);
            case "cubes" -> pl.play.cubes(p);
            case "mobcoins" -> pl.play.mobcoins(p);
            case "weapons" -> pl.play.weapons(p);
            case "enchants" -> pl.play.enchants(p, -1);
            case "garden" -> garden(p, Arrays.copyOfRange(a, 1, a.length));
            case "nether" -> { if (pl.worlds.nether == null) throw new Reject("feature-off"); pl.islands.dimension(p, pl.worlds.nether); }
            case "end" -> { if (pl.worlds.end == null) throw new Reject("feature-off"); pl.islands.dimension(p, pl.worlds.end); }
            default -> throw new Reject("unknown-command", "command", "/is help");
        }
    }

    private IslandState find(String name) {
        return pl.store.all().stream().filter(s -> s.members.get(s.owner).name().equalsIgnoreCase(name) || s.name.equalsIgnoreCase(name)).findFirst()
                .or(() -> pl.store.all().stream().filter(s -> s.members.values().stream().anyMatch(m -> m.name().equalsIgnoreCase(name))).findFirst()).orElseThrow(() -> new Reject("island-unknown"));
    }

    private void info(Player p, String[] a) {
        IslandState s = a.length > 1 ? find(a[1]) : pl.own(p.getUniqueId());
        int r = Game.radius(s, pl.cfg) * 2 + 1;
        List<net.kyori.adventure.text.Component> l = new java.util.ArrayList<>();
        l.add(pl.line(p, "island.info", "island", new Raw(s.name), "player", s.members.get(s.owner).name(), "members", s.members.size(), "size", r, "worth", pl.ranking.worth(s)));
        if (s.members.containsKey(p.getUniqueId())) l.add(pl.line(p, "island.info-own", "coins", s.coinsFree(), "money", new Unit("money", s.coinsFree()), "available", s.xpFree(), "xp", new Unit("xp", s.xpFree())));
        p.sendMessage(pl.msg.block(l));
    }

    // ------------------------------------------------------------------ completion

    @Override public List<String> onTabComplete(CommandSender to, Command cmd, String label, String[] a) {
        if (!(to instanceof Player p) || !pl.ready || a.length == 0) return List.of();
        return switch (cmd.getName()) {
            case "garden" -> a.length == 1 ? match(a[0], gardenSubs()) : List.of();
            case "island" -> a.length == 1 ? match(a[0], islandSubs(p)) : more(p, a);
            default -> List.of();
        };
    }

    private Stream<String> gardenSubs() {
        List<String> l = new ArrayList<>();
        if (!pl.cfg.on("garden")) return l.stream();
        l.addAll(List.of("menu", "plots", "xp", "home", "help"));
        if (pl.cfg.on("garden-orders")) l.add("orders");
        if (pl.cfg.on("garden-upgrades")) l.add("upgrades");
        if (pl.cfg.on("omnitool")) l.add("tool");
        if (pl.cfg.on("cottage-skins")) l.add("skins");
        return l.stream();
    }

    private Stream<String> islandSubs(Player p) {
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        List<String> l = new ArrayList<>(List.of("help"));
        if (pl.cfg.playerLang) l.add("lang");
        if (pl.cfg.on("visits")) { l.add("visit"); if (pl.cfg.on("warps")) l.add("warp"); }
        if (s == null) { l.add("create"); if (pl.cfg.on("teams")) l.addAll(List.of("accept", "decline")); return l.stream(); }
        l.addAll(List.of("home", "sethome", "info", "team", "bank", "stock", "settings", "kick", "ban", "unban", "expel"));
        if (pl.cfg.on("teams")) l.add("invite");
        if (pl.cfg.on("teams") && pl.cfg.on("team-chat")) l.add("chat");
        if (pl.cfg.on("visits")) l.addAll(List.of("lock", "unlock"));
        if (pl.cfg.on("warps")) l.addAll(List.of("setwarp", "delwarp"));
        if (pl.cfg.on("ranking")) l.add("top");
        if (pl.cfg.on("mission-system")) l.add("missions");
        if (pl.cfg.on("island-upgrades")) l.add("upgrades");
        if (pl.cfg.on("garden")) l.add("garden");
        if (pl.cfg.on("dungeons")) l.add("dungeon");
        if (pl.cfg.on("spawner-stacks")) l.add("spawners");
        if (pl.cfg.on("mining-cubes")) l.add("cubes");
        if (pl.cfg.on("mobcoins")) l.add("mobcoins");
        if (pl.cfg.on("weapons")) l.add("weapons");
        if (pl.cfg.on("xp-enchants")) l.add("enchants");
        if (pl.worlds.nether != null) l.add("nether");
        if (pl.worlds.end != null) l.add("end");
        if (s.owner.equals(p.getUniqueId())) { l.addAll(List.of("promote", "demote", "transfer", "permissions", "disband", "confirm", "cancel")); if (pl.cfg.on("reset")) l.add("reset"); } else l.add("leave");
        return l.stream();
    }

    private List<String> more(Player p, String[] a) {
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        if (a[0].equalsIgnoreCase("garden")) return a.length == 2 ? match(a[1], gardenSubs()) : List.of();
        if (a.length == 3) return a[0].equalsIgnoreCase("setwarp") ? match(a[2], Stream.of("public", "private")) : List.of();
        if (a.length != 2) return List.of();
        return switch (a[0].toLowerCase(Locale.ROOT)) {
            case "create" -> match(a[1], pl.cfg.templates.entrySet().stream().filter(java.util.Map.Entry::getValue).map(java.util.Map.Entry::getKey));
            case "dungeon", "dungeons" -> match(a[1], Stream.of("party", "ready", "decline", "leave"));
            case "lang" -> match(a[1], Stream.of("hr", "en"));
            case "invite", "expel", "ban" -> match(a[1], Bukkit.getOnlinePlayers().stream().filter(p::canSee).map(Player::getName));
            case "accept", "decline" -> match(a[1], pl.islands.invitations(p).stream());
            case "visit" -> match(a[1], pl.store.all().stream().filter(o -> pl.islands.mayVisit(p, o)).map(o -> o.members.get(o.owner).name()));
            case "kick", "promote", "demote", "transfer" -> s == null ? List.of() : match(a[1], s.members.values().stream().map(IslandState.Member::name).filter(n -> !n.equals(p.getName())));
            case "unban" -> s == null ? List.of() : match(a[1], s.bans.values().stream());
            case "warp", "delwarp" -> s == null ? List.of() : match(a[1], s.warps.keySet().stream());
            default -> List.of();
        };
    }

    static List<String> match(String start, Stream<String> l) { String t = start.toLowerCase(Locale.ROOT); return l.filter(x -> x.toLowerCase(Locale.ROOT).startsWith(t)).sorted().limit(50).toList(); }
}
