
package ru.aurora.items;

import java.util.EnumMap;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.potion.PotionEffectType;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.Extras;
import ru.aurora.items.UserMessageException;

final class CombatOptions {
    final EnumMap<CombatTalent, CombatTalent.Settings> skills = new EnumMap(CombatTalent.class);
    boolean effectEnabled = false;
    boolean damageEnabled = false;
    String effect = "SLOWNESS";
    int level = 1;
    int durationTicks = 40;
    double cooldown = 8.0;
    double multiplier = 1.15;
    Hit effectHit = Hit.TRIDENT;
    Hit damageHit = Hit.BOTH;
    Condition effectCondition = Condition.ANY;
    Condition damageCondition = Condition.WET;

    CombatOptions() {
        for (CombatTalent t : CombatTalent.values()) {
            this.skills.put(t, new CombatTalent.Settings(t));
        }
    }

    CombatOptions copy() {
        CombatOptions c = new CombatOptions();
        c.effectEnabled = this.effectEnabled;
        c.damageEnabled = this.damageEnabled;
        c.effect = this.effect;
        c.level = this.level;
        c.durationTicks = this.durationTicks;
        c.cooldown = this.cooldown;
        c.multiplier = this.multiplier;
        c.effectHit = this.effectHit;
        c.damageHit = this.damageHit;
        c.effectCondition = this.effectCondition;
        c.damageCondition = this.damageCondition;
        for (CombatTalent t : CombatTalent.values()) {
            c.skills.put(t, this.skills.get((Object)t).copy(t));
        }
        return c;
    }

    static CombatOptions read(ConfigurationSection s) {
        CombatOptions c = new CombatOptions();
        if (s == null) {
            return c;
        }
        c.effectEnabled = s.getBoolean("effect.enabled", false);
        c.damageEnabled = s.getBoolean("damage.enabled", false);
        c.effect = CombatOptions.effectName(s.getString("effect.type", "SLOW"));
        c.level = Extras.integer(s.getString("effect.level", "1"), 1, 255);
        c.durationTicks = Extras.integer(s.getString("effect.duration-ticks", "40"), 1, 72000);
        c.cooldown = Extras.decimal(s.getString("effect.cooldown-seconds", "8"), 0.0, 86400.0);
        c.multiplier = Extras.decimal(s.getString("damage.multiplier", "1.15"), 1.0, 100.0);
        c.effectHit = Hit.valueOf(s.getString("effect.hit", "TRIDENT"));
        c.damageHit = Hit.valueOf(s.getString("damage.hit", "BOTH"));
        c.effectCondition = Condition.valueOf(s.getString("effect.condition", "ANY"));
        c.damageCondition = Condition.valueOf(s.getString("damage.condition", "WET"));
        for (CombatTalent t : CombatTalent.values()) {
            c.skills.put(t, t.read(s.getConfigurationSection("skills." + t.name())));
        }
        return c;
    }

    void write(YamlConfiguration y, String p) {
        for (CombatTalent t : CombatTalent.values()) {
            t.write(y, p + "skills." + t.name() + ".", this.skills.get((Object)t));
        }
        y.set(p + "effect.enabled", (Object)this.effectEnabled);
        y.set(p + "effect.type", (Object)this.effect);
        y.set(p + "effect.level", (Object)this.level);
        y.set(p + "effect.duration-ticks", (Object)this.durationTicks);
        y.set(p + "effect.cooldown-seconds", (Object)this.cooldown);
        y.set(p + "effect.hit", (Object)this.effectHit.name());
        y.set(p + "effect.condition", (Object)this.effectCondition.name());
        y.set(p + "damage.enabled", (Object)this.damageEnabled);
        y.set(p + "damage.multiplier", (Object)this.multiplier);
        y.set(p + "damage.hit", (Object)this.damageHit.name());
        y.set(p + "damage.condition", (Object)this.damageCondition.name());
    }

    static String effectName(String text) {
        PotionEffectType type;
        String n = text.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
        if (n.equals("SLOWNESS")) {
            n = "SLOW";
        }
        if ((type = ApiCompat.effect(n)) == null || type.isInstant()) {
            throw new UserMessageException("error-combat-effect", new Object[0]);
        }
        return type.getKey().getKey().toUpperCase(Locale.ROOT);
    }

    static boolean shouldReplace(int oldAmplifier, int oldDuration, int newAmplifier, int newDuration) {
        return oldAmplifier <= newAmplifier && oldDuration >= 0 && oldDuration <= newDuration;
    }

    static String cooldownKey(UUID attacker, String id) {
        return String.valueOf(attacker) + "|" + id + "|combat-effect";
    }

    static enum Hit {
        MELEE("\u0411\u043b\u0438\u0436\u043d\u0438\u0439 \u0431\u043e\u0439"),
        TRIDENT("\u0411\u0440\u043e\u0448\u0435\u043d\u043d\u044b\u0439 \u0442\u0440\u0435\u0437\u0443\u0431\u0435\u0446"),
        BOTH("\u0411\u043b\u0438\u0436\u043d\u0438\u0439 \u0431\u043e\u0439 + \u0442\u0440\u0435\u0437\u0443\u0431\u0435\u0446");

        final String label;

        private Hit(String label) {
            this.label = label;
        }

        boolean matches(boolean thrown) {
            return this == BOTH || (thrown ? this == TRIDENT : this == MELEE);
        }

        Hit next() {
            return Hit.values()[(this.ordinal() + 1) % Hit.values().length];
        }
    }

    static enum Condition {
        ANY("\u041b\u044e\u0431\u0430\u044f \u0446\u0435\u043b\u044c-\u0438\u0433\u0440\u043e\u043a"),
        WET("\u0426\u0435\u043b\u044c \u0432 \u0432\u043e\u0434\u0435 / \u043f\u043e\u0434 \u0434\u043e\u0436\u0434\u0451\u043c");

        final String label;

        private Condition(String label) {
            this.label = label;
        }

        Condition next() {
            return this == ANY ? WET : ANY;
        }
    }
}

