
package ru.aurora.items;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

record StructureRules(boolean unrestricted, boolean schematicMaterials, boolean worldMaterials, boolean denyLiquids, boolean denyGravity, boolean denyWaterlogged, boolean denyBedrock, boolean denyBarrier, String blockEntities, Set<Material> allowed, Set<Material> blocked, boolean forceRestore, boolean waitForEntities) {
    static final String ROOT = "structures.restrictions.";

    static StructureRules read(ConfigurationSection c) {
        StructureRules.flag(c, "structures.restoration.after-cooldown", true);
        StructureRules.flag(c, "structures.always-place", true);
        boolean schema = StructureRules.flag(c, "structures.restrictions.check-schematic-materials", false);
        boolean world = StructureRules.flag(c, "structures.restrictions.check-world-materials", false);
        boolean liquids = StructureRules.flag(c, "structures.restrictions.deny-liquids", true);
        boolean gravity = StructureRules.flag(c, "structures.restrictions.deny-gravity", true);
        boolean waterlogged = StructureRules.flag(c, "structures.restrictions.deny-waterlogged", true);
        boolean bedrock = StructureRules.flag(c, "structures.restrictions.deny-bedrock", true);
        boolean barrier = StructureRules.flag(c, "structures.restrictions.deny-barrier", true);
        String mode = c.getString("structures.restrictions.block-entities", "PRESERVE");
        if (!Set.of("PRESERVE", "REJECT").contains(mode)) {
            throw new IllegalArgumentException("structures.restrictions.block-entities: PRESERVE \u0438\u043b\u0438 REJECT");
        }
        return new StructureRules(StructureRules.flag(c, "structures.restrictions.unrestricted-materials", true), schema, world, liquids, gravity, waterlogged, bedrock, barrier, mode, StructureRules.materials(c, "allowed-materials"), StructureRules.materials(c, "blocked-materials"), StructureRules.flag(c, "structures.restoration.force", true), StructureRules.flag(c, "structures.restoration.wait-for-entities", true));
    }

    private static boolean flag(ConfigurationSection c, String key, boolean fallback) {
        if (c.contains(key) && !(c.get(key) instanceof Boolean)) {
            throw new IllegalArgumentException(key + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c true/false");
        }
        return c.getBoolean(key, fallback);
    }

    private static Set<Material> materials(ConfigurationSection c, String key) {
        String path = ROOT + key;
        Object value = c.get(path);
        if (value == null) {
            return Set.of();
        }
        if (!(value instanceof List)) {
            throw new IllegalArgumentException(path + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u043f\u0438\u0441\u043a\u043e\u043c \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u043e\u0432");
        }
        List list = (List)value;
        EnumSet<Material> result = EnumSet.noneOf(Material.class);
        for (Object entry : list) {
            if (!(entry instanceof String)) {
                throw new IllegalArgumentException(path + ": \u043d\u0443\u0436\u043d\u044b \u0441\u0442\u0440\u043e\u043a\u043e\u0432\u044b\u0435 \u0438\u043c\u0435\u043d\u0430 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u043e\u0432");
            }
            String name = (String)entry;
            Material material = Material.matchMaterial((String)name);
            if (material == null || !material.isBlock() || material.isAir()) {
                throw new IllegalArgumentException(path + ": \u043d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0431\u043b\u043e\u043a " + name);
            }
            result.add(material);
        }
        return Set.copyOf(result);
    }
}

