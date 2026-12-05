
package ru.aurora.items;

import org.bukkit.configuration.ConfigurationSection;
import ru.aurora.items.Extras;
import ru.aurora.items.SpecialItems;
import ru.aurora.items.TntSettings;
import ru.aurora.items.WorkshopOptions;

record TntLimits(double maxPower, double maxForceRadius, int maxForcedBlocks, int maxScannedBlocks, boolean forceEnabled) {
    static TntLimits defaults() {
        return new TntLimits(64.0, 8.0, 2048, 40000, true);
    }

    static TntLimits read(ConfigurationSection root) {
        ConfigurationSection s = root.getConfigurationSection("tnt-limits");
        if (s == null) {
            if (root.contains("tnt-limits")) {
                throw WorkshopOptions.error("tnt-limits \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u0435\u043a\u0446\u0438\u0435\u0439");
            }
            return TntLimits.defaults();
        }
        return new TntLimits(Extras.decimal(s.getString("max-power", "64"), 0.0, 128.0), Extras.decimal(s.getString("max-force-radius", "8"), 0.0, 16.0), Extras.integer(s.getString("max-forced-blocks", "2048"), 0, 10000), Extras.integer(s.getString("max-scanned-blocks", "40000"), 1, 40000), SpecialItems.bool(s, "force-breaking-enabled", true));
    }

    void write(ConfigurationSection root) {
        root.set("tnt-limits.max-power", (Object)this.maxPower);
        root.set("tnt-limits.max-force-radius", (Object)this.maxForceRadius);
        root.set("tnt-limits.max-forced-blocks", (Object)this.maxForcedBlocks);
        root.set("tnt-limits.max-scanned-blocks", (Object)this.maxScannedBlocks);
        root.set("tnt-limits.force-breaking-enabled", (Object)this.forceEnabled);
    }

    double power(TntSettings s) {
        return Math.min(s.power, this.maxPower);
    }
}

