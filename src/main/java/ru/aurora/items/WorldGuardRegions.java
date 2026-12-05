package ru.aurora.items;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;

/**
 * Isolated WorldGuard API access. The plugin loads this class only when a rule
 * explicitly enables its WorldGuard filter.
 */
final class WorldGuardRegions {
    private WorldGuardRegions() {
    }

    static boolean contains(Location location, List<String> allowedIds) {
        if (location == null || location.getWorld() == null || allowedIds == null || allowedIds.isEmpty()) {
            return false;
        }
        var applicable = WorldGuard.getInstance()
                .getPlatform()
                .getRegionContainer()
                .createQuery()
                .getApplicableRegions(BukkitAdapter.adapt(location));
        for (ProtectedRegion region : applicable) {
            String id = region.getId().toLowerCase(Locale.ROOT);
            if (allowedIds.stream().anyMatch(allowed -> allowed.equalsIgnoreCase(id))) {
                return true;
            }
        }
        return false;
    }
}