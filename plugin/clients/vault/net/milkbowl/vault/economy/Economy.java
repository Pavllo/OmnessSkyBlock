package net.milkbowl.vault.economy;
/** Test double with only the calls this plugin uses. It is not Vault and is never shipped. */
public interface Economy { EconomyResponse withdrawPlayer(org.bukkit.OfflinePlayer p, double amount); }
