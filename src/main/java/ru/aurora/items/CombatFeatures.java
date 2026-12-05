
package ru.aurora.items;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.RuntimeFeatures;

final class CombatFeatures
implements Listener {
    private final AuroraItems plugin;
    private final RuntimeFeatures runtime;
    private final NamespacedKey sourceId;
    private final NamespacedKey sourceShooter;
    private final Method inRain;
    private final Map<EntityDamageByEntityEvent, Hit> pending = new IdentityHashMap<EntityDamageByEntityEvent, Hit>();

    CombatFeatures(AuroraItems plugin, RuntimeFeatures runtime) throws ReflectiveOperationException {
        this.plugin = plugin;
        this.runtime = runtime;
        this.sourceId = new NamespacedKey((Plugin)plugin, "combat_source_id");
        this.sourceShooter = new NamespacedKey((Plugin)plugin, "combat_source_shooter");
        this.inRain = Entity.class.getMethod("isInRain", new Class[0]);
    }

    void enable() {
        this.plugin.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this.plugin);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void launch(ProjectileLaunchEvent e) {
        Projectile projectile = e.getEntity();
        if (!(projectile instanceof Trident t) || !(t.getShooter() instanceof Player p)) {
            return;
        }
        ItemStack stack = t.getItem();
        String id = this.plugin.idOf(stack);
        if (id == null || this.plugin.extras(id) == null || this.runtime.foreign(stack, p)) {
            return;
        }
        t.getPersistentDataContainer().set(this.sourceId, PersistentDataType.STRING, id);
        t.getPersistentDataContainer().set(this.sourceShooter, PersistentDataType.STRING, p.getUniqueId().toString());
    }

    private Hit resolve(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player target)) {
            return null;
        }
        Player attacker;
        boolean thrown;
        String id;
        if (e.getDamager() instanceof Trident trident
                && e.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
            if (!(trident.getShooter() instanceof Player shooterPlayer)) {
                return null;
            }
            attacker = shooterPlayer;
            thrown = true;
            ItemStack original = trident.getItem();
            id = this.plugin.idOf(original);
            if (this.runtime.foreign(original, attacker)) {
                return null;
            }
            String captured = trident.getPersistentDataContainer()
                    .get(this.sourceId, PersistentDataType.STRING);
            String shooter = trident.getPersistentDataContainer()
                    .get(this.sourceShooter, PersistentDataType.STRING);
            if (captured != null
                    && (!captured.equals(id)
                    || !attacker.getUniqueId().toString().equals(shooter))) {
                return null;
            }
        } else if (e.getDamager() instanceof Player player
                && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            attacker = player;
            thrown = false;
            ItemStack stack = player.getInventory().getItemInMainHand();
            if (this.runtime.foreign(stack, player)) {
                return null;
            }
            id = this.plugin.idOf(stack);
        } else {
            return null;
        }
        if (id == null || !this.plugin.workshop.itemAllowed(attacker, id) || attacker.getUniqueId().equals(target.getUniqueId()) || !target.getWorld().getPVP()) {
            return null;
        }
        Extras extra = this.plugin.extras(id);
        if (extra == null) {
            return null;
        }
        return new Hit(attacker, target, id, thrown, extra.combat.copy(), target.getHealth(), false, EnumSet.noneOf(CombatTalent.class));
    }

    static boolean valid(EntityDamageByEntityEvent e) {
        double absorbed = e.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION) ? Math.max(0.0, -e.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION)) : 0.0;
        return !e.isCancelled() && e.getDamage() > 0.0 && e.getFinalDamage() + absorbed > 0.0 && (!e.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING) || e.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) >= 0.0);
    }

    boolean wet(Player p) {
        if (p.isInWater()) {
            return true;
        }
        try {
            return (Boolean)this.inRain.invoke((Object)p, new Object[0]);
        }
        catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Paper isInRain failed", ex);
        }
    }

    private boolean matches(CombatOptions.Condition condition, Player p) {
        return condition == CombatOptions.Condition.ANY || this.wet(p);
    }

    private static double maxHealth(Player p) {
        return Objects.requireNonNull(p.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e) {
        if (!CombatFeatures.valid(e)) {
            return;
        }
        Hit h = this.resolve(e);
        if (h == null) {
            return;
        }
        CombatOptions c = h.options();
        double multiplier = 1.0;
        if (c.damageEnabled && c.damageHit.matches(h.thrown()) && this.matches(c.damageCondition, h.target())) {
            multiplier += c.multiplier - 1.0;
        }
        EnumSet<CombatTalent> talents = EnumSet.noneOf(CombatTalent.class);
        for (CombatTalent t : CombatTalent.values()) {
            CombatTalent.Settings s = c.skills.get((Object)t);
            if (!s.enabled || !s.hit.matches(h.thrown()) || !this.matches(s.condition, h.target())) continue;
            if (t == CombatTalent.EXECUTE) {
                if (!CombatTalent.executable(h.targetHealth(), CombatFeatures.maxHealth(h.target()), s.secondary)) continue;
                multiplier += s.amount / 100.0;
                continue;
            }
            talents.add(t);
        }
        if (multiplier != 1.0) {
            e.setDamage(e.getDamage() * multiplier);
        }
        boolean effect = false;
        if (c.effectEnabled && c.effectHit.matches(h.thrown()) && this.matches(c.effectCondition, h.target())) {
            PotionEffect old = h.target().getPotionEffect(ApiCompat.effect(c.effect));
            boolean bl = effect = old == null || CombatOptions.shouldReplace(old.getAmplifier(), old.getDuration(), c.level - 1, c.durationTicks);
        }
        if (effect || !talents.isEmpty()) {
            this.pending.put(e, new Hit(h.attacker(), h.target(), h.id(), h.thrown(), c, h.targetHealth(), effect, talents));
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void observe(EntityDamageByEntityEvent e) {
        Hit hit = this.pending.remove(e);
        if (hit == null) {
            return;
        }
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> this.commit(e, hit));
    }

    private boolean ready(Hit h, String key) {
        return this.runtime.cooldowns.getOrDefault(key, 0L) <= System.currentTimeMillis();
    }

    private void spend(String key, double seconds) {
        if (seconds > 0.0) {
            this.runtime.cooldowns.put(key, System.currentTimeMillis() + (long)Math.ceil(seconds * 1000.0));
            this.runtime.dirty = true;
        }
    }

    private void commit(EntityDamageByEntityEvent e, Hit h) {
        if (!CombatFeatures.valid(e) || !h.attacker().isOnline() || h.attacker().isDead() || !h.target().getWorld().getPVP()) {
            return;
        }
        for (CombatTalent t : h.talents()) {
            CombatTalent.Settings s = h.options().skills.get((Object)t);
            String key = CombatTalent.key(h.attacker().getUniqueId(), h.id(), t);
            if (!this.ready(h, key)) continue;
            boolean success = false;
            if (t == CombatTalent.LIFESTEAL) {
                success = this.heal(h, CombatTalent.healing(e.getFinalDamage(), h.targetHealth(), s.amount, s.secondary));
            } else if (h.target().isOnline() && h.target().isValid() && !h.target().isDead()) {
                if (t == CombatTalent.KNOCKBACK) {
                    success = this.knockback(h, s);
                } else if (t == CombatTalent.IGNITE) {
                    success = this.ignite(h, s);
                }
            }
            if (!success) continue;
            this.spend(key, s.cooldown);
        }
        if (h.effect() && h.target().isOnline() && h.target().isValid() && !h.target().isDead()) {
            this.commitEffect(h);
        }
    }

    private void commitEffect(Hit h) {
        String key = CombatOptions.cooldownKey(h.attacker().getUniqueId(), h.id());
        if (!this.ready(h, key)) {
            return;
        }
        CombatOptions c = h.options();
        PotionEffectType type = ApiCompat.effect(c.effect);
        if (type == null) {
            return;
        }
        PotionEffect old = h.target().getPotionEffect(type);
        if (old != null && !CombatOptions.shouldReplace(old.getAmplifier(), old.getDuration(), c.level - 1, c.durationTicks)) {
            return;
        }
        if (!h.target().addPotionEffect(new PotionEffect(type, c.durationTicks, c.level - 1))) {
            return;
        }
        PotionEffect applied = h.target().getPotionEffect(type);
        if (applied != null && applied.getAmplifier() == c.level - 1 && applied.getDuration() == c.durationTicks) {
            this.spend(key, c.cooldown);
        }
    }

    private boolean heal(Hit h, double amount) {
        Player p = h.attacker();
        double before = p.getHealth();
        if ((amount = Math.min(amount, Math.max(0.0, CombatFeatures.maxHealth(p) - before))) <= 0.0) {
            return false;
        }
        EntityRegainHealthEvent event = new EntityRegainHealthEvent((Entity)p, amount, EntityRegainHealthEvent.RegainReason.CUSTOM);
        Bukkit.getPluginManager().callEvent((Event)event);
        if (event.isCancelled() || !Double.isFinite(event.getAmount()) || event.getAmount() <= 0.0 || p.isDead() || !p.isOnline()) {
            return false;
        }
        double current = p.getHealth();
        double after = Math.min(CombatFeatures.maxHealth(p), current + event.getAmount());
        if (after <= current) {
            return false;
        }
        p.setHealth(after);
        return true;
    }

    private boolean knockback(Hit h, CombatTalent.Settings s) {
        Vector velocity;
        Player target = h.target();
        Vector original = target.getVelocity();
        Vector impulse = CombatTalent.impulse(target.getLocation().toVector().subtract(h.attacker().getLocation().toVector()), h.attacker().getLocation().getDirection(), original, s.amount, s.secondary);
        PlayerVelocityEvent event = new PlayerVelocityEvent(target, impulse);
        Bukkit.getPluginManager().callEvent((Event)event);
        if (event.isCancelled() || target.isDead() || !target.isOnline()) {
            return false;
        }
        try {
            velocity = CombatTalent.limitVelocity(event.getVelocity());
        }
        catch (IllegalArgumentException ex) {
            return false;
        }
        if (velocity.distanceSquared(original) < 1.0E-10) {
            return false;
        }
        target.setVelocity(velocity);
        return true;
    }

    private int fireProtection(Player p) {
        int max = 0;
        for (ItemStack stack : p.getInventory().getArmorContents()) {
            if (stack == null) continue;
            max = Math.max(max, stack.getEnchantmentLevel(Enchantment.FIRE_PROTECTION));
        }
        return max;
    }

    private boolean ignite(Hit h, CombatTalent.Settings s) {
        Player p = h.target();
        if (this.wet(p) || p.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) {
            return false;
        }
        int protection = this.fireProtection(p);
        int ticks = CombatTalent.fireTicks((int)s.amount, protection);
        if (ticks <= p.getFireTicks()) {
            return false;
        }
        EntityCombustByEntityEvent event = new EntityCombustByEntityEvent((Entity)h.attacker(), (Entity)p, (int)s.amount);
        Bukkit.getPluginManager().callEvent((Event)event);
        if (event.isCancelled() || p.isDead() || !p.isOnline() || this.wet(p) || p.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) {
            return false;
        }
        ticks = CombatTalent.fireTicks(event.getDuration(), this.fireProtection(p));
        if (ticks <= 0 || ticks <= p.getFireTicks()) {
            return false;
        }
        p.setFireTicks(ticks);
        return true;
    }

    record Hit(Player attacker, Player target, String id, boolean thrown, CombatOptions options, double targetHealth, boolean effect, EnumSet<CombatTalent> talents) {
    }
}

