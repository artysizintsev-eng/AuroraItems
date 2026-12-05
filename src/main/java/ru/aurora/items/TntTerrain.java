
package ru.aurora.items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import ru.aurora.items.TntLimits;
import ru.aurora.items.TntSettings;

final class TntTerrain {
    private static final Map<Integer, List<Offset>> OFFSETS = new HashMap<Integer, List<Offset>>();

    TntTerrain() {
    }

    private static List<Offset> offsets(int r) {
        return OFFSETS.computeIfAbsent(r, k -> {
            ArrayList<Offset> all = new ArrayList<Offset>();
            for (int x = -k.intValue(); x <= k; ++x) {
                for (int y = -k.intValue(); y <= k; ++y) {
                    for (int z = -k.intValue(); z <= k; ++z) {
                        all.add(new Offset(x, y, z, x * x + y * y + z * z));
                    }
                }
            }
            all.sort(Comparator.comparingInt(Offset::distance).thenComparingInt(Offset::x).thenComparingInt(Offset::y).thenComparingInt(Offset::z));
            return List.copyOf(all);
        });
    }

    static boolean inRange(Location center, Block b, double radius, TntSettings.Shape shape) {
        if (radius < 0.0) {
            return true;
        }
        double x = Math.abs((double)b.getX() + 0.5 - center.getX());
        double y = Math.abs((double)b.getY() + 0.5 - center.getY());
        double z = Math.abs((double)b.getZ() + 0.5 - center.getZ());
        return shape == TntSettings.Shape.CUBE ? Math.max(x, Math.max(y, z)) <= radius : x * x + y * y + z * z <= radius * radius;
    }

    static boolean waterAt(Location location) {
        Waterlogged w;
        BlockData blockData;
        Block b = location.getBlock();
        return b.getType() == Material.WATER || (blockData = b.getBlockData()) instanceof Waterlogged && (w = (Waterlogged)blockData).isWaterlogged();
    }

    static void filter(List<Block> list, Location center, TntSettings s) {
        list.removeIf(b -> !s.breakBlocks || !s.allows(b.getType()) || !TntTerrain.inRange(center, b, s.blockRadius, s.shape));
    }

    static int expand(List<Block> list, Location center, TntSettings s, TntLimits limits) {
        if (!s.breakBlocks || !s.addsListedCandidates() || s.materials.isEmpty() || !limits.forceEnabled() || limits.maxForcedBlocks() == 0) {
            return 0;
        }
        if (!s.forceInWater && TntTerrain.waterAt(center)) {
            return 0;
        }
        double radius = s.effectiveForceRadius(limits);
        if (radius <= 0.0) {
            return 0;
        }
        World world = Objects.requireNonNull(center.getWorld());
        HashSet<Block> present = new HashSet<Block>(list);
        int visited = 0;
        int added = 0;
        for (Offset d : TntTerrain.offsets((int)Math.ceil(radius) + 1)) {
            Block b;
            if (++visited > limits.maxScannedBlocks() || added >= limits.maxForcedBlocks()) break;
            int x = center.getBlockX() + d.x;
            int y = center.getBlockY() + d.y;
            int z = center.getBlockZ() + d.z;
            if (y < world.getMinHeight() || y >= world.getMaxHeight() || !world.isChunkLoaded(x >> 4, z >> 4) || !s.materials.contains((b = world.getBlockAt(x, y, z)).getType()) || !s.allows(b.getType()) || !TntTerrain.inRange(center, b, radius, s.shape) || !TntTerrain.inRange(center, b, s.blockRadius, s.shape) || !present.add(b)) continue;
            list.add(b);
            ++added;
        }
        return added;
    }

    private record Offset(int x, int y, int z, int distance) {
    }
}

