
package ru.aurora.items;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.SchematicFile;
import ru.aurora.items.StructureRules;

final class TemporaryStructures
implements Listener {
    private final AuroraItems plugin;
    private final Path folder;
    private final Path journal;
    private final LongSupplier clock;
    private final Map<UUID, Lease> leases = new LinkedHashMap<UUID, Lease>();
    private final Set<Pos> occupied = new HashSet<Pos>();
    private boolean blocked = false;
    private boolean restoring = false;
    private boolean enabled = false;

    private static ItemStack previewItem(Material material, Player player) {
        if (material.isItem()) {
            return new ItemStack(material);
        }
        if (material == Material.WATER) {
            return new ItemStack(Material.WATER_BUCKET);
        }
        if (material == Material.LAVA) {
            return new ItemStack(Material.LAVA_BUCKET);
        }
        return player.getInventory().getItemInMainHand().clone();
    }

    TemporaryStructures(AuroraItems plugin) {
        this(plugin, System::currentTimeMillis);
    }

    TemporaryStructures(AuroraItems plugin, LongSupplier clock) {
        this.plugin = plugin;
        this.clock = clock;
        this.folder = plugin.getDataFolder().toPath().resolve("schematics");
        this.journal = plugin.getDataFolder().toPath().resolve("structures-active.yml");
    }

    void enable() throws Exception {
        Files.createDirectories(this.folder, new FileAttribute[0]);
        if (!Files.exists(this.folder.resolve("cage.schem"), new LinkOption[0])) {
            try (InputStream in = this.plugin.getResource("schematics/cage.schem");){
                if (in != null) {
                    Files.copy(in, this.folder.resolve("cage.schem"), new CopyOption[0]);
                }
            }
        }
        if (Files.exists(this.journal, new LinkOption[0])) {
            if (Files.size(this.journal) > 0x1000000L) {
                throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0431\u043e\u043b\u044c\u0448\u043e\u0439 \u0436\u0443\u0440\u043d\u0430\u043b \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440");
            }
            YamlConfiguration y = new YamlConfiguration();
            y.load(this.journal.toFile());
            if (y.getInt("format-version") != 1 || y.contains("entries") && !y.isConfigurationSection("entries")) {
                throw new IOException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u0444\u043e\u0440\u043c\u0430\u0442 \u0436\u0443\u0440\u043d\u0430\u043b\u0430 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440");
            }
            ConfigurationSection entries = y.getConfigurationSection("entries");
            if (entries != null) {
                for (String id : entries.getKeys(false)) {
                    ArrayList<Change> changes = new ArrayList<Change>();
                    for (Map m : entries.getMapList(id + ".blocks")) {
                        Pos pos = new Pos(UUID.fromString(m.get("world").toString()), Integer.parseInt(m.get("x").toString()), Integer.parseInt(m.get("y").toString()), Integer.parseInt(m.get("z").toString()));
                        String before = m.get("before").toString();
                        String after = m.get("after").toString();
                        Bukkit.createBlockData((String)before);
                        Bukkit.createBlockData((String)after);
                        if (!this.occupied.add(pos)) {
                            throw new IOException("\u041f\u0435\u0440\u0435\u0441\u0435\u0447\u0435\u043d\u0438\u0435 \u0432 \u0436\u0443\u0440\u043d\u0430\u043b\u0435 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440");
                        }
                        changes.add(new Change(pos, before, after));
                        if (changes.size() <= 4096) continue;
                        throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u0431\u043b\u043e\u043a\u043e\u0432 \u0432 \u0436\u0443\u0440\u043d\u0430\u043b\u0435");
                    }
                    UUID uuid = UUID.fromString(id);
                    Lease recovered = new Lease(uuid, entries.getLong(id + ".wall-until", 0L), entries.getLong(id + ".restore-at", 0L), changes, entries.getBoolean(id + ".clear-volume", false), true);
                    recovered.cleared = entries.getBoolean(id + ".cleared", false);
                    this.leases.put(uuid, recovered);
                    if (this.leases.size() <= 32 && this.occupied.size() <= 16384) continue;
                    throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440/\u0431\u043b\u043e\u043a\u043e\u0432 \u0432 \u0436\u0443\u0440\u043d\u0430\u043b\u0435");
                }
            }
        }
        this.enabled = true;
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this.plugin);
        this.restoreDue(true);
        Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, () -> this.restoreDue(false), 1L, 1L);
    }

    void close() {
        if (this.enabled) {
            this.restoreDue(true);
        }
    }

    private static Pos pos(Block b) {
        return new Pos(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
    }

    private boolean protectedBlock(Block b) {
        return this.occupied.contains(TemporaryStructures.pos(b));
    }

    private static boolean safeMaterial(Material m) {
        String n = m.name();
        return m.isBlock() && !m.hasGravity() && (n.startsWith("WAXED_") || n.equals("IRON_BARS") || n.equals("CHAIN") || n.equals("GLASS") || n.equals("TINTED_GLASS") || n.endsWith("_STAINED_GLASS") || n.endsWith("_GLASS_PANE") || n.equals("GLASS_PANE") || n.endsWith("_FENCE") || n.endsWith("_WALL") || n.endsWith("_CONCRETE") || n.endsWith("_PLANKS") || n.endsWith("_BRICKS") || n.endsWith("_TERRACOTTA") || n.endsWith("_WOOL") || n.equals("DIRT") || n.equals("COARSE_DIRT") || n.equals("ROOTED_DIRT") || n.equals("GRASS_BLOCK") || n.equals("PODZOL") || n.equals("MYCELIUM") || n.equals("SANDSTONE") || n.equals("RED_SANDSTONE") || n.equals("ANDESITE") || n.equals("DIORITE") || n.equals("GRANITE") || n.equals("TUFF") || n.equals("CALCITE") || n.equals("NETHERRACK") || n.equals("END_STONE") || n.equals("TERRACOTTA") || n.equals("BRICKS") || n.equals("STONE") || n.equals("COBBLESTONE") || n.equals("DEEPSLATE") || n.equals("POLISHED_DEEPSLATE") || n.equals("OBSIDIAN") || n.equals("BEDROCK") || n.equals("IRON_BLOCK") || n.equals("GOLD_BLOCK") || n.equals("BARRIER"));
    }

    private static boolean clearable(Material material) {
        String n = material.name();
        return TemporaryStructures.safeMaterial(material) || n.endsWith("_SLAB") || n.endsWith("_STAIRS") || n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_LEAVES") || n.endsWith("_ORE") || Set.of("DIAMOND_BLOCK", "EMERALD_BLOCK", "NETHERITE_BLOCK", "COAL_BLOCK", "COPPER_BLOCK", "RAW_IRON_BLOCK", "RAW_COPPER_BLOCK", "RAW_GOLD_BLOCK", "AMETHYST_BLOCK", "SHORT_GRASS", "FERN", "DEAD_BUSH", "DANDELION", "POPPY", "SNOW").contains(n);
    }

    List<Change> prepare(Player player, String value) throws Exception {
        return this.prepare(player, player.getLocation(), value);
    }

    List<String> schematicNames() {
        try (Stream<Path> stream = Files.list(this.folder)) {
            return stream.filter(path -> Files.isRegularFile(path, new LinkOption[0]))
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.matches("[A-Za-z0-9_-]{1,80}\\.schem"))
                    .sorted()
                    .toList();
        } catch (IOException ex) {
            return List.of();
        }
    }

    void validateSelection(String value) throws Exception {
        Spec spec = Spec.parse(ActionVariables.sample(value));
        String name = value.trim().split("\\s+")[0];
        if (name.contains("[") || name.contains("{")) {
            return;
        }
        Path path = this.folder.resolve(spec.file());
        if (!Files.isRegularFile(path, new LinkOption[0]) || !path.toRealPath(new LinkOption[0]).startsWith(this.folder.toRealPath(new LinkOption[0]))) {
            throw new IOException("\u041d\u0435\u0442 \u0444\u0430\u0439\u043b\u0430 plugins/AuroraItems/schematics/" + spec.file());
        }
        SchematicFile.read(path);
    }

    List<Change> prepare(Player player, Location anchor, String value) throws Exception {
        Collection<Entity> entities;
        this.restoreDue(false);
        if (this.blocked) {
            throw new IOException("\u0416\u0443\u0440\u043d\u0430\u043b \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u044f \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d; \u043d\u043e\u0432\u044b\u0435 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b \u043e\u0442\u043a\u043b\u044e\u0447\u0435\u043d\u044b");
        }
        if (this.leases.size() >= 32) {
            throw new IOException("\u0414\u043e\u0441\u0442\u0438\u0433\u043d\u0443\u0442 \u043b\u0438\u043c\u0438\u0442 32 \u0430\u043a\u0442\u0438\u0432\u043d\u044b\u0445 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440");
        }
        Spec spec = Spec.parse(value);
        StructureRules rules = StructureRules.read((ConfigurationSection)this.plugin.getConfig());
        Path path = this.folder.resolve(spec.file());
        if (!Files.isRegularFile(path, new LinkOption[0]) || !path.toRealPath(new LinkOption[0]).startsWith(this.folder.toRealPath(new LinkOption[0]))) {
            throw new IOException("\u041d\u0435\u0442 \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e\u0433\u043e \u0444\u0430\u0439\u043b\u0430 schematics/" + spec.file());
        }
        SchematicFile.Shape shape = SchematicFile.read(path);
        TerrainMode terrain = TerrainMode.valueOf(spec.terrain().equals("DEFAULT") ? this.plugin.getConfig().getString("structures.terrain-mode", "KEEP") : spec.terrain());
        EntityMode entityMode = EntityMode.valueOf(spec.entities().equals("DEFAULT") ? this.plugin.getConfig().getString("structures.entity-mode", "PUSH_INSIDE") : spec.entities());
        boolean reversiblePvpCage = spec.file().equalsIgnoreCase("cage.schem") && terrain == TerrainMode.CLEAR_SAFE;
        Location at = anchor.clone();
        World world = Objects.requireNonNull(at.getWorld());
        int ox = at.getBlockX() - shape.width() / 2 + spec.dx();
        int oy = at.getBlockY() + spec.dy();
        int oz = at.getBlockZ() - shape.length() / 2 + spec.dz();
        HashMap<String, BlockData> palette = new HashMap<String, BlockData>();
        BoundingBox box = new BoundingBox((double)ox, (double)oy, (double)oz, (double)(ox + shape.width()), (double)(oy + shape.height()), (double)(oz + shape.length()));
        Prepared result = new Prepared(player, world, box);
        result.clearVolume = terrain == TerrainMode.CLEAR_SAFE;
        result.strictPlacement = this.plugin.getConfig().getBoolean("structures.always-place", true);
        if (result.strictPlacement) {
            entityMode = EntityMode.PUSH_INSIDE;
        }
        if ((entities = world.getNearbyEntities(box, e -> e instanceof LivingEntity || e instanceof Vehicle)).size() > 128) {
            throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0435\u0439 \u0440\u044f\u0434\u043e\u043c: \u043f\u0440\u0435\u0434\u0435\u043b 128");
        }
        for (int y = 0; y < shape.height(); ++y) {
            for (int z = 0; z < shape.length(); ++z) {
                for (int x = 0; x < shape.width(); ++x) {
                    Waterlogged wet;
                    boolean keep;
                    Waterlogged wet2;
                    String state = shape.blocks()[(y * shape.length() + z) * shape.width() + x];
                    BlockData data = palette.computeIfAbsent(state, Bukkit::createBlockData);
                    if (data.getMaterial().isAir() && terrain != TerrainMode.CLEAR_SAFE) continue;
                    if (!rules.unrestricted() && rules.denyWaterlogged() && data instanceof Waterlogged && (wet2 = (Waterlogged)data).isWaterlogged()) {
                        throw new IOException("\u0412 \u0441\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0435 \u0435\u0441\u0442\u044c waterlogged-\u0431\u043b\u043e\u043a\u0438");
                    }
                    if (!rules.unrestricted() && !data.getMaterial().isAir()) {
                        Material material = data.getMaterial();
                        if (rules.blocked().contains(material)) {
                            throw new IOException("\u0411\u043b\u043e\u043a \u0441\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0438 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d \u0432 blocked-materials: " + String.valueOf(material));
                        }
                        if (rules.denyLiquids() && (material == Material.WATER || material == Material.LAVA)) {
                            throw new IOException("\u0416\u0438\u0434\u043a\u043e\u0441\u0442\u0438 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u044b \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-liquids");
                        }
                        if (rules.denyGravity() && material.hasGravity()) {
                            throw new IOException("\u041f\u0430\u0434\u0430\u044e\u0449\u0438\u0435 \u0431\u043b\u043e\u043a\u0438 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u044b \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-gravity");
                        }
                        if (rules.schematicMaterials() && !TemporaryStructures.safeMaterial(material) && !rules.allowed().contains(material)) {
                            throw new IOException("\u041d\u0435\u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u0435\u043c\u044b\u0439 \u0431\u043b\u043e\u043a \u0441\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0438: " + String.valueOf(material) + " (check-schematic-materials)");
                        }
                    }
                    int bx = ox + x;
                    int by = oy + y;
                    int bz = oz + z;
                    if (by < world.getMinHeight() || by >= world.getMaxHeight()) {
                        throw new IOException("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u0432\u044b\u0445\u043e\u0434\u0438\u0442 \u0437\u0430 \u0432\u044b\u0441\u043e\u0442\u0443 \u043c\u0438\u0440\u0430");
                    }
                    Location center = new Location(world, (double)bx + 0.5, (double)by + 0.5, (double)bz + 0.5);
                    if (!world.getWorldBorder().isInside(center)) {
                        throw new IOException("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u0432\u044b\u0445\u043e\u0434\u0438\u0442 \u0437\u0430 \u0433\u0440\u0430\u043d\u0438\u0446\u0443 \u043c\u0438\u0440\u0430");
                    }
                    Block b = world.getBlockAt(bx, by, bz);
                    if (this.protectedBlock(b)) {
                        throw new IOException("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b \u043f\u0435\u0440\u0435\u0441\u0435\u043a\u0430\u044e\u0442\u0441\u044f");
                    }
                    boolean bl = keep = terrain == TerrainMode.KEEP && !b.getType().isAir();
                    if (b.getState() instanceof TileState) {
                        if (!keep && rules.blockEntities().equals("REJECT")) {
                            throw new IOException("\u0411\u043b\u043e\u043a-\u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c \u043c\u0438\u0440\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d: " + String.valueOf(b.getType()) + " (block-entities: REJECT)");
                        }
                        ++result.preservedBlockEntities;
                        continue;
                    }
                    if (!keep && !rules.unrestricted()) {
                        BlockData blockData;
                        Material material = b.getType();
                        if (rules.blocked().contains(material)) {
                            throw new IOException("\u0411\u043b\u043e\u043a \u043c\u0438\u0440\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d \u0432 blocked-materials: " + String.valueOf(material));
                        }
                        if (rules.denyBedrock() && material == Material.BEDROCK) {
                            throw new IOException("\u0417\u0430\u043c\u0435\u043d\u0430 \u0431\u0435\u0434\u0440\u043e\u043a\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u0430 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-bedrock");
                        }
                        if (rules.denyBarrier() && material == Material.BARRIER) {
                            throw new IOException("\u0417\u0430\u043c\u0435\u043d\u0430 \u0431\u0430\u0440\u044c\u0435\u0440\u043e\u0432 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u0430 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-barrier");
                        }
                        if (rules.denyLiquids() && b.isLiquid()) {
                            throw new IOException("\u0416\u0438\u0434\u043a\u043e\u0441\u0442\u0438 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u044b \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-liquids");
                        }
                        if (rules.denyGravity() && material.hasGravity()) {
                            throw new IOException("\u041f\u0430\u0434\u0430\u044e\u0449\u0438\u0435 \u0431\u043b\u043e\u043a\u0438 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u044b \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-gravity");
                        }
                        if (rules.denyWaterlogged() && (blockData = b.getBlockData()) instanceof Waterlogged && (wet = (Waterlogged)blockData).isWaterlogged()) {
                            throw new IOException("Waterlogged-\u0431\u043b\u043e\u043a \u043c\u0438\u0440\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u043e\u0439 deny-waterlogged");
                        }
                        if (!material.isAir() && rules.worldMaterials() && !(terrain != TerrainMode.CLEAR_SAFE ? TemporaryStructures.safeMaterial(material) : TemporaryStructures.clearable(material)) && !rules.allowed().contains(material)) {
                            throw new IOException("\u041d\u0435\u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u0430\u044f \u0437\u0430\u043c\u0435\u043d\u0430 \u0431\u043b\u043e\u043a\u0430: " + String.valueOf(material) + " (check-world-materials)");
                        }
                    }
                    BoundingBox cell = new BoundingBox((double)bx, (double)by, (double)bz, (double)(bx + 1), (double)(by + 1), (double)(bz + 1));
                    Iterator<Entity> entityIterator = entities.iterator();
                    while (entityIterator.hasNext()) {
                        Entity e2 = entityIterator.next();
                        if (keep || data.getMaterial().isAir() || entityMode != EntityMode.DENY || !e2.getBoundingBox().overlaps(cell)) continue;
                        throw new IOException("\u0421\u0442\u0435\u043d\u0430 \u043f\u0435\u0440\u0435\u0441\u0435\u043a\u0430\u0435\u0442 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c (\u0440\u0435\u0436\u0438\u043c DENY)");
                    }
                    int radius = Bukkit.getSpawnRadius();
                    Location spawn = world.getSpawnLocation();
                    if (world.getEnvironment() == World.Environment.NORMAL && radius > 0 && !player.isOp() && Math.max(Math.abs(bx - spawn.getBlockX()), Math.abs(bz - spawn.getBlockZ())) <= radius) {
                        throw new IOException("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u043f\u043e\u043f\u0430\u0434\u0430\u0435\u0442 \u0432 \u0437\u0430\u0449\u0438\u0442\u0443 \u0441\u043f\u0430\u0432\u043d\u0430");
                    }
                    if (terrain == TerrainMode.CLEAR_SAFE && !b.getType().isAir() && !b.getBlockData().getAsString().equals(data.getAsString())) {
                        PreviewBreakEvent breaking = new PreviewBreakEvent(b, player);
                        Bukkit.getPluginManager().callEvent((Event)breaking);
                        if (breaking.isCancelled() && !reversiblePvpCage) {
                            throw new IOException("\u0420\u0430\u0441\u0447\u0438\u0441\u0442\u043a\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u0430 \u0437\u0430\u0449\u0438\u0442\u043e\u0439 \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u0438");
                        }
                    }
                    if (!data.getMaterial().isAir()) {
                        PreviewPlaceEvent event = new PreviewPlaceEvent(b, player, data);
                        Bukkit.getPluginManager().callEvent((Event)event);
                        if ((event.isCancelled() || !event.canBuild()) && !reversiblePvpCage) {
                            throw new IOException("\u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u0430 \u0437\u0430\u0449\u0438\u0442\u043e\u0439 \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u0438");
                        }
                    }
                    String before = b.getBlockData().getAsString();
                    result.add(new Change(TemporaryStructures.pos(b), before, keep ? before : data.getAsString()));
                }
            }
        }
        Map<Pos, BlockData> future = TemporaryStructures.projected(result);
        HashSet<Pos> skip = new HashSet<Pos>();
        for (Entity entity : entities) {
            Location destination;
            if (result.stream().noneMatch(c -> TemporaryStructures.addsSolid(c) && TemporaryStructures.cell(c.pos).overlaps(entity.getBoundingBox()))) continue;
            Location location = destination = entityMode == EntityMode.PUSH_INSIDE ? this.findInside(entity, result.bounds, world, future) : null;
            if (destination != null) {
                result.moves.add(new Relocation(entity, destination));
                continue;
            }
            if (result.strictPlacement) continue;
            for (Change c2 : result) {
                if (!TemporaryStructures.addsSolid(c2) || !TemporaryStructures.cell(c2.pos).overlaps(entity.getBoundingBox())) continue;
                skip.add(c2.pos);
            }
        }
        result.removeIf(c -> skip.contains(c.pos));
        if (result.isEmpty()) {
            throw new IOException("\u041d\u0435\u0442 \u0441\u0432\u043e\u0431\u043e\u0434\u043d\u043e\u0433\u043e \u043c\u0435\u0441\u0442\u0430 \u0434\u043b\u044f \u043d\u043e\u0432\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432; \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0430\u044f \u043f\u043e\u0432\u0435\u0440\u0445\u043d\u043e\u0441\u0442\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430");
        }
        if (this.occupied.size() + result.size() > 16384) {
            throw new IOException("\u0414\u043e\u0441\u0442\u0438\u0433\u043d\u0443\u0442 \u043e\u0431\u0449\u0438\u0439 \u043b\u0438\u043c\u0438\u0442 16384 \u0432\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432");
        }
        return result;
    }

    private static boolean addsSolid(Change c) {
        return !c.before.equals(c.after) && !c.after.equals("minecraft:air") && !c.after.equals("minecraft:cave_air") && !c.after.equals("minecraft:void_air");
    }

    private static Map<Pos, BlockData> projected(List<Change> changes) {
        HashMap<Pos, BlockData> result = new HashMap<Pos, BlockData>();
        HashMap<String, BlockData> cache = new HashMap<String, BlockData>();
        for (Change c : changes) {
            result.put(c.pos, cache.computeIfAbsent(c.after, Bukkit::createBlockData));
        }
        return result;
    }

    static BoundingBox cell(Pos p) {
        return new BoundingBox((double)p.x, (double)p.y, (double)p.z, (double)(p.x + 1), (double)(p.y + 1), (double)(p.z + 1));
    }

    private Location findInside(Entity entity, BoundingBox bounds, World world, Map<Pos, BlockData> future) {
        Location old = entity.getLocation();
        BoundingBox original = entity.getBoundingBox();
        Location best = null;
        double distance = Double.MAX_VALUE;
        int y = (int)Math.floor(bounds.getMinY());
        while ((double)y < bounds.getMaxY()) {
            int z = (int)Math.floor(bounds.getMinZ());
            while ((double)z < bounds.getMaxZ()) {
                int x = (int)Math.floor(bounds.getMinX());
                while ((double)x < bounds.getMaxX()) {
                    Block below;
                    BlockData support;
                    BoundingBox moved;
                    Location candidate = new Location(world, (double)x + 0.5, (double)y, (double)z + 0.5, old.getYaw(), old.getPitch());
                    double score = candidate.distanceSquared(old);
                    if (!(score >= distance) && bounds.contains(moved = original.clone().shift(candidate.toVector().subtract(old.toVector()))) && this.free(moved, world, future) && ((support = future.get(TemporaryStructures.pos(below = world.getBlockAt(x, y - 1, z)))) == null ? below.getType() : support.getMaterial()).isSolid()) {
                        best = candidate;
                        distance = score;
                    }
                    ++x;
                }
                ++z;
            }
            ++y;
        }
        return best;
    }

    private boolean free(BoundingBox box, World world, Map<Pos, BlockData> future) {
        int x = (int)Math.floor(box.getMinX() + 1.0E-5);
        while ((double)x < Math.ceil(box.getMaxX() - 1.0E-5)) {
            int y = (int)Math.floor(box.getMinY() + 1.0E-5);
            while ((double)y < Math.ceil(box.getMaxY() - 1.0E-5)) {
                int z = (int)Math.floor(box.getMinZ() + 1.0E-5);
                while ((double)z < Math.ceil(box.getMaxZ() - 1.0E-5)) {
                    Block block = world.getBlockAt(x, y, z);
                    Material type = block.getType();
                    BlockData projected = future.get(TemporaryStructures.pos(block));
                    if (projected != null ? !projected.getMaterial().isAir() : !block.isPassable() || type == Material.LAVA || type == Material.FIRE || type == Material.SOUL_FIRE || type == Material.POWDER_SNOW) {
                        return false;
                    }
                    ++z;
                }
                ++y;
            }
            ++x;
        }
        return true;
    }

    private void checkUnchanged(List<Change> changes) throws IOException {
        if (this.blocked || this.leases.size() >= 32 || this.occupied.size() + changes.size() > 16384) {
            throw new IOException("\u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440 \u0432\u0440\u0435\u043c\u0435\u043d\u043d\u043e \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430");
        }
        for (Change c : changes) {
            World w = Bukkit.getWorld((UUID)c.pos.world);
            if (w != null && !this.occupied.contains(c.pos) && w.getBlockAt(c.pos.x, c.pos.y, c.pos.z).getBlockData().getAsString().equals(c.before)) continue;
            throw new IOException("\u041c\u0435\u0441\u0442\u043e \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0438 \u0438\u0437\u043c\u0435\u043d\u0438\u043b\u043e\u0441\u044c");
        }
    }

    void placeBatch(List<Pending> plans, long cooldownUntil) throws Exception {
        if (this.leases.size() + plans.size() > 32) {
            throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440 \u0434\u043b\u044f \u0432\u0441\u0435\u0445 \u0446\u0435\u043b\u0435\u0439");
        }
        HashSet<Pos> batch = new HashSet<Pos>();
        for (Pending pending : plans) {
            this.checkUnchanged(pending.changes);
            for (Change c : pending.changes) {
                if (batch.add(c.pos)) continue;
                throw new IOException("\u0421\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0438 \u0446\u0435\u043b\u0435\u0439 \u043f\u0435\u0440\u0435\u0441\u0435\u043a\u0430\u044e\u0442\u0441\u044f; \u0443\u0432\u0435\u043b\u0438\u0447\u044c\u0442\u0435 \u0440\u0430\u0441\u0441\u0442\u043e\u044f\u043d\u0438\u0435 \u043c\u0435\u0436\u0434\u0443 \u0446\u0435\u043b\u044f\u043c\u0438");
            }
        }
        if (this.occupied.size() + batch.size() > 16384) {
            throw new IOException("\u041e\u0431\u0449\u0438\u0439 \u043e\u0431\u044a\u0451\u043c \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440 \u043f\u0440\u0435\u0432\u044b\u0448\u0430\u0435\u0442 16384 \u043a\u043b\u0435\u0442\u043a\u0438");
        }
        HashSet<UUID> previous = new HashSet<UUID>(this.leases.keySet());
        try {
            for (Pending plan : plans) {
                this.place(plan.value, plan.changes, cooldownUntil);
            }
        }
        catch (Exception exception) {
            for (Lease lease : this.leases.values()) {
                if (previous.contains(lease.id)) continue;
                lease.recovering = true;
            }
            this.restoreDue(false);
            throw exception;
        }
    }

    void place(String value, List<Change> prepared) throws Exception {
        this.place(value, prepared, 0L);
    }

    void place(String value, List<Change> prepared, long cooldownUntil) throws Exception {
        ArrayList<Change> changes = new ArrayList<>(prepared);
        LinkedHashMap<Entity, Location> moved = new LinkedHashMap<>();
        Lease lease = null;
        try {
            this.checkUnchanged(changes);
            if (prepared instanceof Prepared plan) {
                Map<Pos, BlockData> future = TemporaryStructures.projected(changes);
                for (Relocation move : plan.moves) {
                    Entity entity = move.entity;
                    if (!entity.isValid() || !entity.getWorld().equals(plan.world)) {
                        continue;
                    }
                    Location old = entity.getLocation();
                    BoundingBox destination = entity.getBoundingBox().clone()
                            .shift(move.destination.toVector().subtract(old.toVector()));
                    if (!this.free(destination, plan.world, future)
                            || !entity.teleport(move.destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
                        continue;
                    }
                    moved.put(entity, old);
                }
                Collection<Entity> entities = plan.world.getNearbyEntities(
                        plan.bounds, entity -> entity instanceof LivingEntity || entity instanceof Vehicle);
                int before = changes.size();
                if (!plan.strictPlacement) {
                    changes.removeIf(change -> overlapsPlacementEntity(entities, change));
                }
                if (changes.size() != before) {
                    AuroraItems.tell((CommandSender)plan.actor, "&e\u041f\u0440\u043e\u043f\u0443\u0449\u0435\u043d\u043e \u0431\u043b\u043e\u043a\u043e\u0432: " + (before - changes.size()) + ". \u0421\u0443\u0449\u043d\u043e\u0441\u0442\u044c \u043d\u0435\u043b\u044c\u0437\u044f \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e \u0441\u0434\u0432\u0438\u043d\u0443\u0442\u044c \u0432\u043d\u0443\u0442\u0440\u044c.");
                }
                if (plan.strictPlacement && changes.stream().anyMatch(change -> overlapsPlacementEntity(entities, change))) {
                    AuroraItems.tell((CommandSender)plan.actor, "&e\u0421\u0442\u0435\u043d\u044b \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u044b \u0431\u0435\u0437 \u043f\u0440\u043e\u043f\u0443\u0441\u043a\u043e\u0432. \u0421\u0443\u0449\u043d\u043e\u0441\u0442\u044c \u0431\u0435\u0437 \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e\u0433\u043e \u0441\u0434\u0432\u0438\u0433\u0430 \u043c\u043e\u0436\u0435\u0442 \u043e\u043a\u0430\u0437\u0430\u0442\u044c\u0441\u044f \u0432\u043d\u0443\u0442\u0440\u0438 \u0431\u043b\u043e\u043a\u0430.");
                }
                if (changes.isEmpty()) {
                    throw new IOException("\u0412\u0441\u0435 \u043d\u043e\u0432\u044b\u0435 \u0431\u043b\u043e\u043a\u0438 \u0437\u0430\u043d\u044f\u0442\u044b \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044f\u043c\u0438");
                }
            }
            this.checkUnchanged(changes);
            UUID id = UUID.randomUUID();
            long wallUntil = this.clock.getAsLong()
                    + (long)(Spec.parse(value).seconds() * 1000.0);
            boolean clearVolume = prepared instanceof Prepared plan && plan.clearVolume;
            lease = new Lease(id, wallUntil, cooldownUntil, List.copyOf(changes), clearVolume, false);
            this.leases.put(id, lease);
            for (Change c : changes) {
                this.occupied.add(c.pos);
            }
            try {
                this.persist();
            }
            catch (IOException ex) {
                this.leases.remove(id);
                for (Change c : changes) {
                    this.occupied.remove(c.pos);
                }
                lease = null;
                throw ex;
            }
            for (Change c : changes) {
                World world = Objects.requireNonNull(Bukkit.getWorld(c.pos.world));
                world.addPluginChunkTicket(c.pos.x >> 4, c.pos.z >> 4, (Plugin)this.plugin);
                if (c.before.equals(c.after)) continue;
                world.getBlockAt(c.pos.x, c.pos.y, c.pos.z)
                        .setBlockData(Bukkit.createBlockData(c.after), false);
            }
            if (prepared instanceof Prepared plan) {
                if (plan.preservedBlockEntities > 0) {
                    AuroraItems.tell((CommandSender)plan.actor, "&e\u0421\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u043e \u043d\u0430 \u043c\u0435\u0441\u0442\u0435 \u043a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440\u043e\u0432/\u0431\u043b\u043e\u043a-\u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0435\u0439: " + plan.preservedBlockEntities + ". \u042d\u0442\u0438 \u043a\u043b\u0435\u0442\u043a\u0438 \u043d\u0435 \u0438\u0437\u043c\u0435\u043d\u044f\u044e\u0442\u0441\u044f \u0438 \u043d\u0435 \u043e\u0442\u043a\u0430\u0442\u044b\u0432\u0430\u044e\u0442\u0441\u044f.");
                }
            }
        }
        catch (Exception ex) {
            if (lease != null) {
                lease.recovering = true;
                this.restoreDue(false);
            }
            for (Map.Entry<Entity, Location> e : moved.entrySet()) {
                try {
                    e.getKey().teleport(e.getValue(), PlayerTeleportEvent.TeleportCause.PLUGIN);
                } catch (Exception ignored) {
                    // Preserve the original failure while attempting to restore the entity.
                }
            }
            throw ex;
        }
    }

    private void persist() throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        y.set("format-version", (Object)1);
        for (Lease lease : this.leases.values()) {
            ArrayList<Map<String, Object>> blocks = new ArrayList<>();
            for (Change c : lease.changes) {
                blocks.add(Map.of("world", c.pos.world.toString(), "x", c.pos.x, "y", c.pos.y, "z", c.pos.z, "before", c.before, "after", c.after));
            }
            String root = "entries." + String.valueOf(lease.id) + ".";
            y.set(root + "blocks", blocks);
            y.set(root + "wall-until", (Object)lease.until);
            y.set(root + "restore-at", (Object)lease.restoreAt);
            y.set(root + "cleared", (Object)lease.cleared);
            y.set(root + "clear-volume", (Object)lease.clearVolume);
        }
        Path tmp = this.journal.resolveSibling(String.valueOf(this.journal.getFileName()) + ".tmp");
        y.save(tmp.toFile());
        try {
            Files.move(tmp, this.journal, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (AtomicMoveNotSupportedException ex) {
            Files.move(tmp, this.journal, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    
    private void restoreDue(boolean all) {
        if (this.restoring) {
            return;
        }
        this.restoring = true;
        try {
            long now = this.clock.getAsLong();
            StructureRules rules = StructureRules.read((ConfigurationSection)this.plugin.getConfig());
            LinkedHashMap<UUID, Lease> previous = new LinkedHashMap<UUID, Lease>(this.leases);
        LinkedHashMap<UUID, ArrayList<Change>> snapshots = new LinkedHashMap<UUID, ArrayList<Change>>();
            for (Lease lease : this.leases.values()) {
                snapshots.put(lease.id, new ArrayList<Change>(lease.changes));
            }
            ArrayList<Change> released = new ArrayList<Change>();
            Iterator<Lease> iterator = this.leases.values().iterator();
            while (iterator.hasNext()) {
                Lease lease = iterator.next();
                if (!all && !lease.recovering && now < lease.until) continue;
                lease.recovering = true;
                HashMap<UUID, Collection<Entity>> nearby = new HashMap<>();
                Iterator<Change> cells = lease.changes.iterator();
                while (cells.hasNext()) {
                    Change c = cells.next();
                    World world = Bukkit.getWorld((UUID)c.pos.world);
                    if (world == null) continue;
                    try {
                        boolean expected;
                        Block b = world.getBlockAt(c.pos.x, c.pos.y, c.pos.z);
                        String current = b.getBlockData().getAsString();
                        boolean hadGap = lease.restoreAt > lease.until;
                        boolean changedByUs = !c.before.equals(c.after) || lease.clearVolume && hadGap;
                        boolean bl = expected = current.equals(c.after) || hadGap && b.getType().isAir();
                        if (!current.equals(c.before) && (rules.forceRestore() || changedByUs && expected)) {
                            Collection<Entity> entities;
                            BlockData original = Bukkit.createBlockData((String)c.before);
                            if (rules.waitForEntities() && original.getMaterial().isSolid() && (entities = nearby.computeIfAbsent(c.pos.world, key -> {
                                List<Change> same = snapshots.get(lease.id).stream()
                                        .filter(change -> change.pos.world.equals(key)).toList();
                                int minX = same.stream().mapToInt(v -> v.pos.x).min().orElse(c.pos.x);
                                int maxX = same.stream().mapToInt(v -> v.pos.x).max().orElse(c.pos.x);
                                int minY = same.stream().mapToInt(v -> v.pos.y).min().orElse(c.pos.y);
                                int maxY = same.stream().mapToInt(v -> v.pos.y).max().orElse(c.pos.y);
                                int minZ = same.stream().mapToInt(v -> v.pos.z).min().orElse(c.pos.z);
                                int maxZ = same.stream().mapToInt(v -> v.pos.z).max().orElse(c.pos.z);
                                return world.getNearbyEntities(new BoundingBox((double)minX, (double)minY, (double)minZ, (double)(maxX + 1), (double)(maxY + 1), (double)(maxZ + 1)), e -> (e instanceof LivingEntity || e instanceof Vehicle) && e.isValid());
                            })).stream().anyMatch(e -> e.getBoundingBox().overlaps(TemporaryStructures.cell(c.pos)))) continue;
                            b.setBlockData(original, false);
                            if (!b.getBlockData().getAsString().equals(original.getAsString())) continue;
                        }
                        cells.remove();
                        released.add(c);
                    }
                    catch (Exception ex) {
                        this.plugin.getLogger().log(Level.SEVERE, "\u041e\u0448\u0438\u0431\u043a\u0430 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u044f \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b " + String.valueOf(lease.id), ex);
                    }
                }
                if (!lease.changes.isEmpty()) continue;
                iterator.remove();
            }
            if (!released.isEmpty() || this.blocked) {
                try {
                    this.persist();
                    this.blocked = false;
                    for (Change c : released) {
                        this.occupied.remove(c.pos);
                    }
                    this.releaseTickets(new Lease(UUID.randomUUID(), 0L, 0L, released, false, false));
                }
                catch (IOException ex) {
                    this.leases.clear();
                    this.leases.putAll(previous);
                    for (Lease lease : this.leases.values()) {
                        lease.changes.clear();
                        lease.changes.addAll((Collection)snapshots.get(lease.id));
                    }
                    this.blocked = true;
                    this.plugin.getLogger().log(Level.SEVERE, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0436\u0443\u0440\u043d\u0430\u043b \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440; \u043d\u043e\u0432\u044b\u0435 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0438 \u0437\u0430\u0431\u043b\u043e\u043a\u0438\u0440\u043e\u0432\u0430\u043d\u044b", ex);
                }
            }
        }
        finally {
            this.restoring = false;
        }
    }

    private void releaseTickets(Lease finished) {
        HashSet<String> seen = new HashSet<>();
        for (Change c : finished.changes) {
            String key = String.valueOf(c.pos.world) + ":" + (c.pos.x >> 4) + ":" + (c.pos.z >> 4);
            if (!seen.add(key)) continue;
            boolean needed = this.occupied.stream().anyMatch(p -> p.world.equals(c.pos.world) && p.x >> 4 == c.pos.x >> 4 && p.z >> 4 == c.pos.z >> 4);
            World w = Bukkit.getWorld((UUID)c.pos.world);
            if (needed || w == null) continue;
            w.removePluginChunkTicket(c.pos.x >> 4, c.pos.z >> 4, (Plugin)this.plugin);
        }
    }

    @EventHandler
    public void worldLoad(WorldLoadEvent e) {
        this.restoreDue(false);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void breakBlock(BlockBreakEvent e) {
        if (this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void placeBlock(BlockPlaceEvent e) {
        if (this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void physics(BlockPhysicsEvent e) {
        if (!this.restoring && this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void flow(BlockFromToEvent e) {
        if (this.protectedBlock(e.getBlock()) || this.protectedBlock(e.getToBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void burn(BlockBurnEvent e) {
        if (this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void fade(BlockFadeEvent e) {
        if (this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void entityChange(EntityChangeBlockEvent e) {
        if (this.protectedBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void entityExplosion(EntityExplodeEvent e) {
        e.blockList().removeIf(this::protectedBlock);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void blockExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(this::protectedBlock);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void extend(BlockPistonExtendEvent e) {
        if (this.protectedBlock(e.getBlock()) || e.getBlocks().stream().anyMatch(b -> this.protectedBlock((Block)b) || this.protectedBlock(b.getRelative(e.getDirection())))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void retract(BlockPistonRetractEvent e) {
        if (this.protectedBlock(e.getBlock()) || e.getBlocks().stream().anyMatch(b -> this.protectedBlock((Block)b) || this.protectedBlock(b.getRelative(e.getDirection())))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent e) {
        if (e.getClickedBlock() != null && this.protectedBlock(e.getClickedBlock())) {
            e.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    private static boolean overlapsPlacementEntity(Collection<Entity> entities, Change c) {
        return TemporaryStructures.addsSolid(c) && entities.stream().anyMatch(e -> e.getBoundingBox().overlaps(TemporaryStructures.cell(c.pos)));
    }

    private static boolean isPlacementEntity(Entity e) {
        return e instanceof LivingEntity || e instanceof Vehicle;
    }

    record Pos(UUID world, int x, int y, int z) {
    }

    record Change(Pos pos, String before, String after) {
    }

    static final class Lease {
        final UUID id;
        final long until;
        final long restoreAt;
        final List<Change> changes;
        final boolean clearVolume;
        boolean cleared;
        boolean recovering;

        Lease(UUID id, long until, long restoreAt, List<Change> changes, boolean clearVolume, boolean recovering) {
            this.id = id;
            this.until = until;
            this.restoreAt = Math.max(until, restoreAt);
            this.changes = new ArrayList<Change>(changes);
            this.clearVolume = clearVolume;
            this.recovering = recovering;
        }
    }

    record Spec(String file, double seconds, int dx, int dy, int dz, String terrain, String entities) {
        String line() {
            return this.file + " " + ActionVariables.n(this.seconds) + " " + this.dx + " " + this.dy + " " + this.dz + " " + this.terrain + " " + this.entities;
        }

        static Spec parse(String value) {
            String entities;
            String[] p = value.trim().split("\\s+");
            if (p.length != 2 && p.length != 5 && p.length != 7) {
                throw new IllegalArgumentException("\u0424\u043e\u0440\u043c\u0430\u0442: cage.schem 15 [dx dy dz [KEEP PUSH_INSIDE]]");
            }
            if (!p[0].matches("[A-Za-z0-9_-]{1,80}\\.schem")) {
                throw new IllegalArgumentException("\u041d\u0443\u0436\u043d\u043e \u0438\u043c\u044f .schem \u0431\u0435\u0437 \u043f\u0443\u0442\u0438");
            }
            double secs = Extras.decimal(p[1], 0.05, 3600.0);
            String terrain = p.length == 7 ? p[5].toUpperCase(Locale.ROOT) : "DEFAULT";
            String string = entities = p.length == 7 ? p[6].toUpperCase(Locale.ROOT) : "DEFAULT";
            if (!terrain.equals("DEFAULT")) {
                TerrainMode.valueOf(terrain);
            }
            if (!entities.equals("DEFAULT")) {
                EntityMode.valueOf(entities);
            }
            return new Spec(p[0], secs, p.length >= 5 ? Extras.integer(p[2], -32, 32) : 0, p.length >= 5 ? Extras.integer(p[3], -32, 32) : 0, p.length >= 5 ? Extras.integer(p[4], -32, 32) : 0, terrain, entities);
        }
    }

    static enum TerrainMode {
        KEEP,
        REPLACE_SAFE,
        CLEAR_SAFE;

    }

    static enum EntityMode {
        PUSH_INSIDE,
        SKIP,
        DENY;

    }

    static final class Prepared
    extends ArrayList<Change> {
        boolean clearVolume = false;
        boolean strictPlacement = false;
        int preservedBlockEntities = 0;
        final List<Relocation> moves = new ArrayList<Relocation>();
        final Player actor;
        final BoundingBox bounds;
        final World world;

        Prepared(Player actor, World world, BoundingBox bounds) {
            this.actor = actor;
            this.world = world;
            this.bounds = bounds;
        }
    }

    static final class PreviewBreakEvent
    extends BlockBreakEvent {
        PreviewBreakEvent(Block block, Player player) {
            super(block, player);
            this.setDropItems(false);
            this.setExpToDrop(0);
        }
    }

    static final class PreviewPlaceEvent
    extends BlockPlaceEvent {
        PreviewPlaceEvent(Block b, Player p, BlockData data) {
            super(b, b.getState(), b.getRelative(BlockFace.DOWN), TemporaryStructures.previewItem(data.getMaterial(), p), p, true, EquipmentSlot.HAND);
        }
    }

    record Relocation(Entity entity, Location destination) {
    }

    record Pending(String value, List<Change> changes) {
    }
}

