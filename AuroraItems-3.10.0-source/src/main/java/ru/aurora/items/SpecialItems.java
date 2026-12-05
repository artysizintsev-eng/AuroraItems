
package ru.aurora.items;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.TntLimits;
import ru.aurora.items.TntSettings;
import ru.aurora.items.TntTerrain;
import ru.aurora.items.WorkshopOptions;

final class SpecialItems
implements Listener {
    final AuroraItems plugin;
    TntLimits limits = TntLimits.defaults();
    private final NamespacedKey entityKey;
    private final Map<String, String> priming = new HashMap<String, String>();
    private final Map<String, String> broken = new HashMap<String, String>();
    private final Deque<Dispensed> dispensing = new ArrayDeque<Dispensed>();

    SpecialItems(AuroraItems p) {
        this.plugin = p;
        this.entityKey = new NamespacedKey((Plugin)p, "tnt_settings");
    }

    static boolean bool(ConfigurationSection s, String key, boolean fallback) {
        if (!s.contains(key)) {
            return fallback;
        }
        Object x = s.get(key);
        if (x instanceof Boolean) {
            Boolean b = (Boolean)x;
            return b;
        }
        throw WorkshopOptions.error(key + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c true \u0438\u043b\u0438 false");
    }

    private NamespacedKey key(Block b) {
        return new NamespacedKey((Plugin)this.plugin, "tnt_" + b.getX() + "_" + b.getY() + "_" + b.getZ());
    }

    private String position(Block b) {
        return String.valueOf(b.getWorld().getUID()) + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
    }

    String stored(Block b) {
        return (String)b.getChunk().getPersistentDataContainer().get(this.key(b), PersistentDataType.STRING);
    }

    private void store(Block b, String text) {
        PersistentDataContainer p = b.getChunk().getPersistentDataContainer();
        if (text == null) {
            p.remove(this.key(b));
        } else {
            p.set(this.key(b), PersistentDataType.STRING, text);
        }
    }

    private String pack(String id, TntSettings settings) {
        return id + "|" + settings.encode();
    }

    private TntSettings settings(String packed) {
        int sep = packed.indexOf(124);
        if (sep < 1 || !AuroraItems.validId(packed.substring(0, sep))) {
            throw WorkshopOptions.error("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u0430\u044f \u0437\u0430\u043f\u0438\u0441\u044c TNT");
        }
        return TntSettings.decode(packed.substring(sep + 1));
    }

    private TntSettings entity(TNTPrimed t) {
        String v = (String)t.getPersistentDataContainer().get(this.entityKey, PersistentDataType.STRING);
        if (v == null) {
            return null;
        }
        try {
            return this.settings(v);
        }
        catch (RuntimeException ex) {
            this.plugin.getLogger().log(Level.WARNING, "\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u0430\u044f \u043c\u0435\u0442\u043a\u0430 TNT " + String.valueOf(t.getUniqueId()), ex);
            return null;
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void placed(BlockPlaceEvent e) {
        Extras extra;
        Block b = e.getBlockPlaced();
        this.store(b, null);
        String id = this.plugin.idOf(e.getItemInHand());
        Extras extras = extra = id == null ? null : this.plugin.extras(id);
        if (b.getType() == Material.TNT && extra != null && extra.tnt.enabled) {
            this.store(b, this.pack(id, extra.tnt));
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void prime(TNTPrimeEvent e) {
        String data = this.stored(e.getBlock());
        if (data == null) {
            return;
        }
        try {
            this.settings(data);
        }
        catch (RuntimeException ex) {
            this.plugin.getLogger().log(Level.WARNING, "\u041f\u0440\u043e\u043f\u0443\u0449\u0435\u043d\u044b \u043d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 TNT", ex);
            return;
        }
        String pos = this.position(e.getBlock());
        this.priming.put(pos, data);
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.priming.remove(pos, data));
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void spawned(EntitySpawnEvent e) {
        Entity entity = e.getEntity();
        if (!(entity instanceof TNTPrimed)) {
            return;
        }
        TNTPrimed t = (TNTPrimed)entity;
        Dispensed shot = this.takeDispensed(t.getLocation());
        if (shot != null) {
            if (e.isCancelled() || shot.event().isCancelled()) {
                return;
            }
            ItemStack finalItem = shot.event().getItem();
            if (finalItem.getType() != Material.TNT || !shot.id().equals(this.plugin.idOf(finalItem))) {
                return;
            }
            this.configure(t, shot.data());
            return;
        }
        Block b = t.getLocation().getBlock();
        String pos = this.position(b);
        String data = this.priming.remove(pos);
        if (data == null || e.isCancelled()) {
            return;
        }
        this.configure(t, data);
        this.store(b, null);
    }

    private void configure(TNTPrimed t, String data) {
        TntSettings s = this.settings(data);
        t.getPersistentDataContainer().set(this.entityKey, PersistentDataType.STRING, data);
        t.setYield((float)this.limits.power(s));
        t.setIsIncendiary(s.fire);
        t.setGravity(s.gravity);
        t.setFuseTicks(s.fuse);
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            if (t.isValid() && !t.isDead()) {
                t.setFuseTicks(Math.max(1, s.fuse - 1));
            }
        });
    }

    private Dispensed takeDispensed(Location at) {
        Iterator<Dispensed> it = this.dispensing.descendingIterator();
        while (it.hasNext()) {
            Dispensed d = it.next();
            Location expected = d.event().getVelocity().toLocation(d.event().getBlock().getWorld());
            if (!expected.getWorld().equals((Object)at.getWorld()) || !(Math.abs(expected.getX() - at.getX()) < 1.0E-6) || !(Math.abs(expected.getY() - at.getY()) < 1.0E-6) || !(Math.abs(expected.getZ() - at.getZ()) < 1.0E-6)) continue;
            it.remove();
            return d;
        }
        return null;
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void explosionPrime(ExplosionPrimeEvent e) {
        TNTPrimed t;
        TntSettings s;
        Entity entity = e.getEntity();
        if (entity instanceof TNTPrimed && (s = this.entity(t = (TNTPrimed)entity)) != null) {
            e.setRadius((float)this.limits.power(s));
            e.setFire(s.fire);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST, ignoreCancelled=true)
    public void terrainCandidates(EntityExplodeEvent e) {
        TNTPrimed t;
        TntSettings s;
        Entity entity = e.getEntity();
        if (entity instanceof TNTPrimed && (s = this.entity(t = (TNTPrimed)entity)) != null) {
            TntTerrain.expand(e.blockList(), e.getLocation(), s, this.limits);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void explode(EntityExplodeEvent e) {
        Entity entity = e.getEntity();
        if (entity instanceof TNTPrimed) {
            TNTPrimed t = (TNTPrimed)entity;
            e.blockList().removeIf(b -> b.getType() == Material.BEDROCK);
            TntSettings s = this.entity(t);
            if (s != null) {
                TntTerrain.filter(e.blockList(), e.getLocation(), s);
                if (s.breakBlocks) {
                    e.setYield((float)(s.drops / 100.0));
                }
            }
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e) {
        Entity entity;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION || !((entity = e.getDamager()) instanceof TNTPrimed)) {
            return;
        }
        TNTPrimed t = (TNTPrimed)entity;
        TntSettings s = this.entity(t);
        if (s != null) {
            e.setDamage(e.getDamage() * s.damage);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void broken(BlockBreakEvent e) {
        if (e instanceof TemporaryStructures.PreviewBreakEvent) {
            return;
        }
        Block b = e.getBlock();
        String data = this.stored(b);
        if (data == null) {
            return;
        }
        String pos = this.position(b);
        this.broken.put(pos, data);
        this.store(b, null);
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.broken.remove(pos, data));
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void drop(BlockDropItemEvent e) {
        String data = this.broken.remove(this.position(e.getBlock()));
        if (data == null) {
            return;
        }
        int sep = data.indexOf(124);
        if (sep < 1) {
            return;
        }
        String id = data.substring(0, sep);
        Extras extra = this.plugin.extras(id);
        if (extra == null || this.plugin.definitions().get((Object)id).material != Material.TNT) {
            return;
        }
        for (Item drop : e.getItems()) {
            if (drop.getItemStack().getType() != Material.TNT) continue;
            ItemStack fresh = this.plugin.fresh(id, null);
            fresh.setAmount(drop.getItemStack().getAmount());
            drop.setItemStack(fresh);
            break;
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void extend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> this.stored((Block)b) != null)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void retract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> this.stored((Block)b) != null)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void dispense(BlockDispenseEvent e) {
        Extras extra;
        if (e.getBlock().getType() != Material.DISPENSER || e.getItem().getType() != Material.TNT) {
            return;
        }
        String id = this.plugin.idOf(e.getItem());
        Extras extras = extra = id == null ? null : this.plugin.extras(id);
        if (extra == null || !extra.tnt.enabled) {
            return;
        }
        Vector v = e.getVelocity();
        if (!(Double.isFinite(v.getX()) && Double.isFinite(v.getY()) && Double.isFinite(v.getZ()))) {
            return;
        }
        Dispensed shot = new Dispensed(e, id, this.pack(id, extra.tnt));
        this.dispensing.addLast(shot);
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.dispensing.remove(shot));
    }

    private void cleanup(List<Block> blocks) {
        List<Block> tagged = blocks.stream().filter(b -> this.stored((Block)b) != null).toList();
        if (tagged.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            for (Block b : tagged) {
                if (b.getType() == Material.TNT) continue;
                this.store(b, null);
            }
        });
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void explosionCleanup(EntityExplodeEvent e) {
        this.cleanup(e.blockList());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void blockExplosionCleanup(BlockExplodeEvent e) {
        this.cleanup(e.blockList());
    }

    private record Dispensed(BlockDispenseEvent event, String id, String data) {
    }
}

