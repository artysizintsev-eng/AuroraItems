
package ru.aurora.items;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.CombatFeatures;
import ru.aurora.items.CombatOptions;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.Extras;
import ru.aurora.items.HeadTexture;
import ru.aurora.items.ItemLore;
import ru.aurora.items.LegacyListeners;
import ru.aurora.items.ListenerMenus;
import ru.aurora.items.MenuLayout;
import ru.aurora.items.MenuTheme;
import ru.aurora.items.Messages;
import ru.aurora.items.PotionSettings;
import ru.aurora.items.RuntimeFeatures;
import ru.aurora.items.SpecialItems;
import ru.aurora.items.SpecialMenus;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.Text;
import ru.aurora.items.TntLimits;
import ru.aurora.items.UserMessageException;
import ru.aurora.items.WorkshopFeatures;
import ru.aurora.items.WorkshopMenus;
import ru.aurora.items.WorkshopOptions;
import ru.aurora.items.WorkshopSupply;

public class AuroraItems
extends JavaPlugin
implements Listener,
CommandExecutor,
TabCompleter {
    private final Map<String, ItemDef> items = new TreeMap<String, ItemDef>();
    private final Map<UUID, Prompt> prompts = new ConcurrentHashMap<UUID, Prompt>();
    private NamespacedKey itemKey;
    private NamespacedKey placementKey;
    private File store;
    private RuntimeFeatures features;
    private CombatFeatures combat;
    WorkshopFeatures workshop;
    WorkshopSupply supply;
    WorkshopMenus workshopMenus;
    SpecialMenus specialMenus;
    SpecialItems specialItems;
    TemporaryStructures structures;
    private NamespacedKey versionKey;
    private NamespacedKey nameKey;
    private final Map<UUID, String> editorSections = new HashMap<UUID, String>();
    private static Messages messages;
    private static MenuTheme menuTheme;
    private final Map<UUID, String> searches = new HashMap<UUID, String>();
    private final Map<UUID, String> categoryFilters = new HashMap<UUID, String>();
    private static final String PREFIX = "&dAuroraItems &8\u00bb &r";
    private static final EquipmentSlot[] SLOTS;

    public void onEnable() {
        this.saveDefaultConfig();
        this.itemKey = new NamespacedKey((Plugin)this, "item_id");
        this.versionKey = new NamespacedKey((Plugin)this, "definition_version");
        this.nameKey = new NamespacedKey((Plugin)this, "definition_name");
        this.placementKey = new NamespacedKey((Plugin)this, "allow_placement");
        this.store = new File(this.getDataFolder(), "items.yml");
        this.features = new RuntimeFeatures(this);
        this.specialMenus = new SpecialMenus(this);
        this.specialItems = new SpecialItems(this);
        try {
            Files.createDirectories(this.getDataFolder().toPath(), new FileAttribute[0]);
            this.specialItems.limits = TntLimits.read((ConfigurationSection)this.getConfig());
            messages = new Messages(this);
            menuTheme = new MenuTheme(this);
            this.loadItems();
            this.features.load();
            this.structures = new TemporaryStructures(this);
            this.structures.enable();
            this.combat = new CombatFeatures(this, this.features);
            this.workshop = new WorkshopFeatures(this, this.features);
            this.supply = new WorkshopSupply(this, this.features);
            this.workshopMenus = new WorkshopMenus(this);
            WorkshopSupply.validate(this.items);
            if (!this.store.exists()) {
                this.saveItems();
            }
        }
        catch (Exception ex) {
            this.getLogger().log(Level.SEVERE, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u0440\u043e\u0447\u0438\u0442\u0430\u0442\u044c items.yml, runtime.yml \u0438\u043b\u0438 messages.yml. \u041f\u043b\u0430\u0433\u0438\u043d \u043e\u0442\u043a\u043b\u044e\u0447\u0451\u043d, \u0444\u0430\u0439\u043b\u044b \u043d\u0435 \u043f\u0435\u0440\u0435\u0437\u0430\u043f\u0438\u0441\u0430\u043d\u044b.", ex);
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        Objects.requireNonNull(this.getCommand("auroraitems")).setExecutor((CommandExecutor)this);
        Objects.requireNonNull(this.getCommand("auroraitems")).setTabCompleter((TabCompleter)this);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)this.specialItems, (Plugin)this);
        this.features.enable();
        this.combat.enable();
        this.workshop.enable();
        this.supply.enable();
        this.getLogger().info("AuroraItems enabled. Loaded items: " + this.items.size());
    }

    public void onDisable() {
        this.prompts.clear();
        if (this.structures != null) {
            this.structures.close();
        }
        if (this.workshop != null) {
            this.workshop.close();
        }
        if (this.supply != null) {
            this.supply.close();
        }
        if (this.features != null) {
            this.features.close();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory() == null || !(p.getOpenInventory().getTopInventory().getHolder() instanceof Gui)) continue;
            p.closeInventory();
        }
    }

    private void loadItems() throws Exception {
        this.items.putAll(this.readItemsFile());
    }

    private Map<String, ItemDef> readItemsFile() throws Exception {
        TreeMap<String, ItemDef> result = new TreeMap<String, ItemDef>();
        if (!this.store.exists()) {
            if (!this.items.isEmpty()) {
                throw new IOException("items.yml \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d; \u0440\u0430\u0431\u043e\u0442\u0430\u044e\u0449\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u044b");
            }
            return result;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(this.store);
        ConfigurationSection root = yaml.getConfigurationSection("items");
        if (root == null) {
            if (!this.items.isEmpty() || yaml.contains("items")) {
                throw new IOException("'items' must be a YAML section");
            }
            return result;
        }
        for (String id : root.getKeys(false)) {
            if (!AuroraItems.validId(id)) {
                throw new IOException("\u041d\u0435\u0434\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u044b\u0439 ID: " + id);
            }
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                throw new IOException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442: " + id);
            }
            ItemDef d = this.readDefinition(id, s);
            result.put(id, d);
        }
        WorkshopSupply.validate(result);
        return result;
    }

    private ItemDef readDefinition(String id, ConfigurationSection s) {
        ItemDef d = new ItemDef(id);
        d.material = AuroraItems.material(s.getString("material", "STONE"));
        d.name = s.getString("name", "");
        d.lore = new ArrayList<String>(s.getStringList("lore"));
        d.allowPlacement = s.getBoolean("allow-placement", true);
        d.unbreakable = s.getBoolean("unbreakable", false);
        for (String flag : s.getStringList("hidden-flags")) {
            d.hiddenFlags.add(ApiCompat.flag(flag));
        }
        d.texture = s.getString("texture", "");
        if (!d.texture.isEmpty()) {
            d.texture = HeadTexture.normalize(d.texture);
        }
        for (Map map : s.getMapList("attributes")) {
            Attribute a = ApiCompat.attribute(Objects.toString(map.get("type")));
            double amount = AuroraItems.finiteAmount(Objects.toString(map.get("amount")));
            AttributeModifier.Operation op = AttributeModifier.Operation.valueOf((String)Objects.toString(map.get("operation")));
            String slotName = Objects.toString(map.get("slot"), "HAND");
            EquipmentSlot slot = slotName.equals("ANY") ? null : EquipmentSlot.valueOf((String)slotName);
            UUID uuid = UUID.fromString(Objects.toString(map.get("uuid")));
            if (d.mods.stream().anyMatch(m -> m.uuid().equals(uuid))) {
                throw new UserMessageException("error-duplicate-attribute-uuid", "id", id);
            }
            d.mods.add(new Mod(a, amount, op, slot, uuid));
        }
        d.extra = Extras.read(s.getConfigurationSection("extras"));
        LegacyListeners.migrate(d.extra);
        this.build(d);
        return d;
    }

    
    private void saveItems() throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", (Object)4);
        yaml.createSection("items");
        for (ItemDef d : this.items.values()) {
            this.writeDefinition(yaml, "items." + d.id + ".", d);
        }
        if (this.store.exists()) {
            this.backup();
        }
        Path tmp = this.getDataFolder().toPath().resolve("items.yml.tmp");
        try {
            yaml.save(tmp.toFile());
            try {
                Files.move(tmp, this.store.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, this.store.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally {
            Files.deleteIfExists(tmp);
        }
    }

    private void writeDefinition(YamlConfiguration yaml, String path, ItemDef d) {
        yaml.set(path + "material", (Object)d.material.name());
        yaml.set(path + "name", (Object)d.name);
        yaml.set(path + "lore", d.lore);
        yaml.set(path + "allow-placement", (Object)d.allowPlacement);
        yaml.set(path + "unbreakable", (Object)d.unbreakable);
        yaml.set(path + "hidden-flags", d.hiddenFlags.stream().map(Enum::name).toList());
        yaml.set(path + "texture", (Object)d.texture);
        ArrayList list = new ArrayList();
        for (Mod m : d.mods) {
            LinkedHashMap<String, Object> value = new LinkedHashMap<String, Object>();
            value.put("type", m.attribute().name());
            value.put("amount", m.amount());
            value.put("operation", m.operation().name());
            value.put("slot", m.slot() == null ? "ANY" : m.slot().name());
            value.put("uuid", m.uuid().toString());
            list.add(value);
        }
        yaml.set(path + "attributes", list);
        d.extra.write(yaml, path + "extras.");
    }

    private void persistOrRollback(String id, ItemDef previous) {
        try {
            WorkshopSupply.validate(this.items);
            if (this.supply != null) {
                this.supply.rebuild();
            }
            this.saveItems();
            if (this.getConfig().getBoolean("auto-update-after-edit", false)) {
                this.syncOnline(id);
            }
        }
        catch (Exception ex) {
            if (previous == null) {
                this.items.remove(id);
            } else {
                this.items.put(id, previous);
            }
            if (this.supply != null) {
                try {
                    this.supply.rebuild();
                }
                catch (Exception rollback) {
                    ex.addSuppressed(rollback);
                }
            }
            this.getLogger().log(Level.SEVERE, "\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c items.yml", ex);
            throw new UserMessageException("error-save-failed", new Object[0]);
        }
    }

    void togglePlacement(String id) {
        this.change(id, d -> {
            d.allowPlacement = !d.allowPlacement;
        });
    }

    private void change(String id, Consumer<ItemDef> edit) {
        ItemDef old = this.requireItem(id);
        ItemDef copy = old.copy();
        edit.accept(copy);
        this.build(copy);
        TreeMap<String, ItemDef> candidate = new TreeMap<String, ItemDef>(this.items);
        candidate.put(id, copy);
        WorkshopSupply.validate(candidate);
        this.items.put(id, copy);
        this.persistOrRollback(id, old);
    }

    private ItemDef requireItem(String id) {
        ItemDef d = this.items.get(id);
        if (d == null) {
            throw new UserMessageException("error-item-not-found", "id", id);
        }
        return d;
    }

    ItemStack build(ItemDef d) {
        d.extra.workshop.validate();
        ItemStack stack = new ItemStack(d.material);
        ItemMeta meta = Objects.requireNonNull(stack.getItemMeta());
        Map<String, String> vars = ItemLore.variables(d.id, d.material.name(), d.extra);
        if (!d.name.isEmpty()) {
            meta.setDisplayName(Text.format(ItemLore.render(d.name, vars)));
        }
        if (!d.lore.isEmpty()) {
            meta.setLore(d.lore.stream().map(line -> Text.format(ItemLore.render(line, vars))).toList());
        }
        YamlConfiguration fingerprint = new YamlConfiguration();
        this.writeDefinition(fingerprint, "item.", d);
        meta.getPersistentDataContainer().set(this.versionKey, PersistentDataType.STRING, ItemLore.fingerprint(fingerprint));
        meta.getPersistentDataContainer().set(this.nameKey, PersistentDataType.STRING, meta.hasDisplayName() ? meta.getDisplayName() : "");
        meta.getPersistentDataContainer().set(this.itemKey, PersistentDataType.STRING, d.id);
        meta.getPersistentDataContainer().set(this.placementKey, PersistentDataType.BYTE, (byte)(d.allowPlacement ? 1 : 0));
        meta.setUnbreakable(d.unbreakable);
        meta.addItemFlags((ItemFlag[])d.hiddenFlags.toArray(ItemFlag[]::new));
        if (meta instanceof SkullMeta) {
            SkullMeta skull = (SkullMeta)meta;
            if (!d.texture.isEmpty()) {
                UUID uuid = UUID.nameUUIDFromBytes(d.texture.getBytes(StandardCharsets.UTF_8));
                PlayerProfile profile = Bukkit.createPlayerProfile((UUID)uuid, (String)"AuroraHead");
                PlayerTextures textures = profile.getTextures();
                textures.setSkin(HeadTexture.url(d.texture));
                profile.setTextures(textures);
                skull.setOwnerProfile(profile);
            }
        }
        for (Mod m : d.mods) {
            meta.addAttributeModifier(m.attribute(), new AttributeModifier(m.uuid(), "auroraitems:" + d.id, m.amount(), m.operation(), m.slot()));
        }
        d.extra.apply(meta);
        this.features.template(meta, d.extra);
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            if (args.length == 0) {
                Player p = AuroraItems.player(sender);
                AuroraItems.permission(sender, "auroraitems.admin");
                this.prompts.remove(p.getUniqueId());
                this.openList(p, 0);
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "give": {
                    Player target;
                    AuroraItems.permission(sender, "auroraitems.give");
                    if (args.length < 2 || args.length > 4) {
                        throw new UserMessageException("error-usage-give", new Object[0]);
                    }
                    Player player = target = args.length >= 3 ? Bukkit.getPlayerExact((String)args[2]) : AuroraItems.player(sender);
                    if (target == null) {
                        throw new UserMessageException("error-player-offline", new Object[0]);
                    }
                    if (target != sender) {
                        AuroraItems.permission(sender, "auroraitems.give.others");
                    }
                    int amount = args.length == 4 ? Extras.integer(args[3], 1, 2304) : 1;
                    this.give(target, args[1].toLowerCase(Locale.ROOT), amount);
                    if (sender != target) {
                        AuroraItems.tell(sender, AuroraItems.msg("item-given-other", "player", target.getName(), "id", args[1], "amount", amount));
                    }
                    break;
                }
                case "id": {
                    AuroraItems.permission(sender, "auroraitems.inspect");
                    String id = this.idOf(AuroraItems.player(sender).getInventory().getItemInMainHand());
                    AuroraItems.tell(sender, id == null ? AuroraItems.msg("no-item-in-hand", new Object[0]) : AuroraItems.msg("item-id", "id", id));
                    break;
                }
                case "update": {
                    AuroraItems.permission(sender, "auroraitems.update");
                    this.updateHand(AuroraItems.player(sender));
                    break;
                }
                case "updateall": {
                    String id;
                    AuroraItems.permission(sender, "auroraitems.admin");
                    if (args.length > 2) {
                        throw WorkshopOptions.error("/auroraitems updateall [ID]");
                    }
                    String string = id = args.length == 2 ? args[1] : null;
                    if (id != null) {
                        this.requireItem(id);
                    }
                    int updated = 0;
                    int skipped = 0;
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        int[] n = this.sync(p, id, true);
                        updated += n[0];
                        skipped += n[1];
                    }
                    AuroraItems.tell(sender, AuroraItems.msg("workshop-sync", "updated", updated, "skipped", skipped));
                    break;
                }
                case "exchange": {
                    AuroraItems.permission(sender, "auroraitems.exchange");
                    Player p = AuroraItems.player(sender);
                    if (args.length == 1) {
                        this.supply.menu(p, 0);
                        break;
                    }
                    if (args.length == 2) {
                        this.supply.exchange(p, args[1]);
                        break;
                    }
                    throw WorkshopOptions.error("/auroraitems exchange [ID]");
                }
                case "debug": {
                    String id;
                    AuroraItems.permission(sender, "auroraitems.admin");
                    Player p = AuroraItems.player(sender);
                    String string = id = args.length == 2 ? args[1] : this.idOf(p.getInventory().getItemInMainHand());
                    if (id == null) {
                        throw WorkshopOptions.error("\u0412\u043e\u0437\u044c\u043c\u0438\u0442\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u043b\u0438 \u0443\u043a\u0430\u0436\u0438\u0442\u0435 ID");
                    }
                    this.workshopMenus.diagnostics(p, id);
                    break;
                }
                case "autoupdate": {
                    AuroraItems.permission(sender, "auroraitems.admin");
                    if (args.length != 2 || !List.of("true", "false").contains(args[1])) {
                        throw WorkshopOptions.error("/auroraitems autoupdate <true|false>");
                    }
                    boolean b = Boolean.parseBoolean(args[1]);
                    this.getConfig().set("auto-update-on-join", (Object)b);
                    this.saveConfig();
                    AuroraItems.tell(sender, AuroraItems.msg("workshop-info", "text", "\u0410\u0432\u0442\u043e\u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u043f\u0440\u0438 \u0432\u0445\u043e\u0434\u0435: " + b));
                    break;
                }
                case "copy": {
                    AuroraItems.permission(sender, "auroraitems.admin");
                    if (args.length != 3) {
                        throw new UserMessageException("error-usage-copy", new Object[0]);
                    }
                    this.duplicate(args[1], args[2]);
                    AuroraItems.tell(sender, AuroraItems.msg("item-copied", "new_id", args[2]));
                    break;
                }
                case "backup": {
                    AuroraItems.permission(sender, "auroraitems.admin");
                    AuroraItems.tell(sender, AuroraItems.msg("backup-created", "file", this.backup().getFileName()));
                    break;
                }
                case "restore": {
                    AuroraItems.permission(sender, "auroraitems.admin");
                    if (args.length < 2 || args.length > 3) {
                        throw new UserMessageException("error-usage-restore", new Object[0]);
                    }
                    this.restore(args[1], args.length == 3 ? args[2] : null);
                    AuroraItems.tell(sender, AuroraItems.msg("item-restored", new Object[0]));
                    break;
                }
                case "reclaim": {
                    this.features.reclaim(AuroraItems.player(sender));
                    break;
                }
                case "reload": {
                    AuroraItems.permission(sender, "auroraitems.reload");
                    String mode = args.length == 1 ? "all" : args.length == 2 ? args[1] : "invalid";
                    if (!List.of("all", "items", "messages", "config").contains(mode)) {
                        throw WorkshopOptions.error("/auroraitems reload [all|items|messages|config]");
                    }
                    try {
                        Map<String, ItemDef> next = mode.equals("all") || mode.equals("items") ? this.readItemsFile() : null;
                        YamlConfiguration settings = null;
                        TntLimits nextTntLimits = null;
                        if (mode.equals("all") || mode.equals("config")) {
                            settings = new YamlConfiguration();
                            settings.load(new File(this.getDataFolder(), "config.yml"));
                            for (String key : List.of("auto-update-on-join", "auto-update-after-edit")) {
                                if (!settings.contains(key) || settings.get(key) instanceof Boolean) continue;
                                throw new IOException(key + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c true/false");
                            }
                        }
                        if (settings != null) {
                            nextTntLimits = TntLimits.read((ConfigurationSection)settings);
                            MenuTheme.validate((ConfigurationSection)settings);
                        }
                        if (mode.equals("all") || mode.equals("messages")) {
                            messages.reload();
                        }
                        if (next != null) {
                            TreeMap<String, ItemDef> old = new TreeMap<String, ItemDef>(this.items);
                            this.items.clear();
                            this.items.putAll(next);
                            try {
                                this.supply.rebuild();
                            }
                            catch (Exception failure) {
                                this.items.clear();
                                this.items.putAll(old);
                                throw failure;
                            }
                            this.workshop.reconcile();
                            this.prompts.clear();
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                if (!this.isGui(p)) continue;
                                p.closeInventory();
                            }
                            this.syncOnline(null);
                        }
                        if (settings != null) {
                            this.specialItems.limits = nextTntLimits;
                            nextTntLimits.write((ConfigurationSection)this.getConfig());
                            this.getConfig().set("auto-update-on-join", (Object)settings.getBoolean("auto-update-on-join", true));
                            this.getConfig().set("auto-update-after-edit", (Object)settings.getBoolean("auto-update-after-edit", false));
                            this.getConfig().set("interface", null);
                            this.getConfig().set("structures", null);
                            this.getConfig().set("cooldown", null);
                            for (String key : settings.getKeys(true)) {
                                if (!key.startsWith("interface.") && !key.startsWith("structures.") && !key.startsWith("cooldown.") || settings.isConfigurationSection(key)) continue;
                                this.getConfig().set(key, settings.get(key));
                            }
                        }
                        AuroraItems.tell(sender, AuroraItems.msg("workshop-reloaded", "mode", mode));
                    }
                    catch (Exception ex) {
                        this.getLogger().log(Level.WARNING, "Reload rejected; working item configuration retained", ex);
                        AuroraItems.tell(sender, AuroraItems.msg("workshop-error", "reason", "\u041f\u0435\u0440\u0435\u0437\u0430\u0433\u0440\u0443\u0437\u043a\u0430 \u043e\u0442\u043a\u043b\u043e\u043d\u0435\u043d\u0430: " + ex.getMessage()));
                    }
                    break;
                }
                default: {
                    AuroraItems.tell(sender, AuroraItems.msg("command-help", new Object[0]));
                }
            }
        }
        catch (IllegalArgumentException ex) {
            messages.error(sender, ex, false);
        }
        catch (Exception ex) {
            this.getLogger().log(Level.SEVERE, "\u041e\u0448\u0438\u0431\u043a\u0430 \u043a\u043e\u043c\u0430\u043d\u0434\u044b AuroraItems", ex);
            AuroraItems.tell(sender, AuroraItems.msg("command-failed", new Object[0]));
        }
        return true;
    }

    private static Player player(CommandSender s) {
        if (s instanceof Player) {
            Player p = (Player)s;
            return p;
        }
        throw new UserMessageException("error-player-only", new Object[0]);
    }

    private static void permission(CommandSender s, String node) {
        if (!s.hasPermission(node)) {
            throw new UserMessageException("no-permission", "permission", node);
        }
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        ArrayList<String> options = new ArrayList<String>();
        if (args.length == 1) {
            if (sender.hasPermission("auroraitems.give")) {
                options.add("give");
            }
            if (sender.hasPermission("auroraitems.inspect")) {
                options.add("id");
            }
            if (sender.hasPermission("auroraitems.update")) {
                options.add("update");
            }
            if (sender.hasPermission("auroraitems.admin")) {
                options.addAll(List.of("copy", "backup", "restore", "help", "updateall", "debug", "autoupdate"));
            }
            if (sender.hasPermission("auroraitems.reload")) {
                options.add("reload");
            }
            options.addAll(List.of("reclaim", "exchange"));
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("copy") || args[0].equalsIgnoreCase("updateall") || args[0].equalsIgnoreCase("exchange")) && sender.hasPermission("auroraitems.give")) {
            options.addAll(this.items.keySet());
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("auroraitems.give.others")) {
            options.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        } else if (args.length == 4 && args[0].equalsIgnoreCase("give")) {
            options.addAll(List.of("1", "16", "64"));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    private void give(Player p, String id) {
        this.give(p, id, 1);
    }

    private void give(Player p, String id, int count) {
        ItemDef d = this.requireItem(id);
        ArrayList<ItemStack> stacks = new ArrayList<ItemStack>();
        int max = d.extra.maxUses > 0 ? 1 : d.material.getMaxStackSize();
        for (int n = count; n > 0; n -= max) {
            ItemStack stack = this.features.personalize(this.build(d), p);
            stack.setAmount(Math.min(n, max));
            stacks.add(stack);
        }
        ItemStack[] plan = AuroraItems.planInventory(p.getInventory().getStorageContents(), stacks);
        if (plan == null) {
            throw new UserMessageException("error-inventory-full", new Object[0]);
        }
        p.getInventory().setStorageContents(plan);
        AuroraItems.tell((CommandSender)p, AuroraItems.msg("item-given", "id", id, "amount", count));
    }

    static ItemStack[] planInventory(ItemStack[] original, List<ItemStack> incoming) {
        ItemStack[] result = (ItemStack[])Arrays.stream(original).map(s -> s == null ? null : s.clone()).toArray(ItemStack[]::new);
        for (ItemStack source : incoming) {
            int left = source.getAmount();
            for (ItemStack s2 : result) {
                if (s2 == null || !s2.isSimilar(source)) continue;
                int n = Math.min(left, Math.max(0, s2.getMaxStackSize() - s2.getAmount()));
                s2.setAmount(s2.getAmount() + n);
                if ((left -= n) == 0) break;
            }
            for (int i = 0; i < result.length && left > 0; ++i) {
                if (result[i] != null && !result[i].getType().isAir()) continue;
                int n = Math.min(left, source.getMaxStackSize());
                result[i] = source.clone();
                result[i].setAmount(n);
                left -= n;
            }
            if (left <= 0) continue;
            return null;
        }
        return result;
    }

    String idOf(ItemStack s) {
        return s == null || !s.hasItemMeta() ? null : (String)s.getItemMeta().getPersistentDataContainer().get(this.itemKey, PersistentDataType.STRING);
    }

    Extras extras(String id) {
        ItemDef d = this.items.get(id);
        return d == null ? null : d.extra;
    }

    boolean isGui(Player p) {
        return p.getOpenInventory().getTopInventory() != null && p.getOpenInventory().getTopInventory().getHolder() instanceof Gui;
    }

    boolean isPlacementBlocked(ItemStack stack) {
        return this.placementBlocked(stack);
    }

    private void updateHand(Player p) {
        ItemStack old = p.getInventory().getItemInMainHand();
        String id = this.idOf(old);
        if (id == null) {
            throw new UserMessageException("error-hold-custom-item", new Object[0]);
        }
        p.getInventory().setItemInMainHand(this.refreshed(old, p, true));
        AuroraItems.tell((CommandSender)p, AuroraItems.msg("item-updated", new Object[0]));
    }

    Map<String, ItemDef> definitions() {
        return Collections.unmodifiableMap(this.items);
    }

    WorkshopOptions options(String id) {
        return this.requireItem((String)id).extra.workshop;
    }

    void editSpecial(String id, Consumer<Extras> edit) {
        this.change(id, d -> edit.accept(d.extra));
    }

    void setUseLimit(String id, int maximum) {
        this.change(id, d -> {
            d.extra.maxUses = maximum;
        });
    }

    void editWorkshop(String id, Consumer<WorkshopOptions> edit) {
        this.change(id, d -> edit.accept(d.extra.workshop));
    }

    ItemStack fresh(String id, Player owner) {
        ItemStack s = this.build(this.requireItem(id));
        return owner == null ? s : this.features.personalize(s, owner);
    }

    List<ItemStack> freshMany(String id, Player owner, int count) {
        ArrayList<ItemStack> result = new ArrayList<ItemStack>();
        ItemDef d = this.requireItem(id);
        int max = d.extra.maxUses > 0 ? 1 : d.material.getMaxStackSize();
        for (int left = count; left > 0; left -= max) {
            ItemStack s = this.fresh(id, owner);
            s.setAmount(Math.min(left, max));
            result.add(s);
        }
        return result;
    }

    ItemStack refreshed(ItemStack old, Player owner, boolean explicit) {
        String original;
        String id = this.idOf(old);
        ItemDef d = this.requireItem(id);
        if (this.features.foreign(old, owner)) {
            throw WorkshopOptions.error("\u0427\u0443\u0436\u043e\u0439 \u043f\u0440\u0438\u0432\u044f\u0437\u0430\u043d\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442");
        }
        ItemStack fresh = this.features.personalize(this.build(d), owner);
        if (old.getAmount() > fresh.getMaxStackSize() || d.extra.maxUses > 0 && old.getAmount() > 1) {
            throw new UserMessageException("error-update-split-stack", new Object[0]);
        }
        fresh.setAmount(old.getAmount());
        this.features.preserveState(old, fresh, owner);
        ItemMeta m = fresh.getItemMeta();
        ItemMeta om = old.getItemMeta();
        if (!(explicit || !om.hasDisplayName() || (original = (String)om.getPersistentDataContainer().get(this.nameKey, PersistentDataType.STRING)) != null && om.getDisplayName().equals(original))) {
            m.setDisplayName(om.getDisplayName());
        }
        if (om instanceof Damageable) {
            Damageable od = (Damageable)om;
            if (m instanceof Damageable) {
                Damageable nd = (Damageable)m;
                if (old.getType().getMaxDurability() > 0 && fresh.getType().getMaxDurability() > 0) {
                    int remaining = Math.max(1, old.getType().getMaxDurability() - od.getDamage());
                    nd.setDamage(Math.max(nd.getDamage(), Math.max(0, fresh.getType().getMaxDurability() - remaining)));
                }
            }
        }
        fresh.setItemMeta(m);
        return fresh;
    }

    int[] sync(Player p, String filter, boolean explicit) {
        int updated = 0;
        int skipped = 0;
        for (int i = 0; i < p.getInventory().getSize(); ++i) {
            ItemStack old = p.getInventory().getItem(i);
            String id = this.idOf(old);
            if (id == null || !this.items.containsKey(id) || filter != null && !filter.equals(id)) continue;
            try {
                ItemStack n = this.refreshed(old, p, explicit);
                if (n.isSimilar(old)) continue;
                p.getInventory().setItem(i, n);
                ++updated;
                continue;
            }
            catch (IllegalArgumentException ex) {
                ++skipped;
            }
        }
        return new int[]{updated, skipped};
    }

    void syncOnline(String id) {
        ArrayList players = new ArrayList(Bukkit.getOnlinePlayers());
        for (int i = 0; i < players.size(); ++i) {
            Player p = (Player)players.get(i);
            Bukkit.getScheduler().runTaskLater((Plugin)this, () -> {
                if (p.isOnline()) {
                    this.sync(p, id, false);
                }
            }, (long)(i / 4 + 1));
        }
    }

    void autoLore(String id) {
        this.change(id, d -> {
            List<String> lines = ItemLore.generated(d.extra);
            for (String l : lines) {
                if (d.lore.contains(l)) continue;
                d.lore.add(l);
            }
            AuroraItems.validateLore(d.lore);
        });
    }

    private void duplicate(String original, String proposed) {
        String id = proposed.toLowerCase(Locale.ROOT);
        if (!AuroraItems.validId(id)) {
            throw new UserMessageException("error-invalid-copy-id", new Object[0]);
        }
        if (this.items.containsKey(id)) {
            throw new UserMessageException("error-id-exists", new Object[0]);
        }
        ItemDef d = this.requireItem(original.toLowerCase(Locale.ROOT)).copyAs(id);
        d.mods = d.mods.stream().map(m -> new Mod(m.attribute(), m.amount(), m.operation(), m.slot(), UUID.randomUUID())).toList();
        this.items.put(id, d);
        this.persistOrRollback(id, null);
    }

    private Path backup() throws IOException {
        Path folder = this.getDataFolder().toPath().resolve("backups");
        Files.createDirectories(folder, new FileAttribute[0]);
        Path target = folder.resolve("items-" + Instant.now().toString().replace(':', '-') + "-" + UUID.randomUUID().toString().substring(0, 8) + ".yml");
        if (!this.store.exists()) {
            throw new IOException("items.yml \u043e\u0442\u0441\u0443\u0442\u0441\u0442\u0432\u0443\u0435\u0442");
        }
        Files.copy(this.store.toPath(), target, new CopyOption[0]);
        try (Stream<Path> stream = Files.list(folder);){
            List<Path> list = stream.filter(p -> p.getFileName().toString().startsWith("items-") && p.toString().endsWith(".yml")).sorted(Comparator.reverseOrder()).toList();
            for (int i = 50; i < list.size(); ++i) {
                Files.deleteIfExists(list.get(i));
            }
        }
        return target;
    }

    private void archiveItem(String id) {
        try {
            Path dir = this.getDataFolder().toPath().resolve("deleted");
            Files.createDirectories(dir, new FileAttribute[0]);
            YamlConfiguration y = new YamlConfiguration();
            y.set("id", (Object)id);
            this.writeDefinition(y, "item.", this.requireItem(id));
            y.save(dir.resolve("deleted-" + System.currentTimeMillis() + "-" + id + "-" + UUID.randomUUID().toString().substring(0, 8) + ".yml").toFile());
        }
        catch (IOException e) {
            throw new UserMessageException("error-archive-write-failed", new Object[0]);
        }
    }

    private ItemDef readArchive(String filename) throws Exception {
        if (!filename.matches("deleted-[a-zA-Z0-9_-]+\\.yml")) {
            throw new UserMessageException("error-invalid-archive-name", new Object[0]);
        }
        YamlConfiguration y = new YamlConfiguration();
        y.load(this.getDataFolder().toPath().resolve("deleted").resolve(filename).toFile());
        String id = y.getString("id");
        ConfigurationSection section = y.getConfigurationSection("item");
        if (!AuroraItems.validId(id) || section == null) {
            throw new UserMessageException("error-invalid-archive", new Object[0]);
        }
        return this.readDefinition(id, section);
    }

    private void restore(String filename, String proposed) throws Exception {
        String id;
        ItemDef old = this.readArchive(filename);
        String string = id = proposed == null ? old.id : proposed.toLowerCase(Locale.ROOT);
        if (!AuroraItems.validId(id) || this.items.containsKey(id)) {
            throw new UserMessageException("error-restore-id-taken", new Object[0]);
        }
        ItemDef d = old.copyAs(id);
        if (!id.equals(old.id)) {
            d.mods = new ArrayList<Mod>(d.mods.stream().map(m -> new Mod(m.attribute(), m.amount(), m.operation(), m.slot(), UUID.randomUUID())).toList());
        }
        this.items.put(id, d);
        this.persistOrRollback(id, null);
    }

    void openList(Player p, int requestedPage) {
        this.editorSections.remove(p.getUniqueId());
        String query = this.searches.getOrDefault(p.getUniqueId(), "").toLowerCase(Locale.ROOT);
        String category = this.categoryFilters.get(p.getUniqueId());
        List<String> ids = this.items.values().stream().filter(d -> !(!query.isEmpty() && !d.id.contains(query) && !ChatColor.stripColor((String)Text.format(d.name)).toLowerCase(Locale.ROOT).contains(query) || category != null && !d.extra.category.equals(category))).map(d -> d.id).toList();
        int pages = Math.max(1, (ids.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75AuroraItems \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < ids.size(); ++i) {
            String id = ids.get(page * 21 + i);
            ItemStack preview = this.build(this.requireItem(id));
            ItemMeta meta = preview.getItemMeta();
            ArrayList<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.add("\u00a78ID: \u00a77" + id);
            lore.add("\u00a77\u041b\u041a\u041c / \u041f\u041a\u041c \u2014 \u043d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c");
            lore.add("\u00a77Shift + \u041f\u041a\u041c \u2014 \u0432\u044b\u0434\u0430\u0442\u044c \u0441\u0435\u0431\u0435 1 \u0448\u0442.");
            meta.setLore(lore);
            preview.setItemMeta(meta);
            gui.itemButton(i, preview, who -> this.openEditor((Player)who, id));
            gui.shiftRightActions.put(i, who -> {
                AuroraItems.permission((CommandSender)who, "auroraitems.give");
                this.give((Player)who, id);
            });
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openList((Player)who, page - 1));
        }
        gui.button(46, AuroraItems.icon(Material.COMPASS, "&e\u041f\u043e\u0438\u0441\u043a \u043f\u043e ID \u0438 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u044e", "&7\u0424\u0438\u043b\u044c\u0442\u0440: " + (query.isEmpty() ? "\u043d\u0435\u0442" : query)), who -> this.ask((Player)who, AuroraItems.msg("input-search", new Object[0]), () -> this.openList((Player)who, 0), text -> {
            if (text.length() > 64) {
                throw new UserMessageException("error-search-too-long", new Object[0]);
            }
            if (text.equals("-")) {
                this.searches.remove(who.getUniqueId());
            } else {
                this.searches.put(who.getUniqueId(), (String)text);
            }
            this.openList((Player)who, 0);
        }, false));
        gui.button(47, AuroraItems.icon(Material.CHEST, "&e\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438", "&7\u0424\u0438\u043b\u044c\u0442\u0440: " + (category == null ? "\u0432\u0441\u0435" : (category.isEmpty() ? "\u0411\u0435\u0437 \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438" : category))), who -> this.openCategories((Player)who, 0));
        gui.button(49, AuroraItems.icon(Material.LIME_DYE, "&a\u0421\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0440\u0435\u0434\u043c\u0435\u0442", "&7\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0443\u043a\u0430\u0436\u0438\u0442\u0435 \u0443\u043d\u0438\u043a\u0430\u043b\u044c\u043d\u044b\u0439 ID"), who -> this.ask((Player)who, AuroraItems.msg("input-id", new Object[0]), () -> this.openList((Player)who, page), text -> {
            String id = text.trim().toLowerCase(Locale.ROOT);
            if (!AuroraItems.validId(id)) {
                throw new UserMessageException("error-invalid-id", new Object[0]);
            }
            if (this.items.containsKey(id)) {
                throw new UserMessageException("error-id-exists", new Object[0]);
            }
            this.items.put(id, new ItemDef(id));
            this.persistOrRollback(id, null);
            AuroraItems.tell((CommandSender)who, AuroraItems.msg("item-created", "id", id));
            this.openEditor((Player)who, id);
        }, false));
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openList((Player)who, page + 1));
        }
        gui.button(50, AuroraItems.icon(Material.COMPARATOR, "&b\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442\u044b \u0441\u043f\u0438\u0441\u043a\u0430", "&7\u0410\u0440\u0445\u0438\u0432, \u0440\u0435\u0437\u0435\u0440\u0432\u043d\u0430\u044f \u043a\u043e\u043f\u0438\u044f, \u0441\u0431\u0440\u043e\u0441 \u0444\u0438\u043b\u044c\u0442\u0440\u043e\u0432 \u0438 \u0441\u043f\u0440\u0430\u0432\u043a\u0430"), who -> this.openListTools((Player)who));
        this.openMenu(p, gui);
    }

    void openListTools(Player p) {
        Gui gui = new Gui(45, "\u00a75\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442\u044b \u0441\u043f\u0438\u0441\u043a\u0430");
        gui.button(10, AuroraItems.icon(Material.RECOVERY_COMPASS, "&e\u0423\u0434\u0430\u043b\u0451\u043d\u043d\u044b\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b", "&7\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u0438\u0442\u044c \u0438\u0437 \u0430\u0440\u0445\u0438\u0432\u0430"), who -> this.openDeleted((Player)who, 0));
        gui.button(12, AuroraItems.icon(Material.CHEST_MINECART, "&e\u0421\u043e\u0437\u0434\u0430\u0442\u044c \u0440\u0435\u0437\u0435\u0440\u0432\u043d\u0443\u044e \u043a\u043e\u043f\u0438\u044e", "&7\u0425\u0440\u0430\u043d\u044f\u0442\u0441\u044f \u043f\u043e\u0441\u043b\u0435\u0434\u043d\u0438\u0435 50 \u043a\u043e\u043f\u0438\u0439"), who -> {
            try {
                AuroraItems.tell((CommandSender)who, AuroraItems.msg("backup-created-gui", "file", this.backup().getFileName()));
            }
            catch (IOException ex) {
                throw new UserMessageException("error-backup-failed", new Object[0]);
            }
        });
        gui.button(14, AuroraItems.icon(Material.PAPER, "&e\u0421\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u043f\u043e\u0438\u0441\u043a \u0438 \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u044e", new String[0]), who -> {
            this.searches.remove(who.getUniqueId());
            this.categoryFilters.remove(who.getUniqueId());
            this.openList((Player)who, 0);
        });
        gui.button(16, AuroraItems.icon(Material.BOOK, "&b\u041f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0430", "&7/auroraitems give <ID>", "&7\u0426\u0432\u0435\u0442\u0430: & + \u043a\u043e\u0434, &#RRGGBB", "&7MiniMessage: \\<gradient:red:blue>"), who -> messages.literal((CommandSender)who, AuroraItems.msg("formatting-help", "codes", "&a, &l, &#FFAA00", "tags", "<red>, <bold>, <gradient:red:blue>")));
        gui.button(36, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434 \u00b7 \u0441\u043f\u0438\u0441\u043e\u043a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432", new String[0]), who -> this.openList((Player)who, 0));
        gui.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        this.openMenu(p, gui);
    }

    void openEditor(Player p, String id) {
        String section = this.editorSections.get(p.getUniqueId());
        if (section != null) {
            this.openEditorSection(p, id, section);
            return;
        }
        ItemDef d = this.requireItem(id);
        Gui g = new Gui(45, "\u00a75Aurora \u203a " + id.substring(0, Math.min(18, id.length())));
        g.itemButton(4, this.build(d), who -> {});
        String[] labels = new String[]{"\u041e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u0435", "\u0425\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a\u0438", "\u0411\u043e\u0435\u0432\u044b\u0435 \u043f\u0440\u0435\u0441\u0435\u0442\u044b", "\u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438", "\u0414\u043e\u0441\u0442\u0443\u043f \u0438 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f", "\u041f\u043e\u043b\u0443\u0447\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u043c", "\u0414\u0438\u0430\u0433\u043d\u043e\u0441\u0442\u0438\u043a\u0430"};
        Material[] icons = new Material[]{Material.NAME_TAG, Material.ANVIL, Material.DIAMOND_SWORD, Material.COMPARATOR, Material.IRON_BARS, Material.CRAFTING_TABLE, Material.CHEST, Material.SPYGLASS};
        String[] tips = new String[]{"\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435, \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u0435, \u0432\u0438\u0434, \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u0438 \u0442\u0435\u043a\u0441\u0442\u0443\u0440\u0430", "\u041f\u0440\u043e\u0447\u043d\u043e\u0441\u0442\u044c, \u0430\u0442\u0440\u0438\u0431\u0443\u0442\u044b \u0438 \u0441\u0432\u043e\u0439\u0441\u0442\u0432\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "\u042d\u0444\u0444\u0435\u043a\u0442\u044b \u0443\u0434\u0430\u0440\u043e\u0432 \u0438 \u0433\u043e\u0442\u043e\u0432\u044b\u0435 \u0431\u043e\u0435\u0432\u044b\u0435 \u043c\u0435\u0445\u0430\u043d\u0438\u043a\u0438", "\u041a\u043e\u0433\u0434\u0430 \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0442\u044c \u0438 \u0447\u0442\u043e \u0434\u0435\u043b\u0430\u0442\u044c: \u043a\u043b\u0435\u0442\u043a\u0430, \u043a\u043e\u043c\u0430\u043d\u0434\u044b, \u044d\u0444\u0444\u0435\u043a\u0442\u044b", "\u0413\u0434\u0435, \u043a\u043e\u043c\u0443 \u0438 \u043a\u0430\u043a \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u043e \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c \u043f\u0440\u0435\u0434\u043c\u0435\u0442", "\u041a\u0440\u0430\u0444\u0442, \u043e\u0431\u043c\u0435\u043d, \u0432\u044b\u043f\u0430\u0434\u0435\u043d\u0438\u0435 \u0438 \u043d\u0430\u0433\u0440\u0430\u0434\u044b", "\u0412\u044b\u0434\u0430\u0447\u0430, \u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435, \u043a\u043e\u043f\u0438\u0438 \u0438 \u0443\u0434\u0430\u043b\u0435\u043d\u0438\u0435", "\u041f\u043e\u0447\u0435\u043c\u0443 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c \u043d\u0435 \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0435\u0442\u0441\u044f \u0438 \u0447\u0442\u043e \u043c\u0435\u0448\u0430\u0435\u0442"};
        int[] slots = new int[]{10, 12, 14, 16, 28, 30, 32, 34};
        for (int i = 0; i < labels.length; ++i) {
            int n = i;
            g.button(slots[i], AuroraItems.icon(icons[i], "&e" + labels[i], "&7" + tips[i], "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u043e\u0442\u043a\u0440\u044b\u0442\u044c"), who -> {
                switch (n) {
                    case 3: {
                        this.workshopMenus.rules((Player)who, id, 0);
                        break;
                    }
                    case 5: {
                        this.workshopMenus.supply((Player)who, id);
                        break;
                    }
                    case 7: {
                        this.workshopMenus.diagnostics((Player)who, id);
                        break;
                    }
                    default: {
                        this.editorSections.put(who.getUniqueId(), "" + n);
                        this.openEditor((Player)who, id);
                    }
                }
            });
        }
        g.button(22, AuroraItems.icon(Material.IRON_BARS, "&b\u041f\u0440\u0435\u0441\u0435\u0442\u044b \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435\u0439", "&7PvP-\u043a\u043b\u0435\u0442\u043a\u0430, \u043b\u0435\u0447\u0435\u043d\u0438\u0435 \u0438 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u044f"), who -> new ListenerMenus(this, this.workshopMenus).presets((Player)who, id));
        g.button(24, AuroraItems.icon(Material.CLOCK, "&e\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "&7\u041e\u0431\u0449\u0438\u0439 \u0442\u0430\u0439\u043c\u0435\u0440 \u0438 \u0437\u0430\u0442\u0435\u043c\u043d\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430"), who -> new ListenerMenus(this, this.workshopMenus).itemCooldown((Player)who, id));
        g.fillBottom();
        g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041a \u0441\u043f\u0438\u0441\u043a\u0443", new String[0]), who -> this.openList((Player)who, 0));
        g.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        g.button(44, AuroraItems.icon(Material.BOOK, "&bID: " + id, "&7\u0412\u0441\u0435 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f \u0441\u043e\u0445\u0440\u0430\u043d\u044f\u044e\u0442\u0441\u044f \u0430\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438"), who -> {});
        this.openMenu(p, g);
    }

    private void openEditorSection(Player p, String id, String section) {
        int n = Integer.parseInt(section);
        if (n == 2) {
            this.openCombat(p, id);
            return;
        }
        if (n == 4) {
            this.workshopMenus.access(p, id);
            return;
        }
        int[] source = switch (n) {
            case 0 -> new int[]{10, 12, 14, 22, 21, 23};
            case 1 -> new int[]{16, 19, 20};
            case 6 -> new int[]{30, 33, 31, 32, 28};
            default -> new int[0];
        };
        String title = n == 0 ? "\u041e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u0435" : (n == 1 ? "\u0425\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a\u0438" : "\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435");
        Gui all = this.editorButtons(id);
        Gui g = new Gui(45, "\u00a75" + title);
        g.itemButton(4, this.build(this.requireItem(id)), who -> {});
        int[] positions = new int[]{10, 12, 14, 16, 28, 30, 32, 34};
        for (int i = 0; i < source.length; ++i) {
            int key = source[i];
            g.button(positions[i], all.inventory.getItem(key), all.actions.get(key));
        }
        if (n == 1) {
            ItemDef def = this.requireItem(id);
            if (PotionSettings.supports(def.material)) {
                g.button(16, AuroraItems.icon(Material.POTION, "&d\u0417\u0435\u043b\u044c\u044f \u0438 \u044d\u0444\u0444\u0435\u043a\u0442\u044b", "&7\u041f\u0438\u0442\u044c\u0435\u0432\u044b\u0435, \u0432\u0437\u0440\u044b\u0432\u043d\u044b\u0435, \u043e\u0441\u0435\u0434\u0430\u044e\u0449\u0438\u0435, \u0441\u0442\u0440\u0435\u043b\u044b"), who -> this.specialMenus.potion((Player)who, id));
            }
            if (def.material == Material.TNT) {
                g.button(16, AuroraItems.icon(Material.TNT, "&c\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 TNT", "&7\u0421\u0438\u043b\u0430, \u0437\u0430\u043f\u0430\u043b, \u043e\u0433\u043e\u043d\u044c, \u0431\u043b\u043e\u043a\u0438 \u0438 \u0443\u0440\u043e\u043d"), who -> this.specialMenus.tnt((Player)who, id));
            }
        }
        if (n == 0) {
            g.button(32, AuroraItems.icon(Material.WRITABLE_BOOK, "&b\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0430\u0432\u0442\u043e\u043e\u043f\u0438\u0441\u0430\u043d\u0438\u0435", "&7\u0427\u0438\u0441\u043b\u0430 \u0431\u0435\u0440\u0443\u0442\u0441\u044f \u0438\u0437 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043a \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0435\u0439", "&7\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u0435 \u0441\u0442\u0440\u043e\u043a\u0438 \u0441\u043e\u0445\u0440\u0430\u043d\u044f\u044e\u0442\u0441\u044f"), who -> {
                this.autoLore(id);
                this.openEditor((Player)who, id);
            });
        }
        if (n == 6) {
            g.button(32, AuroraItems.icon(Material.RECOVERY_COMPASS, "&b\u041e\u0431\u043d\u043e\u0432\u0438\u0442\u044c \u0443 \u043e\u043d\u043b\u0430\u0439\u043d-\u0438\u0433\u0440\u043e\u043a\u043e\u0432", "&7\u0421\u043e\u0445\u0440\u0430\u043d\u044f\u044e\u0442\u0441\u044f \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446, \u0437\u0430\u0440\u044f\u0434\u044b \u0438 \u0438\u0437\u043d\u043e\u0441"), who -> {
                int count = 0;
                for (Player online : Bukkit.getOnlinePlayers()) {
                    count += this.sync(online, id, true)[0];
                }
                AuroraItems.tell((CommandSender)who, AuroraItems.msg("workshop-sync", "updated", count, "skipped", 0));
                this.openEditor((Player)who, id);
            });
        }
        if (n == 6) {
            g.button(34, AuroraItems.icon(Material.COMPARATOR, "&e\u0410\u0432\u0442\u043e\u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u043f\u043e\u0441\u043b\u0435 \u043f\u0440\u0430\u0432\u043a\u0438", "&7\u0421\u0435\u0439\u0447\u0430\u0441: " + this.getConfig().getBoolean("auto-update-after-edit", false)), who -> {
                this.getConfig().set("auto-update-after-edit", (Object)(!this.getConfig().getBoolean("auto-update-after-edit", false) ? 1 : 0));
                this.saveConfig();
                this.openEditor((Player)who, id);
            });
        }
        g.fillBottom();
        g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.editorHome((Player)who, id));
        g.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        this.openMenu(p, g);
    }

    void editorHome(Player p, String id) {
        this.editorSections.remove(p.getUniqueId());
        this.openEditor(p, id);
    }

    private Gui editorButtons(String id) {
        ItemDef d = this.requireItem(id);
        Gui gui = new Gui(54, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430 \u00a78\u2022 \u00a7f" + id);
        gui.itemButton(4, this.build(d), who -> {
            if (who.hasPermission("auroraitems.give")) {
                this.give((Player)who, id);
            } else {
                AuroraItems.tell((CommandSender)who, AuroraItems.msg("no-permission", "permission", "auroraitems.give"));
            }
        });
        gui.button(10, AuroraItems.icon(Material.NAME_TAG, "&e\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435", "&7\u0422\u0435\u043a\u0443\u0449\u0435\u0435: " + (d.name.isEmpty() ? "\u043f\u043e \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u0443" : d.name), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u0432\u0432\u043e\u0434\u0430 \u0432 \u0447\u0430\u0442", "&7\u041e\u0434\u0438\u043d \u0434\u0435\u0444\u0438\u0441: \u0441\u0431\u0440\u043e\u0441"), who -> this.ask((Player)who, AuroraItems.msg("input-name", new Object[0]), () -> this.openEditor((Player)who, id), text -> {
            if (text.length() > 512) {
                throw new UserMessageException("error-name-too-long", new Object[0]);
            }
            this.change(id, edit -> {
                edit.name = text.equals("-") ? "" : text;
            });
            this.openEditor((Player)who, id);
        }, false));
        gui.button(12, AuroraItems.icon(Material.WRITABLE_BOOK, "&e\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435", "&7\u0421\u0442\u0440\u043e\u043a: " + d.lore.size(), "&7\u0414\u043e\u0431\u0430\u0432\u043b\u044f\u0439\u0442\u0435, \u0438\u0437\u043c\u0435\u043d\u044f\u0439\u0442\u0435 \u0438 \u0443\u0434\u0430\u043b\u044f\u0439\u0442\u0435", "&7\u043a\u0430\u0436\u0434\u0443\u044e \u0441\u0442\u0440\u043e\u043a\u0443 \u043f\u043e \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u0438"), who -> this.openLore((Player)who, id, 0));
        gui.button(14, AuroraItems.icon(d.material, "&e\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b", "&f" + d.material.name(), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0432\u044b\u0431\u0440\u0430\u0442\u044c \u0432 \u043c\u0435\u043d\u044e \u0438\u043b\u0438 \u0432\u0432\u0435\u0441\u0442\u0438"), who -> this.openMaterials((Player)who, id, 0));
        gui.button(16, AuroraItems.icon(Material.ANVIL, "&e\u0410\u0442\u0440\u0438\u0431\u0443\u0442\u044b", "&7\u041c\u043e\u0434\u0438\u0444\u0438\u043a\u0430\u0442\u043e\u0440\u043e\u0432: " + d.mods.size(), "&7\u0422\u0438\u043f, \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435, \u043e\u043f\u0435\u0440\u0430\u0446\u0438\u044f, \u0441\u043b\u043e\u0442", "&8\u0421\u0432\u043e\u0438 \u0430\u0442\u0440\u0438\u0431\u0443\u0442\u044b \u0437\u0430\u043c\u0435\u043d\u044f\u044e\u0442 \u0441\u0442\u0430\u043d\u0434\u0430\u0440\u0442\u043d\u044b\u0435"), who -> this.openAttributes((Player)who, id, 0));
        gui.button(22, AuroraItems.icon(d.material == Material.PLAYER_HEAD ? Material.PLAYER_HEAD : Material.BARRIER, "&e\u0422\u0435\u043a\u0441\u0442\u0443\u0440\u0430 \u0433\u043e\u043b\u043e\u0432\u044b", "&7\u0422\u043e\u043b\u044c\u043a\u043e \u0434\u043b\u044f PLAYER_HEAD", d.texture.isEmpty() ? "&7\u0422\u0435\u043a\u0441\u0442\u0443\u0440\u0430 \u043d\u0435 \u0437\u0430\u0434\u0430\u043d\u0430" : "&a\u0422\u0435\u043a\u0441\u0442\u0443\u0440\u0430 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0430", "&7\u0412\u0432\u043e\u0434: basehead-<base64>", "&7\u041e\u0434\u0438\u043d \u0434\u0435\u0444\u0438\u0441: \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0442\u0435\u043a\u0441\u0442\u0443\u0440\u0443"), who -> {
            if (this.requireItem((String)id).material != Material.PLAYER_HEAD) {
                AuroraItems.tell((CommandSender)who, AuroraItems.msg("head-material-required", new Object[0]));
                return;
            }
            this.ask((Player)who, AuroraItems.msg("input-head-texture", new Object[0]), () -> this.openEditor((Player)who, id), text -> {
                String texture = text.equals("-") ? "" : HeadTexture.normalize(text);
                this.change(id, edit -> {
                    edit.texture = texture;
                });
                this.openEditor((Player)who, id);
            }, true);
        });
        gui.button(20, AuroraItems.icon(Material.ENDER_EYE, "&e\u041e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043e\u043a", "&7\u0421\u043a\u0440\u044b\u0442\u043e \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0439: " + d.hiddenFlags.size(), "&7\u0410\u0442\u0440\u0438\u0431\u0443\u0442\u044b, \u0437\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f \u0438 \u0434\u0440\u0443\u0433\u043e\u0435"), who -> this.openFlags((Player)who, id));
        gui.button(24, AuroraItems.icon(d.allowPlacement ? Material.GRASS_BLOCK : Material.BARRIER, "&e\u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430: " + (d.allowPlacement ? "&a\u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0430" : "&c\u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u0430"), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c", "&7\u0411\u043b\u043e\u043a\u0438, \u0433\u043e\u043b\u043e\u0432\u044b, \u0440\u0430\u043c\u043a\u0438, \u0441\u0442\u043e\u0439\u043a\u0438,", "&7\u043b\u043e\u0434\u043a\u0438, \u0432\u0430\u0433\u043e\u043d\u0435\u0442\u043a\u0438, \u0432\u0451\u0434\u0440\u0430 \u0438 \u044f\u0439\u0446\u0430 \u043f\u0440\u0438\u0437\u044b\u0432\u0430", "&8\u0417\u0430\u043f\u0440\u0435\u0442 \u0434\u0435\u0439\u0441\u0442\u0432\u0443\u0435\u0442 \u0438 \u043d\u0430 \u0443\u0436\u0435 \u0432\u044b\u0434\u0430\u043d\u043d\u044b\u0435"), who -> {
            this.change(id, edit -> {
                edit.allowPlacement = !edit.allowPlacement;
            });
            this.openEditor((Player)who, id);
        });
        gui.button(19, AuroraItems.icon(Material.ENCHANTED_BOOK, "&e\u0417\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f", "&7\u041d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u043e: " + d.extra.enchants.size()), who -> this.openEnchants((Player)who, id, 0));
        gui.button(21, AuroraItems.icon(Material.PAINTING, "&eCustomModelData", "&7\u0417\u043d\u0430\u0447\u0435\u043d\u0438\u0435: " + Objects.toString(d.extra.model, "\u043d\u0435\u0442"), "&7\u0414\u043b\u044f \u043c\u043e\u0434\u0435\u043b\u0438 \u043d\u0443\u0436\u0435\u043d \u0440\u0435\u0441\u0443\u0440\u0441\u043f\u0430\u043a"), who -> this.ask((Player)who, AuroraItems.msg("input-model", new Object[0]), () -> this.openEditor((Player)who, id), text -> {
            Integer model = text.equals("-") ? null : Integer.valueOf(Extras.integer(text, 0, Integer.MAX_VALUE));
            this.change(id, edit -> {
                edit.extra.model = model;
            });
            this.openEditor((Player)who, id);
        }, false));
        gui.button(23, AuroraItems.icon(Material.GLOWSTONE_DUST, "&e\u0421\u0432\u0435\u0447\u0435\u043d\u0438\u0435: " + (d.extra.glow ? "&a\u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "&c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e"), "&7\u0411\u0435\u0437 \u0431\u043e\u043d\u0443\u0441\u043e\u0432 \u043e\u0442 \u0437\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u0439"), who -> {
            this.change(id, edit -> {
                edit.extra.glow = !edit.extra.glow;
            });
            this.openEditor((Player)who, id);
        });
        gui.button(25, AuroraItems.icon(Material.IRON_BARS, "&e\u041e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + d.extra.rules.size()), who -> this.openRules((Player)who, id));
        gui.button(28, AuroraItems.icon(Material.CHEST, "&e\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u044f", "&7" + (d.extra.category.isEmpty() ? "\u0411\u0435\u0437 \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438" : d.extra.category)), who -> this.ask((Player)who, AuroraItems.msg("input-category", new Object[0]), () -> this.openEditor((Player)who, id), text -> {
            if (text.length() > 40) {
                throw new UserMessageException("error-category-too-long", new Object[0]);
            }
            this.change(id, edit -> {
                edit.extra.category = text.equals("-") ? "" : text.trim();
            });
            this.openEditor((Player)who, id);
        }, false));
        gui.button(29, AuroraItems.icon(Material.BLAZE_POWDER, "&e\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438 \u0438 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f", "&7\u041f\u041a\u041c / \u041b\u041a\u041c / Shift + \u041f\u041a\u041c"), who -> this.openAbilities((Player)who, id));
        gui.button(34, AuroraItems.icon(Material.TRIDENT, "&b\u0411\u043e\u0435\u0432\u044b\u0435 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438", "&7\u042d\u0444\u0444\u0435\u043a\u0442 \u043f\u0440\u0438 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0438 \u0438 \u0431\u043e\u043d\u0443\u0441 \u0443\u0440\u043e\u043d\u0430", "&7\u0422\u043e\u043b\u044c\u043a\u043e \u043f\u0440\u043e\u0442\u0438\u0432 \u0434\u0440\u0443\u0433\u043e\u0433\u043e \u0438\u0433\u0440\u043e\u043a\u0430"), who -> this.openCombat((Player)who, id));
        gui.button(31, AuroraItems.icon(Material.WRITABLE_BOOK, "&e\u0421\u043e\u0437\u0434\u0430\u0442\u044c \u043a\u043e\u043f\u0438\u044e", "&7\u041d\u043e\u0432\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0441 \u043d\u043e\u0432\u044b\u043c ID"), who -> this.ask((Player)who, AuroraItems.msg("input-copy-id", new Object[0]), () -> this.openEditor((Player)who, id), text -> {
            this.duplicate(id, (String)text);
            this.openEditor((Player)who, text.toLowerCase(Locale.ROOT));
        }, false));
        gui.button(33, AuroraItems.icon(Material.CLOCK, "&e\u041e\u0431\u043d\u043e\u0432\u0438\u0442\u044c \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0432 \u0440\u0443\u043a\u0435", new String[0]), who -> {
            AuroraItems.permission((CommandSender)who, "auroraitems.update");
            this.updateHand((Player)who);
        });
        gui.button(30, AuroraItems.icon(Material.CHEST, "&a\u0412\u044b\u0434\u0430\u0442\u044c \u0441\u0435\u0431\u0435", "&7\u041e\u0434\u0438\u043d \u044d\u043a\u0437\u0435\u043c\u043f\u043b\u044f\u0440 \u0442\u0435\u043a\u0443\u0449\u0435\u0433\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430"), who -> {
            if (!who.hasPermission("auroraitems.give")) {
                AuroraItems.tell((CommandSender)who, AuroraItems.msg("no-permission", "permission", "auroraitems.give"));
                return;
            }
            this.give((Player)who, id);
        });
        gui.button(32, AuroraItems.icon(Material.REDSTONE_BLOCK, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u043f\u0440\u0435\u0434\u043c\u0435\u0442", "&7\u0421 \u043f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0435\u043d\u0438\u0435\u043c"), who -> this.confirmDelete((Player)who, id));
        gui.fillBottom();
        gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041a \u0441\u043f\u0438\u0441\u043a\u0443", new String[0]), who -> this.openList((Player)who, 0));
        gui.button(49, AuroraItems.icon(Material.EMERALD, "&a\u0410\u0432\u0442\u043e\u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0438\u0435", "&7\u041a\u0430\u0436\u0434\u043e\u0435 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u0435 \u0441\u043e\u0445\u0440\u0430\u043d\u044f\u0435\u0442\u0441\u044f \u0441\u0440\u0430\u0437\u0443", "&7\u0414\u043b\u044f \u043d\u043e\u0432\u044b\u0445 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043e\u043a \u0432\u044b\u0434\u0430\u0439\u0442\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0437\u0430\u043d\u043e\u0432\u043e"), who -> AuroraItems.tell((CommandSender)who, AuroraItems.msg("already-saved", new Object[0])));
        return gui;
    }

    void openCombat(Player p, String id) {
        Gui g = new Gui(45, "\u00a75\u0411\u043e\u0435\u0432\u044b\u0435 \u043f\u0440\u0435\u0441\u0435\u0442\u044b");
        g.button(10, AuroraItems.icon(Material.POTION, "&e\u042d\u0444\u0444\u0435\u043a\u0442 \u043f\u0440\u0438 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0438", new String[0]), who -> this.openCombatPart((Player)who, id, true));
        g.button(12, AuroraItems.icon(Material.WATER_BUCKET, "&e\u0423\u0440\u043e\u043d \u043f\u043e \u043c\u043e\u043a\u0440\u043e\u0439 \u0446\u0435\u043b\u0438", new String[0]), who -> this.openCombatPart((Player)who, id, false));
        int[] slots = new int[]{14, 16, 28, 30};
        for (CombatTalent t : CombatTalent.values()) {
            g.button(slots[t.ordinal()], AuroraItems.icon(t.icon, "&e" + t.label, new String[0]), who -> this.openTalent((Player)who, id, t));
        }
        g.button(32, AuroraItems.icon(Material.BLAZE_POWDER, "&e\u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438", "&7\u0421\u043e\u0431\u044b\u0442\u0438\u0435 \u2192 \u0443\u0441\u043b\u043e\u0432\u0438\u044f \u2192 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f"), who -> this.workshopMenus.rules((Player)who, id, 0));
        g.fillBottom();
        g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.editorHome((Player)who, id));
        g.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        this.openMenu(p, g);
    }

    private void openCombatPart(Player p, String id, boolean effect) {
        int[] nArray;
        Gui all = this.combatButtons(id);
        Gui g = new Gui(45, effect ? "\u00a75\u042d\u0444\u0444\u0435\u043a\u0442 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u044f" : "\u00a75\u041c\u043e\u043a\u0440\u0430\u044f \u0446\u0435\u043b\u044c");
        if (effect) {
            int[] nArray2 = new int[7];
            nArray2[0] = 10;
            nArray2[1] = 11;
            nArray2[2] = 12;
            nArray2[3] = 13;
            nArray2[4] = 14;
            nArray2[5] = 15;
            nArray = nArray2;
            nArray2[6] = 16;
        } else {
            int[] nArray3 = new int[4];
            nArray3[0] = 28;
            nArray3[1] = 29;
            nArray3[2] = 30;
            nArray = nArray3;
            nArray3[3] = 31;
        }
        int[] keys = nArray;
        int[] slots = new int[]{10, 12, 14, 16, 28, 30, 32};
        for (int i = 0; i < keys.length; ++i) {
            int key = keys[i];
            g.button(slots[i], all.inventory.getItem(key), all.actions.get(key));
        }
        g.fillBottom();
        g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041a \u0431\u043e\u0435\u0432\u044b\u043c \u043f\u0440\u0435\u0441\u0435\u0442\u0430\u043c", new String[0]), who -> this.openCombat((Player)who, id));
        this.openMenu(p, g);
    }

    private Gui combatButtons(String id) {
        CombatOptions c = this.requireItem((String)id).extra.combat;
        Gui gui = new Gui(54, "\u00a75\u0411\u043e\u0435\u0432\u044b\u0435 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438");
        gui.button(10, AuroraItems.icon(Material.POTION, "&e\u042d\u0444\u0444\u0435\u043a\u0442: " + (c.effectEnabled ? "&a\u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "&c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d"), "&7\u0422\u043e\u043b\u044c\u043a\u043e \u0443\u0441\u043f\u0435\u0448\u043d\u044b\u0439 \u0443\u0440\u043e\u043d \u0434\u0440\u0443\u0433\u043e\u043c\u0443 \u0438\u0433\u0440\u043e\u043a\u0443"), who -> {
            this.change(id, d -> {
                d.extra.combat.effectEnabled = !d.extra.combat.effectEnabled;
            });
            this.openCombat((Player)who, id);
        });
        gui.button(11, AuroraItems.icon(Material.TIPPED_ARROW, "&e\u0422\u0438\u043f \u044d\u0444\u0444\u0435\u043a\u0442\u0430: " + c.effect, "&7\u041d\u0430\u043f\u0440\u0438\u043c\u0435\u0440 SLOW / SLOWNESS", "&7\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u044b \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u044b"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-effect", new Object[0]), () -> this.openCombat((Player)who, id), text -> {
            String n = CombatOptions.effectName(text);
            this.change(id, d -> {
                d.extra.combat.effect = n;
            });
            this.openCombat((Player)who, id);
        }, false));
        gui.button(12, AuroraItems.icon(Material.GLOWSTONE_DUST, "&e\u0423\u0440\u043e\u0432\u0435\u043d\u044c: " + c.level, "&7I = 1, II = 2"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-level", new Object[0]), () -> this.openCombat((Player)who, id), text -> {
            int n = Extras.integer(text, 1, 255);
            this.change(id, d -> {
                d.extra.combat.level = n;
            });
            this.openCombat((Player)who, id);
        }, false));
        gui.button(13, AuroraItems.icon(Material.CLOCK, "&e\u0414\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c: " + (double)c.durationTicks / 20.0 + " \u0441\u0435\u043a.", "&7\u0411\u043e\u043b\u0435\u0435 \u0441\u0438\u043b\u044c\u043d\u044b\u0439 \u0418\u041b\u0418 \u0434\u043e\u043b\u0433\u0438\u0439 \u044d\u0444\u0444\u0435\u043a\u0442", "&7\u0441\u043e\u0445\u0440\u0430\u043d\u044f\u0435\u0442\u0441\u044f \u0431\u0435\u0437 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u0439"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-duration", new Object[0]), () -> this.openCombat((Player)who, id), text -> {
            int ticks = (int)Math.round(Extras.decimal(text, 0.05, 3600.0) * 20.0);
            this.change(id, d -> {
                d.extra.combat.durationTicks = ticks;
            });
            this.openCombat((Player)who, id);
        }, false));
        gui.button(14, AuroraItems.icon(Material.REPEATER, "&e\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430: " + c.cooldown + " \u0441\u0435\u043a.", "&7\u041e\u0431\u0449\u0430\u044f \u0434\u043b\u044f \u0432\u0441\u0435\u0445 \u043a\u043e\u043f\u0438\u0439 \u043e\u0434\u043d\u043e\u0433\u043e ID", "&7\u041d\u0430 \u043a\u0430\u0436\u0434\u043e\u0433\u043e \u0430\u0442\u0430\u043a\u0443\u044e\u0449\u0435\u0433\u043e \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-cooldown", new Object[0]), () -> this.openCombat((Player)who, id), text -> {
            double n = Extras.decimal(text, 0.0, 86400.0);
            this.change(id, d -> {
                d.extra.combat.cooldown = n;
            });
            this.openCombat((Player)who, id);
        }, false));
        gui.button(15, AuroraItems.icon(Material.TRIDENT, "&e\u042d\u0444\u0444\u0435\u043a\u0442 \u2014 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0435", "&7" + c.effectHit.label, "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0438\u0439 \u0432\u0430\u0440\u0438\u0430\u043d\u0442"), who -> {
            this.change(id, d -> {
                d.extra.combat.effectHit = d.extra.combat.effectHit.next();
            });
            this.openCombat((Player)who, id);
        });
        gui.button(16, AuroraItems.icon(Material.WATER_BUCKET, "&e\u0423\u0441\u043b\u043e\u0432\u0438\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u0430", "&7" + c.effectCondition.label), who -> {
            this.change(id, d -> {
                d.extra.combat.effectCondition = d.extra.combat.effectCondition.next();
            });
            this.openCombat((Player)who, id);
        });
        gui.button(28, AuroraItems.icon(Material.DIAMOND_SWORD, "&e\u0411\u043e\u043d\u0443\u0441 \u0443\u0440\u043e\u043d\u0430: " + (c.damageEnabled ? "&a\u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "&c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d"), "&7\u0418\u0437\u043c\u0435\u043d\u044f\u0435\u0442 \u0431\u0430\u0437\u043e\u0432\u044b\u0439 \u0443\u0440\u043e\u043d \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u044f", "&7\u041d\u0435 \u0441\u043e\u0437\u0434\u0430\u0451\u0442 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u044b\u0439 \u0443\u0434\u0430\u0440"), who -> {
            this.change(id, d -> {
                d.extra.combat.damageEnabled = !d.extra.combat.damageEnabled;
            });
            this.openCombat((Player)who, id);
        });
        gui.button(29, AuroraItems.icon(Material.REDSTONE, "&e\u0411\u043e\u043d\u0443\u0441: +" + String.format(Locale.ROOT, "%.2f", (c.multiplier - 1.0) * 100.0) + "%", "&7\u0411\u0440\u043e\u043d\u044f \u0443\u0447\u0438\u0442\u044b\u0432\u0430\u0435\u0442\u0441\u044f \u043e\u0431\u044b\u0447\u043d\u044b\u043c \u043e\u0431\u0440\u0430\u0437\u043e\u043c"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-damage", new Object[0]), () -> this.openCombat((Player)who, id), text -> {
            double n = Extras.decimal(text, 0.0, 9900.0);
            this.change(id, d -> {
                d.extra.combat.multiplier = 1.0 + n / 100.0;
            });
            this.openCombat((Player)who, id);
        }, false));
        gui.button(30, AuroraItems.icon(Material.TRIDENT, "&e\u0411\u043e\u043d\u0443\u0441 \u2014 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0435", "&7" + c.damageHit.label), who -> {
            this.change(id, d -> {
                d.extra.combat.damageHit = d.extra.combat.damageHit.next();
            });
            this.openCombat((Player)who, id);
        });
        gui.button(31, AuroraItems.icon(Material.WATER_BUCKET, "&e\u0423\u0441\u043b\u043e\u0432\u0438\u0435 \u0431\u043e\u043d\u0443\u0441\u0430", "&7" + c.damageCondition.label), who -> {
            this.change(id, d -> {
                d.extra.combat.damageCondition = d.extra.combat.damageCondition.next();
            });
            this.openCombat((Player)who, id);
        });
        gui.button(44, AuroraItems.icon(Material.BOOK, "&b\u041f\u0440\u0430\u0432\u0438\u043b\u0430 \u0431\u043e\u0435\u0432\u044b\u0445 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0435\u0439", "&7\u041c\u043e\u0431\u044b \u0438 \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u043d\u0435 \u0437\u0430\u0442\u0440\u0430\u0433\u0438\u0432\u0430\u044e\u0442\u0441\u044f", "&7\u0429\u0438\u0442 \u0438 \u043e\u0442\u043c\u0435\u043d\u0451\u043d\u043d\u044b\u0439 \u0443\u0440\u043e\u043d: \u0431\u0435\u0437 \u044d\u0444\u0444\u0435\u043a\u0442\u0430", "&7\u0411\u0435\u0437 \u044d\u0444\u0444\u0435\u043a\u0442\u0430 \u2014 \u0431\u0435\u0437 \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0438", "&7\u0414\u043e\u0436\u0434\u044c: \u043d\u0435 \u043a\u0440\u044b\u0448\u0430, \u0441\u043d\u0435\u0433 \u0438\u043b\u0438 \u0441\u0443\u0445\u043e\u0439 \u0431\u0438\u043e\u043c", "&7\u042d\u0444\u0444\u0435\u043a\u0442 \u043f\u0440\u0438\u043c\u0435\u043d\u044f\u0435\u0442\u0441\u044f \u043d\u0430 \u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0435\u043c \u0442\u0438\u043a\u0435", "&7\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0438 lore \u043c\u0435\u043d\u044f\u044e\u0442\u0441\u044f \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e"), who -> {});
        for (CombatTalent talent : CombatTalent.values()) {
            CombatTalent.Settings setting = c.skills.get((Object)talent);
            gui.button(37 + talent.ordinal(), AuroraItems.icon(talent.icon, "&b" + talent.label, setting.enabled ? "&a\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "&7\u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c"), who -> this.openTalent((Player)who, id, talent));
        }
        gui.fillBottom();
        gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        return gui;
    }

    private void openTalent(Player p, String id, CombatTalent talent) {
        String[] stringArray;
        CombatTalent.Settings s = this.requireItem((String)id).extra.combat.skills.get((Object)talent);
        Gui gui = new Gui(36, "\u00a75" + talent.label);
        gui.button(10, AuroraItems.icon(talent.icon, "&e" + talent.label + ": " + (s.enabled ? "&a\u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "&c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e"), "&7\u0422\u043e\u043b\u044c\u043a\u043e \u0443\u0441\u043f\u0435\u0448\u043d\u044b\u0439 \u0443\u0434\u0430\u0440 \u043f\u043e \u0434\u0440\u0443\u0433\u043e\u043c\u0443 \u0438\u0433\u0440\u043e\u043a\u0443"), who -> {
            this.change(id, d -> {
                d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).enabled = !d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).enabled;
            });
            this.openTalent((Player)who, id, talent);
        });
        gui.button(11, AuroraItems.icon(Material.REDSTONE, "&e" + talent.amountLabel, "&f" + s.amount), who -> this.ask((Player)who, AuroraItems.msg("input-talent-value", "setting", talent.amountLabel, "min", talent.min, "max", talent.max), () -> this.openTalent((Player)who, id, talent), text -> {
            double n = talent == CombatTalent.IGNITE ? (double)Extras.integer(text, 1, 30) : Extras.decimal(text, talent.min, talent.max);
            this.change(id, d -> {
                d.extra.combat.skills.get((Object)((Object)((Object)((Object)((Object)talent))))).amount = n;
            });
            this.openTalent((Player)who, id, talent);
        }, false));
        if (!talent.secondaryKey.isEmpty()) {
            gui.button(12, AuroraItems.icon(Material.GLOWSTONE_DUST, "&e" + talent.secondaryLabel, "&f" + s.secondary, "&7HP: 2 \u0435\u0434\u0438\u043d\u0438\u0446\u044b = 1 \u0441\u0435\u0440\u0434\u0435\u0447\u043a\u043e"), who -> this.ask((Player)who, AuroraItems.msg("input-talent-value", "setting", talent.secondaryLabel, "min", talent.secondaryMin, "max", talent.secondaryMax), () -> this.openTalent((Player)who, id, talent), text -> {
                double n = Extras.decimal(text, talent.secondaryMin, talent.secondaryMax);
                this.change(id, d -> {
                    d.extra.combat.skills.get((Object)((Object)((Object)((Object)((Object)talent))))).secondary = n;
                });
                this.openTalent((Player)who, id, talent);
            }, false));
        }
        if (talent != CombatTalent.EXECUTE) {
            gui.button(13, AuroraItems.icon(Material.CLOCK, "&e\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430: " + s.cooldown + " \u0441\u0435\u043a.", "&7\u041d\u0430 \u0438\u0433\u0440\u043e\u043a\u0430 + ID \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 + \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044c", "&7\u0421\u043c\u0435\u043d\u0430 \u043a\u043e\u043f\u0438\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 \u043d\u0435 \u0441\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u0435\u0442"), who -> this.ask((Player)who, AuroraItems.msg("input-combat-cooldown", new Object[0]), () -> this.openTalent((Player)who, id, talent), text -> {
                double n = Extras.decimal(text, 0.0, 86400.0);
                this.change(id, d -> {
                    d.extra.combat.skills.get((Object)((Object)((Object)((Object)((Object)talent))))).cooldown = n;
                });
                this.openTalent((Player)who, id, talent);
            }, false));
        }
        gui.button(14, AuroraItems.icon(Material.IRON_SWORD, "&e\u0422\u0438\u043f \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u044f", "&7" + s.hit.label), who -> {
            this.change(id, d -> {
                d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).hit = d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).hit.next();
            });
            this.openTalent((Player)who, id, talent);
        });
        if (talent != CombatTalent.IGNITE) {
            gui.button(15, AuroraItems.icon(Material.WATER_BUCKET, "&e\u0423\u0441\u043b\u043e\u0432\u0438\u0435", "&7" + s.condition.label), who -> {
                this.change(id, d -> {
                    d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).condition = d.extra.combat.skills.get((Object)((Object)((Object)((Object)talent)))).condition.next();
                });
                this.openTalent((Player)who, id, talent);
            });
        }
        switch (talent) {
            default: {
                throw new MatchException(null, null);
            }
            case LIFESTEAL: {
                String[] stringArray2 = new String[3];
                stringArray2[0] = "&7\u041b\u0435\u0447\u0438\u0442 \u043e\u0442 \u0443\u0440\u043e\u043d\u0430 \u043f\u043e\u0441\u043b\u0435 \u0431\u0440\u043e\u043d\u0438 \u0438 \u0441\u043e\u043f\u0440\u043e\u0442\u0438\u0432\u043b\u0435\u043d\u0438\u044f";
                stringArray2[1] = "&7\u041f\u043e\u0433\u043b\u043e\u0449\u0435\u043d\u0438\u0435 \u0438 \u0438\u0437\u0431\u044b\u0442\u043e\u0447\u043d\u044b\u0439 \u0443\u0440\u043e\u043d \u043d\u0435 \u043b\u0435\u0447\u0430\u0442";
                stringArray = stringArray2;
                stringArray2[2] = "&7\u041f\u043e\u043b\u043d\u043e\u0435 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u0435 / \u043e\u0442\u043c\u0435\u043d\u0430 \u043b\u0435\u0447\u0435\u043d\u0438\u044f: \u0431\u0435\u0437 \u041a\u0414";
                break;
            }
            case EXECUTE: {
                String[] stringArray3 = new String[3];
                stringArray3[0] = "&7\u0411\u043e\u043d\u0443\u0441, \u0435\u0441\u043b\u0438 HP \u0446\u0435\u043b\u0438 \u043d\u0435 \u0432\u044b\u0448\u0435 \u043f\u043e\u0440\u043e\u0433\u0430";
                stringArray3[1] = "&7\u0411\u043e\u043d\u0443\u0441\u044b \u043f\u0440\u043e\u0446\u0435\u043d\u0442\u043e\u0432 \u043a \u0431\u0430\u0437\u043e\u0432\u043e\u043c\u0443 \u0443\u0440\u043e\u043d\u0443 \u0441\u0443\u043c\u043c\u0438\u0440\u0443\u044e\u0442\u0441\u044f";
                stringArray = stringArray3;
                stringArray3[2] = "&7\u041d\u0435\u0442 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e\u0433\u043e \u0443\u0434\u0430\u0440\u0430 \u0438 \u043d\u0435\u0442 \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0438";
                break;
            }
            case KNOCKBACK: {
                String[] stringArray4 = new String[3];
                stringArray4[0] = "&7\u0414\u043e\u0431\u0430\u0432\u043b\u044f\u0435\u0442 \u0438\u043c\u043f\u0443\u043b\u044c\u0441 \u043e\u0442 \u0430\u0442\u0430\u043a\u0443\u044e\u0449\u0435\u0433\u043e \u043a \u0446\u0435\u043b\u0438";
                stringArray4[1] = "&7\u0423\u0447\u0438\u0442\u044b\u0432\u0430\u0435\u0442 \u043e\u0442\u043c\u0435\u043d\u0443 \u0441\u043e\u0431\u044b\u0442\u0438\u044f \u0441\u043a\u043e\u0440\u043e\u0441\u0442\u0438";
                stringArray = stringArray4;
                stringArray4[2] = "&7\u041d\u0435 \u0434\u043e\u0431\u0430\u0432\u043b\u044f\u0435\u0442 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u044b\u0439 \u0443\u0434\u0430\u0440";
                break;
            }
            case IGNITE: {
                String[] stringArray5 = new String[4];
                stringArray5[0] = "&7\u041e\u0431\u044b\u0447\u043d\u043e\u0435 \u0433\u043e\u0440\u0435\u043d\u0438\u0435 \u0431\u0435\u0437 \u043c\u043e\u043b\u043d\u0438\u0438 \u0438 \u0432\u0437\u0440\u044b\u0432\u0430";
                stringArray5[1] = "&7\u0412\u043e\u0434\u0430, \u0434\u043e\u0436\u0434\u044c \u0438 \u043e\u0433\u043d\u0435\u0441\u0442\u043e\u0439\u043a\u043e\u0441\u0442\u044c: \u0431\u0435\u0437 \u0441\u0440\u0430\u0431\u0430\u0442\u044b\u0432\u0430\u043d\u0438\u044f";
                stringArray5[2] = "&7\u041e\u0433\u043d\u0435\u0443\u043f\u043e\u0440\u043d\u043e\u0441\u0442\u044c \u0431\u0440\u043e\u043d\u0438 \u0441\u043e\u043a\u0440\u0430\u0449\u0430\u0435\u0442 \u0433\u043e\u0440\u0435\u043d\u0438\u0435";
                stringArray = stringArray5;
                stringArray5[3] = "&7\u0411\u043e\u043b\u0435\u0435 \u0434\u043e\u043b\u0433\u043e\u0435 \u0433\u043e\u0440\u0435\u043d\u0438\u0435 \u043d\u0435 \u0441\u043e\u043a\u0440\u0430\u0449\u0430\u0435\u0442\u0441\u044f";
            }
        }
        String[] help = stringArray;
        gui.button(22, AuroraItems.icon(Material.BOOK, "&b\u041a\u0430\u043a \u0440\u0430\u0431\u043e\u0442\u0430\u0435\u0442", help), who -> {});
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u0431\u043e\u0435\u0432\u044b\u043c \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044f\u043c", new String[0]), who -> this.openCombat((Player)who, id));
        this.openMenu(p, gui);
    }

    private void openEnchants(Player p, String id, int requestedPage) {
        ItemDef d = this.requireItem(id);
        List<Enchantment> all = Arrays.stream(Enchantment.values()).sorted(Comparator.comparing(en -> en.getKey().toString())).toList();
        int pages = Math.max(1, (all.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u0417\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < all.size(); ++i) {
            Enchantment en2 = all.get(page * 21 + i);
            int level = d.extra.enchants.getOrDefault(en2, 0);
            gui.button(i, AuroraItems.icon(level > 0 ? Material.ENCHANTED_BOOK : Material.BOOK, "&e" + en2.getKey().getKey(), "&7\u0423\u0440\u043e\u0432\u0435\u043d\u044c: " + level, "&7\u0412\u0430\u043d\u0438\u043b\u044c\u043d\u044b\u0439 \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c: " + en2.getMaxLevel(), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u0432\u0432\u043e\u0434\u0430. 0 \u2014 \u0443\u0434\u0430\u043b\u0438\u0442\u044c", "&8\u041d\u0435\u0441\u043e\u0432\u043c\u0435\u0441\u0442\u0438\u043c\u044b\u0435 \u0437\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f \u0442\u043e\u0436\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u044b"), who -> this.ask((Player)who, AuroraItems.msg("input-enchantment-level", "enchantment", en2.getKey().getKey()), () -> this.openEnchants((Player)who, id, page), text -> {
                int n = Extras.integer(text, 0, Short.MAX_VALUE);
                this.change(id, edit -> {
                    if (n == 0) {
                        edit.extra.enchants.remove(en2);
                    } else {
                        edit.extra.enchants.put(en2, n);
                    }
                });
                this.openEnchants((Player)who, id, page);
            }, false));
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openEnchants((Player)who, id, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        gui.button(50, AuroraItems.icon(Material.RED_DYE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0432\u0441\u0435 \u0437\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f", new String[0]), who -> {
            this.change(id, edit -> edit.extra.enchants.clear());
            this.openEnchants((Player)who, id, page);
        });
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openEnchants((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    void openRules(Player p, String id) {
        ItemDef d = this.requireItem(id);
        Gui gui = new Gui(36, "\u00a75\u041e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
        for (Extras.Rule rule : Extras.Rule.values()) {
            gui.button(10 + rule.ordinal(), AuroraItems.icon(d.extra.rules.contains((Object)rule) ? Material.RED_DYE : Material.GRAY_DYE, "&e" + rule.label, d.extra.rules.contains((Object)rule) ? "&c\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "&7\u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c"), who -> {
                this.change(id, edit -> {
                    if (!edit.extra.rules.remove((Object)rule)) {
                        edit.extra.rules.add(rule);
                    }
                });
                this.openRules((Player)who, id);
            });
        }
        gui.button(22, AuroraItems.icon(Material.BOOK, "&e\u041e \u043f\u0440\u0438\u0432\u044f\u0437\u043a\u0435", "&7\u0412\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0437\u0430\u0434\u0430\u0451\u0442\u0441\u044f \u043f\u0440\u0438 \u0432\u044b\u0434\u0430\u0447\u0435", "&7\u041d\u0435\u043b\u044c\u0437\u044f \u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c, \u0432\u044b\u0431\u0440\u043e\u0441\u0438\u0442\u044c,", "&7\u043f\u0435\u0440\u0435\u0440\u0430\u0431\u043e\u0442\u0430\u0442\u044c \u0438\u043b\u0438 \u0443\u0431\u0440\u0430\u0442\u044c \u0432 \u043a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440", "&7\u041f\u043e\u0441\u043b\u0435 \u0441\u043c\u0435\u0440\u0442\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0432\u043e\u0437\u0432\u0440\u0430\u0449\u0430\u0435\u0442\u0441\u044f", "&7\u041f\u0440\u0438 \u043f\u043e\u043b\u043d\u043e\u043c \u0438\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u0435: /aitems reclaim"), who -> {});
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        this.openMenu(p, gui);
    }

    private void openCategories(Player p, int requestedPage) {
        List<String> categories = this.items.values().stream().map(d -> d.extra.category).distinct().sorted().toList();
        int pages = Math.max(1, (categories.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438 \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < categories.size(); ++i) {
            String category = categories.get(page * 21 + i);
            long count = this.items.values().stream().filter(d -> d.extra.category.equals(category)).count();
            gui.button(i, AuroraItems.icon(Material.CHEST, "&e" + (category.isEmpty() ? "\u0411\u0435\u0437 \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438" : category), "&7\u041f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432: " + count), who -> {
                this.categoryFilters.put(who.getUniqueId(), category);
                this.openList((Player)who, 0);
            });
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openCategories((Player)who, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.ARROW, "&e\u041a \u0441\u043f\u0438\u0441\u043a\u0443", new String[0]), who -> this.openList((Player)who, 0));
        gui.button(49, AuroraItems.icon(Material.LIME_DYE, "&a\u0412\u0441\u0435 \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438", new String[0]), who -> {
            this.categoryFilters.remove(who.getUniqueId());
            this.openList((Player)who, 0);
        });
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openCategories((Player)who, page + 1));
        }
        this.openMenu(p, gui);
    }

    private void openDeleted(Player p, int requestedPage) {
        List<Path> files;
        try {
            Path dir = this.getDataFolder().toPath().resolve("deleted");
            Files.createDirectories(dir, new FileAttribute[0]);
            try (Stream<Path> stream = Files.list(dir);){
                files = stream.filter(f -> f.getFileName().toString().matches("deleted-[a-zA-Z0-9_-]+\\.yml")).sorted(Comparator.reverseOrder()).toList();
            }
        }
        catch (IOException e) {
            throw new UserMessageException("error-archive-read-failed", new Object[0]);
        }
        int pages = Math.max(1, (files.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u0423\u0434\u0430\u043b\u0451\u043d\u043d\u044b\u0435 \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < files.size(); ++i) {
            String file = files.get(page * 21 + i).getFileName().toString();
            try {
                ItemDef d = this.readArchive(file);
                gui.button(i, AuroraItems.icon(d.material, "&e" + d.id, "&7\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u0438\u0442\u044c \u043f\u0440\u0435\u0434\u043c\u0435\u0442", "&8" + file), who -> {
                    if (this.items.containsKey(d.id)) {
                        this.ask((Player)who, AuroraItems.msg("input-restore-id", new Object[0]), () -> this.openDeleted((Player)who, page), text -> {
                            this.restoreGui(file, (String)text);
                            this.openEditor((Player)who, text.toLowerCase(Locale.ROOT));
                        }, false);
                    } else {
                        this.restoreGui(file, null);
                        this.openEditor((Player)who, d.id);
                    }
                });
                continue;
            }
            catch (Exception e) {
                gui.button(i, AuroraItems.icon(Material.BARRIER, "&c\u041f\u043e\u0432\u0440\u0435\u0436\u0434\u0451\u043d\u043d\u044b\u0439 \u0430\u0440\u0445\u0438\u0432", "&8" + file), who -> {});
            }
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openDeleted((Player)who, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.ARROW, "&e\u041a \u0441\u043f\u0438\u0441\u043a\u0443", new String[0]), who -> this.openList((Player)who, 0));
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openDeleted((Player)who, page + 1));
        }
        this.openMenu(p, gui);
    }

    private void restoreGui(String file, String proposed) {
        try {
            this.restore(file, proposed);
        }
        catch (IllegalArgumentException e) {
            throw e;
        }
        catch (Exception e) {
            throw new UserMessageException("error-restore-failed", "reason", e.getMessage());
        }
    }

    void openAbilities(Player p, String id) {
        ItemDef d = this.requireItem(id);
        Gui gui = new Gui(36, "\u00a75\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
        for (Extras.Trigger trigger : Extras.Trigger.values()) {
            Extras.Ability a = d.extra.abilities.get((Object)trigger);
            gui.button(11 + trigger.ordinal() * 2, AuroraItems.icon(Material.BLAZE_POWDER, "&e" + trigger.label, "&7\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u0439: " + a.actions.size(), "&7\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430: " + a.cooldown + " \u0441", a.enabled ? "&a\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u0430" : "&c\u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u0430"), who -> this.openActions((Player)who, id, trigger));
        }
        gui.button(22, AuroraItems.icon(Material.CLOCK, "&e\u041b\u0438\u043c\u0438\u0442 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0439", "&7" + (String)(d.extra.maxUses == 0 ? "\u0411\u0435\u0437 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u0439" : d.extra.maxUses + " \u043d\u0430 \u044d\u043a\u0437\u0435\u043c\u043f\u043b\u044f\u0440"), "&7\u041e\u0431\u0449\u0438\u0439 \u0434\u043b\u044f \u0432\u0441\u0435\u0445 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0435\u0439", "&7\u041f\u0440\u0438 \u0438\u0441\u0447\u0435\u0440\u043f\u0430\u043d\u0438\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u0441\u0447\u0435\u0437\u0430\u0435\u0442", "&7\u041f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u0441 \u043b\u0438\u043c\u0438\u0442\u043e\u043c \u0432\u044b\u0434\u0430\u044e\u0442\u0441\u044f \u043f\u043e \u043e\u0434\u043d\u043e\u043c\u0443"), who -> this.ask((Player)who, AuroraItems.msg("input-use-limit", new Object[0]), () -> this.openAbilities((Player)who, id), text -> {
            int n = Extras.integer(text, 0, 1000000);
            this.change(id, edit -> {
                edit.extra.maxUses = n;
            });
            this.openAbilities((Player)who, id);
        }, false));
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        this.openMenu(p, gui);
    }

    private void openActions(Player p, String id, Extras.Trigger trigger) {
        this.openActions(p, id, trigger, 0);
    }

    private void openActions(Player p, String id, Extras.Trigger trigger, int requested) {
        Extras.Ability a = this.requireItem((String)id).extra.abilities.get((Object)trigger);
        Gui gui = new Gui(54, "\u00a75\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u00a78\u2022 \u00a7f" + trigger.label);
        int pages = Math.max(1, (a.actions.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        for (int i = 0; i < 21 && page * 21 + i < a.actions.size(); ++i) {
            Extras.Act action = a.actions.get(page * 21 + i);
            gui.button(i, AuroraItems.icon(Material.PAPER, "&e" + (i + 1) + ". " + action.kind().label, "&f" + action.value(), "&7\u0418\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0438\u043b\u0438 \u0443\u0434\u0430\u043b\u0438\u0442\u044c"), who -> this.openAction((Player)who, id, trigger, action.uuid()));
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openActions((Player)who, id, trigger, page - 1));
        }
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.openActions((Player)who, id, trigger, page + 1));
        }
        gui.button(46, AuroraItems.icon(a.enabled ? Material.LIME_DYE : Material.GRAY_DYE, a.enabled ? "&a\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044c \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u0430" : "&c\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044c \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u0430", new String[0]), who -> {
            this.change(id, edit -> {
                edit.extra.abilities.get((Object)((Object)((Object)((Object)trigger)))).enabled = !edit.extra.abilities.get((Object)((Object)((Object)((Object)trigger)))).enabled;
            });
            this.openActions((Player)who, id, trigger);
        });
        gui.button(48, AuroraItems.icon(Material.ARROW, "&e\u041a \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044f\u043c", new String[0]), who -> this.openAbilities((Player)who, id));
        gui.button(49, AuroraItems.icon(Material.LIME_DYE, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435", "&7\u0412\u044b\u043f\u043e\u043b\u043d\u044f\u044e\u0442\u0441\u044f \u043f\u043e \u043f\u043e\u0440\u044f\u0434\u043a\u0443 \u0441\u0432\u0435\u0440\u0445\u0443 \u0432\u043d\u0438\u0437"), who -> this.chooseAction((Player)who, id, trigger));
        gui.button(50, AuroraItems.icon(Material.CLOCK, "&e\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430: " + a.cooldown + " \u0441", "&7\u041e\u0431\u0449\u0430\u044f \u0434\u043b\u044f \u0432\u0441\u0435\u0445 \u043a\u043e\u043f\u0438\u0439 \u044d\u0442\u043e\u0433\u043e ID", "&7\u0421\u043e\u0445\u0440\u0430\u043d\u044f\u0435\u0442\u0441\u044f \u043f\u0440\u0438 \u0432\u044b\u0445\u043e\u0434\u0435 \u0438 \u043f\u0435\u0440\u0435\u0437\u0430\u043f\u0443\u0441\u043a\u0435"), who -> this.ask((Player)who, AuroraItems.msg("input-cooldown", new Object[0]), () -> this.openActions((Player)who, id, trigger), text -> {
            double n = Extras.decimal(text, 0.0, 86400.0);
            this.change(id, edit -> {
                edit.extra.abilities.get((Object)((Object)((Object)((Object)((Object)trigger))))).cooldown = n;
            });
            this.openActions((Player)who, id, trigger);
        }, false));
        this.openMenu(p, gui);
    }

    private void chooseAction(Player p, String id, Extras.Trigger trigger) {
        this.requireItem(id);
        Gui gui = new Gui(27, "\u00a75\u0422\u0438\u043f \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f");
        for (Extras.Kind kind : Extras.Kind.values()) {
            gui.button(10 + kind.ordinal(), AuroraItems.icon(kind == Extras.Kind.CONSOLE_COMMAND ? Material.COMMAND_BLOCK : Material.PAPER, "&e" + kind.label, "&7" + AuroraItems.example(kind)), who -> {
                if (kind == Extras.Kind.CONSOLE_COMMAND) {
                    AuroraItems.permission((CommandSender)who, "auroraitems.console-actions");
                }
                this.ask((Player)who, AuroraItems.msg("input-action-add", "example", AuroraItems.example(kind)), () -> this.openActions((Player)who, id, trigger), text -> {
                    if (kind == Extras.Kind.CONSOLE_COMMAND) {
                        AuroraItems.permission((CommandSender)who, "auroraitems.console-actions");
                    }
                    Extras.validate(kind, text);
                    this.change(id, edit -> {
                        Extras.Ability a = edit.extra.abilities.get((Object)trigger);
                        if (a.actions.size() >= 32) {
                            throw new UserMessageException("error-too-many-actions", new Object[0]);
                        }
                        if (kind == Extras.Kind.STRUCTURE && a.actions.isEmpty()) {
                            a.cooldown = 15.0;
                        }
                        a.actions.add(new Extras.Act(UUID.randomUUID(), kind, text.trim()));
                    });
                    this.openActions((Player)who, id, trigger);
                }, false);
            });
        }
        gui.button(22, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.openActions((Player)who, id, trigger));
        this.openMenu(p, gui);
    }

    private static String example(Extras.Kind kind) {
        return switch (kind) {
            default -> throw new MatchException(null, null);
            case Extras.Kind.PLAYER_COMMAND -> "\u041a\u043e\u043c\u0430\u043d\u0434\u0430: say \u041f\u0440\u0438\u0432\u0435\u0442";
            case Extras.Kind.CONSOLE_COMMAND -> "\u041a\u043e\u043c\u0430\u043d\u0434\u0430: give %player% diamond 1";
            case Extras.Kind.EFFECT -> "\u042d\u0444\u0444\u0435\u043a\u0442: SPEED 2 10 (\u0442\u0438\u043f, \u0443\u0440\u043e\u0432\u0435\u043d\u044c, \u0441\u0435\u043a\u0443\u043d\u0434\u044b)";
            case Extras.Kind.PARTICLE -> "\u0427\u0430\u0441\u0442\u0438\u0446\u044b: FLAME 20 \u0438\u043b\u0438 REDSTONE 20 #FF5500";
            case Extras.Kind.SOUND -> "\u0417\u0432\u0443\u043a: ENTITY_PLAYER_LEVELUP 1 1";
            case Extras.Kind.STRUCTURE -> "cage.schem 15 0 -1 0 (\u0444\u0430\u0439\u043b, \u0441\u0435\u043a\u0443\u043d\u0434\u044b, dx dy dz)";
        };
    }

    private Extras.Act findAction(String id, Extras.Trigger trigger, UUID uuid) {
        return this.requireItem((String)id).extra.abilities.get((Object)((Object)trigger)).actions.stream().filter(a -> a.uuid().equals(uuid)).findFirst().orElseThrow(() -> new UserMessageException("error-action-not-found", new Object[0]));
    }

    private void openAction(Player p, String id, Extras.Trigger trigger, UUID uuid) {
        Extras.Act action = this.findAction(id, trigger, uuid);
        Gui gui = new Gui(36, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f");
        gui.button(4, AuroraItems.icon(Material.PAPER, "&e" + action.kind().label, "&f" + action.value()), who -> {});
        gui.button(11, AuroraItems.icon(Material.WRITABLE_BOOK, "&e\u0418\u0437\u043c\u0435\u043d\u0438\u0442\u044c", new String[0]), who -> {
            if (action.kind() == Extras.Kind.CONSOLE_COMMAND) {
                AuroraItems.permission((CommandSender)who, "auroraitems.console-actions");
            }
            this.ask((Player)who, AuroraItems.msg("input-action-edit", "example", AuroraItems.example(action.kind())), () -> this.openActions((Player)who, id, trigger), text -> {
                if (action.kind() == Extras.Kind.CONSOLE_COMMAND) {
                    AuroraItems.permission((CommandSender)who, "auroraitems.console-actions");
                }
                Extras.validate(action.kind(), text);
                this.change(id, edit -> {
                    List<Extras.Act> list = edit.extra.abilities.get((Object)((Object)((Object)((Object)((Object)trigger))))).actions;
                    for (int i = 0; i < list.size(); ++i) {
                        if (!list.get(i).uuid().equals(uuid)) continue;
                        list.set(i, new Extras.Act(uuid, action.kind(), text.trim()));
                        return;
                    }
                    throw new UserMessageException("error-action-not-found", new Object[0]);
                });
                this.openActions((Player)who, id, trigger);
            }, false);
            messages.literal((CommandSender)who, AuroraItems.msg("source-text", "value", action.value()));
        });
        gui.button(15, AuroraItems.icon(Material.RED_DYE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c", new String[0]), who -> {
            if (action.kind() == Extras.Kind.CONSOLE_COMMAND) {
                AuroraItems.permission((CommandSender)who, "auroraitems.console-actions");
            }
            this.change(id, edit -> edit.extra.abilities.get((Object)((Object)((Object)((Object)trigger)))).actions.removeIf(a -> a.uuid().equals(uuid)));
            this.openActions((Player)who, id, trigger);
        });
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f\u043c", new String[0]), who -> this.openActions((Player)who, id, trigger));
        this.openMenu(p, gui);
    }

    private void openLore(Player p, String id, int requestedPage) {
        ItemDef d = this.requireItem(id);
        List<String> expected = List.copyOf(d.lore);
        int pages = Math.max(1, (expected.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435 \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < expected.size(); ++i) {
            int index = page * 21 + i;
            String line = expected.get(index);
            gui.button(i, AuroraItems.icon(Material.PAPER, "&e\u0421\u0442\u0440\u043e\u043a\u0430 " + (index + 1), new String[]{line.isEmpty() ? "&8(\u043f\u0443\u0441\u0442\u0430\u044f \u0441\u0442\u0440\u043e\u043a\u0430)" : "&f" + line, "", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0438\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0438\u043b\u0438 \u0443\u0434\u0430\u043b\u0438\u0442\u044c"}), who -> this.openLoreLine((Player)who, id, index, expected));
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.openLore((Player)who, id, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.BARRIER, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        gui.button(49, AuroraItems.icon(Material.LIME_DYE, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443", "&7\u0412\u0432\u043e\u0434\u0438\u0442\u0441\u044f \u043e\u0434\u043d\u0430 \u0441\u0442\u0440\u043e\u043a\u0430, \u0431\u0435\u0437 \u0440\u0430\u0437\u0434\u0435\u043b\u0438\u0442\u0435\u043b\u0435\u0439", "&7\u0421\u0438\u043c\u0432\u043e\u043b | \u0442\u0435\u043f\u0435\u0440\u044c \u043e\u0431\u044b\u0447\u043d\u044b\u0439 \u0442\u0435\u043a\u0441\u0442"), who -> this.ask((Player)who, AuroraItems.msg("input-lore-add", new Object[0]), () -> this.openLore((Player)who, id, page), text -> {
            this.change(id, edit -> {
                AuroraItems.requireLoreSnapshot(edit, expected);
                edit.lore.add((String)text);
                AuroraItems.validateLore(edit.lore);
            });
            this.openLore((Player)who, id, (this.requireItem((String)id).lore.size() - 1) / 21);
        }, false));
        gui.button(50, AuroraItems.icon(Material.GLASS_PANE, "&b\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u043f\u0443\u0441\u0442\u0443\u044e \u0441\u0442\u0440\u043e\u043a\u0443", new String[0]), who -> {
            this.change(id, edit -> {
                AuroraItems.requireLoreSnapshot(edit, expected);
                edit.lore.add("");
                AuroraItems.validateLore(edit.lore);
            });
            this.openLore((Player)who, id, (this.requireItem((String)id).lore.size() - 1) / 21);
        });
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openLore((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    private void openLoreLine(Player p, String id, int index, List<String> expected) {
        AuroraItems.requireLoreSnapshot(this.requireItem(id), expected);
        if (index < 0 || index >= expected.size()) {
            throw new UserMessageException("error-lore-line-not-found", new Object[0]);
        }
        int page = index / 21;
        String line = expected.get(index);
        Gui gui = new Gui(36, "\u00a75\u0421\u0442\u0440\u043e\u043a\u0430 \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u044f \u00a78\u2022 \u00a7f" + (index + 1));
        gui.button(4, AuroraItems.icon(Material.PAPER, "&e\u0421\u0442\u0440\u043e\u043a\u0430 " + (index + 1), new String[]{line.isEmpty() ? "&8(\u043f\u0443\u0441\u0442\u0430\u044f \u0441\u0442\u0440\u043e\u043a\u0430)" : "&f" + line}), who -> {});
        gui.button(11, AuroraItems.icon(Material.WRITABLE_BOOK, "&e\u0418\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443", "&7\u041e\u0441\u0442\u0430\u043b\u044c\u043d\u044b\u0435 \u0441\u0442\u0440\u043e\u043a\u0438 \u043d\u0435 \u0438\u0437\u043c\u0435\u043d\u044f\u0442\u0441\u044f"), who -> {
            this.ask((Player)who, AuroraItems.msg("input-lore-edit", "line", index + 1), () -> this.openLore((Player)who, id, page), text -> {
                this.change(id, edit -> {
                    AuroraItems.requireLoreSnapshot(edit, expected);
                    edit.lore.set(index, (String)text);
                    AuroraItems.validateLore(edit.lore);
                });
                this.openLore((Player)who, id, page);
            }, false);
            messages.literal((CommandSender)who, AuroraItems.msg("source-text", "value", line));
        });
        gui.button(13, AuroraItems.icon(Material.GLASS_PANE, "&b\u0421\u0434\u0435\u043b\u0430\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443 \u043f\u0443\u0441\u0442\u043e\u0439", new String[0]), who -> {
            this.change(id, edit -> {
                AuroraItems.requireLoreSnapshot(edit, expected);
                edit.lore.set(index, "");
            });
            this.openLore((Player)who, id, page);
        });
        gui.button(15, AuroraItems.icon(Material.RED_DYE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443", "&7\u0423\u0434\u0430\u043b\u044f\u0435\u0442\u0441\u044f \u0442\u043e\u043b\u044c\u043a\u043e \u044d\u0442\u0430 \u0441\u0442\u0440\u043e\u043a\u0430"), who -> {
            this.change(id, edit -> {
                AuroraItems.requireLoreSnapshot(edit, expected);
                edit.lore.remove(index);
            });
            this.openLore((Player)who, id, page);
        });
        if (index > 0) {
            gui.button(20, AuroraItems.icon(Material.ARROW, "&e\u041f\u043e\u0434\u043d\u044f\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443", new String[0]), who -> {
                this.change(id, edit -> {
                    AuroraItems.requireLoreSnapshot(edit, expected);
                    Collections.swap(edit.lore, index, index - 1);
                });
                this.openLore((Player)who, id, (index - 1) / 21);
            });
        }
        if (index + 1 < expected.size()) {
            gui.button(24, AuroraItems.icon(Material.ARROW, "&e\u041e\u043f\u0443\u0441\u0442\u0438\u0442\u044c \u0441\u0442\u0440\u043e\u043a\u0443", new String[0]), who -> {
                this.change(id, edit -> {
                    AuroraItems.requireLoreSnapshot(edit, expected);
                    Collections.swap(edit.lore, index, index + 1);
                });
                this.openLore((Player)who, id, (index + 1) / 21);
            });
        }
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u044e", new String[0]), who -> this.openLore((Player)who, id, page));
        this.openMenu(p, gui);
    }

    private static void requireLoreSnapshot(ItemDef d, List<String> expected) {
        if (!d.lore.equals(expected)) {
            throw new UserMessageException("error-lore-concurrent-edit", new Object[0]);
        }
    }

    static void validateLore(List<String> lines) {
        if (lines.size() > 50) {
            throw new UserMessageException("error-lore-too-many-lines", new Object[0]);
        }
        if (lines.stream().anyMatch(line -> line.length() > 512)) {
            throw new UserMessageException("error-lore-line-too-long", new Object[0]);
        }
        if (lines.stream().mapToInt(String::length).sum() > 4096) {
            throw new UserMessageException("error-lore-too-long", new Object[0]);
        }
    }

    private void openFlags(Player p, String id) {
        this.openFlags(p, id, 0);
    }

    private void openFlags(Player p, String id, int requestedPage) {
        ItemDef d = this.requireItem(id);
        ItemFlag[] flags = ItemFlag.values();
        int pages = Math.max(1, (flags.length + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u041e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043e\u043a \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < flags.length; ++i) {
            ItemFlag flag = flags[page * 21 + i];
            boolean hidden = d.hiddenFlags.contains(flag);
            gui.button(i, AuroraItems.icon(hidden ? Material.RED_DYE : Material.LIME_DYE, "&e" + AuroraItems.flagName(flag), hidden ? "&c\u0421\u043a\u0440\u044b\u0442\u043e" : "&a\u041f\u043e\u043a\u0430\u0437\u044b\u0432\u0430\u0435\u0442\u0441\u044f", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c", "&8" + flag.name()), who -> {
                this.change(id, edit -> {
                    if (!edit.hiddenFlags.remove(flag)) {
                        edit.hiddenFlags.add(flag);
                    }
                });
                this.openFlags((Player)who, id, page);
            });
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.openFlags((Player)who, id, page - 1));
        }
        gui.button(47, AuroraItems.icon(Material.REDSTONE, "&c\u0421\u043a\u0440\u044b\u0442\u044c \u0432\u0441\u0435 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0438", "&7\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0439 \u043d\u0430 \u0441\u0435\u0440\u0432\u0435\u0440\u0435: " + flags.length, "&7\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0438 \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u0435 \u043e\u0441\u0442\u0430\u043d\u0443\u0442\u0441\u044f"), who -> {
            this.change(id, edit -> {
                edit.hiddenFlags = EnumSet.allOf(ItemFlag.class);
            });
            this.openFlags((Player)who, id, page);
        });
        gui.button(48, AuroraItems.icon(Material.GLOWSTONE_DUST, "&a\u041f\u043e\u043a\u0430\u0437\u0430\u0442\u044c \u0432\u0441\u0435 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0438", new String[0]), who -> {
            this.change(id, edit -> edit.hiddenFlags.clear());
            this.openFlags((Player)who, id, page);
        });
        gui.button(49, AuroraItems.icon(Material.NETHERITE_PICKAXE, "&e\u041d\u0435\u0440\u0430\u0437\u0440\u0443\u0448\u0438\u043c\u043e\u0441\u0442\u044c: " + (d.unbreakable ? "&a\u0432\u043a\u043b\u044e\u0447\u0435\u043d\u0430" : "&c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u0430"), "&7\u041e\u0442\u0434\u0435\u043b\u044c\u043d\u043e\u0435 \u0441\u0432\u043e\u0439\u0441\u0442\u0432\u043e, \u0430 \u043d\u0435 \u0441\u043a\u0440\u044b\u0442\u0438\u0435", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u043d\u0435 \u0442\u0435\u0440\u044f\u0435\u0442 \u043f\u0440\u043e\u0447\u043d\u043e\u0441\u0442\u044c", "&7\u041d\u0430\u0434\u043f\u0438\u0441\u044c \u0441\u043a\u0440\u044b\u0432\u0430\u0435\u0442\u0441\u044f \u0441\u0432\u043e\u0438\u043c \u0444\u043b\u0430\u0433\u043e\u043c"), who -> {
            this.change(id, edit -> {
                edit.unbreakable = !edit.unbreakable;
            });
            this.openFlags((Player)who, id, page);
        });
        gui.button(50, AuroraItems.icon(Material.BOOK, "&e\u041e \u043f\u0440\u043e\u0447\u043d\u043e\u0441\u0442\u0438", "&7\u041f\u043e\u043b\u043e\u0441\u043a\u0430 \u0438\u0437\u043d\u043e\u0441\u0430 \u0438 \u0447\u0438\u0441\u043b\u043e \u0432 F3+H", "&7\u043d\u0435 \u0441\u043a\u0440\u044b\u0432\u0430\u044e\u0442\u0441\u044f \u0441\u0442\u0430\u043d\u0434\u0430\u0440\u0442\u043d\u044b\u043c\u0438 \u0444\u043b\u0430\u0433\u0430\u043c\u0438", "&7\u0424\u043b\u0430\u0433 \u0441\u043a\u0440\u044b\u0432\u0430\u0435\u0442 \u043b\u0438\u0448\u044c \u00ab\u041d\u0435\u0440\u0430\u0437\u0440\u0443\u0448\u0438\u043c\u044b\u0439\u00bb"), who -> {});
        gui.button(51, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openFlags((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    static String flagName(ItemFlag flag) {
        return AuroraItems.flagName(flag.name());
    }

    static String flagName(String name) {
        return switch (name) {
            case "HIDE_ENCHANTS" -> "\u0417\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f";
            case "HIDE_ATTRIBUTES" -> "\u0410\u0442\u0440\u0438\u0431\u0443\u0442\u044b";
            case "HIDE_UNBREAKABLE" -> "\u041d\u0430\u0434\u043f\u0438\u0441\u044c \u00ab\u041d\u0435\u0440\u0430\u0437\u0440\u0443\u0448\u0438\u043c\u044b\u0439\u00bb";
            case "HIDE_DESTROYS" -> "\u041c\u043e\u0436\u0435\u0442 \u0440\u0430\u0437\u0440\u0443\u0448\u0430\u0442\u044c (\u043f\u0440\u0438\u043a\u043b\u044e\u0447\u0435\u043d\u0438\u0435)";
            case "HIDE_PLACED_ON" -> "\u041c\u043e\u0436\u0435\u0442 \u0431\u044b\u0442\u044c \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d \u043d\u0430";
            case "HIDE_ADDITIONAL_TOOLTIP", "HIDE_POTION_EFFECTS" -> "\u042d\u0444\u0444\u0435\u043a\u0442\u044b \u0437\u0435\u043b\u0438\u0439 \u0438 \u0441\u043e\u0434\u0435\u0440\u0436\u0438\u043c\u043e\u0435";
            case "HIDE_DYE" -> "\u0426\u0432\u0435\u0442 \u043a\u043e\u0436\u0430\u043d\u043e\u0439 \u0431\u0440\u043e\u043d\u0438";
            case "HIDE_ARMOR_TRIM" -> "\u041e\u0442\u0434\u0435\u043b\u043a\u0430 \u0431\u0440\u043e\u043d\u0438";
            case "HIDE_STORED_ENCHANTS" -> "\u0417\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u0438\u044f \u0437\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u043d\u043e\u0439 \u043a\u043d\u0438\u0433\u0438";
            case "HIDE_ITEM_SPECIFICS" -> "\u041e\u0441\u043e\u0431\u044b\u0435 \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430";
            default -> name;
        };
    }

    private void openMaterials(Player p, String id, int requestedPage) {
        this.requireItem(id);
        List<Material> materials = Arrays.stream(Material.values()).filter(m -> m.isItem() && !m.isAir() && !m.isLegacy()).toList();
        int pages = (materials.size() + 20) / 21;
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < materials.size(); ++i) {
            Material m2 = materials.get(page * 21 + i);
            gui.button(i, AuroraItems.icon(m2, "&f" + m2.name(), "&e\u0412\u044b\u0431\u0440\u0430\u0442\u044c"), who -> {
                this.change(id, d -> {
                    d.material = m2;
                });
                this.openEditor((Player)who, id);
            });
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.openMaterials((Player)who, id, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.OAK_SIGN, "&e\u0412\u0432\u0435\u0441\u0442\u0438 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u0430", "&7\u041d\u0430\u043f\u0440\u0438\u043c\u0435\u0440: DIAMOND_SWORD \u0438\u043b\u0438 PLAYER_HEAD"), who -> this.ask((Player)who, AuroraItems.msg("input-material", new Object[0]), () -> this.openMaterials((Player)who, id, page), text -> {
            Material m = AuroraItems.material(text);
            this.change(id, d -> {
                d.material = m;
            });
            this.openEditor((Player)who, id);
        }, false));
        gui.button(49, AuroraItems.icon(Material.BARRIER, "&c\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        gui.button(50, AuroraItems.icon(Material.PLAYER_HEAD, "&e\u0411\u044b\u0441\u0442\u0440\u043e \u0432\u044b\u0431\u0440\u0430\u0442\u044c PLAYER_HEAD", new String[0]), who -> {
            this.change(id, d -> {
                d.material = Material.PLAYER_HEAD;
            });
            this.openEditor((Player)who, id);
        });
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openMaterials((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    private void openAttributes(Player p, String id, int requestedPage) {
        ItemDef d = this.requireItem(id);
        int pages = Math.max(1, (d.mods.size() + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u0410\u0442\u0440\u0438\u0431\u0443\u0442\u044b \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < d.mods.size(); ++i) {
            Mod m = d.mods.get(page * 21 + i);
            gui.button(i, AuroraItems.modIcon(m), who -> this.openModifier((Player)who, id, m.uuid()));
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.openAttributes((Player)who, id, page - 1));
        }
        gui.button(48, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", new String[0]), who -> this.openEditor((Player)who, id));
        gui.button(49, AuroraItems.icon(Material.LIME_DYE, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0430\u0442\u0440\u0438\u0431\u0443\u0442", new String[0]), who -> this.chooseAttribute((Player)who, id));
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.openAttributes((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    private void chooseAttribute(Player p, String id) {
        this.chooseAttribute(p, id, 0);
    }

    private void chooseAttribute(Player p, String id, int requestedPage) {
        this.requireItem(id);
        Attribute[] attributes = Attribute.values();
        int pages = Math.max(1, (attributes.length + 20) / 21);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Gui gui = new Gui(54, "\u00a75\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 \u0430\u0442\u0440\u0438\u0431\u0443\u0442 \u00a78\u2022 \u00a7f" + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < attributes.length; ++i) {
            Attribute a = attributes[page * 21 + i];
            gui.button(i, AuroraItems.icon(AuroraItems.attributeMaterial(a), "&e" + AuroraItems.attributeName(a), "&8" + a.name(), "&7\u041f\u043e\u0441\u043b\u0435 \u0432\u044b\u0431\u043e\u0440\u0430 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u0442\u0435 \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435 \u0438 \u0441\u043b\u043e\u0442"), who -> {
                UUID uuid = UUID.randomUUID();
                this.change(id, d -> {
                    if (d.mods.size() >= 128) {
                        throw new UserMessageException("error-too-many-attributes", new Object[0]);
                    }
                    d.mods.add(new Mod(a, 1.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.HAND, uuid));
                });
                this.openModifier((Player)who, id, uuid);
            });
        }
        gui.fillBottom();
        if (page > 0) {
            gui.button(45, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.chooseAttribute((Player)who, id, page - 1));
        }
        gui.button(49, AuroraItems.icon(Material.ARROW, "&e\u041a \u0430\u0442\u0440\u0438\u0431\u0443\u0442\u0430\u043c \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", new String[0]), who -> this.openAttributes((Player)who, id, 0));
        if (page + 1 < pages) {
            gui.button(53, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.chooseAttribute((Player)who, id, page + 1));
        }
        this.openMenu(p, gui);
    }

    private Mod getMod(String id, UUID uuid) {
        return this.requireItem((String)id).mods.stream().filter(m -> m.uuid().equals(uuid)).findFirst().orElseThrow(() -> new UserMessageException("error-attribute-not-found", new Object[0]));
    }

    private void replaceMod(String id, UUID uuid, UnaryOperator<Mod> replacement) {
        this.change(id, d -> {
            for (int i = 0; i < d.mods.size(); ++i) {
                if (!d.mods.get(i).uuid().equals(uuid)) continue;
                d.mods.set(i, (Mod)replacement.apply(d.mods.get(i)));
                return;
            }
            throw new UserMessageException("error-attribute-not-found", new Object[0]);
        });
    }

    private void openModifier(Player p, String id, UUID uuid) {
        Mod m = this.getMod(id, uuid);
        Gui gui = new Gui(36, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430 \u0430\u0442\u0440\u0438\u0431\u0443\u0442\u0430");
        gui.button(4, AuroraItems.modIcon(m), who -> {});
        gui.button(10, AuroraItems.icon(Material.PAPER, "&e\u0417\u043d\u0430\u0447\u0435\u043d\u0438\u0435: &f" + m.amount(), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u0432\u0432\u043e\u0434\u0430", "&7\u0414\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u044b \u043e\u0442\u0440\u0438\u0446\u0430\u0442\u0435\u043b\u044c\u043d\u044b\u0435 \u0438 \u0434\u0440\u043e\u0431\u043d\u044b\u0435 \u0447\u0438\u0441\u043b\u0430"), who -> this.ask((Player)who, AuroraItems.msg("input-attribute-amount", new Object[0]), () -> this.openModifier((Player)who, id, uuid), text -> {
            double value = AuroraItems.finiteAmount(text);
            this.replaceMod(id, uuid, old -> new Mod(old.attribute(), value, old.operation(), old.slot(), uuid));
            this.openModifier((Player)who, id, uuid);
        }, false));
        gui.button(13, AuroraItems.icon(Material.COMPARATOR, "&e\u041e\u043f\u0435\u0440\u0430\u0446\u0438\u044f", "&f" + AuroraItems.operationName(m.operation()), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c", "&7\u0421\u043b\u043e\u0436\u0435\u043d\u0438\u0435 / \u0434\u043e\u043b\u044f \u0431\u0430\u0437\u044b / \u043c\u043d\u043e\u0436\u0438\u0442\u0435\u043b\u044c", "&7\u0414\u043b\u044f \u0434\u043e\u043b\u0435\u0439: 0.1 \u043e\u0437\u043d\u0430\u0447\u0430\u0435\u0442 +10%"), who -> {
            this.replaceMod(id, uuid, old -> {
                AttributeModifier.Operation[] ops = AttributeModifier.Operation.values();
                return new Mod(old.attribute(), old.amount(), ops[(old.operation().ordinal() + 1) % ops.length], old.slot(), uuid);
            });
            this.openModifier((Player)who, id, uuid);
        });
        gui.button(16, AuroraItems.icon(Material.IRON_CHESTPLATE, "&e\u0421\u043b\u043e\u0442: &f" + AuroraItems.slotName(m.slot()), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c", "&7\u0420\u0443\u043a\u0430 / \u0432\u0442\u043e\u0440\u0430\u044f \u0440\u0443\u043a\u0430 / \u0431\u0440\u043e\u043d\u044f / \u043b\u044e\u0431\u043e\u0439"), who -> {
            this.replaceMod(id, uuid, old -> {
                int next = 0;
                if (old.slot() != null) {
                    next = Arrays.asList(SLOTS).indexOf(old.slot()) + 1;
                }
                EquipmentSlot slot = next < SLOTS.length ? SLOTS[next] : null;
                return new Mod(old.attribute(), old.amount(), old.operation(), slot, uuid);
            });
            this.openModifier((Player)who, id, uuid);
        });
        gui.fillBottom();
        gui.button(27, AuroraItems.icon(Material.ARROW, "&e\u041a \u0430\u0442\u0440\u0438\u0431\u0443\u0442\u0430\u043c", new String[0]), who -> this.openAttributes((Player)who, id, 0));
        gui.button(31, AuroraItems.icon(Material.RED_DYE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u043c\u043e\u0434\u0438\u0444\u0438\u043a\u0430\u0442\u043e\u0440", new String[0]), who -> {
            this.change(id, d -> d.mods.removeIf(mod -> mod.uuid().equals(uuid)));
            this.openAttributes((Player)who, id, 0);
        });
        this.openMenu(p, gui);
    }

    private void confirmDelete(Player p, String id) {
        this.requireItem(id);
        Gui gui = new Gui(27, "\u00a74\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u00a78\u2022 \u00a7f" + id + "?");
        gui.button(11, AuroraItems.icon(Material.RED_CONCRETE, "&c\u0414\u0430, \u0443\u0434\u0430\u043b\u0438\u0442\u044c", "&7\u0423\u0436\u0435 \u0432\u044b\u0434\u0430\u043d\u043d\u044b\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u043e\u0441\u0442\u0430\u043d\u0443\u0442\u0441\u044f"), who -> {
            this.archiveItem(id);
            ItemDef old = this.requireItem(id);
            this.items.remove(id);
            this.persistOrRollback(id, old);
            AuroraItems.tell((CommandSender)who, AuroraItems.msg("item-deleted", "id", id));
            this.openList((Player)who, 0);
        });
        gui.button(15, AuroraItems.icon(Material.LIME_CONCRETE, "&a\u041e\u0442\u043c\u0435\u043d\u0430", new String[0]), who -> this.openEditor((Player)who, id));
        this.openMenu(p, gui);
    }

    void ask(Player p, Messages.Request question, Runnable back, Consumer<String> accept, boolean texture) {
        Prompt prompt = new Prompt(back, accept, texture);
        this.prompts.put(p.getUniqueId(), prompt);
        p.closeInventory();
        AuroraItems.tell((CommandSender)p, question);
        AuroraItems.tell((CommandSender)p, AuroraItems.msg("input-cancel-hint", new Object[0]));
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Prompt prompt = this.prompts.get(uuid);
        if (prompt == null) {
            return;
        }
        event.setCancelled(true);
        String text = event.getMessage();
        Bukkit.getScheduler().runTask((Plugin)this, () -> {
            Player p = Bukkit.getPlayer((UUID)uuid);
            if (p == null || !p.isOnline() || this.prompts.get(uuid) != prompt) {
                return;
            }
            if (!p.hasPermission("auroraitems.admin")) {
                this.prompts.remove(uuid);
                AuroraItems.tell((CommandSender)p, AuroraItems.msg("no-permission", "permission", "auroraitems.admin"));
                return;
            }
            if (text.equalsIgnoreCase("\u043e\u0442\u043c\u0435\u043d\u0430") || text.equalsIgnoreCase("cancel")) {
                this.prompts.remove(uuid);
                this.safely(p, prompt.back);
                return;
            }
            try {
                if (prompt.texture && !text.equals("-")) {
                    if (text.equalsIgnoreCase("\u0433\u043e\u0442\u043e\u0432\u043e") || text.equalsIgnoreCase("done")) {
                        this.textAcceptTexture(prompt);
                    } else {
                        if (prompt.buffer.length() + text.trim().length() > 16009) {
                            prompt.buffer.setLength(0);
                            throw new UserMessageException("error-texture-too-long", new Object[0]);
                        }
                        prompt.buffer.append(text.trim());
                        try {
                            HeadTexture.normalize(prompt.buffer.toString());
                        }
                        catch (IllegalArgumentException incomplete) {
                            AuroraItems.tell((CommandSender)p, AuroraItems.msg("texture-part-received", "count", prompt.buffer.length()));
                            return;
                        }
                        this.textAcceptTexture(prompt);
                    }
                } else {
                    prompt.accept.accept(text);
                }
                this.prompts.remove(uuid, prompt);
                if (menuTheme != null) {
                    menuTheme.sound(p, "success");
                }
            }
            catch (IllegalArgumentException ex) {
                if (menuTheme != null) {
                    menuTheme.sound(p, "error");
                }
                messages.error((CommandSender)p, ex, true);
            }
            catch (Exception ex) {
                this.prompts.remove(uuid, prompt);
                this.getLogger().log(Level.SEVERE, "\u041e\u0448\u0438\u0431\u043a\u0430 \u0440\u0435\u0434\u0430\u043a\u0442\u0438\u0440\u043e\u0432\u0430\u043d\u0438\u044f \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", ex);
                AuroraItems.tell((CommandSender)p, AuroraItems.msg("edit-failed", new Object[0]));
            }
        });
    }

    private void textAcceptTexture(Prompt prompt) {
        String value = prompt.buffer.toString();
        try {
            HeadTexture.normalize(value);
        }
        catch (IllegalArgumentException ex) {
            prompt.buffer.setLength(0);
            throw ex;
        }
        prompt.accept.accept(value);
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        Consumer<Player> action;
        InventoryHolder inventoryHolder = event.getView().getTopInventory().getHolder();
        if (!(inventoryHolder instanceof Gui)) {
            return;
        }
        Gui gui = (Gui)inventoryHolder;
        event.setCancelled(true);
        HumanEntity humanEntity = event.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player p = (Player)humanEntity;
        if (event.getClick() == ClickType.SHIFT_RIGHT && !gui.shiftRightActions.containsKey(event.getRawSlot())) {
            if (!p.hasPermission(gui.permission) || !gui.additionalPermission.isEmpty() && !p.hasPermission(gui.additionalPermission)) {
                return;
            }
            List<String> detail = gui.details.get(event.getRawSlot());
            if (detail != null) {
                if (menuTheme != null) {
                    menuTheme.sound(p, "click");
                }
                for (String line : detail) {
                    p.sendMessage(line);
                }
            }
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT && event.getClick() != ClickType.SHIFT_RIGHT) {
            return;
        }
        action = event.getClick() == ClickType.SHIFT_RIGHT
                ? gui.shiftRightActions.get(event.getRawSlot())
                : event.getClick() == ClickType.RIGHT
                        ? gui.rightActions.getOrDefault(event.getRawSlot(), gui.actions.get(event.getRawSlot()))
                        : gui.actions.get(event.getRawSlot());
        if (action == null) {
            return;
        }
        Bukkit.getScheduler().runTask((Plugin)this, () -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory() == null || p.getOpenInventory().getTopInventory().getHolder() != gui) {
                return;
            }
            if (!p.hasPermission(gui.permission) || !gui.additionalPermission.isEmpty() && !p.hasPermission(gui.additionalPermission)) {
                p.closeInventory();
                AuroraItems.tell((CommandSender)p, AuroraItems.msg("no-permission", "permission", gui.permission));
                return;
            }
            if (menuTheme != null) {
                String name;
                String string = name = event.getCurrentItem() != null && event.getCurrentItem().hasItemMeta() ? ChatColor.stripColor((String)event.getCurrentItem().getItemMeta().getDisplayName()) : "";
                menuTheme.sound(p, name.contains("\u041d\u0430\u0437\u0430\u0434") ? "back" : (name.contains("\u0423\u0434\u0430\u043b\u0438\u0442\u044c") ? "delete" : "click"));
            }
            this.safely(p, () -> action.accept(p));
        });
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void onMenuOpen(InventoryOpenEvent event) {
        HumanEntity humanEntity;
        if (menuTheme != null && event.getInventory().getHolder() instanceof Gui && (humanEntity = event.getPlayer()) instanceof Player) {
            Player p = (Player)humanEntity;
            menuTheme.sound(p, "open");
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Gui) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        this.prompts.remove(uuid);
        this.editorSections.remove(uuid);
        this.searches.remove(uuid);
        this.categoryFilters.remove(uuid);
        if (messages != null) {
            messages.forget(uuid);
        }
    }

    private boolean placementBlocked(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        PersistentDataContainer data = stack.getItemMeta().getPersistentDataContainer();
        String id = (String)data.get(this.itemKey, PersistentDataType.STRING);
        if (id == null) {
            return false;
        }
        ItemDef current = this.items.get(id);
        if (current != null) {
            return !current.allowPlacement;
        }
        return Byte.valueOf((byte)0).equals(data.get(this.placementKey, PersistentDataType.BYTE));
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (this.placementBlocked(event.getItemInHand())) {
            event.setCancelled(true);
            AuroraItems.tell((CommandSender)event.getPlayer(), AuroraItems.msg("placement-denied", new Object[0]));
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onEntityPlace(EntityPlaceEvent event) {
        Player p = event.getPlayer();
        if (p != null && this.placementBlocked(p.getInventory().getItem(event.getHand() == null ? EquipmentSlot.HAND : event.getHand()))) {
            event.setCancelled(true);
            AuroraItems.tell((CommandSender)p, AuroraItems.msg("entity-placement-denied", new Object[0]));
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onHangingPlace(HangingPlaceEvent event) {
        Player p = event.getPlayer();
        if (p == null) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack == null) {
            stack = p.getInventory().getItem(event.getHand() == null ? EquipmentSlot.HAND : event.getHand());
        }
        if (this.placementBlocked(stack)) {
            event.setCancelled(true);
            AuroraItems.tell((CommandSender)p, AuroraItems.msg("entity-placement-denied", new Object[0]));
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (this.placementBlocked(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
            AuroraItems.tell((CommandSender)event.getPlayer(), AuroraItems.msg("entity-placement-denied", new Object[0]));
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onSpawnEggUse(PlayerInteractEvent event) {
        ItemStack stack = event.getItem();
        if ((event.getAction() == Action.RIGHT_CLICK_BLOCK || event.getAction() == Action.RIGHT_CLICK_AIR) && stack != null && stack.getType().name().endsWith("_SPAWN_EGG") && this.placementBlocked(stack)) {
            event.setCancelled(true);
            AuroraItems.tell((CommandSender)event.getPlayer(), AuroraItems.msg("entity-placement-denied", new Object[0]));
        }
    }

    private void safely(Player p, Runnable action) {
        try {
            action.run();
        }
        catch (IllegalArgumentException ex) {
            if (menuTheme != null) {
                menuTheme.sound(p, "error");
            }
            messages.error((CommandSender)p, ex, false);
        }
        catch (Exception ex) {
            this.getLogger().log(Level.SEVERE, "\u041e\u0448\u0438\u0431\u043a\u0430 \u043c\u0435\u043d\u044e", ex);
            AuroraItems.tell((CommandSender)p, AuroraItems.msg("menu-failed", new Object[0]));
        }
    }

    static ItemStack icon(Material material, String title, String ... lines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = Objects.requireNonNull(stack.getItemMeta());
        meta.setDisplayName(Text.format(title));
        meta.setLore(Arrays.stream(lines).map(Text::format).toList());
        stack.setItemMeta(meta);
        return menuTheme == null ? stack : menuTheme.decorate(stack, material, title);
    }

    static void tell(CommandSender sender, String text) {
        messages.send(sender, AuroraItems.msg("generic-notice", "message", text));
    }

    static void tell(CommandSender sender, Messages.Request request) {
        messages.send(sender, request);
    }

    static Messages.Request msg(String key, Object ... args) {
        return new Messages.Request(key, args);
    }

    static void bar(Player p, String key, Object ... args) {
        messages.bar(p, key, args);
    }

    static String part(String key, Object ... args) {
        return messages.part(key, args);
    }

    static boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,48}");
    }

    static double finiteAmount(String text) {
        try {
            double value = Double.parseDouble(text.trim().replace(',', '.'));
            if (!Double.isFinite(value) || Math.abs(value) > 1.0E9) {
                throw new NumberFormatException();
            }
            return value;
        }
        catch (RuntimeException ex) {
            throw new UserMessageException("error-invalid-attribute-amount", new Object[0]);
        }
    }

    private static Material material(String text) {
        Material m = Material.matchMaterial((String)text.trim());
        if (m == null || !m.isItem() || m.isAir() || m.isLegacy()) {
            throw new UserMessageException("error-invalid-material", "value", text);
        }
        return m;
    }

    static Material attributeMaterial(Attribute a) {
        return switch (a) {
            case Attribute.GENERIC_MAX_HEALTH -> Material.GOLDEN_APPLE;
            case Attribute.GENERIC_ATTACK_DAMAGE, Attribute.GENERIC_ATTACK_SPEED, Attribute.GENERIC_ATTACK_KNOCKBACK, Attribute.PLAYER_SWEEPING_DAMAGE_RATIO -> Material.DIAMOND_SWORD;
            case Attribute.GENERIC_ARMOR, Attribute.GENERIC_ARMOR_TOUGHNESS, Attribute.GENERIC_KNOCKBACK_RESISTANCE, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE -> Material.DIAMOND_CHESTPLATE;
            case Attribute.GENERIC_MOVEMENT_SPEED, Attribute.GENERIC_FLYING_SPEED, Attribute.GENERIC_JUMP_STRENGTH, Attribute.PLAYER_SNEAKING_SPEED -> Material.LEATHER_BOOTS;
            case Attribute.GENERIC_LUCK -> Material.RABBIT_FOOT;
            case Attribute.GENERIC_FOLLOW_RANGE, Attribute.PLAYER_ENTITY_INTERACTION_RANGE -> Material.SPYGLASS;
            case Attribute.GENERIC_FALL_DAMAGE_MULTIPLIER, Attribute.GENERIC_SAFE_FALL_DISTANCE, Attribute.GENERIC_GRAVITY -> Material.FEATHER;
            case Attribute.GENERIC_MAX_ABSORPTION -> Material.ENCHANTED_GOLDEN_APPLE;
            case Attribute.GENERIC_SCALE -> Material.ARMOR_STAND;
            case Attribute.GENERIC_STEP_HEIGHT -> Material.OAK_STAIRS;
            case Attribute.GENERIC_BURNING_TIME -> Material.BLAZE_POWDER;
            case Attribute.GENERIC_MOVEMENT_EFFICIENCY -> Material.SOUL_SAND;
            case Attribute.GENERIC_OXYGEN_BONUS -> Material.TURTLE_HELMET;
            case Attribute.GENERIC_WATER_MOVEMENT_EFFICIENCY -> Material.PRISMARINE_SHARD;
            case Attribute.PLAYER_BLOCK_INTERACTION_RANGE -> Material.SCAFFOLDING;
            case Attribute.PLAYER_BLOCK_BREAK_SPEED, Attribute.PLAYER_MINING_EFFICIENCY -> Material.DIAMOND_PICKAXE;
            case Attribute.PLAYER_SUBMERGED_MINING_SPEED -> Material.PRISMARINE_BRICKS;
            case Attribute.ZOMBIE_SPAWN_REINFORCEMENTS -> Material.ZOMBIE_HEAD;
            default -> Material.PAPER;
        };
    }

    static String attributeName(Attribute a) {
        return switch (a) {
            case Attribute.GENERIC_MAX_HEALTH -> "\u041c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u043e\u0435 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u0435";
            case Attribute.GENERIC_FOLLOW_RANGE -> "\u0414\u0430\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u043e\u0431\u043d\u0430\u0440\u0443\u0436\u0435\u043d\u0438\u044f (\u0434\u043b\u044f \u043c\u043e\u0431\u043e\u0432)";
            case Attribute.GENERIC_KNOCKBACK_RESISTANCE -> "\u0421\u043e\u043f\u0440\u043e\u0442\u0438\u0432\u043b\u0435\u043d\u0438\u0435 \u043e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u044e";
            case Attribute.GENERIC_MOVEMENT_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u043f\u0435\u0440\u0435\u0434\u0432\u0438\u0436\u0435\u043d\u0438\u044f";
            case Attribute.GENERIC_FLYING_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u043f\u043e\u043b\u0451\u0442\u0430 (\u0434\u043b\u044f \u043c\u043e\u0431\u043e\u0432)";
            case Attribute.GENERIC_ATTACK_DAMAGE -> "\u0423\u0440\u043e\u043d \u0430\u0442\u0430\u043a\u0438";
            case Attribute.GENERIC_ATTACK_KNOCKBACK -> "\u041e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u0435 \u043f\u0440\u0438 \u0430\u0442\u0430\u043a\u0435";
            case Attribute.GENERIC_ATTACK_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u0430\u0442\u0430\u043a\u0438";
            case Attribute.GENERIC_ARMOR -> "\u0411\u0440\u043e\u043d\u044f";
            case Attribute.GENERIC_ARMOR_TOUGHNESS -> "\u0422\u0432\u0451\u0440\u0434\u043e\u0441\u0442\u044c \u0431\u0440\u043e\u043d\u0438";
            case Attribute.GENERIC_FALL_DAMAGE_MULTIPLIER -> "\u041c\u043d\u043e\u0436\u0438\u0442\u0435\u043b\u044c \u0443\u0440\u043e\u043d\u0430 \u043e\u0442 \u043f\u0430\u0434\u0435\u043d\u0438\u044f";
            case Attribute.GENERIC_LUCK -> "\u0423\u0434\u0430\u0447\u0430";
            case Attribute.GENERIC_MAX_ABSORPTION -> "\u041c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u043e\u0435 \u043f\u043e\u0433\u043b\u043e\u0449\u0435\u043d\u0438\u0435";
            case Attribute.GENERIC_SAFE_FALL_DISTANCE -> "\u0411\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u0430\u044f \u0432\u044b\u0441\u043e\u0442\u0430 \u043f\u0430\u0434\u0435\u043d\u0438\u044f";
            case Attribute.GENERIC_SCALE -> "\u0420\u0430\u0437\u043c\u0435\u0440 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0438";
            case Attribute.GENERIC_STEP_HEIGHT -> "\u0412\u044b\u0441\u043e\u0442\u0430 \u043f\u0435\u0440\u0435\u0448\u0430\u0433\u0438\u0432\u0430\u043d\u0438\u044f";
            case Attribute.GENERIC_GRAVITY -> "\u0413\u0440\u0430\u0432\u0438\u0442\u0430\u0446\u0438\u044f";
            case Attribute.GENERIC_JUMP_STRENGTH -> "\u0421\u0438\u043b\u0430 \u043f\u0440\u044b\u0436\u043a\u0430";
            case Attribute.GENERIC_BURNING_TIME -> "\u0414\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u0433\u043e\u0440\u0435\u043d\u0438\u044f";
            case Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE -> "\u0421\u043e\u043f\u0440\u043e\u0442\u0438\u0432\u043b\u0435\u043d\u0438\u0435 \u043e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u044e \u0432\u0437\u0440\u044b\u0432\u043e\u043c";
            case Attribute.GENERIC_MOVEMENT_EFFICIENCY -> "\u041f\u0440\u043e\u0445\u043e\u0434\u0438\u043c\u043e\u0441\u0442\u044c \u0441\u043b\u043e\u0436\u043d\u043e\u0439 \u043c\u0435\u0441\u0442\u043d\u043e\u0441\u0442\u0438";
            case Attribute.GENERIC_OXYGEN_BONUS -> "\u0417\u0430\u043f\u0430\u0441 \u0434\u044b\u0445\u0430\u043d\u0438\u044f \u043f\u043e\u0434 \u0432\u043e\u0434\u043e\u0439";
            case Attribute.GENERIC_WATER_MOVEMENT_EFFICIENCY -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u043f\u0435\u0440\u0435\u0434\u0432\u0438\u0436\u0435\u043d\u0438\u044f \u0432 \u0432\u043e\u0434\u0435";
            case Attribute.PLAYER_BLOCK_INTERACTION_RANGE -> "\u0414\u0430\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u0432\u0437\u0430\u0438\u043c\u043e\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u0441 \u0431\u043b\u043e\u043a\u0430\u043c\u0438";
            case Attribute.PLAYER_ENTITY_INTERACTION_RANGE -> "\u0414\u0430\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u0432\u0437\u0430\u0438\u043c\u043e\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u0441 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044f\u043c\u0438";
            case Attribute.PLAYER_BLOCK_BREAK_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u0440\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u044f \u0431\u043b\u043e\u043a\u043e\u0432";
            case Attribute.PLAYER_MINING_EFFICIENCY -> "\u042d\u0444\u0444\u0435\u043a\u0442\u0438\u0432\u043d\u043e\u0441\u0442\u044c \u0434\u043e\u0431\u044b\u0447\u0438 \u0438\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442\u043e\u043c";
            case Attribute.PLAYER_SNEAKING_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u043f\u0435\u0440\u0435\u0434\u0432\u0438\u0436\u0435\u043d\u0438\u044f \u0432 \u043f\u0440\u0438\u0441\u0435\u0434\u0430\u043d\u0438\u0438";
            case Attribute.PLAYER_SUBMERGED_MINING_SPEED -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u0434\u043e\u0431\u044b\u0447\u0438 \u043f\u043e\u0434 \u0432\u043e\u0434\u043e\u0439";
            case Attribute.PLAYER_SWEEPING_DAMAGE_RATIO -> "\u0414\u043e\u043b\u044f \u0443\u0440\u043e\u043d\u0430 \u0440\u0430\u0437\u043c\u0430\u0448\u0438\u0441\u0442\u043e\u0439 \u0430\u0442\u0430\u043a\u0438";
            case Attribute.ZOMBIE_SPAWN_REINFORCEMENTS -> "\u041f\u043e\u0434\u043a\u0440\u0435\u043f\u043b\u0435\u043d\u0438\u0435 \u0437\u043e\u043c\u0431\u0438";
            default -> a.name();
        };
    }

    private static String operationName(AttributeModifier.Operation op) {
        return switch (op) {
            default -> throw new MatchException(null, null);
            case AttributeModifier.Operation.ADD_NUMBER -> "\u041f\u0440\u0438\u0431\u0430\u0432\u0438\u0442\u044c \u0447\u0438\u0441\u043b\u043e";
            case AttributeModifier.Operation.ADD_SCALAR -> "\u041f\u0440\u0438\u0431\u0430\u0432\u0438\u0442\u044c \u0434\u043e\u043b\u044e \u0431\u0430\u0437\u043e\u0432\u043e\u0433\u043e \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u044f";
            case AttributeModifier.Operation.MULTIPLY_SCALAR_1 -> "\u0423\u043c\u043d\u043e\u0436\u0438\u0442\u044c \u043d\u0430 (1 + \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435)";
        };
    }

    private static String slotName(EquipmentSlot slot) {
        if (slot == null) {
            return "\u041b\u044e\u0431\u043e\u0439 \u0441\u043b\u043e\u0442 \u044d\u043a\u0438\u043f\u0438\u0440\u043e\u0432\u043a\u0438";
        }
        return switch (slot) {
            default -> throw new MatchException(null, null);
            case EquipmentSlot.HAND -> "\u041e\u0441\u043d\u043e\u0432\u043d\u0430\u044f \u0440\u0443\u043a\u0430";
            case EquipmentSlot.OFF_HAND -> "\u0412\u0442\u043e\u0440\u0430\u044f \u0440\u0443\u043a\u0430";
            case EquipmentSlot.HEAD -> "\u0413\u043e\u043b\u043e\u0432\u0430";
            case EquipmentSlot.CHEST -> "\u041d\u0430\u0433\u0440\u0443\u0434\u043d\u0438\u043a";
            case EquipmentSlot.LEGS -> "\u041f\u043e\u043d\u043e\u0436\u0438";
            case EquipmentSlot.FEET -> "\u0411\u043e\u0442\u0438\u043d\u043a\u0438";
            case EquipmentSlot.BODY -> "\u0422\u0435\u043b\u043e \u0436\u0438\u0432\u043e\u0442\u043d\u043e\u0433\u043e";
        };
    }

    private static ItemStack modIcon(Mod m) {
        return AuroraItems.icon(AuroraItems.attributeMaterial(m.attribute()), "&e" + AuroraItems.attributeName(m.attribute()), "&7\u0417\u043d\u0430\u0447\u0435\u043d\u0438\u0435: &f" + m.amount(), "&7\u041e\u043f\u0435\u0440\u0430\u0446\u0438\u044f: &f" + AuroraItems.operationName(m.operation()), "&7\u0421\u043b\u043e\u0442: &f" + AuroraItems.slotName(m.slot()), "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438");
    }

    void openMenu(Player p, Gui g) {
        MenuLayout.apply(g);
        p.openInventory(g.inventory);
    }

    static {
        SLOTS = new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    }

    static final class Gui
    implements InventoryHolder {
        final Inventory inventory;
        final String title;
        boolean rendered = false;
        final Set<Integer> itemPreviews = new HashSet<Integer>();
        final Map<Integer, List<String>> details = new HashMap<Integer, List<String>>();
        final Map<Integer, Integer> renderedSlots = new HashMap<Integer, Integer>();
        final Map<Integer, Consumer<Player>> actions = new HashMap<Integer, Consumer<Player>>();
        final Map<Integer, Consumer<Player>> rightActions = new HashMap<Integer, Consumer<Player>>();
        final Map<Integer, Consumer<Player>> shiftRightActions = new HashMap<Integer, Consumer<Player>>();
        String permission = "auroraitems.admin";
        String additionalPermission = "";

        Gui(int size, String title) {
            this.title = title;
            this.inventory = Bukkit.createInventory((InventoryHolder)this, (int)size, (String)("\u00a78Aurora \u00a77\u203a \u00a7f" + ChatColor.stripColor((String)title)));
        }

        public Inventory getInventory() {
            return this.inventory;
        }

        void button(int slot, ItemStack icon, Consumer<Player> action) {
            this.inventory.setItem(slot, icon);
            this.actions.put(slot, action);
        }

        void itemButton(int slot, ItemStack item, Consumer<Player> action) {
            this.button(slot, item, action);
            this.itemPreviews.add(slot);
        }

        void fillBottom() {
            for (int slot = this.inventory.getSize() - 9; slot < this.inventory.getSize(); ++slot) {
                this.inventory.setItem(slot, AuroraItems.icon(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]));
            }
        }
    }

    static final class ItemDef {
        final String id;
        Material material = Material.STONE;
        String name = "";
        String texture = "";
        boolean allowPlacement = true;
        boolean unbreakable = false;
        EnumSet<ItemFlag> hiddenFlags = EnumSet.noneOf(ItemFlag.class);
        List<String> lore = new ArrayList<String>();
        List<Mod> mods = new ArrayList<Mod>();
        Extras extra = new Extras();

        ItemDef(String id) {
            this.id = id;
        }

        ItemDef copy() {
            return this.copyAs(this.id);
        }

        ItemDef copyAs(String newId) {
            ItemDef copy = new ItemDef(newId);
            copy.material = this.material;
            copy.name = this.name;
            copy.texture = this.texture;
            copy.lore = new ArrayList<String>(this.lore);
            copy.mods = new ArrayList<Mod>(this.mods);
            copy.allowPlacement = this.allowPlacement;
            copy.unbreakable = this.unbreakable;
            copy.hiddenFlags = this.hiddenFlags.clone();
            copy.extra = this.extra.copy();
            return copy;
        }
    }

    private record Mod(Attribute attribute, double amount, AttributeModifier.Operation operation, EquipmentSlot slot, UUID uuid) {
    }

    private static final class Prompt {
        final Runnable back;
        final Consumer<String> accept;
        final boolean texture;
        final StringBuilder buffer = new StringBuilder();

        Prompt(Runnable back, Consumer<String> accept, boolean texture) {
            this.back = back;
            this.accept = accept;
            this.texture = texture;
        }
    }
}

