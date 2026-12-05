
package ru.aurora.items;

import java.io.File;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.CooldownView;
import ru.aurora.items.Extras;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.UserMessageException;

final class RuntimeFeatures
implements Listener {
    final AuroraItems plugin;
    final NamespacedKey rulesKey;
    final NamespacedKey ownerKey;
    final NamespacedKey usesKey;
    final NamespacedKey instanceKey;
    final Map<String, Long> cooldowns = new HashMap<String, Long>();
    final Map<String, Long> debounce = new HashMap<String, Long>();
    final Map<UUID, List<ItemStack>> pending = new HashMap<UUID, List<ItemStack>>();
    final Map<String, Long> progress = new HashMap<String, Long>();
    boolean dirty = false;
    int ticks = 0;

    RuntimeFeatures(AuroraItems p) {
        this.plugin = p;
        this.rulesKey = new NamespacedKey((Plugin)p, "rules");
        this.ownerKey = new NamespacedKey((Plugin)p, "owner");
        this.usesKey = new NamespacedKey((Plugin)p, "uses");
        this.instanceKey = new NamespacedKey((Plugin)p, "instance");
    }

    void load() throws Exception {
        ConfigurationSection q;
        ConfigurationSection progressSection;
        File file = this.plugin.getDataFolder().toPath().resolve("runtime.yml").toFile();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration y = new YamlConfiguration();
        y.load(file);
        ConfigurationSection c = y.getConfigurationSection("cooldowns");
        if (c != null) {
            for (Object k : c.getKeys(false)) {
                long time = c.getLong((String)k);
                if (time <= System.currentTimeMillis()) continue;
                this.cooldowns.put((String)k, time);
            }
        }
        if ((progressSection = y.getConfigurationSection("progress")) != null) {
            for (String k : progressSection.getKeys(false)) {
                this.progress.put(k, progressSection.getLong(k));
            }
        }
        if ((q = y.getConfigurationSection("pending")) != null) {
            for (String k : q.getKeys(false)) {
                ArrayList<ItemStack> list = new ArrayList<ItemStack>();
                for (Object o : q.getList(k, List.of())) {
                    if (!(o instanceof ItemStack)) {
                        throw new UserMessageException("error-invalid-pending-item", new Object[0]);
                    }
                    ItemStack stack = (ItemStack)o;
                    list.add(stack);
                }
                if (list.isEmpty()) continue;
                this.pending.put(UUID.fromString(k), list);
            }
        }
    }

    void save() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, Long> entry : this.cooldowns.entrySet()) {
            if (entry.getValue() <= System.currentTimeMillis()) continue;
            y.set("cooldowns." + entry.getKey(), (Object)entry.getValue());
        }
        for (Map.Entry<String, Long> entry : this.progress.entrySet()) {
            y.set("progress." + entry.getKey(), (Object)entry.getValue());
        }
        for (Map.Entry<UUID, List<ItemStack>> entry : this.pending.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            y.set("pending." + String.valueOf(entry.getKey()), entry.getValue());
        }
        Path file = this.plugin.getDataFolder().toPath().resolve("runtime.yml");
        Path path = file.resolveSibling("runtime.yml.tmp");
        y.save(path.toFile());
        try {
            Files.move(path, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (AtomicMoveNotSupportedException ex) {
            Files.move(path, file, StandardCopyOption.REPLACE_EXISTING);
        }
        this.dirty = false;
    }

    void enable() {
        this.plugin.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this.plugin);
        Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tick, 10L, 5L);
    }

    void close() {
        try {
            if (this.dirty) {
                this.save();
            }
        }
        catch (Exception e) {
            this.plugin.getLogger().log(Level.SEVERE, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c runtime.yml", e);
        }
    }

    private void tick() {
        this.ticks += 5;
        long now = System.currentTimeMillis();
        this.cooldowns.entrySet().removeIf(e -> (Long)e.getValue() <= now);
        this.debounce.entrySet().removeIf(e -> now - (Long)e.getValue() > 2000L);
        for (Player p : Bukkit.getOnlinePlayers()) {
            String value;
            Integer remaining;
            ItemStack held;
            String id;
            if (this.ticks % 20 == 0) {
                for (int i = 0; i < p.getInventory().getSize(); ++i) {
                    ItemStack s = p.getInventory().getItem(i);
                    if (s == null || !this.has(s, Extras.Rule.SOULBOUND) || this.owner(s) != null) continue;
                    this.bind(s, p);
                    p.getInventory().setItem(i, s);
                }
            }
            if ((id = this.plugin.idOf(held = p.getInventory().getItemInMainHand())) == null) continue;
            ArrayList<String> text = new ArrayList<>();
            if (CooldownView.actionbar(this.plugin)) {
                String value2;
                Long itemEnd = this.cooldowns.get(CooldownView.itemKey(p, id));
                if (itemEnd != null && itemEnd > now) {
                    text.add("\u00a7e\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: " + ActionVariables.n((double)(itemEnd - now) / 1000.0) + " \u0441.");
                }
                for (Extras.Trigger t : Extras.Trigger.values()) {
                    String value3;
                    Long end = this.cooldowns.get(RuntimeFeatures.key(p, id, t));
                    if (end == null || end <= now || (value3 = AuroraItems.part("status-cooldown", "trigger", t.label, "seconds", String.format(Locale.ROOT, "%.1f", (double)(end - now) / 1000.0))).isEmpty()) continue;
                    text.add(value3);
                }
                Long combatEnd = this.cooldowns.get(CombatOptions.cooldownKey(p.getUniqueId(), id));
                if (combatEnd != null && combatEnd > now && !(value2 = AuroraItems.part("status-combat-cooldown", "seconds", String.format(Locale.ROOT, "%.1f", (double)(combatEnd - now) / 1000.0))).isEmpty()) {
                    text.add(value2);
                }
                for (CombatTalent talent : CombatTalent.values()) {
                    String value4;
                    String name;
                    Long end = this.cooldowns.get(CombatTalent.key(p.getUniqueId(), id, talent));
                    if (end == null || end <= now || (name = AuroraItems.part("talent-name-" + talent.name().toLowerCase(Locale.ROOT), new Object[0])).isEmpty() || (value4 = AuroraItems.part("status-talent-cooldown", "talent", name, "seconds", String.format(Locale.ROOT, "%.1f", (double)(end - now) / 1000.0))).isEmpty()) continue;
                    text.add(value4);
                }
            }
            if (held.hasItemMeta() && (remaining = (Integer)held.getItemMeta().getPersistentDataContainer().get(this.usesKey, PersistentDataType.INTEGER)) != null && !(value = AuroraItems.part("status-uses", "remaining", remaining)).isEmpty()) {
                text.add(value);
            }
            if (text.isEmpty()) continue;
            AuroraItems.bar(p, "status", "status", String.join(AuroraItems.part("status-separator", new Object[0]), text));
        }
        if (this.ticks % 20 == 0 && this.dirty) {
            try {
                this.save();
            }
            catch (Exception e2) {
                this.plugin.getLogger().log(Level.WARNING, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c runtime.yml", e2);
            }
        }
    }

    void template(ItemMeta meta, Extras e) {
        meta.getPersistentDataContainer().set(this.rulesKey, PersistentDataType.INTEGER, e.mask());
        if (e.maxUses > 0) {
            meta.getPersistentDataContainer().set(this.usesKey, PersistentDataType.INTEGER, e.maxUses);
        }
    }

    ItemStack personalize(ItemStack stack, Player p) {
        if (this.has(stack, Extras.Rule.SOULBOUND)) {
            this.bind(stack, p);
        }
        Extras e = this.extra(stack);
        if (e.maxUses > 0) {
            ItemMeta m = stack.getItemMeta();
            m.getPersistentDataContainer().set(this.instanceKey, PersistentDataType.STRING, UUID.randomUUID().toString());
            stack.setItemMeta(m);
        }
        return stack;
    }

    Extras extra(ItemStack s) {
        String id = this.plugin.idOf(s);
        if (id == null) {
            return new Extras();
        }
        Extras e = this.plugin.extras(id);
        if (e != null) {
            return e;
        }
        return Extras.fromMask((Integer)s.getItemMeta().getPersistentDataContainer().getOrDefault(this.rulesKey, PersistentDataType.INTEGER, 0));
    }

    boolean has(ItemStack s, Extras.Rule r) {
        return s != null && !s.getType().isAir() && this.extra((ItemStack)s).rules.contains((Object)r);
    }

    private String owner(ItemStack s) {
        return s != null && s.hasItemMeta() ? (String)s.getItemMeta().getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING) : null;
    }

    void bind(ItemStack s, Player p) {
        if (s == null || !s.hasItemMeta()) {
            return;
        }
        ItemMeta m = s.getItemMeta();
        if (!m.getPersistentDataContainer().has(this.ownerKey, PersistentDataType.STRING)) {
            m.getPersistentDataContainer().set(this.ownerKey, PersistentDataType.STRING, p.getUniqueId().toString());
            s.setItemMeta(m);
        }
    }

    boolean foreign(ItemStack s, Player p) {
        if (!this.has(s, Extras.Rule.SOULBOUND)) {
            return false;
        }
        String owner = this.owner(s);
        return owner != null && !owner.equals(p.getUniqueId().toString());
    }

    private boolean blocked(ItemStack s, Extras.Rule r) {
        return this.has(s, r) || this.has(s, Extras.Rule.SOULBOUND);
    }

    private boolean any(Inventory inv, Extras.Rule r) {
        if (inv instanceof CraftingInventory) {
            CraftingInventory craft = (CraftingInventory)inv;
            for (ItemStack s : craft.getMatrix()) {
                if (!this.blocked(s, r)) continue;
                return true;
            }
            return false;
        }
        int inputs = switch (inv.getType()) {
            case InventoryType.ANVIL, InventoryType.GRINDSTONE, InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER -> 2;
            case InventoryType.SMITHING -> 3;
            default -> inv.getSize();
        };
        for (int i = 0; i < inputs; ++i) {
            if (!this.blocked(inv.getItem(i), r)) continue;
            return true;
        }
        return false;
    }

    private boolean workBlocked(Inventory inv) {
        Extras.Rule rule = switch (inv.getType()) {
            case InventoryType.ANVIL -> Extras.Rule.NO_ANVIL;
            case InventoryType.GRINDSTONE -> Extras.Rule.NO_GRINDSTONE;
            case InventoryType.SMITHING -> Extras.Rule.NO_SMITHING;
            case InventoryType.WORKBENCH, InventoryType.CRAFTING -> Extras.Rule.NO_CRAFT;
            case InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER -> Extras.Rule.NO_SMELT;
            default -> null;
        };
        return rule != null && this.any(inv, rule);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void drop(PlayerDropItemEvent e) {
        ItemStack s = e.getItemDrop().getItemStack();
        if (this.blocked(s, Extras.Rule.NO_DROP)) {
            e.setCancelled(true);
            AuroraItems.bar(e.getPlayer(), "drop-denied", new Object[0]);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent e) {
        Player p;
        ItemStack s = e.getItem().getItemStack();
        if (!this.has(s, Extras.Rule.SOULBOUND)) {
            return;
        }
        LivingEntity livingEntity = e.getEntity();
        if (!(livingEntity instanceof Player) || this.foreign(s, p = (Player)livingEntity)) {
            e.setCancelled(true);
            return;
        }
        this.bind(s, p);
        e.getItem().setItemStack(s);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void hopper(InventoryPickupItemEvent e) {
        if (this.has(e.getItem().getItemStack(), Extras.Rule.SOULBOUND)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void move(InventoryMoveItemEvent e) {
        if (this.has(e.getItem(), Extras.Rule.SOULBOUND)) {
            e.setCancelled(true);
            return;
        }
        InventoryType type = e.getDestination().getType();
        if ((type == InventoryType.FURNACE || type == InventoryType.BLAST_FURNACE || type == InventoryType.SMOKER) && this.has(e.getItem(), Extras.Rule.NO_SMELT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void click(InventoryClickEvent e) {
        boolean external;
        ItemStack swap;
        Player p;
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player) || this.plugin.isGui(p = (Player)humanEntity)) {
            return;
        }
        ItemStack cur = e.getCurrentItem();
        ItemStack cursor = e.getCursor();
        swap = e.getHotbarButton() >= 0
                ? p.getInventory().getItem(e.getHotbarButton())
                : e.getClick() == ClickType.SWAP_OFFHAND ? p.getInventory().getItemInOffHand() : null;
        if (this.foreign(cur, p) || this.foreign(cursor, p) || this.foreign(swap, p)) {
            e.setCancelled(true);
            return;
        }
        boolean top = e.getRawSlot() >= 0 && e.getRawSlot() < e.getView().getTopInventory().getSize();
        InventoryType t = e.getView().getTopInventory().getType();
        boolean bl = external = t != InventoryType.CRAFTING && t != InventoryType.CREATIVE && t != InventoryType.PLAYER;
        if (external && (top && (this.has(cursor, Extras.Rule.SOULBOUND) || this.has(swap, Extras.Rule.SOULBOUND)) || !top && e.isShiftClick() && this.has(cur, Extras.Rule.SOULBOUND))) {
            e.setCancelled(true);
            AuroraItems.bar(p, "transfer-denied", new Object[0]);
            return;
        }
        if ((e.getAction() == InventoryAction.DROP_ALL_SLOT || e.getAction() == InventoryAction.DROP_ONE_SLOT) && this.blocked(cur, Extras.Rule.NO_DROP) || (e.getAction() == InventoryAction.DROP_ALL_CURSOR || e.getAction() == InventoryAction.DROP_ONE_CURSOR) && this.blocked(cursor, Extras.Rule.NO_DROP)) {
            e.setCancelled(true);
            return;
        }
        if (e.getSlotType() == InventoryType.SlotType.RESULT && this.workBlocked(e.getView().getTopInventory())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void drag(InventoryDragEvent e) {
        Player p;
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player) || this.plugin.isGui(p = (Player)humanEntity)) {
            return;
        }
        ItemStack s = e.getOldCursor();
        if (this.foreign(s, p)) {
            e.setCancelled(true);
            return;
        }
        InventoryType t = e.getView().getTopInventory().getType();
        if (t != InventoryType.CRAFTING && t != InventoryType.CREATIVE && t != InventoryType.PLAYER && this.has(s, Extras.Rule.SOULBOUND) && e.getRawSlots().stream().anyMatch(i -> i < e.getView().getTopInventory().getSize())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void craft(PrepareItemCraftEvent e) {
        if (this.any((Inventory)e.getInventory(), Extras.Rule.NO_CRAFT)) {
            e.getInventory().setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void crafted(CraftItemEvent e) {
        if (this.any((Inventory)e.getInventory(), Extras.Rule.NO_CRAFT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void anvil(PrepareAnvilEvent e) {
        if (this.any((Inventory)e.getView().getTopInventory(), Extras.Rule.NO_ANVIL)) {
            e.setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void grind(PrepareGrindstoneEvent e) {
        if (this.any(e.getView().getTopInventory(), Extras.Rule.NO_GRINDSTONE)) {
            e.setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void smith(PrepareSmithingEvent e) {
        if (this.any(e.getView().getTopInventory(), Extras.Rule.NO_SMITHING)) {
            e.setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void smelt(FurnaceSmeltEvent e) {
        if (this.blocked(e.getSource(), Extras.Rule.NO_SMELT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void burn(FurnaceBurnEvent e) {
        if (this.blocked(e.getFuel(), Extras.Rule.NO_SMELT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void frame(PlayerInteractEntityEvent e) {
        ItemStack s = e.getPlayer().getInventory().getItem(e.getHand());
        if (this.foreign(s, e.getPlayer()) || this.has(s, Extras.Rule.SOULBOUND) && (e.getRightClicked() instanceof ItemFrame || e.getRightClicked() instanceof ArmorStand)) {
            e.setCancelled(true);
        }
        if (s.getType().name().endsWith("_SPAWN_EGG") && this.plugin.isPlacementBlocked(s)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void stand(PlayerArmorStandManipulateEvent e) {
        if (this.has(e.getPlayerItem(), Extras.Rule.SOULBOUND) || this.foreign(e.getArmorStandItem(), e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e) {
        Player p;
        Entity entity = e.getDamager();
        if (entity instanceof Player && this.foreign((p = (Player)entity).getInventory().getItemInMainHand(), p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void breaking(BlockBreakEvent e) {
        if (this.foreign(e.getPlayer().getInventory().getItemInMainHand(), e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void death(PlayerDeathEvent e) {
        if (e.getKeepInventory()) {
            return;
        }
        Player p = e.getEntity();
        ArrayList<ItemStack> kept = new ArrayList<ItemStack>();
        for (ItemStack s2 : e.getDrops()) {
            if (!this.has(s2, Extras.Rule.SOULBOUND)) continue;
            this.bind(s2, p);
            kept.add(s2.clone());
        }
        if (kept.isEmpty()) {
            return;
        }
        UUID id = p.getUniqueId();
        ArrayList old = new ArrayList(this.pending.getOrDefault(id, List.of()));
        ArrayList<ItemStack> all = new ArrayList<ItemStack>(old);
        all.addAll(kept);
        this.pending.put(id, all);
        try {
            this.dirty = true;
            this.save();
            e.getDrops().removeIf(s -> this.has((ItemStack)s, Extras.Rule.SOULBOUND));
        }
        catch (Exception ex) {
            if (old.isEmpty()) {
                this.pending.remove(id);
            } else {
                this.pending.put(id, old);
            }
            this.plugin.getLogger().log(Level.SEVERE, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0432\u043e\u0437\u0432\u0440\u0430\u0442 \u043f\u0440\u0438\u0432\u044f\u0437\u0430\u043d\u043d\u044b\u0445 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432; \u043e\u043d\u0438 \u043e\u0441\u0442\u0430\u044e\u0442\u0441\u044f \u0432 \u0434\u0440\u043e\u043f\u0435 \u0441 \u0437\u0430\u0449\u0438\u0442\u043e\u0439 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430", ex);
        }
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> this.reclaim(e.getPlayer()), 2L);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void heldCooldown(PlayerItemHeldEvent e) {
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> CooldownView.restore(this.plugin, e.getPlayer(), this));
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> {
            this.reclaim(e.getPlayer());
            CooldownView.restore(this.plugin, e.getPlayer(), this);
        }, 20L);
    }

    void reclaim(Player p) {
        List<ItemStack> list = this.pending.get(p.getUniqueId());
        if (list == null || list.isEmpty()) {
            return;
        }
        ItemStack[] plan = p.getInventory().getStorageContents();
        ArrayList<ItemStack> left = new ArrayList<ItemStack>();
        boolean restored = false;
        for (ItemStack stack : list) {
            ItemStack[] attempt = AuroraItems.planInventory(plan, List.of(stack));
            if (attempt == null) {
                left.add(stack);
                continue;
            }
            plan = attempt;
            restored = true;
        }
        if (!restored) {
            AuroraItems.tell((CommandSender)p, AuroraItems.msg("reclaim-full", new Object[0]));
            return;
        }
        if (left.isEmpty()) {
            this.pending.remove(p.getUniqueId());
        } else {
            this.pending.put(p.getUniqueId(), left);
        }
        try {
            this.dirty = true;
            this.save();
            p.getInventory().setStorageContents(plan);
            AuroraItems.tell((CommandSender)p, AuroraItems.msg(left.isEmpty() ? "reclaim-success" : "reclaim-partial", new Object[0]));
        }
        catch (Exception ex) {
            this.pending.put(p.getUniqueId(), list);
            this.dirty = true;
            this.plugin.getLogger().log(Level.SEVERE, "\u041e\u0448\u0438\u0431\u043a\u0430 \u0432\u043e\u0437\u0432\u0440\u0430\u0442\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432", ex);
        }
    }

    private static String key(Player p, String id, Extras.Trigger t) {
        return String.valueOf(p.getUniqueId()) + "|" + id + "|" + t.name();
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void interact(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || this.plugin.isGui(e.getPlayer()) || e.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Player p = e.getPlayer();
        ItemStack s = e.getItem();
        if (this.foreign(s, p)) {
            e.setCancelled(true);
            return;
        }
        Action a = e.getAction();
        if ((a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) && this.activate(p, p.isSneaking() ? Extras.Trigger.SHIFT_RIGHT : Extras.Trigger.RIGHT)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void animation(PlayerAnimationEvent e) {
        if (e.getAnimationType() == PlayerAnimationType.ARM_SWING && !this.plugin.isGui(e.getPlayer())) {
            this.activate(e.getPlayer(), Extras.Trigger.LEFT);
        }
    }

    private boolean activate(Player p, Extras.Trigger trigger) {
        List<Extras.Act> structures;
        long now;
        Extras extra;
        ItemStack held = p.getInventory().getItemInMainHand();
        String id = this.plugin.idOf(held);
        Extras extras = extra = id == null ? null : this.plugin.extras(id);
        if (extra == null || this.foreign(held, p)) {
            return false;
        }
        if (!this.plugin.workshop.itemAllowed(p, id)) {
            return true;
        }
        Extras.Ability a = extra.abilities.get((Object)trigger);
        if (!a.enabled || a.actions.isEmpty()) {
            return false;
        }
        String key = RuntimeFeatures.key(p, id, trigger);
        Long previous = this.debounce.put(key, now = System.currentTimeMillis());
        if (previous != null && now - previous < 150L) {
            return true;
        }
        long deadline = this.cooldowns.getOrDefault(key, 0L);
        if (deadline > now) {
            if (CooldownView.actionbar(this.plugin)) {
                AuroraItems.bar(p, "cooldown-active", "seconds", String.format(Locale.ROOT, "%.1f", (double)(deadline - now) / 1000.0));
            }
            return true;
        }
        int remain = 0;
        if (extra.maxUses > 0) {
            remain = (Integer)held.getItemMeta().getPersistentDataContainer().getOrDefault(this.usesKey, PersistentDataType.INTEGER, extra.maxUses);
            if (remain <= 0) {
                AuroraItems.bar(p, "uses-exhausted", new Object[0]);
                return true;
            }
            if (held.getAmount() > 1) {
                AuroraItems.bar(p, "uses-split-stack", new Object[0]);
                return true;
            }
        }
        if (!(structures = a.actions.stream().filter(act -> act.kind() == Extras.Kind.STRUCTURE).toList()).isEmpty()) {
            try {
                if (structures.size() > 1) {
                    throw new IllegalArgumentException("\u041c\u043e\u0436\u043d\u043e \u043e\u0434\u043d\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b \u043d\u0430 \u043e\u0434\u043d\u0443 \u0430\u043a\u0442\u0438\u0432\u0430\u0446\u0438\u044e");
                }
                Extras.Act act2 = structures.getFirst();
                List<TemporaryStructures.Change> plan = this.plugin.structures.prepare(p, act2.value());
                this.plugin.structures.place(act2.value(), plan, now + (long)Math.ceil(a.cooldown * 1000.0));
            }
            catch (Exception ex) {
                p.sendMessage("\u00a7dAuroraItems \u00a78\u00bb \u00a7c\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u043d\u0435 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0430: " + ex.getMessage());
                this.plugin.getLogger().log(Level.FINE, "\u041e\u0442\u043a\u0430\u0437 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0438 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b " + id, ex);
                return true;
            }
        }
        if (extra.maxUses > 0) {
            if (remain == 1) {
                p.getInventory().setItemInMainHand(null);
            } else {
                ItemMeta meta = held.getItemMeta();
                meta.getPersistentDataContainer().set(this.usesKey, PersistentDataType.INTEGER, (remain - 1));
                held.setItemMeta(meta);
                p.getInventory().setItemInMainHand(held);
            }
        }
        if (a.cooldown > 0.0) {
            long end = now + (long)Math.ceil(a.cooldown * 1000.0);
            this.cooldowns.put(key, end);
            CooldownView.show(this.plugin, p, id, end);
            this.dirty = true;
        }
        for (Extras.Act act3 : List.copyOf(a.actions)) {
            if (act3.kind() == Extras.Kind.STRUCTURE) continue;
            try {
                this.execute(p, id, act3);
            }
            catch (Exception ex) {
                this.plugin.getLogger().log(Level.WARNING, "\u041e\u0448\u0438\u0431\u043a\u0430 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438 " + id + " / " + String.valueOf((Object)trigger) + " / " + String.valueOf((Object)act3.kind()), ex);
            }
        }
        return true;
    }

    private void execute(Player p, String id, Extras.Act act) {
        String value = act.value();
        String[] parts = value.trim().split("\\s+");
        switch (act.kind()) {
            case STRUCTURE: {
                throw new IllegalStateException("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b \u0443\u0441\u0442\u0430\u043d\u0430\u0432\u043b\u0438\u0432\u0430\u044e\u0442\u0441\u044f \u0434\u043e \u0440\u0430\u0441\u0445\u043e\u0434\u0430 \u0437\u0430\u0440\u044f\u0434\u043e\u0432");
            }
            case PLAYER_COMMAND: 
            case CONSOLE_COMMAND: {
                value = value.replace("%player%", p.getName()).replace("%uuid%", p.getUniqueId().toString()).replace("%id%", id).replace("%world%", p.getWorld().getName()).replace("%x%", Integer.toString(p.getLocation().getBlockX())).replace("%y%", Integer.toString(p.getLocation().getBlockY())).replace("%z%", Integer.toString(p.getLocation().getBlockZ()));
                if (value.startsWith("/")) {
                    value = value.substring(1);
                }
                Bukkit.dispatchCommand((CommandSender)(act.kind() == Extras.Kind.CONSOLE_COMMAND ? Bukkit.getConsoleSender() : p), (String)value);
                break;
            }
            case EFFECT: {
                p.addPotionEffect(new PotionEffect(Objects.requireNonNull(ApiCompat.effect(parts[0].replace("minecraft:", "").toUpperCase(Locale.ROOT))), Integer.parseInt(parts[2]) * 20, Integer.parseInt(parts[1]) - 1));
                break;
            }
            case SOUND: {
                p.getWorld().playSound(p.getLocation(), Sound.valueOf((String)parts[0].toUpperCase(Locale.ROOT)), Float.parseFloat(parts[1].replace(',', '.')), Float.parseFloat(parts[2].replace(',', '.')));
                break;
            }
            case PARTICLE: {
                Particle particle = ApiCompat.particle(parts[0].toUpperCase(Locale.ROOT));
                int count = Integer.parseInt(parts[1]);
                Location l = p.getLocation().add(0.0, 1.0, 0.0);
                if (particle == Particle.DUST) {
                    p.getWorld().spawnParticle(particle, l, count, 0.4, 0.5, 0.4, (Object)new Particle.DustOptions(Color.fromRGB((int)Integer.parseInt(parts[2].substring(1), 16)), 1.0f));
                    break;
                }
                p.getWorld().spawnParticle(particle, l, count, 0.4, 0.5, 0.4, 0.02);
            }
        }
    }

    void preserveState(ItemStack old, ItemStack fresh, Player p) {
        if (this.foreign(old, p)) {
            throw new UserMessageException("error-foreign-owner", new Object[0]);
        }
        ItemMeta from = old.getItemMeta();
        ItemMeta to = fresh.getItemMeta();
        if (from == null) {
            return;
        }
        PersistentDataContainer oldData = from.getPersistentDataContainer();
        PersistentDataContainer newData = to.getPersistentDataContainer();
        if (oldData.has(this.ownerKey, PersistentDataType.STRING)) {
            newData.set(this.ownerKey, PersistentDataType.STRING, Objects.requireNonNull((String)oldData.get(this.ownerKey, PersistentDataType.STRING)));
        }
        if (oldData.has(this.instanceKey, PersistentDataType.STRING)) {
            newData.set(this.instanceKey, PersistentDataType.STRING, Objects.requireNonNull((String)oldData.get(this.instanceKey, PersistentDataType.STRING)));
        }
        Extras e = this.extra(fresh);
        if (e.maxUses > 0) {
            int remain = (Integer)oldData.getOrDefault(this.usesKey, PersistentDataType.INTEGER, e.maxUses);
            newData.set(this.usesKey, PersistentDataType.INTEGER, Math.min(remain, e.maxUses));
        }
        if (from instanceof Damageable) {
            Damageable d = (Damageable)from;
            if (to instanceof Damageable) {
                Damageable target = (Damageable)to;
                target.setDamage(Math.min(d.getDamage(), Math.max(0, fresh.getType().getMaxDurability() - 1)));
            }
        }
        fresh.setItemMeta(to);
    }
}

