package net.omnessempire.skyblock.game;

import java.util.UUID;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Role;

/** Island rights. Everything except ownership actions can be delegated by the owner. */
public enum Perm {
    BUILD("build", Role.MEMBER), CONTAINERS("containers", Role.MEMBER), INTERACT("interact", Role.MEMBER),
    GARDEN_ENTER("garden.enter", Role.MEMBER), HARVEST("garden.harvest", Role.MEMBER), STOCK_DEPOSIT("stock.deposit", Role.MEMBER),
    ORDERS("garden.orders", Role.MANAGER), SELL("garden.sell", Role.MANAGER), UNLOCK("garden.unlock", Role.MANAGER), GARDEN_BUILD("garden.build", Role.MANAGER),
    REPLACE("garden.replace", Role.OWNER), GARDEN_UPGRADE("garden.upgrade", Role.MANAGER), TOOL_UPGRADE("garden.tool.upgrade", Role.MANAGER), SKIN("garden.skin", Role.OWNER),
    SPEND("bank.spend", Role.MANAGER), STOCK_WITHDRAW("stock.withdraw", Role.MANAGER), CLAIM("missions.claim", Role.MANAGER), UPGRADE("island.upgrade", Role.MANAGER),
    INVITE("team.invite", Role.MANAGER), KICK("team.kick", Role.MANAGER), BAN("visits.ban", Role.MANAGER), LOCK("visits.lock", Role.MANAGER), WARPS("warps", Role.MANAGER), SETHOME("sethome", Role.MANAGER),
    SPAWNERS("spawners", Role.MEMBER), CUBE_MINE("cubes.mine", Role.MEMBER), CUBE_MANAGE("cubes.manage", Role.MANAGER);

    public final String key;
    public final Role base;
    Perm(String key, Role base) { this.key = key; this.base = base; }

    public static boolean can(IslandState s, UUID player, Perm p) {
        Role r = s == null ? null : s.role(player);
        return r != null && allowed(s, r, p);
    }

    public static boolean allowed(IslandState s, Role r, Perm p) {
        if (r == Role.OWNER) return true;
        Boolean b = s.perms.get(r.name() + ":" + p.key);
        return b != null ? b : r.compareTo(p.base) >= 0;
    }
}
