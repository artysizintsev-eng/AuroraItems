
package ru.aurora.items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.Extras;
import ru.aurora.items.SpecialItems;
import ru.aurora.items.WorkshopOptions;

final class PotionSettings {
    boolean enabled;
    PotionType base = PotionType.WATER;
    Integer color;
    List<Effect> effects = new ArrayList<Effect>();

    PotionSettings() {
    }

    static boolean supports(Material m) {
        return m == Material.POTION || m == Material.SPLASH_POTION || m == Material.LINGERING_POTION || m == Material.TIPPED_ARROW;
    }

    static int durationTicks(String seconds) {
        return (int)Math.round(Extras.decimal(seconds, 0.05, 3600.0) * 20.0);
    }

    static Integer parseColor(String text) {
        if (text.trim().equals("-")) {
            return null;
        }
        if (!text.trim().matches("#[0-9a-fA-F]{6}")) {
            throw WorkshopOptions.error("\u0426\u0432\u0435\u0442: #RRGGBB \u0438\u043b\u0438 - \u0434\u043b\u044f \u0441\u0431\u0440\u043e\u0441\u0430");
        }
        return Integer.parseInt(text.trim().substring(1), 16);
    }

    PotionSettings copy() {
        PotionSettings p = new PotionSettings();
        p.enabled = this.enabled;
        p.base = this.base;
        p.color = this.color;
        p.effects = new ArrayList<Effect>(this.effects);
        return p;
    }

    void validate() {
        if (this.base == null || this.color != null && (this.color < 0 || this.color > 0xFFFFFF) || this.effects.size() > 64) {
            throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0437\u0435\u043b\u044c\u044f");
        }
        HashSet<PotionEffectType> seen = new HashSet<PotionEffectType>();
        for (Effect e : this.effects) {
            if (e != null && seen.add(e.type())) continue;
            throw WorkshopOptions.error("\u042d\u0444\u0444\u0435\u043a\u0442\u044b \u0437\u0435\u043b\u044c\u044f \u0434\u043e\u043b\u0436\u043d\u044b \u0438\u043c\u0435\u0442\u044c \u0443\u043d\u0438\u043a\u0430\u043b\u044c\u043d\u044b\u0439 \u0442\u0438\u043f");
        }
    }

    void apply(PotionMeta meta) {
        this.validate();
        if (!this.enabled) {
            return;
        }
        meta.setBasePotionType(this.base);
        meta.clearCustomEffects();
        meta.setColor(this.color == null ? null : Color.fromRGB((int)this.color));
        for (Effect e : this.effects) {
            meta.addCustomEffect(e.nativeEffect(), true);
        }
    }

    Effect effect(PotionEffectType type) {
        return this.effects.stream().filter(e -> e.type().equals(type)).findFirst().orElseThrow(() -> WorkshopOptions.error("\u042d\u0444\u0444\u0435\u043a\u0442 \u0443\u0436\u0435 \u0443\u0434\u0430\u043b\u0451\u043d"));
    }

    void update(PotionEffectType type, UnaryOperator<Effect> edit) {
        for (int i = 0; i < this.effects.size(); ++i) {
            if (!this.effects.get(i).type().equals(type)) continue;
            this.effects.set(i, (Effect)edit.apply(this.effects.get(i)));
            this.validate();
            return;
        }
        throw WorkshopOptions.error("\u042d\u0444\u0444\u0435\u043a\u0442 \u0443\u0436\u0435 \u0443\u0434\u0430\u043b\u0451\u043d");
    }

    void add(PotionEffectType type) {
        if (this.effects.stream().noneMatch(e -> e.type().equals(type))) {
            this.effects.add(new Effect(type, 1, 600, false, true, true));
        }
        this.validate();
    }

    static PotionSettings read(ConfigurationSection s) {
        List rows;
        Object object;
        PotionSettings p = new PotionSettings();
        if (s == null) {
            return p;
        }
        p.enabled = SpecialItems.bool(s, "enabled", false);
        p.base = PotionType.valueOf((String)s.getString("base", "WATER"));
        if (s.contains("color")) {
            p.color = PotionSettings.parseColor(s.getString("color", "-"));
        }
        if (s.contains("effects") && (!((object = s.get("effects")) instanceof List) || (rows = (List)object).stream().anyMatch(x -> !(x instanceof Map)))) {
            throw WorkshopOptions.error("potion.effects \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u043f\u0438\u0441\u043a\u043e\u043c \u0441\u0435\u043a\u0446\u0438\u0439");
        }
        for (Map m : s.getMapList("effects")) {
            PotionEffectType t = ApiCompat.effect(Objects.toString(m.get("type"), ""));
            int level = Extras.integer(Objects.toString(m.get("level"), "1"), 1, 255);
            int ticks = PotionSettings.durationTicks(Objects.toString(m.get("seconds"), "30"));
            p.effects.add(new Effect(t, level, ticks, PotionSettings.flag(m, "ambient", false), PotionSettings.flag(m, "particles", true), PotionSettings.flag(m, "icon", true)));
        }
        p.validate();
        return p;
    }

    private static boolean flag(Map<?, ?> m, String k, boolean fallback) {
        Object x = m.get(k);
        if (x == null) {
            return fallback;
        }
        if (x instanceof Boolean) {
            Boolean b = (Boolean)x;
            return b;
        }
        throw WorkshopOptions.error(k + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c true \u0438\u043b\u0438 false");
    }

    void write(YamlConfiguration y, String path) {
        this.validate();
        y.set(path + "enabled", (Object)this.enabled);
        y.set(path + "base", (Object)this.base.name());
        y.set(path + "color", this.color == null ? null : String.format("#%06X", this.color));
        ArrayList<Map<String, Object>> rows = new ArrayList<>();
        for (Effect e : this.effects) {
            rows.add(Map.of("type", e.type().getKey().toString(), "level", e.level(), "seconds", (double)e.ticks() / 20.0, "ambient", e.ambient(), "particles", e.particles(), "icon", e.icon()));
        }
        y.set(path + "effects", rows);
    }

    record Effect(PotionEffectType type, int level, int ticks, boolean ambient, boolean particles, boolean icon) {
        Effect {
            if (type == null || level < 1 || level > 255 || ticks < 1 || ticks > 72000) {
                throw WorkshopOptions.error("\u042d\u0444\u0444\u0435\u043a\u0442: \u0443\u0440\u043e\u0432\u0435\u043d\u044c 1\u2013255, \u0434\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c 0.05\u20133600 \u0441\u0435\u043a\u0443\u043d\u0434");
            }
        }

        PotionEffect nativeEffect() {
            return new PotionEffect(this.type, this.type.isInstant() ? 1 : this.ticks, this.level - 1, this.ambient, this.particles, this.icon);
        }

        Effect level(int n) {
            return new Effect(this.type, n, this.ticks, this.ambient, this.particles, this.icon);
        }

        Effect duration(String n) {
            return new Effect(this.type, this.level, PotionSettings.durationTicks(n), this.ambient, this.particles, this.icon);
        }
    }
}

