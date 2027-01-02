package net.omnessempire.skyblock.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.game.Game;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Generator, limits, mission events, chat and the life cycle of the OmniTool item. */
public final class PlayListener implements Listener {
    private final OmnessSkyBlock pl;
    private final NamespacedKey generated;

    public PlayListener(OmnessSkyBlock pl) { this.pl = pl; generated = new NamespacedKey(pl, "generated"); }

    private boolean isle(Block b) { return pl.worlds.islands.equals(b.getWorld()); }

    // ------------------------------------------------------------------ generated blocks

    private static int pos(Block b) { return (b.getX() & 15) | (b.getZ() & 15) << 4 | (b.getY() + 2048) << 8; }

    private boolean marked(Block b) {
        int[] a = b.getChunk().getPersistentDataContainer().get(generated, PersistentDataType.INTEGER_ARRAY);
        if (a != null) for (int i : a) if (i == pos(b)) return true;
        return false;
    }

    private void mark(Block b, boolean on) {
        Chunk c = b.getChunk();
        int[] a = c.getPersistentDataContainer().getOrDefault(generated, PersistentDataType.INTEGER_ARRAY, new int[0]);
        int p = pos(b), n = 0;
        for (int i : a) if (i != p) n++;
        if (!on && n == a.length) return;
        int[] r = new int[on ? n + 1 : n];
        int k = 0;
        for (int i : a) if (i != p) r[k++] = i;
        if (on) r[k] = p;
        if (r.length == 0) c.getPersistentDataContainer().remove(generated); else c.getPersistentDataContainer().set(generated, PersistentDataType.INTEGER_ARRAY, r);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void onForm(BlockFormEvent e) {
        if (!isle(e.getBlock()) || e.getNewState().getType() != Material.COBBLESTONE) return;
        IslandState s = pl.worlds.zone(e.getBlock());
        if (s == null) return;
        if (pl.cfg.on("ore-generator")) {
            int roll = pl.harvest.dice.applyAsInt(100);
            for (var w : Game.generator(s, pl.cfg).entrySet()) { roll -= w.getValue(); if (roll < 0) { e.getNewState().setType(Material.valueOf(w.getKey())); break; } }
        }
        mark(e.getBlock(), true);
        pl.ranking.changed(s, e.getBlock(), e.getBlock().getType(), e.getNewState().getType());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) {
        if (!pl.worlds.ours(e.getBlock().getWorld())) return;
        IslandState s = pl.worlds.zone(e.getBlock());
        if (s == null || e.getBlock().getWorld().equals(pl.worlds.garden)) return;
        if (isle(e.getBlock()) && marked(e.getBlock())) {
            mark(e.getBlock(), false);
            if (s.members.containsKey(e.getPlayer().getUniqueId())) pl.harvest.event(e.getPlayer(), "MINE_GENERATED", e.getBlock().getType().name(), 1);
        }
        pl.ranking.changed(s, e.getBlock(), e.getBlock().getType(), Material.AIR);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onSpawner(BlockPlaceEvent e) {
        if (e.getBlock().getType() != Material.SPAWNER || !pl.worlds.ours(e.getBlock().getWorld()) || !pl.cfg.on("spawner-limit") || pl.cfg.on("spawner-stacks")) return;
        IslandState s = pl.worlds.zone(e.getBlock());
        if (s != null && pl.ranking.spawners(s) >= Game.spawnerLimit(s, pl.cfg)) { e.setCancelled(true); pl.fail(e.getPlayer(), new Reject("spawner-limit", "limit", Game.spawnerLimit(s, pl.cfg))); }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) {
        if (!pl.worlds.ours(e.getBlock().getWorld())) return;
        IslandState s = pl.worlds.zone(e.getBlock());
        if (s == null) return;
        if (isle(e.getBlock())) mark(e.getBlock(), false);
        pl.ranking.changed(s, e.getBlock(), e.getBlockReplacedState().getType(), e.getBlock().getType());
    }
    private void gone(List<Block> l) {
        for (Block b : l) { if (!isle(b)) continue; IslandState s = pl.worlds.zone(b); if (s != null) { mark(b, false); pl.ranking.changed(s, b, b.getType(), Material.AIR); } }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { gone(e.blockList()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { gone(e.blockList()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBurn(BlockBurnEvent e) { gone(List.of(e.getBlock())); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onPush(BlockPistonExtendEvent e) { if (isle(e.getBlock())) e.getBlocks().forEach(b -> mark(b, false)); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onPull(BlockPistonRetractEvent e) { if (isle(e.getBlock())) e.getBlocks().forEach(b -> mark(b, false)); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onTree(StructureGrowEvent e) { IslandState s = isle(e.getLocation().getBlock()) ? pl.worlds.zone(e.getLocation()) : null; if (s != null) for (BlockState b : e.getBlocks()) pl.ranking.changed(s, b.getBlock(), b.getBlock().getType(), b.getType()); }

    /** One bucket back for a failed generator: only obsidian made from a lava source, once in five minutes. */
    public static final long RESCUE_WAIT = 300_000;
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onObsidian(BlockFormEvent e) {
        if (isle(e.getBlock()) && e.getNewState().getType() == Material.OBSIDIAN) e.getBlock().getChunk().getPersistentDataContainer().set(new NamespacedKey(pl, "obsidian_" + pos(e.getBlock())), PersistentDataType.BYTE, (byte) 1);
    }
    @EventHandler(priority = EventPriority.HIGH) public void onRescue(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || e.getAction() != Action.RIGHT_CLICK_BLOCK || b.getType() != Material.OBSIDIAN || !isle(b) || e.getItem() == null || e.getItem().getType() != Material.BUCKET || !pl.cfg.on("generator-rescue") || !pl.ready) return;
        NamespacedKey k = new NamespacedKey(pl, "obsidian_" + pos(b));
        IslandState s = pl.worlds.zone(b);
        if (s == null || !s.members.containsKey(e.getPlayer().getUniqueId()) || !b.getChunk().getPersistentDataContainer().has(k)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        pl.act(p, "generator-rescue", t -> {
            Game.need(t, net.omnessempire.skyblock.game.Perm.BUILD);
            long wait = t.s.counters.getOrDefault("rescue.at", 0L) + RESCUE_WAIT - t.now;
            if (wait > 0) throw new Reject("cooldown", "seconds", Math.ceilDiv(wait, 1000L));
            t.s.counters.put("rescue.at", t.now);
            return null;
        }, v -> {
            if (b.getType() != Material.OBSIDIAN) return;
            b.getChunk().getPersistentDataContainer().remove(k);
            pl.ranking.changed(s, b, Material.OBSIDIAN, Material.AIR);
            b.setType(Material.AIR);
            ItemStack i = p.getInventory().getItemInMainHand();
            if (i.getType() == Material.BUCKET) i.setAmount(i.getAmount() - 1);
            p.getInventory().addItem(new ItemStack(Material.LAVA_BUCKET)).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x));
            pl.say(p, "island.rescued");
        });
    }

    // ------------------------------------------------------------------ mission events

    private boolean home(Player p) { IslandState s = pl.worlds.ours(p.getWorld()) ? pl.worlds.zone(p.getLocation()) : null; return s != null && s.members.containsKey(p.getUniqueId()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onCraft(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !home(p) || e.getRecipe() == null) return;
        ItemStack r = e.getRecipe().getResult();
        int before = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.getType() == r.getType()) before += i.getAmount();
        ItemStack cur = e.getCursor();
        if (cur.getType() == r.getType()) before += cur.getAmount();
        int had = before;
        // Count what really arrived, so a full inventory or a shift click is always right.
        org.bukkit.Bukkit.getScheduler().runTask(pl, () -> {
            int after = 0;
            for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.getType() == r.getType()) after += i.getAmount();
            if (p.getItemOnCursor().getType() == r.getType()) after += p.getItemOnCursor().getAmount();
            if (after > had) pl.harvest.event(p, "CRAFT", r.getType().name(), Math.min(after - had, 64L * 36));
        });
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onFish(PlayerFishEvent e) {
        if (e.getState() == PlayerFishEvent.State.CAUGHT_FISH && home(e.getPlayer()) && e.getCaught() instanceof org.bukkit.entity.Item i) pl.harvest.event(e.getPlayer(), "FISH", i.getItemStack().getType().name(), i.getItemStack().getAmount());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onKill(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k != null && !(e.getEntity() instanceof Player) && home(k)) pl.harvest.event(k, "KILL", e.getEntityType().name(), 1);
    }

    // ------------------------------------------------------------------ chat

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(e.originalMessage());
        if (pl.menus.input(p, text)) { e.setCancelled(true); return; }
        if (pl.store != null && pl.store.player(p.getUniqueId()).teamChat()) { e.setCancelled(true); e.viewers().clear(); pl.sync(() -> pl.menus.teamChat(p, text)); }
    }

    // ------------------------------------------------------------------ presence

    @EventHandler public void onJoin(PlayerJoinEvent e) { pl.dungeons.joined(e.getPlayer()); pl.islands.joined(e.getPlayer()); pl.arrived(e.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent e) { pl.dungeons.quit(e.getPlayer()); pl.cubes.quit(e.getPlayer().getUniqueId()); pl.gear.quit(e.getPlayer().getUniqueId()); pl.menus.quit(e.getPlayer()); pl.islands.quit(e.getPlayer()); pl.harvest.quit(e.getPlayer().getUniqueId()); }
    @EventHandler public void onWorld(PlayerChangedWorldEvent e) { pl.islands.border(e.getPlayer(), e.getPlayer().getLocation()); }

    // ------------------------------------------------------------------ OmniTool item

    /** Things that belong to one player: the OmniTool and the MobCoin weapons. */
    private boolean bound(ItemStack i) { return pl.harvest.isTool(i) || pl.gear.isWeapon(i); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onDeath(PlayerDeathEvent e) {
        if (!e.getKeepInventory()) for (ItemStack i : List.copyOf(e.getDrops())) if (pl.gear.isWeapon(i)) { e.getDrops().remove(i); e.getItemsToKeep().add(i); }
        if (e.getDrops().removeIf(pl.harvest::isTool)) pl.harvest.lostOnDeath.add(e.getPlayer().getUniqueId());
        for (ItemStack i : List.copyOf(e.getItemsToKeep())) if (pl.harvest.isTool(i)) pl.harvest.lostOnDeath.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        IslandState s = pl.ready ? pl.store.ofPlayer(p.getUniqueId()) : null;
        if (s != null && s.status.equals("READY") && !e.isBedSpawn() && !e.isAnchorSpawn()) org.bukkit.Bukkit.getScheduler().runTask(pl, () -> pl.islands.home(p));
        org.bukkit.Bukkit.getScheduler().runTask(pl, () -> pl.harvest.respawned(p));
    }
    @EventHandler(ignoreCancelled = true) public void onToolDrop(PlayerDropItemEvent e) { if (bound(e.getItemDrop().getItemStack())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onToolEntity(PlayerInteractEntityEvent e) {
        ItemStack i = e.getPlayer().getInventory().getItem(e.getHand());
        if (pl.harvest.isTool(i) || pl.gear.isWeapon(i) && (e.getRightClicked() instanceof org.bukkit.entity.ItemFrame || e.getRightClicked() instanceof org.bukkit.entity.Allay)) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true) public void onThrown(PlayerPickupArrowEvent e) { if (pl.gear.isWeapon(e.getArrow().getItemStack()) && !e.getPlayer().getUniqueId().equals(e.getArrow().getOwnerUniqueId())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onToolStand(PlayerArmorStandManipulateEvent e) { if (bound(e.getPlayerItem())) e.setCancelled(true); }

    private static final java.util.Set<InventoryType> OWN = java.util.Set.of(InventoryType.PLAYER, InventoryType.CREATIVE);
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onToolClick(InventoryClickEvent e) {
        ItemStack hot = e.getClick() == ClickType.NUMBER_KEY ? e.getWhoClicked().getInventory().getItem(e.getHotbarButton()) : e.getClick() == ClickType.SWAP_OFFHAND ? e.getWhoClicked().getInventory().getItemInOffHand() : null;
        boolean cursor = bound(e.getCursor()), clicked = bound(e.getCurrentItem()), key = bound(hot);
        if (!cursor && !clicked && !key) return;
        boolean own = e.getClickedInventory() != null && OWN.contains(e.getClickedInventory().getType());
        boolean bundle = e.getCursor().getType().name().endsWith("BUNDLE") || e.getCurrentItem() != null && e.getCurrentItem().getType().name().endsWith("BUNDLE");
        // The tool stays in the player's own slots: no container, crafting grid, bundle or throw.
        if (!own || bundle || e.isShiftClick() && clicked && e.getView().getTopInventory().getType() != InventoryType.CRAFTING || e.getClick() == ClickType.DROP || e.getClick() == ClickType.CONTROL_DROP) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onToolDrag(InventoryDragEvent e) {
        if (bound(e.getOldCursor()) && e.getRawSlots().stream().anyMatch(i -> i < e.getView().getTopInventory().getSize())) e.setCancelled(true);
    }
    @EventHandler public void onPrepareCraft(PrepareItemCraftEvent e) { for (ItemStack i : e.getInventory().getMatrix()) if (pl.harvest.isTool(i)) e.getInventory().setResult(null); }
}
