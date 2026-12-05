
package ru.aurora.items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareInventoryResultEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.RuntimeFeatures;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.WorkshopOptions;

final class WorkshopSupply
implements Listener {
    final AuroraItems plugin;
    final RuntimeFeatures runtime;
    final Map<NamespacedKey, Recipe> registered = new LinkedHashMap<NamespacedKey, Recipe>();
    boolean enabled;

    WorkshopSupply(AuroraItems p, RuntimeFeatures r) {
        this.plugin = p;
        this.runtime = r;
    }

    static void reference(Map<String, AuroraItems.ItemDef> defs, String token) {
        WorkshopOptions.token(token);
        if (token.startsWith("id:") && !defs.containsKey(token.substring(3))) {
            throw WorkshopOptions.error("\u041a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d: " + token);
        }
    }

    static void validate(Map<String, AuroraItems.ItemDef> defs) {
        HashSet<String> stationRecipes = new HashSet<>();
        for (AuroraItems.ItemDef d : defs.values()) {
            WorkshopOptions o = d.extra.workshop;
            o.validate();
            if (o.recipeEnabled) {
                for (AuroraItems.ItemDef other : defs.values()) {
                    if (other.id.equals(d.id) || !other.extra.workshop.recipeEnabled || !WorkshopSupply.matchesGrid(o.recipe, other.extra.workshop.recipe)) continue;
                    throw WorkshopOptions.error("\u041f\u043e\u0432\u0442\u043e\u0440 \u0440\u0435\u0446\u0435\u043f\u0442\u0430: " + d.id + " \u0438 " + other.id);
                }
            }
            if (o.recipeEnabled) {
                int max;
                for (String t : o.recipe) {
                    WorkshopSupply.reference(defs, t);
                }
                int n = max = d.extra.maxUses > 0 ? 1 : d.material.getMaxStackSize();
                if (o.output > max) {
                    throw WorkshopOptions.error("\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0440\u0435\u0437\u0443\u043b\u044c\u0442\u0430\u0442\u0430 \u0440\u0435\u0446\u0435\u043f\u0442\u0430 " + d.id + " \u043f\u0440\u0435\u0432\u044b\u0448\u0430\u0435\u0442 \u0440\u0430\u0437\u043c\u0435\u0440 \u0441\u0442\u0430\u043a\u0430 " + max);
                }
            }
            if (o.exchangeEnabled) {
                WorkshopSupply.reference(defs, o.exchangeCost);
            }
            for (WorkshopOptions.Station station : WorkshopOptions.Station.values()) {
                WorkshopOptions.StationRecipe stationRecipe = o.stationRecipe(station);
                if (!stationRecipe.enabled) {
                    continue;
                }
                for (String input : stationRecipe.inputs) {
                    if (!input.isBlank()) {
                        WorkshopSupply.reference(defs, input);
                    }
                }
                int max = d.extra.maxUses > 0 ? 1 : d.material.getMaxStackSize();
                if (stationRecipe.output > max) {
                    throw WorkshopOptions.error("Количество результата " + d.id + " превышает размер стака " + max);
                }
                String signature = station.name() + "|" + String.join("|", stationRecipe.inputs);
                if (!stationRecipes.add(signature)) {
                    throw WorkshopOptions.error("Повтор рецепта в блоке " + station.label + ": " + d.id);
                }
            }
            for (WorkshopOptions.Rule rule : o.rules) {
                if (!rule.enabled) continue;
                if (!rule.resource.isEmpty()) {
                    WorkshopSupply.reference(defs, rule.resource);
                }
                if (rule.event != WorkshopOptions.Event.ARMOR_SET) continue;
                if (rule.setItems.size() != 4 || new HashSet<String>(rule.setItems).size() != 4) {
                    throw WorkshopOptions.error("\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0447\u0435\u0442\u044b\u0440\u0435 \u0440\u0430\u0437\u043d\u044b\u0445 ID");
                }
                for (String id : rule.setItems) {
                    if (defs.containsKey(id)) continue;
                    throw WorkshopOptions.error("\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0430 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d: " + id);
                }
            }
        }
    }

    void enable() {
        this.enabled = true;
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this.plugin);
        this.rebuild();
    }

    void close() {
        for (NamespacedKey key : this.registered.keySet()) {
            Bukkit.removeRecipe((NamespacedKey)key);
        }
        this.registered.clear();
        this.enabled = false;
    }

    static int[] bounds(List<String> cells) {
        int minX = 3;
        int minY = 3;
        int maxX = -1;
        int maxY = -1;
        for (int i = 0; i < 9; ++i) {
            if (cells.get(i).isBlank()) continue;
            minX = Math.min(minX, i % 3);
            maxX = Math.max(maxX, i % 3);
            minY = Math.min(minY, i / 3);
            maxY = Math.max(maxY, i / 3);
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    static boolean matchesGrid(List<String> expected, List<String> actual) {
        if (expected.size() != 9 || actual.size() != 9) {
            return false;
        }
        int[] a = WorkshopSupply.bounds(expected);
        int[] b = WorkshopSupply.bounds(actual);
        if (a[2] < 0 || b[2] < 0 || a[2] - a[0] != b[2] - b[0] || a[3] - a[1] != b[3] - b[1]) {
            return false;
        }
        for (boolean mirror : new boolean[]{false, true}) {
            boolean match = true;
            for (int y = 0; y <= a[3] - a[1]; ++y) {
                for (int x = 0; x <= a[2] - a[0]; ++x) {
                    String v;
                    String e = expected.get((a[1] + y) * 3 + (mirror ? a[2] - x : a[0] + x));
                    if (e.equals(v = actual.get((b[1] + y) * 3 + b[0] + x))) continue;
                    match = false;
                }
            }
            if (!match) continue;
            return true;
        }
        return false;
    }

    void rebuild() {
        if (!this.enabled) {
            return;
        }
        LinkedHashMap<NamespacedKey, ShapedRecipe> next = new LinkedHashMap<NamespacedKey, ShapedRecipe>();
        for (AuroraItems.ItemDef itemDef : this.plugin.definitions().values()) {
            WorkshopOptions o = itemDef.extra.workshop;
            if (!o.recipeEnabled) continue;
            int[] b = WorkshopSupply.bounds(o.recipe);
            ArrayList<String> shape = new ArrayList<String>();
            HashMap<Character, Material> ingredients = new HashMap<Character, Material>();
            for (int y = b[1]; y <= b[3]; ++y) {
                StringBuilder row = new StringBuilder();
                for (int x = b[0]; x <= b[2]; ++x) {
                    int index = y * 3 + x;
                    String token = o.recipe.get(index);
                    char c = token.isBlank() ? (char)' ' : (char)(65 + index);
                    row.append(c);
                    if (c == 32) continue;
                    ingredients.put(Character.valueOf(c), this.material(token));
                }
                shape.add(row.toString());
            }
            NamespacedKey key = new NamespacedKey((Plugin)this.plugin, "recipe_" + itemDef.id);
            ItemStack result = this.plugin.fresh(itemDef.id, null);
            result.setAmount(o.output);
            ShapedRecipe recipe = new ShapedRecipe(key, result);
            recipe.shape((String[])shape.toArray(String[]::new));
            ingredients.forEach((arg_0, arg_1) -> ((ShapedRecipe)recipe).setIngredient(arg_0, arg_1));
            next.put(key, recipe);
        }
        LinkedHashMap<NamespacedKey, Recipe> old = new LinkedHashMap<NamespacedKey, Recipe>(this.registered);
        for (NamespacedKey key : old.keySet()) {
            Bukkit.removeRecipe((NamespacedKey)key);
        }
        try {
            for (Map.Entry e : next.entrySet()) {
                if (Bukkit.addRecipe((Recipe)((Recipe)e.getValue()))) continue;
                throw WorkshopOptions.error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0437\u0430\u0440\u0435\u0433\u0438\u0441\u0442\u0440\u0438\u0440\u043e\u0432\u0430\u0442\u044c \u0440\u0435\u0446\u0435\u043f\u0442 " + String.valueOf(e.getKey()));
            }
            this.registered.clear();
            this.registered.putAll(next);
        }
        catch (RuntimeException runtimeException) {
            next.keySet().forEach(Bukkit::removeRecipe);
            old.values().forEach(Bukkit::addRecipe);
            throw runtimeException;
        }
    }

    Material material(String token) {
        return token.startsWith("id:") ? this.plugin.definitions().get((Object)token.substring((int)3)).material : Objects.requireNonNull(Material.matchMaterial((String)token));
    }

    String token(ItemStack s) {
        if (s == null || s.getType().isAir()) {
            return "";
        }
        String id = this.plugin.idOf(s);
        return id == null ? s.getType().name() : "id:" + id;
    }

    String recipeId(CraftingInventory inv, Player p) {
        if (inv.getMatrix().length != 9) {
            return null;
        }
        List<String> actual = Arrays.stream(inv.getMatrix()).map(this::token).toList();
        for (AuroraItems.ItemDef d : this.plugin.definitions().values()) {
            if (!d.extra.workshop.recipeEnabled || !WorkshopSupply.matchesGrid(d.extra.workshop.recipe, actual) || !this.plugin.workshop.itemAllowed(p, d.id)) continue;
            return d.id;
        }
        return null;
    }

    private WorkshopOptions.Station station(Inventory inventory) {
        if (inventory == null) {
            return null;
        }
        String name = inventory.getType().name();
        for (WorkshopOptions.Station station : WorkshopOptions.Station.values()) {
            if (station.name().equals(name) && inventory.getSize() == station.inputSlots + 1) {
                return station;
            }
        }
        return null;
    }

    private String stationRecipeId(Inventory inventory, Player player, WorkshopOptions.Station station) {
        for (AuroraItems.ItemDef item : this.plugin.definitions().values()) {
            WorkshopOptions.StationRecipe recipe = item.extra.workshop.stationRecipe(station);
            if (!recipe.enabled || !this.plugin.workshop.itemAllowed(player, item.id)) {
                continue;
            }
            boolean matches = true;
            for (int slot = 0; slot < station.inputSlots; slot++) {
                String expected = recipe.inputs.get(slot);
                ItemStack actual = inventory.getItem(slot);
                if (expected.isBlank()) {
                    if (actual != null && !actual.getType().isAir()) {
                        matches = false;
                        break;
                    }
                } else if (!WorkshopSupply.tokenMatches(this.plugin, actual, expected)) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return item.id;
            }
        }
        return null;
    }

    private boolean stationInputsAllowed(Inventory inventory, Player player, WorkshopOptions.Station station) {
        Extras.Rule restriction = switch (station) {
            case ANVIL -> Extras.Rule.NO_ANVIL;
            case SMITHING -> Extras.Rule.NO_SMITHING;
            case GRINDSTONE -> Extras.Rule.NO_GRINDSTONE;
            case STONECUTTER, CARTOGRAPHY, LOOM -> Extras.Rule.NO_CRAFT;
        };
        for (int slot = 0; slot < station.inputSlots; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (this.runtime.foreign(stack, player)
                    || this.runtime.has(stack, Extras.Rule.SOULBOUND)
                    || this.runtime.has(stack, restriction)) {
                return false;
            }
        }
        return true;
    }

    private void setStationResult(Inventory inventory, Player player) {
        WorkshopOptions.Station station = this.station(inventory);
        if (station == null) {
            return;
        }
        String id = this.stationRecipeId(inventory, player, station);
        if (id != null && this.stationInputsAllowed(inventory, player, station)) {
            ItemStack result = this.plugin.fresh(id, null);
            result.setAmount(this.plugin.options(id).stationRecipe(station).output);
            inventory.setItem(inventory.getSize() - 1, result);
            return;
        }
        ItemStack current = inventory.getItem(inventory.getSize() - 1);
        String currentId = this.plugin.idOf(current);
        if (currentId != null && this.plugin.definitions().containsKey(currentId)
                && this.plugin.options(currentId).stationRecipe(station).inputs.stream().anyMatch(input -> !input.isBlank())) {
            inventory.setItem(inventory.getSize() - 1, null);
        }
    }

    private void refreshStationNextTick(Player player, InventoryView view) {
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == view.getTopInventory()) {
                this.setStationResult(view.getTopInventory(), player);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepareStation(PrepareInventoryResultEvent event) {
        Inventory inventory = event.getView().getTopInventory();
        WorkshopOptions.Station station = this.station(inventory);
        if (station == null || !(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        String id = this.stationRecipeId(inventory, player, station);
        if (id != null && this.stationInputsAllowed(inventory, player, station)) {
            ItemStack result = this.plugin.fresh(id, null);
            result.setAmount(this.plugin.options(id).stationRecipe(station).output);
            event.setResult(result);
        } else {
            ItemStack current = event.getResult();
            String currentId = this.plugin.idOf(current);
            if (currentId != null && this.plugin.definitions().containsKey(currentId)
                    && this.plugin.options(currentId).stationRecipe(station).inputs.stream().anyMatch(input -> !input.isBlank())) {
                event.setResult(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void stationOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && this.station(event.getInventory()) != null) {
            this.refreshStationNextTick(player, event.getView());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void stationClick(InventoryClickEvent event) {
        Inventory inventory = event.getView().getTopInventory();
        WorkshopOptions.Station station = this.station(inventory);
        if (station == null || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int resultSlot = inventory.getSize() - 1;
        if (event.getRawSlot() == resultSlot) {
            String id = this.stationRecipeId(inventory, player, station);
            if (id == null) {
                return;
            }
            event.setCancelled(true);
            if (event.isShiftClick()
                    || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)
                    || !this.stationInputsAllowed(inventory, player, station)) {
                return;
            }
            ItemStack output = this.plugin.fresh(id, player);
            output.setAmount(this.plugin.options(id).stationRecipe(station).output);
            ItemStack cursor = event.getCursor();
            if (cursor == null || cursor.getType().isAir()) {
                player.setItemOnCursor(output);
            } else if (cursor.isSimilar(output)
                    && cursor.getAmount() + output.getAmount() <= cursor.getMaxStackSize()) {
                cursor.setAmount(cursor.getAmount() + output.getAmount());
                player.setItemOnCursor(cursor);
            } else {
                return;
            }
            for (int slot = 0; slot < station.inputSlots; slot++) {
                String input = this.plugin.options(id).stationRecipe(station).inputs.get(slot);
                if (input.isBlank()) {
                    continue;
                }
                ItemStack stack = inventory.getItem(slot);
                if (stack.getAmount() <= 1) {
                    inventory.setItem(slot, null);
                } else {
                    stack.setAmount(stack.getAmount() - 1);
                }
            }
            this.refreshStationNextTick(player, event.getView());
        } else if (event.getRawSlot() >= 0 && event.getRawSlot() < inventory.getSize()) {
            this.refreshStationNextTick(player, event.getView());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void stationDrag(InventoryDragEvent event) {
        Inventory inventory = event.getView().getTopInventory();
        if (this.station(inventory) == null
                || event.getRawSlots().stream().noneMatch(slot -> slot < inventory.getSize())
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        this.refreshStationNextTick(player, event.getView());
    }

    boolean protectedInputs(CraftingInventory inv, Player p) {
        for (ItemStack s : inv.getMatrix()) {
            if (s == null || !this.runtime.has(s, Extras.Rule.NO_CRAFT) && !this.runtime.has(s, Extras.Rule.SOULBOUND) && !this.runtime.foreign(s, p)) continue;
            return true;
        }
        return false;
    }

    boolean managed(Recipe r) {
        Keyed k;
        return r instanceof Keyed && (k = (Keyed)r).getKey().getNamespace().equalsIgnoreCase(this.plugin.getName()) && k.getKey().getKey().startsWith("recipe_");
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void prepare(PrepareItemCraftEvent e) {
        HumanEntity humanEntity = e.getView().getPlayer();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player p = (Player)humanEntity;
        String id = this.recipeId(e.getInventory(), p);
        if (this.protectedInputs(e.getInventory(), p)) {
            if (id != null || this.managed(e.getRecipe())) {
                e.getInventory().setResult(null);
            }
            return;
        }
        if (id != null) {
            ItemStack out = this.plugin.fresh(id, null);
            out.setAmount(this.plugin.options((String)id).output);
            e.getInventory().setResult(out);
        } else if (this.managed(e.getRecipe())) {
            e.getInventory().setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void craft(CraftItemEvent e) {
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player p = (Player)humanEntity;
        String id = this.recipeId(e.getInventory(), p);
        if (id == null) {
            if (this.managed(e.getRecipe())) {
                e.setCancelled(true);
            }
            return;
        }
        if (this.protectedInputs(e.getInventory(), p) || e.isShiftClick() || e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) {
            e.setCancelled(true);
            return;
        }
        ItemStack out = this.plugin.fresh(id, p);
        out.setAmount(this.plugin.options((String)id).output);
        e.setCurrentItem(out);
    }

    static boolean tokenMatches(AuroraItems plugin, ItemStack s, String token) {
        if (s == null || s.getType().isAir()) {
            return false;
        }
        String id = plugin.idOf(s);
        return token.startsWith("id:") ? token.substring(3).equals(id) : id == null && s.getType() == Material.matchMaterial((String)token);
    }

    static ItemStack[] remove(AuroraItems plugin, RuntimeFeatures runtime, Player p, ItemStack[] original, String token, int amount) {
        ItemStack[] copy = (ItemStack[])Arrays.stream(original).map(s -> s == null ? null : s.clone()).toArray(ItemStack[]::new);
        int left = amount;
        for (int i = 0; i < copy.length && left > 0; ++i) {
            ItemStack s2 = copy[i];
            if (!WorkshopSupply.tokenMatches(plugin, s2, token) || runtime.foreign(s2, p) || runtime.has(s2, Extras.Rule.NO_CRAFT) || runtime.has(s2, Extras.Rule.SOULBOUND)) continue;
            int n = Math.min(left, s2.getAmount());
            s2.setAmount(s2.getAmount() - n);
            left -= n;
            if (s2.getAmount() != 0) continue;
            copy[i] = null;
        }
        return left == 0 ? copy : null;
    }

    void exchange(Player p, String id) {
        WorkshopOptions o = this.plugin.options(id);
        if (!o.exchangeEnabled) {
            throw WorkshopOptions.error("\u041e\u0431\u043c\u0435\u043d \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d");
        }
        if (!this.plugin.workshop.itemAllowed(p, id)) {
            throw WorkshopOptions.error("\u041d\u0435\u0442 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u044f \u0438\u043b\u0438 \u043c\u0438\u0440 \u0437\u0430\u043f\u0440\u0435\u0449\u0451\u043d");
        }
        ItemStack[] paid = WorkshopSupply.remove(this.plugin, this.runtime, p, p.getInventory().getStorageContents(), o.exchangeCost, o.exchangeAmount);
        if (paid == null) {
            throw WorkshopOptions.error("\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442\u043e\u0432 \u043e\u0431\u043c\u0435\u043d\u0430");
        }
        ItemStack[] plan = AuroraItems.planInventory(paid, this.plugin.freshMany(id, p, o.exchangeOutput));
        if (plan == null) {
            throw WorkshopOptions.error("\u041d\u0435\u0442 \u043c\u0435\u0441\u0442\u0430 \u0434\u043b\u044f \u0440\u0435\u0437\u0443\u043b\u044c\u0442\u0430\u0442\u0430 \u043e\u0431\u043c\u0435\u043d\u0430");
        }
        p.getInventory().setStorageContents(plan);
        AuroraItems.tell((CommandSender)p, AuroraItems.msg("workshop-exchanged", "id", id, "amount", o.exchangeOutput));
    }

    void menu(Player p, int requested) {
        List<String> ids = this.plugin.definitions().values().stream().filter(d -> d.extra.workshop.exchangeEnabled && this.plugin.workshop.itemAllowed(p, d.id)).map(d -> d.id).toList();
        int pages = Math.max(1, (ids.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041e\u0431\u043c\u0435\u043d \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432 \u2022 " + (page + 1) + "/" + pages);
        g.permission = "auroraitems.exchange";
        int[] slots = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        for (int i = 0; i < 21 && page * 21 + i < ids.size(); ++i) {
            String id = ids.get(page * 21 + i);
            WorkshopOptions o = this.plugin.options(id);
            g.button(slots[i], AuroraItems.icon(this.plugin.definitions().get((Object)id).material, "&e" + id, "&7\u0426\u0435\u043d\u0430: " + o.exchangeCost + " \u00d7" + o.exchangeAmount, "&7\u041f\u043e\u043b\u0443\u0447\u0438\u0442\u0435: \u00d7" + o.exchangeOutput, "&a\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u043e\u0431\u043c\u0435\u043d\u0430"), who -> {
                this.exchange((Player)who, id);
                this.menu((Player)who, page);
            });
        }
        g.fillBottom();
        if (page > 0) {
            g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), who -> this.menu((Player)who, page - 1));
        }
        g.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        if (page + 1 < pages) {
            g.button(44, AuroraItems.icon(Material.ARROW, "&e\u0412\u043f\u0435\u0440\u0451\u0434", new String[0]), who -> this.menu((Player)who, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void death(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player) {
            return;
        }
        Player killer = e.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        for (AuroraItems.ItemDef d : this.plugin.definitions().values()) {
            WorkshopOptions o = d.extra.workshop;
            if (!this.plugin.workshop.itemAllowed(killer, d.id)) continue;
            if (o.lootEnabled && o.lootType.equals(e.getEntityType().name()) && ThreadLocalRandom.current().nextDouble(100.0) < o.lootChance) {
                int count = ThreadLocalRandom.current().nextInt(o.lootMin, o.lootMax + 1);
                e.getDrops().addAll(this.plugin.freshMany(d.id, killer, count));
            }
            if (!o.rewardEnabled || o.rewardEvent != WorkshopOptions.RewardEvent.KILL || !o.rewardFilter.equals(e.getEntityType().name())) continue;
            this.reward(killer, d.id);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void broken(BlockBreakEvent e) {
        if (e instanceof TemporaryStructures.PreviewBreakEvent) {
            return;
        }
        Material material = e.getBlock().getType();
        if (e.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            if (e.isCancelled()) {
                return;
            }
            for (AuroraItems.ItemDef d : this.plugin.definitions().values()) {
                WorkshopOptions o = d.extra.workshop;
                if (!o.rewardEnabled || o.rewardEvent != WorkshopOptions.RewardEvent.BREAK || !o.rewardFilter.equals(material.name()) || !this.plugin.workshop.itemAllowed(e.getPlayer(), d.id)) continue;
                this.reward(e.getPlayer(), d.id);
            }
        });
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void advancement(PlayerAdvancementDoneEvent e) {
        for (AuroraItems.ItemDef d : this.plugin.definitions().values()) {
            WorkshopOptions o = d.extra.workshop;
            if (!o.rewardEnabled || o.rewardEvent != WorkshopOptions.RewardEvent.ADVANCEMENT || !o.rewardFilter.equals(e.getAdvancement().getKey().toString()) || !this.plugin.workshop.itemAllowed(e.getPlayer(), d.id)) continue;
            this.reward(e.getPlayer(), d.id);
        }
    }

    void reward(Player p, String id) {
        WorkshopOptions o = this.plugin.options(id);
        String key = String.valueOf(p.getUniqueId()) + "|reward|" + id + "|" + String.valueOf((Object)o.rewardEvent) + "|" + Integer.toHexString(o.rewardFilter.hashCode());
        long previous = this.runtime.progress.getOrDefault(key, 0L);
        if (previous < 0L) {
            return;
        }
        long count = previous + 1L;
        if (count < (long)o.rewardGoal) {
            this.runtime.progress.put(key, count);
            this.runtime.dirty = true;
            return;
        }
        ArrayList before = new ArrayList(this.runtime.pending.getOrDefault(p.getUniqueId(), List.of()));
        ArrayList<ItemStack> next = new ArrayList<ItemStack>(before);
        next.addAll(this.plugin.freshMany(id, p, o.rewardAmount));
        this.runtime.progress.put(key, o.rewardOnce ? -1L : 0L);
        this.runtime.pending.put(p.getUniqueId(), next);
        this.runtime.dirty = true;
        try {
            this.runtime.save();
            this.runtime.reclaim(p);
            AuroraItems.tell((CommandSender)p, AuroraItems.msg("workshop-reward", "id", id, "amount", o.rewardAmount));
        }
        catch (Exception ex) {
            this.runtime.progress.put(key, previous);
            if (before.isEmpty()) {
                this.runtime.pending.remove(p.getUniqueId());
            } else {
                this.runtime.pending.put(p.getUniqueId(), before);
            }
            this.runtime.dirty = true;
            this.plugin.getLogger().log(Level.SEVERE, "Reward save failed", ex);
        }
    }
}

