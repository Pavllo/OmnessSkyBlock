package net.omnessempire.skyblock.api;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired once per accepted swing, before any block changes. Cancelling it keeps the plant and pays nothing. */
public final class CropHarvestEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Block block;
    private final String crop;
    private final int plants;
    private boolean cancelled;

    public CropHarvestEvent(Player player, Block block, String crop, int plants) { super(player); this.block = block; this.crop = crop; this.plants = plants; }
    public Block getBlock() { return block; }
    public String getCrop() { return crop; }
    public int getPlants() { return plants; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean c) { cancelled = c; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
