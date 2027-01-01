package net.omnessempire.skyblock.world;

import java.lang.reflect.InvocationTargetException;
import java.util.UUID;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.data.Store.Job;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.msg.Messages.Unit;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Optional one way deposit from a Vault economy into the island bank. Vault has no transactions, so a transfer is
 * stored before the external call. An unclear answer stays on record and is never repeated automatically.
 */
public final class Vault {
    public enum Answer { PAID, REFUSED, UNKNOWN }
    private final OmnessSkyBlock pl;
    public Vault(OmnessSkyBlock pl) { this.pl = pl; }

    private Object provider() {
        for (Class<?> c : Bukkit.getServicesManager().getKnownServices()) if (c.getName().equals("net.milkbowl.vault.economy.Economy")) {
            RegisteredServiceProvider<?> r = Bukkit.getServicesManager().getRegistration(c);
            return r == null ? null : r.getProvider();
        }
        return null;
    }

    public boolean available() { return pl.cfg.on("vault-bridge") && pl.cfg.on("coins") && provider() != null; }

    private Answer take(Object eco, OfflinePlayer p, double n) {
        try {
            Class<?> type = null;
            for (Class<?> c : Bukkit.getServicesManager().getKnownServices()) if (c.getName().equals("net.milkbowl.vault.economy.Economy")) type = c;
            if (type == null) return Answer.REFUSED;
            Object r = type.getMethod("withdrawPlayer", OfflinePlayer.class, double.class).invoke(eco, p, n);
            return (boolean) r.getClass().getMethod("transactionSuccess").invoke(r) ? Answer.PAID : Answer.REFUSED;
        } catch (InvocationTargetException e) { pl.getLogger().severe("Vault provider failed: " + e.getCause()); return Answer.UNKNOWN; }
        catch (ReflectiveOperationException e) { pl.getLogger().severe("Vault API is not compatible: " + e); return Answer.REFUSED; }
    }

    public void deposit(Player p, long n, Runnable done) {
        try {
            if (!pl.cfg.on("vault-bridge") || !pl.cfg.on("coins")) throw new Reject("feature-off");
            Object eco = provider();
            if (eco == null) throw new Reject("vault-missing");
            if (n <= 0 || n > 1_000_000_000L) throw new Reject("bad-number");
            IslandState s = pl.own(p.getUniqueId());
            Job j = new Job("vault:" + UUID.randomUUID(), s.id, "VAULT", p.getUniqueId().toString(), "deposit", "RESERVED", n, "", System.currentTimeMillis());
            pl.change(s.id, j.id(), "vault-start", p.getUniqueId(), t -> { t.job(j); return null; }).whenComplete((v, e) -> pl.sync(() -> {
                if (e != null) {
                    pl.fail(p, e);
                    if (e instanceof Store.Unavailable) pl.insist(() -> pl.store.job(j.with("CANCELLED"))); // no money was taken yet
                    return;
                }
                Answer a = take(eco, p, n);
                switch (a) {
                    case PAID -> finish(j, p, done);
                    case REFUSED -> { pl.insist(() -> pl.store.job(j.with("CANCELLED"))); pl.fail(p, new Reject("vault-refused")); }
                    case UNKNOWN -> { pl.insist(() -> pl.store.job(j.with("UNCLEAR"))); pl.store.audit(p.getUniqueId(), "vault transfer " + j.id() + " of " + n + " is unclear"); pl.fail(p, new Reject("vault-unclear")); }
                }
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Also used by an administrator who checked that the external account was charged. */
    public void finish(Job j, Player p, Runnable done) {
        pl.settle(j.island(), j.id() + ":done", "vault", UUID.fromString(j.target()), t -> { Game.addCoins(t, j.coins(), "vault:" + j.id()); t.job(j.with("DONE")); })
                .whenComplete((v, e) -> pl.sync(() -> { if (e != null) { pl.fail(p, e); return; } if (p != null) pl.say(p, "refund-in", "amount", j.coins(), "unit", new Unit("money", j.coins())); done.run(); }));
    }
}
