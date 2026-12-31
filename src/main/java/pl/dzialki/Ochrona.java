package pl.dzialki;

import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.InventoryHolder;

public final class Ochrona implements Listener {
    private final DzialkiPlugin plugin;

    public Ochrona(DzialkiPlugin plugin) {
        this.plugin = plugin;
    }

    private void sprawdz(Player p, Block b, Cancellable e) {
        if (!plugin.wolno(p, b.getLocation())) {
            e.setCancelled(true);
            p.sendActionBar(net.kyori.adventure.text.Component.text("To cudza działka!"));
        }
    }

    /** Czy zrodlo i cel leza na roznych terenach, a cel jest dzialka. */
    private boolean zZewnatrz(Block zrodlo, Block cel) {
        Dzialka d = plugin.na(cel.getLocation());
        return d != null && d != plugin.na(zrodlo.getLocation());
    }

    @EventHandler(ignoreCancelled = true)
    public void niszczenie(BlockBreakEvent e) { sprawdz(e.getPlayer(), e.getBlock(), e); }

    @EventHandler(ignoreCancelled = true)
    public void stawianie(BlockPlaceEvent e) { sprawdz(e.getPlayer(), e.getBlock(), e); }

    @EventHandler(ignoreCancelled = true)
    public void wylewanie(PlayerBucketEmptyEvent e) { sprawdz(e.getPlayer(), e.getBlock(), e); }

    @EventHandler(ignoreCancelled = true)
    public void nabieranie(PlayerBucketFillEvent e) { sprawdz(e.getPlayer(), e.getBlock(), e); }

    // bez ignoreCancelled: klikniecia w powietrze sa domyslnie "anulowane"
    @EventHandler
    public void klikanie(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b != null && !plugin.wolno(e.getPlayer(), b.getLocation())) e.setCancelled(true);
    }

    // tylko ramki, zwierzeta, wiesniacy i pojemniki - stoly kasyna zostaja klikalne
    private static boolean chroniony(Entity e) {
        return e instanceof Hanging || e instanceof Animals || e instanceof AbstractVillager
                || e instanceof ArmorStand || (e instanceof Vehicle && e instanceof InventoryHolder);
    }

    @EventHandler(ignoreCancelled = true)
    public void klikEncji(PlayerInteractEntityEvent e) {
        Entity cel = e.getRightClicked();
        if (chroniony(cel) && !plugin.wolno(e.getPlayer(), cel.getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void stojak(PlayerArmorStandManipulateEvent e) {
        if (!plugin.wolno(e.getPlayer(), e.getRightClicked().getLocation())) e.setCancelled(true);
    }

    private static Player sprawca(Entity e) {
        if (e instanceof Player p) return p;
        return e instanceof Projectile s && s.getShooter() instanceof Player p ? p : null;
    }

    @EventHandler(ignoreCancelled = true)
    public void bicie(EntityDamageByEntityEvent e) {
        Player p = sprawca(e.getDamager());
        if (p != null && chroniony(e.getEntity()) && !plugin.wolno(p, e.getEntity().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void ramkaNiszczona(HangingBreakByEntityEvent e) {
        Player p = sprawca(e.getRemover());
        if (p == null ? plugin.na(e.getEntity().getLocation()) != null
                : !plugin.wolno(p, e.getEntity().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void ramkaStawiana(HangingPlaceEvent e) {
        if (e.getPlayer() != null && !plugin.wolno(e.getPlayer(), e.getEntity().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void pojazd(VehicleDestroyEvent e) {
        Player p = sprawca(e.getAttacker());
        if (p != null && !plugin.wolno(p, e.getVehicle().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void wybuch(EntityExplodeEvent e) { e.blockList().removeIf(b -> plugin.na(b.getLocation()) != null); }

    @EventHandler(ignoreCancelled = true)
    public void wybuchBloku(BlockExplodeEvent e) { e.blockList().removeIf(b -> plugin.na(b.getLocation()) != null); }

    @EventHandler(ignoreCancelled = true)
    public void palenie(BlockBurnEvent e) {
        if (plugin.na(e.getBlock().getLocation()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void podpalenie(BlockIgniteEvent e) {
        if (e.getPlayer() != null) sprawdz(e.getPlayer(), e.getBlock(), e);
        else if (plugin.na(e.getBlock().getLocation()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void potwory(EntityChangeBlockEvent e) {
        String typ = e.getEntity().getType().name();
        if ((typ.equals("ENDERMAN") || typ.equals("WITHER") || typ.equals("RAVAGER"))
                && plugin.na(e.getBlock().getLocation()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void ciecz(BlockFromToEvent e) {
        if (zZewnatrz(e.getBlock(), e.getToBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void dozownik(BlockDispenseEvent e) {
        if (e.getBlock().getBlockData() instanceof org.bukkit.block.data.Directional k
                && zZewnatrz(e.getBlock(), e.getBlock().getRelative(k.getFacing()))) e.setCancelled(true);
    }

    private boolean tlokPrzezGranice(Block tlok, List<Block> bloki, BlockFace kierunek) {
        if (zZewnatrz(tlok, tlok.getRelative(kierunek))) return true;
        return bloki.stream().anyMatch(b -> zZewnatrz(tlok, b)
                || zZewnatrz(tlok, b.getRelative(kierunek)) || zZewnatrz(tlok, b.getRelative(kierunek.getOppositeFace())));
    }

    @EventHandler(ignoreCancelled = true)
    public void tlok(BlockPistonExtendEvent e) {
        if (tlokPrzezGranice(e.getBlock(), e.getBlocks(), e.getDirection())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void tlokWraca(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> zZewnatrz(e.getBlock(), b))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void drzewo(StructureGrowEvent e) {
        Dzialka zrodlo = plugin.na(e.getLocation());
        e.getBlocks().removeIf(s -> {
            Dzialka d = plugin.na(s.getLocation());
            return d != null && d != zrodlo;
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void wejscie(PlayerMoveEvent e) {
        if (e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Dzialka d = plugin.na(e.getTo());
        if (d != null && d != plugin.na(e.getFrom())) {
            e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text(plugin.opis(d)));
        }
    }
}
