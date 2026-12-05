
package ru.aurora.items;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.aurora.items.Extras;
import ru.aurora.items.SpecialItems;
import ru.aurora.items.TntLimits;
import ru.aurora.items.WorkshopOptions;

final class TntSettings {
    boolean enabled;
    boolean fire = false;
    boolean breakBlocks = true;
    boolean gravity = true;
    double power = 4.0;
    double damage = 1.0;
    double drops = 100.0;
    int fuse = 80;
    BlockMode blockMode = BlockMode.ALL;
    Shape shape = Shape.SPHERE;
    Set<Material> materials = EnumSet.noneOf(Material.class);
    double blockRadius = -1.0;
    double forceRadius = 3.0;
    boolean forceBreak;
    boolean forceInWater;

    TntSettings() {
    }

    TntSettings copy() {
        TntSettings t = new TntSettings();
        t.enabled = this.enabled;
        t.fire = this.fire;
        t.breakBlocks = this.breakBlocks;
        t.gravity = this.gravity;
        t.power = this.power;
        t.damage = this.damage;
        t.drops = this.drops;
        t.fuse = this.fuse;
        t.blockMode = this.blockMode;
        t.shape = this.shape;
        t.materials = EnumSet.noneOf(Material.class);
        t.materials.addAll(this.materials);
        t.blockRadius = this.blockRadius;
        t.forceRadius = this.forceRadius;
        t.forceBreak = this.forceBreak;
        t.forceInWater = this.forceInWater;
        return t;
    }

    static Material blockMaterial(String text) {
        Material m = Material.matchMaterial((String)text.trim());
        if (m == null || !m.isBlock() || m.isAir() || m.isLegacy() || m == Material.BEDROCK) {
            throw WorkshopOptions.error("\u041d\u0443\u0436\u0435\u043d \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u0439 \u0431\u043b\u043e\u043a, \u043a\u0440\u043e\u043c\u0435 BEDROCK: " + text);
        }
        return m;
    }

    void addMaterials(String input) {
        EnumSet<Material> next = EnumSet.noneOf(Material.class);
        next.addAll(this.materials);
        for (String part : input.trim().split("[\\s,;]+")) {
            next.add(TntSettings.blockMaterial(part));
        }
        if (next.size() > 512) {
            throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u044c\u0448\u0435 512 \u0442\u0438\u043f\u043e\u0432 \u0431\u043b\u043e\u043a\u043e\u0432");
        }
        this.materials = next;
    }

    boolean allows(Material material) {
        if (material == Material.BEDROCK || material.isAir() || !material.isBlock()) {
            return false;
        }
        return switch (this.blockMode.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0, 3 -> true;
            case 1 -> this.materials.contains(material);
            case 2 -> !this.materials.contains(material);
        };
    }

    boolean addsListedCandidates() {
        return this.blockMode == BlockMode.VANILLA_PLUS_LIST || this.blockMode == BlockMode.WHITELIST && this.forceBreak;
    }

    double effectiveForceRadius(TntLimits limits) {
        return Math.min(this.forceRadius, limits.maxForceRadius());
    }

    void validate() {
        Extras.decimal("" + this.power, 0.0, 128.0);
        Extras.integer("" + this.fuse, 1, 72000);
        Extras.decimal("" + this.damage, 0.0, 10.0);
        Extras.decimal("" + this.drops, 0.0, 100.0);
        if (this.blockRadius != -1.0) {
            Extras.decimal("" + this.blockRadius, 0.0, 128.0);
        }
        Extras.decimal("" + this.forceRadius, 0.0, 16.0);
        if (this.blockMode == null || this.shape == null || this.materials.size() > 512) {
            throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0441\u043f\u0438\u0441\u043a\u0430 \u0431\u043b\u043e\u043a\u043e\u0432 TNT");
        }
        for (Material m : this.materials) {
            TntSettings.blockMaterial(m.name());
        }
    }

    static TntSettings read(ConfigurationSection s) {
        TntSettings t = new TntSettings();
        if (s == null) {
            return t;
        }
        t.enabled = SpecialItems.bool(s, "enabled", false);
        t.fire = SpecialItems.bool(s, "fire", false);
        t.breakBlocks = SpecialItems.bool(s, "break-blocks", true);
        t.gravity = SpecialItems.bool(s, "gravity", true);
        t.power = Extras.decimal(s.getString("power", "4"), 0.0, 128.0);
        t.fuse = (int)Math.round(Extras.decimal(s.getString("fuse-seconds", "4"), 0.05, 3600.0) * 20.0);
        t.damage = Extras.decimal(s.getString("damage-multiplier", "1"), 0.0, 10.0);
        t.drops = Extras.decimal(s.getString("block-drops-percent", "100"), 0.0, 100.0);
        t.blockMode = BlockMode.valueOf(s.getString("block-mode", "ALL").toUpperCase(Locale.ROOT));
        t.shape = Shape.valueOf(s.getString("shape", "SPHERE").toUpperCase(Locale.ROOT));
        if (s.contains("materials")) {
            List list;
            Object raw = s.get("materials");
            if (!(raw instanceof List) || (list = (List)raw).stream().anyMatch(x -> !(x instanceof String))) {
                throw WorkshopOptions.error("tnt.materials \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u043f\u0438\u0441\u043a\u043e\u043c \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0439 \u0431\u043b\u043e\u043a\u043e\u0432");
            }
            for (String m : s.getStringList("materials")) {
                t.materials.add(TntSettings.blockMaterial(m));
            }
        }
        t.blockRadius = Double.parseDouble(s.getString("block-radius", "-1"));
        t.forceRadius = Extras.decimal(s.getString("force-radius", "3"), 0.0, 16.0);
        t.forceBreak = SpecialItems.bool(s, "force-break-whitelist", false);
        t.forceInWater = SpecialItems.bool(s, "force-in-water", false);
        SpecialItems.bool(s, "list-radius-from-power", false);
        t.validate();
        return t;
    }

    void write(YamlConfiguration y, String p) {
        this.validate();
        y.set(p + "enabled", (Object)this.enabled);
        y.set(p + "power", (Object)this.power);
        y.set(p + "fuse-seconds", (Object)((double)this.fuse / 20.0));
        y.set(p + "fire", (Object)this.fire);
        y.set(p + "break-blocks", (Object)this.breakBlocks);
        y.set(p + "gravity", (Object)this.gravity);
        y.set(p + "damage-multiplier", (Object)this.damage);
        y.set(p + "block-drops-percent", (Object)this.drops);
        y.set(p + "block-mode", (Object)this.blockMode.name());
        y.set(p + "materials", this.materials.stream().map(Enum::name).sorted().toList());
        y.set(p + "block-radius", (Object)this.blockRadius);
        y.set(p + "shape", (Object)this.shape.name());
        y.set(p + "force-break-whitelist", (Object)this.forceBreak);
        y.set(p + "force-radius", (Object)this.forceRadius);
        y.set(p + "force-in-water", (Object)this.forceInWater);
        y.set(p + "list-radius-from-power", null);
    }

    String encode() {
        this.validate();
        return this.power + ";" + this.fuse + ";" + this.fire + ";" + this.breakBlocks + ";" + this.gravity + ";" + this.damage + ";" + this.drops + ";" + String.valueOf((Object)this.blockMode) + ";" + String.join((CharSequence)",", this.materials.stream().map(Enum::name).sorted().toList()) + ";" + this.blockRadius + ";" + String.valueOf((Object)this.shape) + ";" + this.forceBreak + ";" + this.forceRadius + ";" + this.forceInWater;
    }

    static TntSettings decode(String data) {
        String[] s = data.split(";", -1);
        if (s.length != 7 && s.length != 14 && s.length != 15) {
            throw WorkshopOptions.error("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0435 \u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 TNT");
        }
        TntSettings t = new TntSettings();
        t.enabled = true;
        t.power = Extras.decimal(s[0], 0.0, 128.0);
        t.fuse = Extras.integer(s[1], 1, 72000);
        t.fire = TntSettings.bool(s[2]);
        t.breakBlocks = TntSettings.bool(s[3]);
        t.gravity = TntSettings.bool(s[4]);
        t.damage = Extras.decimal(s[5], 0.0, 10.0);
        t.drops = Extras.decimal(s[6], 0.0, 100.0);
        if (s.length >= 14) {
            t.blockMode = BlockMode.valueOf(s[7]);
            if (!s[8].isEmpty()) {
                t.addMaterials(s[8]);
            }
            t.blockRadius = Double.parseDouble(s[9]);
            t.shape = Shape.valueOf(s[10]);
            t.forceBreak = TntSettings.bool(s[11]);
            t.forceRadius = Double.parseDouble(s[12]);
            t.forceInWater = TntSettings.bool(s[13]);
        }
        if (s.length == 15) {
            TntSettings.bool(s[14]);
        }
        t.validate();
        return t;
    }

    private static boolean bool(String s) {
        if (s.equals("true")) {
            return true;
        }
        if (s.equals("false")) {
            return false;
        }
        throw WorkshopOptions.error("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u0444\u043b\u0430\u0433 TNT");
    }

    static enum BlockMode {
        ALL,
        WHITELIST,
        BLACKLIST,
        VANILLA_PLUS_LIST;

    }

    static enum Shape {
        SPHERE,
        CUBE;

    }
}

