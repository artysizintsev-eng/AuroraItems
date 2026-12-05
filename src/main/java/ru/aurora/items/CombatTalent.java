
package ru.aurora.items;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.Extras;

enum CombatTalent {
    LIFESTEAL("\u0412\u0430\u043c\u043f\u0438\u0440\u0438\u0437\u043c", Material.GOLDEN_APPLE, "percent", "\u041b\u0435\u0447\u0435\u043d\u0438\u0435 \u043e\u0442 \u0443\u0440\u043e\u043d\u0430, %", 20.0, 0.1, 100.0, "max-heal", "\u041c\u0430\u043a\u0441\u0438\u043c\u0443\u043c \u043b\u0435\u0447\u0435\u043d\u0438\u044f, HP", 4.0, 0.1, 40.0, 8.0),
    EXECUTE("\u0414\u043e\u0431\u0438\u0432\u0430\u043d\u0438\u0435", Material.IRON_AXE, "bonus-percent", "\u0411\u043e\u043d\u0443\u0441 \u0431\u0430\u0437\u043e\u0432\u043e\u0433\u043e \u0443\u0440\u043e\u043d\u0430, %", 25.0, 0.0, 500.0, "threshold-percent", "\u041f\u043e\u0440\u043e\u0433 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u044f \u0446\u0435\u043b\u0438, %", 30.0, 1.0, 100.0, 0.0),
    KNOCKBACK("\u041e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u0435", Material.PISTON, "strength", "\u0413\u043e\u0440\u0438\u0437\u043e\u043d\u0442\u0430\u043b\u044c\u043d\u044b\u0439 \u0438\u043c\u043f\u0443\u043b\u044c\u0441", 0.8, 0.1, 3.0, "lift", "\u041c\u0438\u043d\u0438\u043c\u0430\u043b\u044c\u043d\u044b\u0439 \u043f\u043e\u0434\u044a\u0451\u043c", 0.25, 0.0, 1.5, 6.0),
    IGNITE("\u041e\u0433\u043d\u0435\u043d\u043d\u044b\u0439 \u0443\u0434\u0430\u0440", Material.FIRE_CHARGE, "seconds", "\u0413\u043e\u0440\u0435\u043d\u0438\u0435, \u0441\u0435\u043a\u0443\u043d\u0434\u044b", 3.0, 1.0, 30.0, "", "", 0.0, 0.0, 0.0, 8.0);

    final String label;
    final String amountKey;
    final String amountLabel;
    final String secondaryKey;
    final String secondaryLabel;
    final Material icon;
    final double defaultAmount;
    final double min;
    final double max;
    final double defaultSecondary;
    final double secondaryMin;
    final double secondaryMax;
    final double defaultCooldown;

    private CombatTalent(String label, Material icon, String key, String name, double value, double min, double max, String secondKey, String secondName, double second, double secondMin, double secondMax, double cooldown) {
        this.label = label;
        this.icon = icon;
        this.amountKey = key;
        this.amountLabel = name;
        this.defaultAmount = value;
        this.min = min;
        this.max = max;
        this.secondaryKey = secondKey;
        this.secondaryLabel = secondName;
        this.defaultSecondary = second;
        this.secondaryMin = secondMin;
        this.secondaryMax = secondMax;
        this.defaultCooldown = cooldown;
    }

    Settings read(ConfigurationSection section) {
        Settings s = new Settings(this);
        if (section == null) {
            return s;
        }
        s.enabled = section.getBoolean("enabled", false);
        s.hit = CombatOptions.Hit.valueOf(section.getString("hit", "MELEE"));
        if (this != IGNITE) {
            s.condition = CombatOptions.Condition.valueOf(section.getString("condition", "ANY"));
        }
        if (this != EXECUTE) {
            s.cooldown = Extras.decimal(section.getString("cooldown-seconds", Double.toString(this.defaultCooldown)), 0.0, 86400.0);
        }
        double d = s.amount = this == IGNITE ? (double)Extras.integer(section.getString(this.amountKey, "3"), 1, 30) : Extras.decimal(section.getString(this.amountKey, Double.toString(this.defaultAmount)), this.min, this.max);
        if (!this.secondaryKey.isEmpty()) {
            s.secondary = Extras.decimal(section.getString(this.secondaryKey, Double.toString(this.defaultSecondary)), this.secondaryMin, this.secondaryMax);
        }
        return s;
    }

    void write(YamlConfiguration y, String p, Settings s) {
        y.set(p + "enabled", (Object)s.enabled);
        y.set(p + "hit", (Object)s.hit.name());
        if (this != IGNITE) {
            y.set(p + "condition", (Object)s.condition.name());
        }
        if (this != EXECUTE) {
            y.set(p + "cooldown-seconds", (Object)s.cooldown);
        }
        y.set(p + this.amountKey, (Object)(this == IGNITE ? (Number)((int)s.amount) : (Number)s.amount));
        if (!this.secondaryKey.isEmpty()) {
            y.set(p + this.secondaryKey, (Object)s.secondary);
        }
    }

    static String key(UUID player, String id, CombatTalent t) {
        return String.valueOf(player) + "|" + id + "|combat-" + t.name();
    }

    static double healing(double damage, double healthBefore, double percent, double cap) {
        return Math.min(cap, Math.max(0.0, Math.min(damage, healthBefore)) * percent / 100.0);
    }

    static boolean executable(double health, double maxHealth, double threshold) {
        return maxHealth > 0.0 && health > 0.0 && health / maxHealth * 100.0 <= threshold;
    }

    static Vector limitVelocity(Vector v) {
        v.checkFinite();
        Vector n = v.clone();
        double horizontal = Math.hypot(n.getX(), n.getZ());
        if (horizontal > 3.0) {
            n.setX(n.getX() * 3.0 / horizontal);
            n.setZ(n.getZ() * 3.0 / horizontal);
        }
        n.setY(Math.max(-1.5, Math.min(1.5, n.getY())));
        return n;
    }

    static Vector impulse(Vector direction, Vector facing, Vector old, double strength, double lift) {
        Vector d = direction.clone().setY(0);
        if (d.lengthSquared() < 1.0E-8) {
            d = facing.clone().setY(0);
        }
        if (d.lengthSquared() < 1.0E-8) {
            d = new Vector(0, 0, 1);
        }
        return CombatTalent.limitVelocity(old.clone().add(d.normalize().multiply(strength)).setY(Math.max(old.getY(), lift)));
    }

    static int fireTicks(float seconds, int protection) {
        int ticks = Math.round(Math.max(0.0f, Math.min(120.0f, seconds)) * 20.0f);
        return Math.max(0, ticks - (int)Math.floor((double)(ticks * Math.max(0, protection)) * 0.15));
    }

    static final class Settings {
        boolean enabled = false;
        CombatOptions.Hit hit = CombatOptions.Hit.MELEE;
        CombatOptions.Condition condition = CombatOptions.Condition.ANY;
        double amount;
        double secondary;
        double cooldown;

        Settings(CombatTalent t) {
            this.amount = t.defaultAmount;
            this.secondary = t.defaultSecondary;
            this.cooldown = t.defaultCooldown;
        }

        Settings copy(CombatTalent t) {
            Settings s = new Settings(t);
            s.enabled = this.enabled;
            s.hit = this.hit;
            s.condition = this.condition;
            s.amount = this.amount;
            s.secondary = this.secondary;
            s.cooldown = this.cooldown;
            return s;
        }
    }
}

