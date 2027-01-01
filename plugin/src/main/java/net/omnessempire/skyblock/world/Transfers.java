package net.omnessempire.skyblock.world;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.msg.Messages.Unit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Moves real items between a player inventory and the stored stock. Both sides are journaled. */
public final class Transfers {
    private final OmnessSkyBlock pl;
    public Transfers(OmnessSkyBlock pl) { this.pl = pl; }

    /** Plain items only: no name, enchantment, damage or other data. */
    public static int count(Player p, Material m) {
        int n = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (plain(i, m)) n += i.getAmount();
        return n;
    }
    private static boolean plain(ItemStack i, Material m) { return i != null && i.getType() == m && i.isSimilar(new ItemStack(m)); }

    private static int room(Player p, Material m) {
        int n = 0, max = m.getMaxStackSize();
        for (ItemStack i : p.getInventory().getStorageContents()) if (i == null || i.getType().isAir()) n += max; else if (plain(i, m)) n += max - i.getAmount();
        return n;
    }

    private void line(String... c) { try { pl.harvest.journal.append(String.join("|", c)); } catch (IOException e) { throw new Reject("storage"); } }

    /** amount -1 deposits everything the player carries. */
    public void deposit(Player p, String item, long amount, Runnable done) {
        try {
            Material m = Material.valueOf(item);
            IslandState s = pl.own(p.getUniqueId());
            if (pl.frozen) throw new Reject("maintenance");
            if (!pl.cfg.stockItems().contains(item)) throw new Reject("not-stock");
            if (!Perm.can(s, p.getUniqueId(), Perm.STOCK_DEPOSIT)) throw new Reject("no-permission");
            long have = count(p, m), n = amount == -1 ? Math.min(have, Game.capacity(s, pl.cfg) - s.stock(item)) : amount;
            if (have < n || have == 0) throw new Reject("missing", "quantity", Math.max(1, n - have), "unit", item);
            if (n <= 0 || s.stock(item) + n > Game.capacity(s, pl.cfg)) throw new Reject("stock-full");
            String op = "deposit:" + UUID.randomUUID();
            line("D", op, s.id.toString(), p.getUniqueId().toString(), item, "" + n);
            long left = n;
            for (int k = 0; k < p.getInventory().getStorageContents().length && left > 0; k++) {
                ItemStack i = p.getInventory().getItem(k);
                if (!plain(i, m)) continue;
                int t = (int) Math.min(left, i.getAmount());
                i.setAmount(i.getAmount() - t);
                p.getInventory().setItem(k, i.getAmount() == 0 ? null : i);
                left -= t;
            }
            p.saveData();
            line("OK", op);
            pl.harvest.hold();
            pl.change(s.id, op, "deposit", p.getUniqueId(), t -> { Game.deposit(t, pl.cfg, item, n); return null; }).whenComplete((v, e) -> pl.sync(() -> {
                if (e != null) {
                    // The items return to the player. When the storage itself failed the outcome is unknown, so the same operation is repeated.
                    Throwable c = e instanceof java.util.concurrent.CompletionException ? e.getCause() : e;
                    if (c instanceof Reject) { p.getInventory().addItem(new ItemStack(m, (int) n)); p.saveData(); pl.harvest.release(); } else book(p.getUniqueId(), s.id, op, item, n);
                    pl.fail(p, e);
                } else { pl.harvest.release(); pl.say(p, "stock.deposited", "amount", n, "item", new Unit(item, n)); }
                done.run();
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Repeats a deposit whose items already left the inventory. A stored operation is refused as a duplicate. */
    private void book(UUID player, UUID island, String op, String item, long n) {
        if (!pl.isEnabled()) return; // stays in the journal for the next start
        org.bukkit.Bukkit.getScheduler().runTaskLater(pl, () -> pl.store.change(island, op, "deposit", null, t -> { Game.addStock(t, item, n); t.ledger(item, n, "deposit"); return null; })
                .whenComplete((v, e) -> pl.sync(() -> {
                    Throwable c = e instanceof java.util.concurrent.CompletionException ? e.getCause() : e;
                    if (c != null && !(c instanceof Reject)) { book(player, island, op, item, n); return; }
                    pl.harvest.release();
                    Player p = org.bukkit.Bukkit.getPlayer(player);
                    if (c == null && p != null) pl.say(p, "stock.deposited", "amount", n, "item", new Unit(item, n));
                })), 100);
    }

    /** The amount first moves to a personal mailbox entry and from there to the inventory. */
    public void withdraw(Player p, String item, long amount, Runnable done) {
        String id = "take:" + UUID.randomUUID();
        try {
            int room = room(p, Material.valueOf(item));
            if (room <= 0) throw new Reject("inventory-full");
            pl.act(p, "withdraw", t -> {
                long n = Math.min(amount == -1 ? t.s.stockFree(item) : amount, room);
                if (n <= 0) throw new Reject("missing", "quantity", 1L, "unit", item);
                Game.withdraw(t, item, n);
                t.s.mail.put(id, new IslandState.Mail(p.getUniqueId().toString(), item, n));
                return n;
            }, n -> mail(p, id, done));
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void mail(Player p, String id, Runnable done) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            IslandState.Mail m = s.mail.get(id);
            if (m == null) return;
            int room = room(p, Material.valueOf(m.item()));
            if (room <= 0) throw new Reject("inventory-full");
            long n = Math.min(room, m.amount());
            String op = "mail:" + UUID.randomUUID();
            line("G", op, s.id.toString(), p.getUniqueId().toString(), m.item(), "" + n);
            pl.harvest.hold();
            pl.change(s.id, op, "mail", p.getUniqueId(), t -> Game.takeMail(t, id, n)).whenComplete((v, e) -> pl.sync(() -> {
                if (e != null) { pl.harvest.release(); pl.fail(p, e); return; }
                if (!p.isOnline()) { giveBack(s.id, p.getUniqueId(), op, m.item(), n); return; }
                ItemStack stack = new ItemStack(Material.valueOf(v.item()), (int) v.amount());
                p.getInventory().addItem(stack).values().forEach(x -> giveBack(s.id, p.getUniqueId(), op + ":rest", v.item(), x.getAmount()));
                p.saveData();
                line("OK", op);
                pl.harvest.release();
                pl.say(p, "stock.received", "amount", v.amount(), "item", new Unit(v.item(), v.amount()));
                done.run();
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    private void giveBack(UUID island, UUID player, String op, String item, long n) {
        pl.store.change(island, "return:" + op, "mail-return", null, t -> { t.s.mail.put("return:" + op.hashCode() + ":" + t.now, new IslandState.Mail(player.toString(), item, n)); return null; }).whenComplete((v, e) -> pl.sync(pl.harvest::release));
    }

    /** Finishes transfers cut by a crash: confirmed deposits are booked, undelivered items return to the mailbox. */
    void recover(Map<String, String[]> moves, Set<String> confirmed) {
        for (String[] c : moves.values()) {
            UUID island = UUID.fromString(c[2]), player = UUID.fromString(c[3]);
            if (pl.store.island(island) == null) continue;
            long n = Long.parseLong(c[5]);
            boolean ok = confirmed.contains(c[1]);
            if (c[0].equals("D")) {
                if (!ok) { pl.getLogger().warning("Deposit " + c[1] + " was cut before the items left the inventory, nothing was booked"); continue; }
                pl.harvest.hold();
                pl.store.change(island, c[1], "deposit", null, t -> { Game.addStock(t, c[4], n); t.ledger(c[4], n, "deposit"); return null; }).whenComplete((v, e) -> pl.sync(pl.harvest::release));
            } else if (!ok) {
                pl.harvest.hold();
                pl.store.known(c[1]).whenComplete((k, e) -> pl.sync(() -> { if (Boolean.TRUE.equals(k)) giveBack(island, player, c[1], c[4], n); else pl.harvest.release(); }));
            }
        }
    }
}
