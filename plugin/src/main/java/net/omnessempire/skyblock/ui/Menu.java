package net.omnessempire.skyblock.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** One opened window. The session id makes every confirmation in it usable at most once. */
public final class Menu implements InventoryHolder {
    public final String id;
    public final UUID session = UUID.randomUUID();
    final int openedTick = Bukkit.getCurrentTick();
    final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
    /** Set by a confirmation until its answer arrives. */
    boolean busy;
    /** Chosen slot of the player's own inventory, used by windows that work on an item. */
    java.util.function.IntConsumer own;
    private final Inventory inventory;
    final Player player;

    Menu(Player p, String id, int size, net.kyori.adventure.text.Component title) { this.player = p; this.id = id; inventory = Bukkit.createInventory(this, size, title); }
    @Override public Inventory getInventory() { return inventory; }
    public String op(String action) { return session + ":" + action; }
}
