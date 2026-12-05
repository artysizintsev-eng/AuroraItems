
package ru.aurora.items;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.CombatFeatures;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.CooldownView;
import ru.aurora.items.Extras;
import ru.aurora.items.ItemLore;
import ru.aurora.items.ListenerActionExecutor;
import ru.aurora.items.ListenerCommands;
import ru.aurora.items.ParticleRings;
import ru.aurora.items.RuntimeFeatures;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.Text;
import ru.aurora.items.WorkshopOptions;
import ru.aurora.items.WorkshopSupply;

final class WorkshopFeatures
implements Listener {
    final AuroraItems plugin;
    final RuntimeFeatures runtime;
    final ParticleRings rings;
    final NamespacedKey sourceId;
    final NamespacedKey sourceOwner;
    final Map<UUID, Set<String>> active = new HashMap<UUID, Set<String>>();
    final Map<UUID, Map<String, String>> failures = new HashMap<UUID, Map<String, String>>();
    final Map<UUID, Last> last = new HashMap<UUID, Last>();
    final Map<UUID, Map<UUID, Attribute>> attributes = new HashMap<UUID, Map<UUID, Attribute>>();
    final Map<UUID, Map<PotionEffectType, Lease>> potions = new HashMap<UUID, Map<PotionEffectType, Lease>>();
    final Set<UUID> ownPotion = new HashSet<UUID>();
    final Set<String> executing = new HashSet<String>();
    final Set<String> firingItems = new HashSet<String>();
    boolean worldGuardWarningLogged = false;

    WorkshopFeatures(AuroraItems p, RuntimeFeatures r) {
        this.plugin = p;
        this.runtime = r;
        this.rings = new ParticleRings(p);
        this.sourceId = new NamespacedKey((Plugin)p, "work_source_id");
        this.sourceOwner = new NamespacedKey((Plugin)p, "work_source_owner");
    }

    void enable() {
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this.plugin);
        this.reconcile();
        Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tick, 20L, 20L);
    }

    void close() {
        this.rings.close();
        this.reconcile();
    }

    void reconcile() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.clear(p);
        }
        this.active.clear();
    }

    void clear(Player p) {
        this.rings.cancelOwner(p.getUniqueId());
        for (Attribute a : Attribute.values()) {
            AttributeInstance x = p.getAttribute(a);
            if (x == null) continue;
            for (AttributeModifier m : new ArrayList<>(x.getModifiers())) {
                if (!m.getName().startsWith("auroraitems.passive.")) continue;
                x.removeModifier(m);
            }
        }
        this.attributes.remove(p.getUniqueId());
        Map<PotionEffectType, Lease> leases = this.potions.remove(p.getUniqueId());
        if (leases != null) {
            for (Map.Entry<PotionEffectType, Lease> e : leases.entrySet()) {
                this.removePotion(p, e.getKey(), e.getValue());
            }
        }
        this.active.remove(p.getUniqueId());
        double max = WorkshopFeatures.maxHealth((LivingEntity)p);
        if (!p.isDead() && p.getHealth() > max) {
            p.setHealth(max);
        }
    }

    static double maxHealth(LivingEntity e) {
        AttributeInstance a = e.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return a == null ? 20.0 : Math.max(1.0, a.getValue());
    }

    boolean itemAllowed(Player p, String id) {
        if (id == null) {
            return true;
        }
        Extras e = this.plugin.extras(id);
        return !(e == null || !e.workshop.permission.isEmpty() && !p.hasPermission(e.workshop.permission) || !e.workshop.worlds.isEmpty() && !e.workshop.worlds.contains(p.getWorld().getName()));
    }

    boolean allies(Player p, Player q) {
        Team a = p.getScoreboard().getEntryTeam(p.getName());
        Team b = p.getScoreboard().getEntryTeam(q.getName());
        return a != null && b != null && a.getName().equals(b.getName());
    }

    boolean wet(LivingEntity p) {
        if (p.isInWater()) {
            return true;
        }
        try {
            return (Boolean)Entity.class.getMethod("isInRain", new Class[0]).invoke((Object)p, new Object[0]);
        }
        catch (Exception ex) {
            return false;
        }
    }

    boolean setMatches(Player p, List<String> ids) {
        if (ids.size() != 4) {
            return false;
        }
        ArrayList<String> actual = new ArrayList<String>();
        for (ItemStack s : p.getInventory().getArmorContents()) {
            String id = this.plugin.idOf(s);
            if (id == null || this.runtime.foreign(s, p)) {
                return false;
            }
            actual.add(id);
        }
        ArrayList<String> wanted = new ArrayList<String>(ids);
        Collections.sort(actual);
        Collections.sort(wanted);
        return actual.equals(wanted);
    }

    LivingEntity looking(Player p) {
        LivingEntity l;
        Entity entity;
        RayTraceResult ray = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 12.0, 0.3, e -> e instanceof LivingEntity && e != p);
        return ray != null && (entity = ray.getHitEntity()) instanceof LivingEntity ? (l = (LivingEntity)entity) : null;
    }

    static boolean combat(WorkshopOptions.Event e) {
        return e == WorkshopOptions.Event.MELEE_HIT || e == WorkshopOptions.Event.PROJECTILE_HIT || e == WorkshopOptions.Event.TAKE_DAMAGE || e == WorkshopOptions.Event.SHIELD_BLOCK || e == WorkshopOptions.Event.KILL;
    }

    boolean inWorldGuardRegions(Location location, List<String> regionIds) {
        Plugin worldGuard = Bukkit.getPluginManager().getPlugin("WorldGuard");
        if (worldGuard == null || !worldGuard.isEnabled()) {
            if (!this.worldGuardWarningLogged) {
                this.plugin.getLogger().warning("WorldGuard-фильтр включён в правилах, но WorldGuard не загружен. Такие слушатели заблокированы.");
                this.worldGuardWarningLogged = true;
            }
            return false;
        }
        try {
            return WorldGuardRegions.contains(location, regionIds);
        }
        catch (LinkageError | RuntimeException ex) {
            if (!this.worldGuardWarningLogged) {
                this.plugin.getLogger().warning("Не удалось проверить регион WorldGuard; запуск слушателя заблокирован: " + ex.getMessage());
                this.worldGuardWarningLogged = true;
            }
            return false;
        }
    }

    boolean regionAllowed(Context c, WorkshopOptions.Rule r) {
        if (!r.worldGuardEnabled) {
            return true;
        }
        if (r.worldGuardRegions.isEmpty()) {
            return false;
        }
        Location triggerLocation = c.block == null ? c.owner.getLocation() : c.block.getLocation();
        LivingEntity target = r.target == WorkshopOptions.Target.SELF ? null : c.target;
        if (this.inWorldGuardRegions(triggerLocation, r.worldGuardRegions)
                || this.inWorldGuardRegions(c.owner.getLocation(), r.worldGuardRegions)) {
            return true;
        }
        return target != null && target != c.owner
                && this.inWorldGuardRegions(target.getLocation(), r.worldGuardRegions);
    }

    String key(Context c, WorkshopOptions.Rule r) {
        return String.valueOf(c.owner.getUniqueId()) + "|" + (r.group.isEmpty() ? c.id + "|" + (String)(r.legacyTrigger.isEmpty() ? "rule-" + r.id : r.legacyTrigger) : "group-" + r.group);
    }

    String leaseKey(Context c, WorkshopOptions.Rule r) {
        return c.slot + "|" + c.id + "|" + r.id;
    }

    int chargeSlot(Context c, WorkshopOptions.Rule r) {
        if (r.charges == 0) {
            return -1;
        }
        long now = System.currentTimeMillis();
        for (int i = 0; i < r.charges; ++i) {
            if (this.runtime.cooldowns.getOrDefault(String.valueOf(c.owner.getUniqueId()) + "|" + c.id + "|charge-" + r.id + "-" + i, 0L) > now) continue;
            return i;
        }
        return -2;
    }

    String reason(Context c, WorkshopOptions.Rule r, boolean budget) {
        LivingEntity t;
        if (!r.enabled) {
            return "\u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d";
        }
        if (!this.itemAllowed(c.owner, c.id)) {
            return "\u041d\u0435\u0442 \u043f\u0440\u0430\u0432\u0430 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f \u0438\u043b\u0438 \u043c\u0438\u0440 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d";
        }
        if (c.item != null && this.runtime.foreign(c.item, c.owner)) {
            return "\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u043f\u0440\u0438\u0432\u044f\u0437\u0430\u043d \u043a \u0434\u0440\u0443\u0433\u043e\u043c\u0443 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0443";
        }
        if (!r.permission.isEmpty() && !c.owner.hasPermission(r.permission)) {
            return "\u041d\u0435\u0442 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u044f " + r.permission;
        }
        if (!r.worlds.isEmpty() && !r.worlds.contains(c.owner.getWorld().getName())) {
            return "\u041c\u0438\u0440 \u043d\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d";
        }
        if (!this.regionAllowed(c, r)) {
            return "Регион WorldGuard не разрешён";
        }
        if (!r.biomes.isEmpty() && !r.biomes.contains(c.owner.getLocation().getBlock().getBiome().name())) {
            return "\u041d\u0435 \u043f\u043e\u0434\u0445\u043e\u0434\u0438\u0442 \u0431\u0438\u043e\u043c";
        }
        double hp = c.owner.getHealth() / WorkshopFeatures.maxHealth((LivingEntity)c.owner) * 100.0;
        if (hp < r.healthMin || hp > r.healthMax) {
            return "\u041d\u0435 \u043f\u043e\u0434\u0445\u043e\u0434\u0438\u0442 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430";
        }
        t = r.target == WorkshopOptions.Target.SELF ? c.owner : c.target;
        if (t == null && r.target != WorkshopOptions.Target.RADIUS) {
            return "\u0426\u0435\u043b\u044c \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u0430";
        }
        if (t != null) {
            if (t != c.owner) {
                Tameable pet;
                boolean ally;
                if (r.target == WorkshopOptions.Target.SELF) {
                    return "\u041d\u0435\u0432\u0435\u0440\u043d\u0430\u044f \u0446\u0435\u043b\u044c";
                }
                boolean player = t instanceof Player;
                if (r.target == WorkshopOptions.Target.PLAYERS && !player || r.target == WorkshopOptions.Target.MOBS && player) {
                    return "\u041d\u0435 \u043f\u043e\u0434\u0445\u043e\u0434\u0438\u0442 \u0442\u0438\u043f \u0446\u0435\u043b\u0438";
                }
                if (r.target == WorkshopOptions.Target.TYPES && !r.types.contains(t.getType().name())) {
                    return "\u0422\u0438\u043f \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430 \u043d\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d";
                }
                boolean bl = ally = player && this.allies(c.owner, (Player)t);
                if (!(r.target != WorkshopOptions.Target.ALLIES || player && ally)) {
                    return "\u0426\u0435\u043b\u044c \u043d\u0435 \u0441\u043e\u044e\u0437\u043d\u0438\u043a";
                }
                if (r.excludeAllies && r.target != WorkshopOptions.Target.ALLIES && ally) {
                    return "\u0421\u043e\u044e\u0437\u043d\u0438\u043a \u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d";
                }
                if (r.excludePets && t instanceof Tameable && (pet = (Tameable)t).getOwner() != null && pet.getOwner().getUniqueId().equals(c.owner.getUniqueId())) {
                    return "\u041f\u0438\u0442\u043e\u043c\u0435\u0446 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430 \u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d";
                }
                if (player && WorkshopFeatures.combat(c.event) && !t.getWorld().getPVP()) {
                    return "PvP \u0432 \u043c\u0438\u0440\u0435 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d";
                }
            } else if (!(r.target == WorkshopOptions.Target.SELF || r.target == WorkshopOptions.Target.RADIUS && r.radiusOwner)) {
                return "\u0421\u0430\u043c \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d";
            }
            if (!r.types.isEmpty() && !r.types.contains(t.getType().name())) {
                return "\u0422\u0438\u043f \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430 \u043d\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d";
            }
            double th = t.getHealth() / WorkshopFeatures.maxHealth((LivingEntity)t) * 100.0;
            if (th < r.targetMin || th > r.targetMax) {
                return "\u041d\u0435 \u043f\u043e\u0434\u0445\u043e\u0434\u0438\u0442 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0446\u0435\u043b\u0438";
            }
            boolean wet = this.wet((LivingEntity)t);
            if (r.weather == WorkshopOptions.Weather.WET && !wet || r.weather == WorkshopOptions.Weather.DRY && wet || r.weather == WorkshopOptions.Weather.RAIN && (t.isInWater() || !wet)) {
                return "\u041d\u0435 \u043f\u043e\u0434\u0445\u043e\u0434\u0438\u0442 \u043f\u043e\u0433\u043e\u0434\u0430/\u0432\u043e\u0434\u0430";
            }
        }
        if (r.event == WorkshopOptions.Event.ARMOR_SET && !this.setMatches(c.owner, r.setItems)) {
            return "\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u043d\u0435 \u0441\u043e\u0431\u0440\u0430\u043d";
        }
        if (r.actions.isEmpty()) {
            return "\u041d\u0435\u0442 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439";
        }
        if (budget) {
            long end;
            long until;
            if (!r.passive() && !this.firingItems.contains(CooldownView.itemKey(c.owner, c.id)) && (until = this.runtime.cooldowns.getOrDefault(CooldownView.itemKey(c.owner, c.id), 0L).longValue()) > System.currentTimeMillis()) {
                return "\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: " + ActionVariables.n((double)(until - System.currentTimeMillis()) / 1000.0) + " \u0441.";
            }
            Extras opts = this.plugin.extras(c.id);
            if (!r.passive() && opts != null && opts.maxUses > 0 && c.item != null) {
                ItemStack stack = this.useStack(c);
                if (stack == null) {
                    return "\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0441\u043e\u0431\u044b\u0442\u0438\u044f \u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u0432 \u0441\u0432\u043e\u0451\u043c \u0441\u043b\u043e\u0442\u0435";
                }
                if (stack.getAmount() > 1) {
                    return "\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0441 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435\u043c \u0434\u043e\u043b\u0436\u0435\u043d \u043b\u0435\u0436\u0430\u0442\u044c \u043f\u043e \u043e\u0434\u043d\u043e\u043c\u0443";
                }
                if ((Integer)stack.getItemMeta().getPersistentDataContainer().getOrDefault(this.runtime.usesKey, PersistentDataType.INTEGER, opts.maxUses) <= 0) {
                    return "\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f \u0437\u0430\u043a\u043e\u043d\u0447\u0438\u043b\u0438\u0441\u044c";
                }
            }
            if ((end = this.runtime.cooldowns.getOrDefault(this.key(c, r), 0L).longValue()) > System.currentTimeMillis()) {
                return "\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430: " + ItemLore.number(Math.ceil((double)(end - System.currentTimeMillis()) / 100.0) / 10.0) + " \u0441.";
            }
            if (this.chargeSlot(c, r) == -2) {
                return "\u0417\u0430\u0440\u044f\u0434\u044b \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u0430\u0432\u043b\u0438\u0432\u0430\u044e\u0442\u0441\u044f";
            }
            if (c.owner.getLevel() < r.levels) {
                return "\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u0443\u0440\u043e\u0432\u043d\u0435\u0439 \u043e\u043f\u044b\u0442\u0430";
            }
            if (!r.resource.isBlank() && WorkshopSupply.remove(this.plugin, this.runtime, c.owner, c.owner.getInventory().getStorageContents(), r.resource, r.resourceAmount) == null) {
                return "\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u0440\u0435\u0441\u0443\u0440\u0441\u0430 " + r.resource;
            }
        }
        return null;
    }

    void remember(Context c, WorkshopOptions.Rule r, String reason) {
        this.failures.computeIfAbsent(c.owner.getUniqueId(), k -> new HashMap()).put(c.id + "|" + r.id, reason == null ? "\u041f\u043e\u0441\u043b\u0435\u0434\u043d\u044f\u044f \u0430\u043a\u0442\u0438\u0432\u0430\u0446\u0438\u044f \u0443\u0441\u043f\u0435\u0448\u043d\u0430" : reason);
    }

    boolean valid(Context c) {
        if (!c.owner.isOnline() || c.owner.isDead()) {
            return false;
        }
        if (c.damage != null) {
            boolean bl;
            if (c.damage.isCancelled()) {
                return false;
            }
            if (c.event == WorkshopOptions.Event.SHIELD_BLOCK) {
                return WorkshopFeatures.blocking(c.damage);
            }
            EntityDamageEvent entityDamageEvent = c.damage;
            if (entityDamageEvent instanceof EntityDamageByEntityEvent) {
                EntityDamageByEntityEvent x = (EntityDamageByEntityEvent)entityDamageEvent;
                bl = CombatFeatures.valid(x);
            } else {
                bl = c.damage.getFinalDamage() > 0.0;
            }
            return bl;
        }
        return true;
    }

    static boolean blocking(EntityDamageEvent e) {
        return e.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING) && e.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0.0;
    }

    
    void fire(Context c) {
        if (!this.valid(c)) {
            return;
        }
        Extras extra = this.plugin.extras(c.id);
        if (extra == null) {
            return;
        }
        String itemKey = CooldownView.itemKey(c.owner, c.id);
        if (!this.firingItems.add(itemKey)) {
            return;
        }
        try {
            long until = this.runtime.cooldowns.getOrDefault(itemKey, 0L);
            if (until > System.currentTimeMillis()) {
                for (WorkshopOptions.Rule r : extra.workshop.rules) {
                    if (r.event != c.event) continue;
                    this.remember(c, r, "\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
                    this.feedback(c, "\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: " + ActionVariables.n((double)(until - System.currentTimeMillis()) / 1000.0) + " \u0441.", true);
                }
                return;
            }
            for (WorkshopOptions.Rule r : extra.workshop.rules) {
                if (r.event != c.event) continue;
                this.run(c, r);
            }
        }
        finally {
            this.firingItems.remove(itemKey);
        }
    }

    void feedback(Context c, String text) {
        this.feedback(c, text, false);
    }

    void feedback(Context c, String text, boolean cooldown) {
        if (cooldown && !CooldownView.actionbar(this.plugin)) {
            return;
        }
        if (c.event != WorkshopOptions.Event.RIGHT && c.event != WorkshopOptions.Event.SHIFT_RIGHT && c.event != WorkshopOptions.Event.LEFT && c.event != WorkshopOptions.Event.SHIFT_LEFT && c.event != WorkshopOptions.Event.INTERACT_ENTITY && c.event != WorkshopOptions.Event.SWAP_HANDS) {
            return;
        }
        String key = String.valueOf(c.owner.getUniqueId()) + "|listener-feedback";
        long now = System.currentTimeMillis();
        if (now - this.runtime.debounce.getOrDefault(key, 0L) < 600L) {
            return;
        }
        this.runtime.debounce.put(key, now);
        AuroraItems.bar(c.owner, "listener-status", "reason", text);
    }

    ItemStack useStack(Context c) {
        String expected;
        ItemStack stack = switch (c.slot) {
            case "HAND" -> c.owner.getInventory().getItemInMainHand();
            case "OFF_HAND" -> c.owner.getInventory().getItemInOffHand();
            case "HEAD" -> c.owner.getInventory().getHelmet();
            case "CHEST" -> c.owner.getInventory().getChestplate();
            case "LEGS" -> c.owner.getInventory().getLeggings();
            case "FEET" -> c.owner.getInventory().getBoots();
            case "SHIELD" -> c.owner.getInventory().getItemInOffHand().getType() == Material.SHIELD
                    ? c.owner.getInventory().getItemInOffHand()
                    : c.owner.getInventory().getItemInMainHand();
            default -> null;
        };
        if (stack == null || !c.id.equals(this.plugin.idOf(stack)) || this.runtime.foreign(stack, c.owner)) {
            return null;
        }
        if (c.item != null && c.item.hasItemMeta() && (expected = (String)c.item.getItemMeta().getPersistentDataContainer().get(this.runtime.instanceKey, PersistentDataType.STRING)) != null && !expected.equals(stack.getItemMeta().getPersistentDataContainer().get(this.runtime.instanceKey, PersistentDataType.STRING))) {
            return null;
        }
        return stack;
    }

    void consumeUse(Context c, WorkshopOptions.Rule r) {
        ItemStack fresh;
        Extras e = this.plugin.extras(c.id);
        if (r.passive() || e == null || e.maxUses <= 0 || c.item == null) {
            return;
        }
        ItemStack stack = this.useStack(c);
        if (stack == null) {
            return;
        }
        int count = (Integer)stack.getItemMeta().getPersistentDataContainer().getOrDefault(this.runtime.usesKey, PersistentDataType.INTEGER, e.maxUses);
        ItemStack itemStack = fresh = count <= 1 ? null : stack.clone();
        if (fresh != null) {
            ItemMeta meta = fresh.getItemMeta();
            meta.getPersistentDataContainer().set(this.runtime.usesKey, PersistentDataType.INTEGER, (count - 1));
            fresh.setItemMeta(meta);
        }
        this.writeUseStack(c, fresh);
    }

    void writeUseStack(Context c, ItemStack fresh) {
        PlayerInventory inventory = c.owner.getInventory();
        switch (c.slot) {
            case "HAND": {
                inventory.setItemInMainHand(fresh);
                break;
            }
            case "OFF_HAND": {
                inventory.setItemInOffHand(fresh);
                break;
            }
            case "HEAD": {
                inventory.setHelmet(fresh);
                break;
            }
            case "CHEST": {
                inventory.setChestplate(fresh);
                break;
            }
            case "LEGS": {
                inventory.setLeggings(fresh);
                break;
            }
            case "FEET": {
                inventory.setBoots(fresh);
                break;
            }
            case "SHIELD": {
                if (inventory.getItemInOffHand().getType() == Material.SHIELD) {
                    inventory.setItemInOffHand(fresh);
                    break;
                }
                inventory.setItemInMainHand(fresh);
                break;
            }
            default: {
                throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0441\u043b\u043e\u0442 \u0430\u043a\u0442\u0438\u0432\u0430\u0446\u0438\u0438");
            }
        }
    }

    String checkTake(Context c, WorkshopOptions.Rule r, ItemStack[] paid) {
        ItemStack available;
        int total = 0;
        for (WorkshopOptions.Action a : r.actions) {
            if (a.kind != WorkshopOptions.Kind.TAKE) continue;
            LivingEntity t = r.target == WorkshopOptions.Target.SELF ? c.owner : c.target;
            String value = ActionVariables.render(a.value, ActionVariables.values(this, c, r, (LivingEntity)t));
            total += Extras.integer(value, 1, 64);
        }
        if (total == 0) {
            return null;
        }
        if (r.passive()) {
            return "TAKE \u043d\u0435\u043b\u044c\u0437\u044f \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0442\u044c \u043f\u0430\u0441\u0441\u0438\u0432\u043d\u043e";
        }
        ItemStack current = this.useStack(c);
        if (current == null) {
            return "TAKE: \u0430\u043a\u0442\u0438\u0432\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u0432 \u0441\u0432\u043e\u0451\u043c \u0441\u043b\u043e\u0442\u0435";
        }
        ItemStack itemStack = available = c.slot.equals("HAND") ? paid[c.owner.getInventory().getHeldItemSlot()] : current;
        if (available == null || !c.id.equals(this.plugin.idOf(available)) || available.getAmount() < total) {
            return "TAKE: \u043d\u0435 \u0445\u0432\u0430\u0442\u0430\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u043e\u0433\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 (\u043d\u0443\u0436\u043d\u043e " + total + ")";
        }
        return null;
    }

    boolean take(Context c, int count) {
        ItemStack rest;
        ItemStack current = this.useStack(c);
        if (current == null || current.getAmount() < count) {
            return false;
        }
        ItemStack itemStack = rest = current.getAmount() == count ? null : current.clone();
        if (rest != null) {
            rest.setAmount(current.getAmount() - count);
        }
        this.writeUseStack(c, rest);
        return true;
    }

    List<Context> radiusContexts(Context c, WorkshopOptions.Rule r) {
        List<LivingEntity> found = c.owner.getWorld()
                .getNearbyEntities(c.owner.getLocation(), r.radius + 0.001, r.radius + 0.001, r.radius + 0.001)
                .stream()
                .filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .filter(entity -> entity.isValid() && !entity.isDead()
                        && (entity != c.owner || r.radiusOwner)
                        && entity.getLocation().distanceSquared(c.owner.getLocation()) <= r.radius * r.radius)
                .filter(entity -> r.radiusFilter.equals("LIVING")
                        || r.radiusFilter.equals("PLAYERS") == (entity instanceof Player))
                .sorted(Comparator.comparingDouble((LivingEntity entity) ->
                                entity.getLocation().distanceSquared(c.owner.getLocation()))
                        .thenComparing(entity -> entity.getUniqueId().toString()))
                .toList();
        if (r.radiusOwner && !found.contains(c.owner) && !r.radiusFilter.equals("MOBS")) {
            ArrayList<LivingEntity> copy = new ArrayList<LivingEntity>(found);
            copy.addFirst((LivingEntity)c.owner);
            found = copy;
        }
        return found.stream().map(t -> new Context(c.owner, (LivingEntity)t, c.id, c.item, c.event, c.damage, c.slot, c.block, c.blockType)).filter(ctx -> this.reason((Context)ctx, r, false) == null).toList();
    }

    List<Context> actionContexts(Context c, WorkshopOptions.Rule r, WorkshopOptions.Action a, List<Context> recipients) {
        if (r.target != WorkshopOptions.Target.RADIUS) {
            return List.of(c);
        }
        boolean perTarget = a.kind == WorkshopOptions.Kind.PLAYER_COMMAND || a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND || ListenerCommands.usesRecipient(a.kind) && !a.self;
        return perTarget ? recipients : List.of(c);
    }

    
    void run(Context c, WorkshopOptions.Rule r) {
        String why;
        boolean emptyRadius;
        List<Context> recipients = r.target == WorkshopOptions.Target.RADIUS ? this.radiusContexts(c, r) : List.of(c);
        boolean bl = emptyRadius = r.target == WorkshopOptions.Target.RADIUS && recipients.isEmpty();
        if (recipients.size() > 32) {
            this.remember(c, r, "\u0412 \u0440\u0430\u0434\u0438\u0443\u0441\u0435 \u0431\u043e\u043b\u044c\u0448\u0435 32 \u0446\u0435\u043b\u0435\u0439; \u0443\u043c\u0435\u043d\u044c\u0448\u0438\u0442\u0435 \u0440\u0430\u0434\u0438\u0443\u0441");
            this.feedback(c, "\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u0446\u0435\u043b\u0435\u0439: \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c 32");
            return;
        }
        if (r.target == WorkshopOptions.Target.RADIUS) {
            Context context = c = emptyRadius ? new Context(c.owner, null, c.id, c.item, c.event, c.damage, c.slot, c.block, c.blockType) : recipients.getFirst();
        }
        if ((why = this.reason(c, r, true)) != null) {
            this.remember(c, r, why);
            if (r.enabled) {
                this.feedback(c, why, why.startsWith("\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430") || why.startsWith("\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430:") || why.equals("\u0417\u0430\u0440\u044f\u0434\u044b \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u0430\u0432\u043b\u0438\u0432\u0430\u044e\u0442\u0441\u044f"));
            }
            return;
        }
        String guard = this.key(c, r);
        if (!this.executing.add(guard)) {
            return;
        }
        try {
            ItemStack[] paid;
            int charge = this.chargeSlot(c, r);
            ItemStack[] old = c.owner.getInventory().getStorageContents();
            ItemStack[] itemStackArray = paid = r.resource.isBlank() ? (ItemStack[])Arrays.stream(old).map(stack -> stack == null ? null : stack.clone()).toArray(ItemStack[]::new) : WorkshopSupply.remove(this.plugin, this.runtime, c.owner, old, r.resource, r.resourceAmount);
            if (paid == null) {
                return;
            }
            String takeProblem = this.checkTake(c, r, paid);
            if (takeProblem != null) {
                this.remember(c, r, takeProblem);
                this.feedback(c, takeProblem);
                return;
            }
            try {
                for (WorkshopOptions.Action a2 : r.actions) {
                    if (a2.kind != WorkshopOptions.Kind.PARTICLE_RING) continue;
                    ParticleRings.Spec.parse(ActionVariables.render(a2.value, ActionVariables.values(this, c, r, c.target)));
                }
            }
            catch (IllegalArgumentException ex) {
                this.remember(c, r, ex.getMessage());
                this.feedback(c, ex.getMessage());
                this.executing.remove(guard);
                return;
            }
            int ringCount = (int)r.actions.stream().filter(a -> a.kind == WorkshopOptions.Kind.PARTICLE_RING).count();
            String ringProblem = this.rings.limitReason(c.owner, ringCount);
            if (ringProblem != null) {
                this.remember(c, r, ringProblem);
                this.feedback(c, ringProblem);
                return;
            }
            boolean structurePlaced = false;
            long activatedAt = System.currentTimeMillis();
            Extras activationExtras = this.plugin.extras(c.id);
            double effectiveCooldown = Math.max(r.cooldown, !r.passive() && activationExtras != null ? activationExtras.workshop.itemCooldown : 0.0);
            long structureRestoreAt = activatedAt + (long)Math.ceil(effectiveCooldown * 1000.0);
            try {
                ArrayList<TemporaryStructures.Pending> plans = new ArrayList<TemporaryStructures.Pending>();
                for (WorkshopOptions.Action a3 : r.actions) {
                    if (a3.kind != WorkshopOptions.Kind.STRUCTURE) continue;
                    for (Context context : this.actionContexts(c, r, a3, recipients)) {
                        LivingEntity target = a3.self || r.target == WorkshopOptions.Target.SELF ? context.owner : context.target;
                        String value = ActionVariables.render(a3.value, ActionVariables.values(this, context, r, (LivingEntity)target));
                        plans.add(new TemporaryStructures.Pending(value, this.plugin.structures.prepare(context.owner, target.getLocation(), value)));
                    }
                }
                if (!plans.isEmpty()) {
                    this.plugin.structures.placeBatch(plans, structureRestoreAt);
                    structurePlaced = true;
                }
            }
            catch (Exception ex) {
                this.remember(c, r, "\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u043d\u0435 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0430: " + ex.getMessage());
                this.feedback(c, "\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u043d\u0435 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0430: " + ex.getMessage());
                this.executing.remove(guard);
                return;
            }
            ArrayList<ItemStack> refund = new ArrayList<ItemStack>();
            if (!r.resource.isBlank()) {
                for (int i = 0; i < old.length; ++i) {
                    int count;
                    if (old[i] == null || (count = old[i].getAmount() - (paid[i] == null ? 0 : paid[i].getAmount())) <= 0) continue;
                    ItemStack stack2 = old[i].clone();
                    stack2.setAmount(count);
                    refund.add(stack2);
                }
            }
            if (!r.resource.isBlank()) {
                c.owner.getInventory().setStorageContents(paid);
            }
            if (r.levels > 0) {
                c.owner.setLevel(c.owner.getLevel() - r.levels);
            }
            boolean success = structurePlaced || emptyRadius;
            for (WorkshopOptions.Action a4 : r.actions) {
                if (a4.kind == WorkshopOptions.Kind.STRUCTURE) continue;
                for (Context ctx : this.actionContexts(c, r, a4, recipients)) {
                    try {
                        success |= this.act(ctx, r, a4);
                    }
                    catch (Exception ex) {
                        this.plugin.getLogger().log(Level.WARNING, "Listener action failed: " + c.id + " / " + r.id, ex);
                    }
                }
            }
            if (success) {
                long now;
                long l = now = activatedAt;
                if (r.cooldown > 0.0) {
                    l = now + (long)Math.ceil(r.cooldown * 1000.0);
                    this.runtime.cooldowns.put(guard, l);
                }
                Extras e = this.plugin.extras(c.id);
                if (!r.passive() && e != null && e.workshop.itemCooldown > 0.0) {
                    long end = now + (long)Math.ceil(e.workshop.itemCooldown * 1000.0);
                    this.runtime.cooldowns.put(CooldownView.itemKey(c.owner, c.id), end);
                    l = Math.max(l, end);
                }
                if (charge >= 0) {
                    this.runtime.cooldowns.put(String.valueOf(c.owner.getUniqueId()) + "|" + c.id + "|charge-" + r.id + "-" + charge, now + (long)Math.ceil(r.regeneration * 1000.0));
                }
                if (!r.passive()) {
                    this.consumeUse(c, r);
                    CooldownView.show(this.plugin, c.owner, c.id, l);
                }
                this.runtime.dirty = true;
                this.remember(c, r, null);
            } else {
                c.owner.setLevel(c.owner.getLevel() + r.levels);
                for (ItemStack stack2 : refund) {
                    for (ItemStack overflow : c.owner.getInventory().addItem(new ItemStack[]{stack2}).values()) {
                        this.runtime.pending.computeIfAbsent(c.owner.getUniqueId(), k -> new ArrayList()).add(overflow);
                        this.runtime.dirty = true;
                    }
                }
                this.remember(c, r, "\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u043e\u0442\u043c\u0435\u043d\u0435\u043d\u044b \u0438\u043b\u0438 \u043d\u0435 \u0434\u0430\u043b\u0438 \u0440\u0435\u0437\u0443\u043b\u044c\u0442\u0430\u0442\u0430");
            }
        }
        finally {
            this.executing.remove(guard);
        }
    }

    
    boolean act(Context c, WorkshopOptions.Rule r, WorkshopOptions.Action a) {
        LivingEntity t = !ListenerCommands.usesRecipient(a.kind) || a.self || r.target == WorkshopOptions.Target.SELF ? c.owner : c.target;
        if (t == null) {
            return false;
        }
        String value = ActionVariables.render(a.value, ActionVariables.values(this, c, r, (LivingEntity)(r.target == WorkshopOptions.Target.SELF ? c.owner : c.target)));
        String[] v = value.trim().split("\\s+");
        String lease = this.leaseKey(c, r);
        switch (a.kind) {
            case PARTICLE_RING: {
                return this.rings.start(c.owner, ParticleRings.Spec.parse(value));
            }
            case TAKE: {
                return this.take(c, Extras.integer(value, 1, 64));
            }
            case MESSAGE_ALL: 
            case ACTIONBAR_ALL: 
            case TITLE_ALL: 
            case SOUND_ALL: 
            case FOOD: 
            case SATURATION: 
            case EXPERIENCE: 
            case LEVEL: 
            case FIRE: 
            case FREEZE: 
            case EXTINGUISH: 
            case CLEAR_EFFECTS: 
            case REMOVE_EFFECT: 
            case REPAIR: 
            case CLOSE_INVENTORY: 
            case LIGHTNING_EFFECT: 
            case STOP_SOUND: 
            case GIVE_ITEM: {
                return ListenerActionExecutor.execute(this, c, r, a, (LivingEntity)t, value);
            }
            case STRUCTURE: {
                return false;
            }
            case MESSAGE: {
                if (!(t instanceof Player p)) {
                    return false;
                }
                AuroraItems.tell((CommandSender)p, value);
                return true;
            }
            case ACTIONBAR: {
                if (!(t instanceof Player p)) {
                    return false;
                }
                p.spigot().sendMessage(ChatMessageType.ACTION_BAR, (BaseComponent)new TextComponent(Text.format(value)));
                return true;
            }
            case TITLE: {
                if (!(t instanceof Player p)) {
                    return false;
                }
                String[] fields = a.value.split("\\|", -1);
                if (fields.length != 5) {
                    return false;
                }
                Map<String, String> vars = ActionVariables.values(this, c, r, (LivingEntity)(r.target == WorkshopOptions.Target.SELF ? c.owner : c.target));
                p.sendTitle(Text.format(ActionVariables.render(fields[0], vars)), Text.format(ActionVariables.render(fields[1], vars)), Extras.integer(ActionVariables.render(fields[2], vars), 0, 1200), Extras.integer(ActionVariables.render(fields[3], vars), 0, 1200), Extras.integer(ActionVariables.render(fields[4], vars), 0, 1200));
                return true;
            }
            case POTION: {
                boolean added;
                PotionEffect old;
                if (t.isDead()) {
                    return false;
                }
                String n = v[0].equalsIgnoreCase("SLOWNESS") ? "SLOW" : v[0].replace("minecraft:", "");
                PotionEffectType type = ApiCompat.effect(n.toUpperCase(Locale.ROOT));
                int amp = Integer.parseInt(v[1]) - 1;
                int ticks = (int)Math.round(Double.parseDouble(v[2].replace(',', '.')) * 20.0);
                if (r.passive()) {
                    ticks = Math.min(ticks, 60);
                }
                if ((old = t.getPotionEffect(type)) != null && !CombatOptions.shouldReplace(old.getAmplifier(), old.getDuration(), amp, ticks)) {
                    return false;
                }
                this.ownPotion.add(t.getUniqueId());
                try {
                    added = t.addPotionEffect(new PotionEffect(type, ticks, amp));
                }
                finally {
                    this.ownPotion.remove(t.getUniqueId());
                }
                PotionEffect now = t.getPotionEffect(type);
                if (!added || now == null || now.getAmplifier() != amp || now.getDuration() != ticks) {
                    return false;
                }
                if (r.passive() && t == c.owner) {
                    this.potions.computeIfAbsent(c.owner.getUniqueId(), k -> new HashMap()).put(type, new Lease(lease, amp, ticks, System.currentTimeMillis() + (long)ticks * 50L));
                }
                return true;
            }
            case HEAL: {
                if (t.isDead()) {
                    return false;
                }
                double amount = Math.min(Extras.decimal(value, 0.1, 2048.0), WorkshopFeatures.maxHealth((LivingEntity)t) - t.getHealth());
                if (amount <= 0.0) {
                    return false;
                }
                EntityRegainHealthEvent e = new EntityRegainHealthEvent((Entity)t, amount, EntityRegainHealthEvent.RegainReason.CUSTOM);
                Bukkit.getPluginManager().callEvent((Event)e);
                if (e.isCancelled() || !Double.isFinite(e.getAmount()) || e.getAmount() <= 0.0 || t.isDead()) {
                    return false;
                }
                double hp = t.getHealth();
                double after = Math.min(WorkshopFeatures.maxHealth((LivingEntity)t), hp + e.getAmount());
                if (after <= hp) {
                    return false;
                }
                t.setHealth(after);
                return true;
            }
            case IMPULSE: {
                if (t.isDead()) {
                    return false;
                }
                Vector velocity = CombatTalent.impulse(t.getLocation().toVector().subtract(c.owner.getLocation().toVector()), c.owner.getLocation().getDirection(), t.getVelocity(), Extras.decimal(v[0], 0.1, 3.0), Extras.decimal(v[1], 0.0, 1.5));
                if (t instanceof Player p) {
                    PlayerVelocityEvent e = new PlayerVelocityEvent(p, velocity);
                    Bukkit.getPluginManager().callEvent((Event)e);
                    if (e.isCancelled()) {
                        return false;
                    }
                    velocity = CombatTalent.limitVelocity(e.getVelocity());
                }
                t.setVelocity(velocity);
                return true;
            }
            case ATTRIBUTE: {
                if (!r.passive() || t != c.owner) {
                    return false;
                }
                Attribute at = ApiCompat.attribute(v[0]);
                AttributeInstance attr = c.owner.getAttribute(at);
                if (attr == null) {
                    return false;
                }
                UUID uuid = UUID.nameUUIDFromBytes(("auroraitems:" + String.valueOf(c.owner.getUniqueId()) + ":" + lease + ":" + String.valueOf(a.uuid)).getBytes(StandardCharsets.UTF_8));
                double amount = AuroraItems.finiteAmount(v[1]);
                AttributeModifier.Operation op = AttributeModifier.Operation.valueOf((String)v[2]);
                AttributeModifier existing = attr.getModifiers().stream().filter(x -> x.getUniqueId().equals(uuid)).findFirst().orElse(null);
                if (existing == null || existing.getAmount() != amount || existing.getOperation() != op) {
                    if (existing != null) {
                        attr.removeModifier(existing);
                    }
                    attr.addModifier(new AttributeModifier(uuid, "auroraitems.passive." + lease, amount, op));
                }
                this.attributes.computeIfAbsent(c.owner.getUniqueId(), k -> new HashMap()).put(uuid, at);
                return true;
            }
            case PARTICLE: {
                Particle p = ApiCompat.particle(v[0].toUpperCase(Locale.ROOT));
                int count = Integer.parseInt(v[1]);
                Location l = t.getLocation().add(0.0, 1.0, 0.0);
                if (p == Particle.DUST) {
                    t.getWorld().spawnParticle(p, l, count, 0.4, 0.5, 0.4, (Object)new Particle.DustOptions(Color.fromRGB((int)Integer.parseInt(v[2].substring(1), 16)), 1.0f));
                } else {
                    t.getWorld().spawnParticle(p, l, count, 0.4, 0.5, 0.4, 0.02);
                }
                return true;
            }
            case SOUND: {
                t.getWorld().playSound(t.getLocation(), Sound.valueOf((String)v[0].toUpperCase(Locale.ROOT)), Float.parseFloat(v[1].replace(',', '.')), Float.parseFloat(v[2].replace(',', '.')));
                return true;
            }
            case PLAYER_COMMAND: 
            case CONSOLE_COMMAND: {
                if (value.startsWith("/")) {
                    value = value.substring(1);
                }
                if (value.length() > 2048) {
                    throw WorkshopOptions.error("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u043f\u043e\u0441\u043b\u0435 \u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0445 \u0441\u043b\u0438\u0448\u043a\u043e\u043c \u0434\u043b\u0438\u043d\u043d\u0430\u044f");
                }
                return Bukkit.dispatchCommand((CommandSender)(a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND ? Bukkit.getConsoleSender() : c.owner), (String)value);
            }
        }
        return false;
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void permission(PlayerInteractEvent e) {
        String id = this.plugin.idOf(e.getItem());
        if (id != null && !this.itemAllowed(e.getPlayer(), id)) {
            e.setUseItemInHand(Event.Result.DENY);
            e.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void interact(PlayerInteractEvent e) {
        boolean right;
        if (e.getHand() != EquipmentSlot.HAND || this.plugin.isGui(e.getPlayer()) || e.useItemInHand() == Event.Result.DENY) {
            return;
        }
        boolean bl = right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (!right) {
            return;
        }
        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        String id = this.plugin.idOf(item);
        if (id == null) {
            return;
        }
        Context c = new Context(p, this.targetFor(p, id), id, item, p.isSneaking() ? WorkshopOptions.Event.SHIFT_RIGHT : WorkshopOptions.Event.RIGHT, null, "HAND");
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            if (e.useItemInHand() != Event.Result.DENY) {
                this.fire(c);
            }
        });
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void animation(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING || this.plugin.isGui(e.getPlayer())) {
            return;
        }
        Player p = e.getPlayer();
        ItemStack item = p.getInventory().getItemInMainHand();
        String id = this.plugin.idOf(item);
        if (id != null) {
            this.fire(new Context(p, this.targetFor(p, id), id, item, p.isSneaking() ? WorkshopOptions.Event.SHIFT_LEFT : WorkshopOptions.Event.LEFT, null, "HAND"));
        }
    }

    LivingEntity targetFor(Player p, String id) {
        Extras e = this.plugin.extras(id);
        return e != null && e.workshop.rules.stream().anyMatch(r -> r.enabled && r.target != WorkshopOptions.Target.SELF && r.target != WorkshopOptions.Target.RADIUS) ? this.looking(p) : null;
    }

    Context held(Player p, WorkshopOptions.Event event, String slot, ItemStack item, Block block) {
        String id = this.plugin.idOf(item);
        return id == null ? null : new Context(p, this.targetFor(p, id), id, item == null ? null : item.clone(), event, null, slot, block, block == null ? "AIR" : block.getType().name());
    }

    void later(Context c, BooleanSupplier allowed) {
        if (c != null) {
            Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
                if (allowed.getAsBoolean()) {
                    this.fire(c);
                }
            });
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void blockBreak(BlockBreakEvent e) {
        if (e instanceof TemporaryStructures.PreviewBreakEvent) {
            return;
        }
        this.later(this.held(e.getPlayer(), WorkshopOptions.Event.BREAK_BLOCK, "HAND", e.getPlayer().getInventory().getItemInMainHand(), e.getBlock()), () -> !e.isCancelled());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void blockPlace(BlockPlaceEvent e) {
        if (e instanceof TemporaryStructures.PreviewPlaceEvent) {
            return;
        }
        this.later(this.held(e.getPlayer(), WorkshopOptions.Event.PLACE_BLOCK, e.getHand() == EquipmentSlot.OFF_HAND ? "OFF_HAND" : "HAND", e.getItemInHand(), e.getBlock()), () -> !e.isCancelled() && e.canBuild());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void consume(PlayerItemConsumeEvent e) {
        this.later(this.held(e.getPlayer(), WorkshopOptions.Event.CONSUME, e.getHand() == EquipmentSlot.OFF_HAND ? "OFF_HAND" : "HAND", e.getItem(), null), () -> !e.isCancelled());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void swap(PlayerSwapHandItemsEvent e) {
        this.later(this.held(e.getPlayer(), WorkshopOptions.Event.SWAP_HANDS, "OFF_HAND", e.getOffHandItem(), null), () -> !e.isCancelled());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void sneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) {
            this.later(this.held(e.getPlayer(), WorkshopOptions.Event.SNEAK, "HAND", e.getPlayer().getInventory().getItemInMainHand(), null), () -> !e.isCancelled());
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void sprint(PlayerToggleSprintEvent e) {
        if (e.isSprinting()) {
            this.later(this.held(e.getPlayer(), WorkshopOptions.Event.SPRINT, "HAND", e.getPlayer().getInventory().getItemInMainHand(), null), () -> !e.isCancelled());
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void entityClick(PlayerInteractEntityEvent e) {
        LivingEntity target;
        block5: {
            block4: {
                Entity entity;
                if (e.getHand() != EquipmentSlot.HAND || !((entity = e.getRightClicked()) instanceof LivingEntity)) break block4;
                target = (LivingEntity)entity;
                if (!this.plugin.isGui(e.getPlayer())) break block5;
            }
            return;
        }
        ItemStack item = e.getPlayer().getInventory().getItemInMainHand();
        String id = this.plugin.idOf(item);
        if (id != null) {
            this.later(new Context(e.getPlayer(), target, id, item.clone(), WorkshopOptions.Event.INTERACT_ENTITY, null, "HAND"), () -> !e.isCancelled());
        }
    }

    void stamp(Projectile p, Player shooter, String id) {
        p.getPersistentDataContainer().set(this.sourceId, PersistentDataType.STRING, id);
        p.getPersistentDataContainer().set(this.sourceOwner, PersistentDataType.STRING, shooter.getUniqueId().toString());
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void shoot(EntityShootBowEvent e) {
        LivingEntity livingEntity = e.getEntity();
        if (!(livingEntity instanceof Player)) {
            return;
        }
        Player p = (Player)livingEntity;
        String id = this.plugin.idOf(e.getBow());
        if (id == null) {
            return;
        }
        if (!this.itemAllowed(p, id) || this.runtime.foreign(e.getBow(), p)) {
            e.setCancelled(true);
            return;
        }
        Entity entity = e.getProjectile();
        if (entity instanceof Projectile) {
            Projectile projectile = (Projectile)entity;
            this.stamp(projectile, p, id);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void launch(ProjectileLaunchEvent e) {
        Projectile projectile = e.getEntity();
        if (projectile instanceof Trident t && t.getShooter() instanceof Player p) {
            String id = this.plugin.idOf(t.getItem());
            if (id == null) {
                return;
            }
            if (!this.itemAllowed(p, id) || this.runtime.foreign(t.getItem(), p)) {
                e.setCancelled(true);
                return;
            }
            this.stamp((Projectile)t, p, id);
        }
    }

    Source source(Entity damager) {
        if (damager instanceof Player player) {
            ItemStack item = player.getInventory().getItemInMainHand();
            String id = this.plugin.idOf(item);
            return id == null ? null : new Source(player, id, item, WorkshopOptions.Event.MELEE_HIT);
        }
        if (!(damager instanceof Projectile projectile)
                || !(projectile.getShooter() instanceof Player player)) {
            return null;
        }
        String id = projectile.getPersistentDataContainer().get(this.sourceId, PersistentDataType.STRING);
        String owner = projectile.getPersistentDataContainer().get(this.sourceOwner, PersistentDataType.STRING);
        ItemStack item = projectile instanceof Trident trident ? trident.getItem() : null;
        if (id == null && item != null) {
            id = this.plugin.idOf(item);
        }
        if (id == null || owner != null && !owner.equals(player.getUniqueId().toString())) {
            return null;
        }
        return new Source(player, id, item, WorkshopOptions.Event.PROJECTILE_HIT);
    }

    Source damageSource(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            return null;
        }
        if (e.getDamager() instanceof Projectile && e.getCause() != EntityDamageEvent.DamageCause.PROJECTILE) {
            return null;
        }
        return this.source(e.getDamager());
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void attackPermission(EntityDamageByEntityEvent e) {
        Source s = this.damageSource(e);
        if (s != null && (!this.itemAllowed(s.owner, s.id) || s.item != null && this.runtime.foreign(s.item, s.owner))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void hit(EntityDamageByEntityEvent e) {
        Entity entity = e.getEntity();
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        LivingEntity target = (LivingEntity)entity;
        Source s = this.damageSource(e);
        if (s != null) {
            Context c = new Context(s.owner, target, s.id, s.item, s.event, (EntityDamageEvent)e, "HAND");
            Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
                if (CombatFeatures.valid(e)) {
                    this.last.put(target.getUniqueId(), new Last(s.owner.getUniqueId(), s.id, System.currentTimeMillis()));
                    this.fire(c);
                }
            });
        }
        if (target instanceof Player) {
            Player defender = (Player)target;
            if (WorkshopFeatures.blocking((EntityDamageEvent)e)) {
                ItemStack shield = defender.getInventory().getItemInOffHand();
                if (shield.getType() != Material.SHIELD) {
                    shield = defender.getInventory().getItemInMainHand();
                }
                String id = this.plugin.idOf(shield);
                Entity damager = e.getDamager();
                LivingEntity attacker = null;
                if (damager instanceof LivingEntity livingDamager) {
                    attacker = livingDamager;
                } else if (damager instanceof Projectile projectile
                        && projectile.getShooter() instanceof LivingEntity livingShooter) {
                    attacker = livingShooter;
                }
                if (id != null) {
                    Context c = new Context(defender, attacker, id, shield, WorkshopOptions.Event.SHIELD_BLOCK, (EntityDamageEvent)e, "SHIELD");
                    Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.fire(c));
                }
            }
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void hurt(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) {
            return;
        }
        LivingEntity other = null;
        if (e instanceof EntityDamageByEntityEvent damageByEntity) {
            Entity damager = damageByEntity.getDamager();
            if (damager instanceof LivingEntity livingDamager) {
                other = livingDamager;
            } else if (damager instanceof Projectile projectile
                    && projectile.getShooter() instanceof LivingEntity livingShooter) {
                other = livingShooter;
            }
        }
        for (Map.Entry<String, ItemStack> entry : this.equipment(p).entrySet()) {
            String id = this.plugin.idOf(entry.getValue());
            if (id == null) continue;
            Context c = new Context(p, other, id, entry.getValue(), WorkshopOptions.Event.TAKE_DAMAGE, e, entry.getKey());
            Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.fire(c));
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void death(EntityDeathEvent e) {
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            Player p;
            Last l = this.last.remove(e.getEntity().getUniqueId());
            if (l != null && System.currentTimeMillis() - l.time < 15000L && (p = Bukkit.getPlayer((UUID)l.owner)) != null) {
                this.fire(new Context(p, e.getEntity(), l.id, null, WorkshopOptions.Event.KILL, null, "KILL"));
            }
        });
        LivingEntity livingEntity = e.getEntity();
        if (livingEntity instanceof Player) {
            Player p = (Player)livingEntity;
            this.clear(p);
        }
    }

    Map<String, ItemStack> equipment(Player p) {
        LinkedHashMap<String, ItemStack> m = new LinkedHashMap<String, ItemStack>();
        m.put("HAND", p.getInventory().getItemInMainHand());
        ItemStack[] armor = p.getInventory().getArmorContents();
        String[] slots = new String[]{"FEET", "LEGS", "CHEST", "HEAD"};
        for (int i = 0; i < 4; ++i) {
            m.put(slots[i], armor[i]);
        }
        return m;
    }

    void tick() {
        long now = System.currentTimeMillis();
        this.last.entrySet().removeIf(x -> now - ((Last)x.getValue()).time > 15000L);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Map<PotionEffectType, Lease> ownedPotions;
            if (p.isDead()) continue;
            Set was = this.active.getOrDefault(p.getUniqueId(), Set.of());
            HashSet<String> present = new HashSet<String>();
            for (Map.Entry<String, ItemStack> entry : this.equipment(p).entrySet()) {
                Extras e;
                String id = this.plugin.idOf(entry.getValue());
                Extras extras = e = id == null ? null : this.plugin.extras(id);
                if (e == null) continue;
                for (WorkshopOptions.Rule r : e.workshop.rules) {
                    Context c;
                    if (!r.passive() || entry.getKey().equals("HAND") && r.event != WorkshopOptions.Event.HOLD || !entry.getKey().equals("HAND") && r.event == WorkshopOptions.Event.HOLD || this.reason(c = new Context(p, this.looking(p), id, entry.getValue(), r.event, null, entry.getKey()), r, false) != null) continue;
                    String key = this.leaseKey(c, r);
                    present.add(key);
                    if (r.event == WorkshopOptions.Event.EQUIP && was.contains(key)) continue;
                    this.run(c, r);
                }
            }
            this.active.put(p.getUniqueId(), present);
            Map<UUID, Attribute> owned = this.attributes.get(p.getUniqueId());
            if (owned != null) {
                Iterator<Map.Entry<UUID, Attribute>> it = owned.entrySet().iterator();
                while (it.hasNext()) {
                    AttributeModifier mod;
                    Map.Entry<UUID, Attribute> x2 = it.next();
                    AttributeInstance at = p.getAttribute(x2.getValue());
                    AttributeModifier attributeModifier = mod = at == null ? null : (AttributeModifier)at.getModifiers().stream().filter(a -> a.getUniqueId().equals(x2.getKey())).findFirst().orElse(null);
                    if (mod == null) {
                        it.remove();
                        continue;
                    }
                    String key = mod.getName().substring("auroraitems.passive.".length());
                    boolean configured = false;
                    for (Map.Entry<String, ItemStack> entry : this.equipment(p).entrySet()) {
                        Extras opts;
                        String itemId = this.plugin.idOf(entry.getValue());
                        Extras extras = opts = itemId == null ? null : this.plugin.extras(itemId);
                        if (opts == null) continue;
                        for (WorkshopOptions.Rule rule : opts.workshop.rules) {
                            if (!(entry.getKey() + "|" + itemId + "|" + rule.id).equals(key)) continue;
                            for (WorkshopOptions.Action action : rule.actions) {
                                UUID wanted;
                                if (action.kind != WorkshopOptions.Kind.ATTRIBUTE || !(wanted = UUID.nameUUIDFromBytes(("auroraitems:" + String.valueOf(p.getUniqueId()) + ":" + key + ":" + String.valueOf(action.uuid)).getBytes(StandardCharsets.UTF_8))).equals(x2.getKey()) || ApiCompat.attribute(action.value.trim().split("\\s+")[0]) != x2.getValue()) continue;
                                configured = true;
                            }
                        }
                    }
                    if (present.contains(key) && configured) continue;
                    at.removeModifier(mod);
                    it.remove();
                }
            }
            if ((ownedPotions = this.potions.get(p.getUniqueId())) != null) {
                Iterator<Map.Entry<PotionEffectType, Lease>> it = ownedPotions.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<PotionEffectType, Lease> x3 = it.next();
                    if (!present.contains(x3.getValue().key)) {
                        this.removePotion(p, x3.getKey(), x3.getValue());
                        it.remove();
                        continue;
                    }
                    if (now <= x3.getValue().expires + 100L) continue;
                    it.remove();
                }
            }
            double max = WorkshopFeatures.maxHealth((LivingEntity)p);
            if (!(p.getHealth() > max)) continue;
            p.setHealth(max);
        }
    }

    
    void removePotion(Player p, PotionEffectType type, Lease l) {
        PotionEffect current = p.getPotionEffect(type);
        long expected = Math.max(0L, (l.expires - System.currentTimeMillis()) / 50L);
        if (current != null && current.getAmplifier() == l.amplifier && Math.abs((long)current.getDuration() - expected) <= 3L) {
            this.ownPotion.add(p.getUniqueId());
            try {
                p.removePotionEffect(type);
            }
            finally {
                this.ownPotion.remove(p.getUniqueId());
            }
        }
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void changedPotion(EntityPotionEffectEvent e) {
        if (this.ownPotion.contains(e.getEntity().getUniqueId())) {
            return;
        }
        Map<PotionEffectType, Lease> leases = this.potions.get(e.getEntity().getUniqueId());
        if (leases != null) {
            leases.remove(e.getModifiedType());
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        this.clear(e.getPlayer());
        if (this.plugin.getConfig().getBoolean("auto-update-on-join", true)) {
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> {
                if (e.getPlayer().isOnline()) {
                    this.plugin.sync(e.getPlayer(), null, false);
                }
            }, 20L);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        this.clear(e.getPlayer());
        this.failures.remove(e.getPlayer().getUniqueId());
    }

    List<String> diagnose(Player p, String id) {
        ArrayList<String> result = new ArrayList<String>();
        Extras e = this.plugin.extras(id);
        if (e == null) {
            return List.of("\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d");
        }
        result.add(this.itemAllowed(p, id) ? "\u0414\u043e\u0441\u0442\u0443\u043f \u043a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d" : "\u041d\u0435\u0442 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u044f \u0438\u043b\u0438 \u043c\u0438\u0440 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d");
        LivingEntity target = this.looking(p);
        for (WorkshopOptions.Rule r : e.workshop.rules) {
            Context c = new Context(p, target, id, p.getInventory().getItemInMainHand(), r.event, null, "HAND");
            if (r.target == WorkshopOptions.Target.RADIUS) {
                List<Context> near = this.radiusContexts(c, r);
                result.add("\u0420\u0430\u0434\u0438\u0443\u0441 " + r.radius + " \u0431\u043b\u043e\u043a\u043e\u0432: \u043f\u043e\u0434\u0445\u043e\u0434\u044f\u0449\u0438\u0445 \u0446\u0435\u043b\u0435\u0439 " + near.size());
                if (!near.isEmpty()) {
                    c = near.getFirst();
                }
            }
            String reason = this.reason(c, r, true);
            result.add(r.name + ": " + (String)(reason == null ? "\u0423\u0441\u043b\u043e\u0432\u0438\u044f \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u044b; \u0441\u043e\u0431\u044b\u0442\u0438\u0435 " + r.event.label : reason));
            String previous = (String)this.failures.getOrDefault(p.getUniqueId(), Map.of()).get(id + "|" + r.id);
            if (previous == null) continue;
            result.add("  " + previous);
        }
        if (e.workshop.rules.isEmpty()) {
            result.add("\u041f\u043e\u043a\u0430 \u043d\u0435\u0442 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435\u0439. \u041e\u0442\u043a\u0440\u043e\u0439\u0442\u0435 \u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438 \u2192 \u0421\u043e\u0437\u0434\u0430\u0442\u044c \u0438\u043b\u0438 \u041f\u0440\u0435\u0441\u0435\u0442\u044b.");
        }
        return result;
    }

    record Lease(String key, int amplifier, int ticks, long expires) {
    }

    record Context(Player owner, LivingEntity target, String id, ItemStack item, WorkshopOptions.Event event, EntityDamageEvent damage, String slot, Block block, String blockType) {
        Context(Player owner, LivingEntity target, String id, ItemStack item, WorkshopOptions.Event event, EntityDamageEvent damage, String slot) {
            this(owner, target, id, item, event, damage, slot, null, "AIR");
        }
    }

    record Source(Player owner, String id, ItemStack item, WorkshopOptions.Event event) {
    }

    record Last(UUID owner, String id, long time) {
    }
}

