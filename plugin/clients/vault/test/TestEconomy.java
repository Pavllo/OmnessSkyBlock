package test;
import net.milkbowl.vault.economy.*;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
/** /testeco ok | refuse | crash | gone | back : behaviour of the next withdrawals. Prints every charge. */
public final class TestEconomy extends JavaPlugin implements Economy {
    private String mode = "ok"; private double charged;
    @Override public void onEnable() { getServer().getServicesManager().register(Economy.class, this, this, ServicePriority.Normal); }
    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (a.length > 0) { mode = a[0]; if (mode.equals("gone")) getServer().getServicesManager().unregister(Economy.class, this); if (mode.equals("back")) { getServer().getServicesManager().register(Economy.class, this, this, ServicePriority.Normal); mode = "ok"; } }
        s.sendMessage("mode " + mode + " charged " + charged); return true;
    }
    @Override public EconomyResponse withdrawPlayer(OfflinePlayer p, double n) {
        if (mode.equals("refuse")) return new EconomyResponse(false);
        charged += n;
        if (mode.equals("crash")) throw new IllegalStateException("provider lost the connection after the charge");
        return new EconomyResponse(true);
    }
}
