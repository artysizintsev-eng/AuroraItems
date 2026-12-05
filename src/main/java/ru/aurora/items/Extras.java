
package ru.aurora.items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.PotionSettings;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.TntSettings;
import ru.aurora.items.UserMessageException;
import ru.aurora.items.WorkshopOptions;

final class Extras {
    PotionSettings potion = new PotionSettings();
    TntSettings tnt = new TntSettings();
    WorkshopOptions workshop = new WorkshopOptions();
    CombatOptions combat = new CombatOptions();
    boolean glow = false;
    Integer model = null;
    String category = "";
    int maxUses = 0;
    EnumSet<Rule> rules = EnumSet.noneOf(Rule.class);
    Map<Enchantment, Integer> enchants = new LinkedHashMap<Enchantment, Integer>();
    EnumMap<Trigger, Ability> abilities = new EnumMap(Trigger.class);

    Extras() {
        for (Trigger t : Trigger.values()) {
            this.abilities.put(t, new Ability());
        }
    }

    Extras copy() {
        Extras e = new Extras();
        e.potion = this.potion.copy();
        e.tnt = this.tnt.copy();
        e.workshop = this.workshop.copy();
        e.combat = this.combat.copy();
        e.glow = this.glow;
        e.model = this.model;
        e.category = this.category;
        e.maxUses = this.maxUses;
        e.rules = this.rules.clone();
        e.enchants = new LinkedHashMap<Enchantment, Integer>(this.enchants);
        for (Trigger t : Trigger.values()) {
            e.abilities.put(t, this.abilities.get((Object)t).copy());
        }
        return e;
    }

    int mask() {
        int n = 0;
        for (Rule r : this.rules) {
            n |= 1 << r.ordinal();
        }
        return n;
    }

    static Extras fromMask(int mask) {
        Extras e = new Extras();
        for (Rule r : Rule.values()) {
            if ((mask & 1 << r.ordinal()) == 0) continue;
            e.rules.add(r);
        }
        return e;
    }

    static Extras read(ConfigurationSection s) {
        Extras e = new Extras();
        if (s == null) {
            return e;
        }
        for (String key : List.of("potion", "tnt")) {
            if (!s.contains(key) || s.isConfigurationSection(key)) continue;
            throw WorkshopOptions.error("extras." + key + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u0435\u043a\u0446\u0438\u0435\u0439 YAML");
        }
        e.potion = PotionSettings.read(s.getConfigurationSection("potion"));
        e.tnt = TntSettings.read(s.getConfigurationSection("tnt"));
        if (s.contains("workshop") && !s.isConfigurationSection("workshop")) {
            throw WorkshopOptions.error("extras.workshop \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u0435\u043a\u0446\u0438\u0435\u0439 YAML");
        }
        e.workshop = WorkshopOptions.read(s.getConfigurationSection("workshop"));
        e.combat = CombatOptions.read(s.getConfigurationSection("combat"));
        e.glow = s.getBoolean("glow", false);
        e.category = s.getString("category", "");
        e.maxUses = Extras.integer(s.getString("max-uses", "0"), 0, 1000000);
        if (s.contains("custom-model-data")) {
            e.model = Extras.integer(s.getString("custom-model-data"), 0, Integer.MAX_VALUE);
        }
        for (String r : s.getStringList("rules")) {
            e.rules.add(Rule.valueOf(r));
        }
        ConfigurationSection en = s.getConfigurationSection("enchantments");
        if (en != null) {
            for (String key : en.getKeys(false)) {
                Enchantment enchant = Extras.enchantment(key);
                e.enchants.put(enchant, Extras.integer(en.getString(key), 1, Short.MAX_VALUE));
            }
        }
        for (Trigger t : Trigger.values()) {
            ConfigurationSection a = s.getConfigurationSection("abilities." + t.name());
            if (a == null) continue;
            Ability b = e.abilities.get((Object)t);
            b.enabled = a.getBoolean("enabled", true);
            b.cooldown = Extras.decimal(a.getString("cooldown", "1"), 0.0, 86400.0);
            for (Map v : a.getMapList("actions")) {
                Kind k = Kind.valueOf(Objects.toString(v.get("kind")));
                String value = Objects.toString(v.get("value"), "");
                Extras.validate(k, value);
                b.actions.add(new Act(UUID.fromString(Objects.toString(v.get("uuid"))), k, value));
            }
            if (b.actions.size() <= 32) continue;
            throw new UserMessageException("error-too-many-actions", new Object[0]);
        }
        return e;
    }

    void write(YamlConfiguration y, String path) {
        this.potion.write(y, path + "potion.");
        this.tnt.write(y, path + "tnt.");
        this.workshop.write(y, path + "workshop.");
        this.combat.write(y, path + "combat.");
        y.set(path + "glow", (Object)this.glow);
        y.set(path + "custom-model-data", (Object)this.model);
        y.set(path + "category", (Object)this.category);
        y.set(path + "max-uses", (Object)this.maxUses);
        y.set(path + "rules", this.rules.stream().map(Enum::name).toList());
        for (Map.Entry<Enchantment, Integer> en : this.enchants.entrySet()) {
            y.set(path + "enchantments." + en.getKey().getKey().getKey(), (Object)en.getValue());
        }
        for (Trigger t : Trigger.values()) {
            Ability a = this.abilities.get((Object)t);
            String p = path + "abilities." + t.name() + ".";
            y.set(p + "enabled", (Object)a.enabled);
            y.set(p + "cooldown", (Object)a.cooldown);
            ArrayList<Map<String, String>> list = new ArrayList<Map<String, String>>();
            for (Act act : a.actions) {
                list.add(Map.of("uuid", act.uuid().toString(), "kind", act.kind().name(), "value", act.value()));
            }
            y.set(p + "actions", list);
        }
    }

    void apply(ItemMeta meta) {
        this.potion.validate();
        this.tnt.validate();
        if (meta instanceof PotionMeta) {
            PotionMeta pm = (PotionMeta)meta;
            this.potion.apply(pm);
        }
        meta.setCustomModelData(this.model);
        for (Map.Entry<Enchantment, Integer> en : this.enchants.entrySet()) {
            if (meta instanceof EnchantmentStorageMeta) {
                EnchantmentStorageMeta book = (EnchantmentStorageMeta)meta;
                book.addStoredEnchant(en.getKey(), en.getValue().intValue(), true);
                continue;
            }
            meta.addEnchant(en.getKey(), en.getValue().intValue(), true);
        }
        meta.setEnchantmentGlintOverride(this.glow ? Boolean.TRUE : null);
    }

    static Enchantment enchantment(String text) {
        NamespacedKey ns;
        Enchantment en;
        Object key = text.trim().toLowerCase(Locale.ROOT);
        if (!((String)key).contains(":")) {
            key = "minecraft:" + (String)key;
        }
        Enchantment enchantment = en = (ns = NamespacedKey.fromString((String)key)) == null ? null : Enchantment.getByKey((NamespacedKey)ns);
        if (en == null) {
            throw new UserMessageException("error-invalid-enchantment", "value", text);
        }
        return en;
    }

    static int integer(String text, int min, int max) {
        try {
            int n = Integer.parseInt(text.trim());
            if (n < min || n > max) {
                throw new NumberFormatException();
            }
            return n;
        }
        catch (Exception ex) {
            throw new UserMessageException("error-invalid-integer", "min", min, "max", max);
        }
    }

    static double decimal(String text, double min, double max) {
        try {
            double n = Double.parseDouble(text.trim().replace(',', '.'));
            if (!Double.isFinite(n) || n < min || n > max) {
                throw new NumberFormatException();
            }
            return n;
        }
        catch (Exception ex) {
            throw new UserMessageException("error-invalid-number", "min", min, "max", max);
        }
    }

    static void validate(Kind kind, String value) {
        if (value == null || value.isBlank() || value.length() > 512 || value.contains("\n") || value.contains("\r")) {
            throw new UserMessageException("error-invalid-action-text", new Object[0]);
        }
        String[] p = value.trim().split("\\s+");
        switch (kind.ordinal()) {
            case 5: {
                TemporaryStructures.Spec.parse(value);
                break;
            }
            case 0: 
            case 1: {
                if (!value.replaceFirst("^/", "").isBlank()) break;
                throw new UserMessageException("error-empty-command", new Object[0]);
            }
            case 2: {
                if (p.length != 3 || ApiCompat.effect(p[0].replace("minecraft:", "").toUpperCase(Locale.ROOT)) == null) {
                    throw new UserMessageException("error-invalid-effect-format", new Object[0]);
                }
                Extras.integer(p[1], 1, 255);
                Extras.integer(p[2], 1, 3600);
                break;
            }
            case 4: {
                try {
                    Sound.valueOf((String)p[0].toUpperCase(Locale.ROOT));
                }
                catch (Exception ex) {
                    throw new UserMessageException("error-invalid-sound", new Object[0]);
                }
                if (p.length != 3) {
                    throw new UserMessageException("error-invalid-sound-format", new Object[0]);
                }
                Extras.decimal(p[1], 0.0, 4.0);
                Extras.decimal(p[2], 0.0, 2.0);
                break;
            }
            case 3: {
                Particle particle;
                try {
                    particle = ApiCompat.particle(p[0].toUpperCase(Locale.ROOT));
                }
                catch (Exception ex) {
                    throw new UserMessageException("error-invalid-particle", new Object[0]);
                }
                if (p.length < 2) {
                    throw new UserMessageException("error-invalid-particle-format", new Object[0]);
                }
                Extras.integer(p[1], 1, 500);
                if (particle == Particle.DUST) {
                    if (p.length == 3 && p[2].matches("#[0-9a-fA-F]{6}")) break;
                    throw new UserMessageException("error-invalid-dust-format", new Object[0]);
                }
                if (particle.getDataType() == Void.class && p.length == 2) break;
                throw new UserMessageException("error-particle-data-unsupported", new Object[0]);
            }
        }
    }

    static enum Rule {
        NO_DROP("\u0417\u0430\u043f\u0440\u0435\u0442 \u0432\u044b\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u044f"),
        SOULBOUND("\u041f\u0440\u0438\u0432\u044f\u0437\u043a\u0430 \u043a \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0443"),
        NO_CRAFT("\u0417\u0430\u043f\u0440\u0435\u0442 \u043a\u0440\u0430\u0444\u0442\u0430"),
        NO_SMELT("\u0417\u0430\u043f\u0440\u0435\u0442 \u043f\u0435\u0440\u0435\u043f\u043b\u0430\u0432\u043a\u0438"),
        NO_ANVIL("\u0417\u0430\u043f\u0440\u0435\u0442 \u043d\u0430\u043a\u043e\u0432\u0430\u043b\u044c\u043d\u0438"),
        NO_GRINDSTONE("\u0417\u0430\u043f\u0440\u0435\u0442 \u0442\u043e\u0447\u0438\u043b\u0430"),
        NO_SMITHING("\u0417\u0430\u043f\u0440\u0435\u0442 \u043a\u0443\u0437\u043d\u0435\u0447\u043d\u043e\u0433\u043e \u0441\u0442\u043e\u043b\u0430");

        final String label;

        private Rule(String label) {
            this.label = label;
        }
    }

    static enum Trigger {
        RIGHT("\u041f\u041a\u041c"),
        LEFT("\u041b\u041a\u041c"),
        SHIFT_RIGHT("Shift + \u041f\u041a\u041c");

        final String label;

        private Trigger(String label) {
            this.label = label;
        }
    }

    static final class Ability {
        boolean enabled = true;
        double cooldown = 1.0;
        List<Act> actions = new ArrayList<Act>();

        Ability() {
        }

        Ability copy() {
            Ability b = new Ability();
            b.enabled = this.enabled;
            b.cooldown = this.cooldown;
            b.actions = new ArrayList<Act>(this.actions);
            return b;
        }
    }

    static enum Kind {
        PLAYER_COMMAND("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0438\u0433\u0440\u043e\u043a\u0430"),
        CONSOLE_COMMAND("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u043a\u043e\u043d\u0441\u043e\u043b\u0438"),
        EFFECT("\u042d\u0444\u0444\u0435\u043a\u0442 \u0437\u0435\u043b\u044c\u044f"),
        PARTICLE("\u0427\u0430\u0441\u0442\u0438\u0446\u044b"),
        SOUND("\u0417\u0432\u0443\u043a"),
        STRUCTURE("\u0412\u0440\u0435\u043c\u0435\u043d\u043d\u0430\u044f \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430");

        final String label;

        private Kind(String label) {
            this.label = label;
        }
    }

    record Act(UUID uuid, Kind kind, String value) {
    }
}

