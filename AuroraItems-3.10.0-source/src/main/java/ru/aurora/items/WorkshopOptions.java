
package ru.aurora.items;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.ListenerCommands;
import ru.aurora.items.ParticleRings;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.UserMessageException;

final class WorkshopOptions {
    double itemCooldown = 0.0;
    boolean visualCooldown = true;
    String permission = "";
    List<String> worlds = new ArrayList<String>();
    List<Rule> rules = new ArrayList<Rule>();
    boolean recipeEnabled = false;
    boolean exchangeEnabled = false;
    boolean lootEnabled = false;
    boolean rewardEnabled = false;
    boolean rewardOnce = true;
    List<String> recipe = new ArrayList<String>(Collections.nCopies(9, ""));
    int output = 1;
    int exchangeAmount = 1;
    int exchangeOutput = 1;
    int lootMin = 1;
    int lootMax = 1;
    int rewardGoal = 10;
    int rewardAmount = 1;
    String exchangeCost = "";
    String lootType = "ZOMBIE";
    String rewardFilter = "ZOMBIE";
    double lootChance = 5.0;
    RewardEvent rewardEvent = RewardEvent.KILL;
    EnumMap<Station, StationRecipe> stationRecipes = new EnumMap<>(Station.class);

    WorkshopOptions() {
        for (Station station : Station.values()) {
            this.stationRecipes.put(station, new StationRecipe(station));
        }
    }

    WorkshopOptions copy() {
        WorkshopOptions o = new WorkshopOptions();
        o.itemCooldown = this.itemCooldown;
        o.visualCooldown = this.visualCooldown;
        o.permission = this.permission;
        o.worlds = new ArrayList<String>(this.worlds);
        for (Rule r : this.rules) {
            o.rules.add(r.copy());
        }
        o.recipeEnabled = this.recipeEnabled;
        o.exchangeEnabled = this.exchangeEnabled;
        o.lootEnabled = this.lootEnabled;
        o.rewardEnabled = this.rewardEnabled;
        o.rewardOnce = this.rewardOnce;
        o.recipe = new ArrayList<String>(this.recipe);
        o.output = this.output;
        o.exchangeCost = this.exchangeCost;
        o.exchangeAmount = this.exchangeAmount;
        o.exchangeOutput = this.exchangeOutput;
        o.lootType = this.lootType;
        o.lootMin = this.lootMin;
        o.lootMax = this.lootMax;
        o.lootChance = this.lootChance;
        o.rewardEvent = this.rewardEvent;
        o.rewardFilter = this.rewardFilter;
        o.rewardGoal = this.rewardGoal;
        o.rewardAmount = this.rewardAmount;
        this.stationRecipes.forEach((station, recipe) -> o.stationRecipes.put(station, recipe.copy()));
        return o;
    }

    StationRecipe stationRecipe(Station station) {
        return this.stationRecipes.computeIfAbsent(station, StationRecipe::new);
    }

    Rule rule(String id) {
        return this.rules.stream().filter(r -> r.id.equals(id)).findFirst().orElseThrow(() -> WorkshopOptions.error("\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044c \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u0430: " + id));
    }

    static IllegalArgumentException error(String text) {
        return new UserMessageException("workshop-error", "reason", text);
    }

    static int integer(ConfigurationSection s, String p, int d, int min, int max) {
        return Extras.integer(s.getString(p, "" + d), min, max);
    }

    static double number(ConfigurationSection s, String p, double d, double min, double max) {
        return Extras.decimal(s.getString(p, "" + d), min, max);
    }

    static WorkshopOptions read(ConfigurationSection s) {
        WorkshopOptions o = new WorkshopOptions();
        if (s == null) {
            return o;
        }
        for (String section : List.of("recipe", "exchange", "loot", "reward", "rules", "stations")) {
            if (!s.contains(section) || s.isConfigurationSection(section)) continue;
            throw WorkshopOptions.error(section + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u0435\u043a\u0446\u0438\u0435\u0439 YAML");
        }
        o.itemCooldown = WorkshopOptions.number(s, "item-cooldown", 0.0, 0.0, 86400.0);
        WorkshopOptions.typed(s, Boolean.class, "visual-cooldown");
        o.visualCooldown = s.getBoolean("visual-cooldown", true);
        WorkshopOptions.typed(s, Boolean.class, "recipe.enabled", "exchange.enabled", "loot.enabled", "reward.enabled", "reward.once");
        WorkshopOptions.strings(s, "worlds", "recipe.grid");
        o.permission = s.getString("permission", "");
        o.worlds = new ArrayList<String>(s.getStringList("worlds"));
        ConfigurationSection rs = s.getConfigurationSection("rules");
        if (rs != null) {
            for (String id : rs.getKeys(false)) {
                Iterator iterator;
                ConfigurationSection x = rs.getConfigurationSection(id);
                if (x == null) {
                    throw WorkshopOptions.error("\u041f\u0440\u0430\u0432\u0438\u043b\u043e \u0434\u043e\u043b\u0436\u043d\u043e \u0431\u044b\u0442\u044c \u0441\u0435\u043a\u0446\u0438\u0435\u0439");
                }
                WorkshopOptions.typed(x, Boolean.class, "enabled", "exclude-allies", "exclude-pets", "radius.include-owner");
                WorkshopOptions.typed(x, Boolean.class, "worldguard.enabled");
                WorkshopOptions.strings(x, "worlds", "biomes", "entity-types", "set-items", "worldguard.regions");
                if (x.contains("actions")) {
                    Object rawActions = x.get("actions");
                    if (!(rawActions instanceof List<?> actionList)
                            || actionList.stream().anyMatch(action -> !(action instanceof Map<?, ?>))) {
                        throw WorkshopOptions.error("actions \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u043f\u0438\u0441\u043a\u043e\u043c \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439");
                    }
                }
                Rule r = new Rule(id);
                r.radius = WorkshopOptions.number(x, "radius.blocks", 5.0, 0.5, 64.0);
                r.radiusFilter = x.getString("radius.filter", "LIVING");
                r.radiusOwner = x.getBoolean("radius.include-owner", false);
                r.name = x.getString("name", id);
                r.description = x.getString("description", "");
                r.legacyTrigger = x.getString("legacy-trigger", "");
                r.enabled = x.getBoolean("enabled", false);
                r.event = Event.valueOf(x.getString("event", "RIGHT"));
                r.target = Target.valueOf(x.getString("target", "SELF"));
                r.weather = Weather.valueOf(x.getString("weather", "ANY"));
                r.permission = x.getString("permission", "");
                r.group = x.getString("cooldown-group", "");
                r.resource = x.getString("cost.resource", "");
                r.levels = WorkshopOptions.integer(x, "cost.levels", 0, 0, 10000);
                r.resourceAmount = WorkshopOptions.integer(x, "cost.amount", 1, 1, 2304);
                r.charges = WorkshopOptions.integer(x, "charges.maximum", 0, 0, 100);
                r.regeneration = WorkshopOptions.number(x, "charges.regeneration", 30.0, 0.05, 86400.0);
                r.cooldown = WorkshopOptions.number(x, "cooldown", 1.0, 0.0, 86400.0);
                r.healthMin = WorkshopOptions.number(x, "health.min", 0.0, 0.0, 100.0);
                r.healthMax = WorkshopOptions.number(x, "health.max", 100.0, 0.0, 100.0);
                r.targetMin = WorkshopOptions.number(x, "target-health.min", 0.0, 0.0, 100.0);
                r.targetMax = WorkshopOptions.number(x, "target-health.max", 100.0, 0.0, 100.0);
                r.excludeAllies = x.getBoolean("exclude-allies", true);
                r.excludePets = x.getBoolean("exclude-pets", true);
                r.worlds = new ArrayList<String>(x.getStringList("worlds"));
                r.biomes = new ArrayList<String>(x.getStringList("biomes"));
                r.types = new ArrayList<String>(x.getStringList("entity-types"));
                r.setItems = new ArrayList<String>(x.getStringList("set-items"));
                r.worldGuardEnabled = x.getBoolean("worldguard.enabled", false);
                r.worldGuardRegions = new ArrayList<String>(x.getStringList("worldguard.regions"));
                if (x.contains("commands")) {
                    WorkshopOptions.strings(x, "commands", "command-ids");
                    if (x.contains("actions")) {
                        throw WorkshopOptions.error("\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439\u0442\u0435 commands \u0438\u043b\u0438 \u0441\u0442\u0430\u0440\u044b\u0439 actions, \u043d\u0435 \u043e\u0431\u0430 \u0441\u0440\u0430\u0437\u0443");
                    }
                    List commands = x.getStringList("commands");
                    List ids = x.getStringList("command-ids");
                    if (commands.size() > 32) {
                        throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 32 \u043a\u043e\u043c\u0430\u043d\u0434");
                    }
                    if (x.contains("command-ids") && ids.size() != commands.size()) {
                        throw WorkshopOptions.error("command-ids: \u0447\u0438\u0441\u043b\u043e UUID \u0434\u043e\u043b\u0436\u043d\u043e \u0441\u043e\u0432\u043f\u0430\u0434\u0430\u0442\u044c \u0441 commands");
                    }
                    for (int i = 0; i < commands.size(); ++i) {
                        Action a2 = ListenerCommands.parse((String)commands.get(i));
                        a2.uuid = ids.isEmpty() ? UUID.nameUUIDFromBytes((r.id + ":" + i + ":" + (String)commands.get(i)).getBytes(StandardCharsets.UTF_8)) : UUID.fromString((String)ids.get(i));
                        r.actions.add(a2);
                    }
                } else {
                    iterator = x.getMapList("actions").iterator();
                    while (iterator.hasNext()) {
                        Map m = (Map)iterator.next();
                        Action a3 = new Action();
                        a3.uuid = UUID.fromString(Objects.toString(m.get("uuid")));
                        a3.kind = Kind.valueOf(Objects.toString(m.get("kind")));
                        a3.self = Boolean.parseBoolean(Objects.toString(m.get("self"), "false"));
                        a3.value = Objects.toString(m.get("value"), "");
                        r.actions.add(a3);
                    }
                }
                o.rules.add(r);
            }
        }
        o.recipeEnabled = s.getBoolean("recipe.enabled", false);
        if (s.contains("recipe.grid")) {
            o.recipe = new ArrayList<String>(s.getStringList("recipe.grid"));
        }
        o.output = WorkshopOptions.integer(s, "recipe.output", 1, 1, 64);
        o.exchangeEnabled = s.getBoolean("exchange.enabled", false);
        o.exchangeCost = s.getString("exchange.cost", "");
        o.exchangeAmount = WorkshopOptions.integer(s, "exchange.amount", 1, 1, 2304);
        o.exchangeOutput = WorkshopOptions.integer(s, "exchange.output", 1, 1, 64);
        o.lootEnabled = s.getBoolean("loot.enabled", false);
        o.lootType = s.getString("loot.entity", "ZOMBIE");
        o.lootMin = WorkshopOptions.integer(s, "loot.min", 1, 1, 64);
        o.lootMax = WorkshopOptions.integer(s, "loot.max", 1, 1, 64);
        o.lootChance = WorkshopOptions.number(s, "loot.chance", 5.0, 0.0, 100.0);
        o.rewardEnabled = s.getBoolean("reward.enabled", false);
        o.rewardEvent = RewardEvent.valueOf(s.getString("reward.event", "KILL"));
        o.rewardFilter = s.getString("reward.filter", "ZOMBIE");
        o.rewardGoal = WorkshopOptions.integer(s, "reward.goal", 10, 1, 1000000);
        o.rewardAmount = WorkshopOptions.integer(s, "reward.amount", 1, 1, 64);
        o.rewardOnce = s.getBoolean("reward.once", true);
        ConfigurationSection stations = s.getConfigurationSection("stations");
        if (stations != null) {
            for (Station station : Station.values()) {
                ConfigurationSection section = stations.getConfigurationSection(station.key);
                if (section == null) {
                    continue;
                }
                WorkshopOptions.typed(section, Boolean.class, "enabled");
                WorkshopOptions.strings(section, "inputs");
                StationRecipe recipe = o.stationRecipe(station);
                recipe.enabled = section.getBoolean("enabled", false);
                if (section.contains("inputs")) {
                    recipe.inputs = new ArrayList<>(section.getStringList("inputs"));
                }
                recipe.output = WorkshopOptions.integer(section, "output", 1, 1, 64);
            }
        }
        for (Rule rule : o.rules) {
            rule.types = rule.types.stream().map(t -> ApiCompat.entityType(t).name()).collect(Collectors.toCollection(ArrayList::new));
        }
        if (o.lootEnabled) {
            o.lootType = ApiCompat.entityType(o.lootType).name();
        }
        if (o.rewardEnabled && o.rewardEvent == RewardEvent.KILL) {
            o.rewardFilter = ApiCompat.entityType(o.rewardFilter).name();
        }
        o.validate();
        return o;
    }

    void write(YamlConfiguration y, String p) {
        y.set(p + "item-cooldown", (Object)this.itemCooldown);
        y.set(p + "visual-cooldown", (Object)this.visualCooldown);
        y.set(p + "permission", (Object)this.permission);
        y.set(p + "worlds", this.worlds);
        for (Rule r : this.rules) {
            String q = p + "rules." + r.id + ".";
            y.set(q + "radius.blocks", (Object)r.radius);
            y.set(q + "radius.filter", (Object)r.radiusFilter);
            y.set(q + "radius.include-owner", (Object)r.radiusOwner);
            y.set(q + "name", (Object)r.name);
            y.set(q + "description", (Object)r.description);
            y.set(q + "legacy-trigger", (Object)r.legacyTrigger);
            y.set(q + "enabled", (Object)r.enabled);
            y.set(q + "event", (Object)r.event.name());
            y.set(q + "target", (Object)r.target.name());
            y.set(q + "weather", (Object)r.weather.name());
            y.set(q + "permission", (Object)r.permission);
            y.set(q + "cooldown-group", (Object)r.group);
            y.set(q + "cooldown", (Object)r.cooldown);
            y.set(q + "cost.resource", (Object)r.resource);
            y.set(q + "cost.amount", (Object)r.resourceAmount);
            y.set(q + "cost.levels", (Object)r.levels);
            y.set(q + "charges.maximum", (Object)r.charges);
            y.set(q + "charges.regeneration", (Object)r.regeneration);
            y.set(q + "health.min", (Object)r.healthMin);
            y.set(q + "health.max", (Object)r.healthMax);
            y.set(q + "target-health.min", (Object)r.targetMin);
            y.set(q + "target-health.max", (Object)r.targetMax);
            y.set(q + "exclude-allies", (Object)r.excludeAllies);
            y.set(q + "exclude-pets", (Object)r.excludePets);
            y.set(q + "worlds", r.worlds);
            y.set(q + "biomes", r.biomes);
            y.set(q + "entity-types", r.types);
            y.set(q + "set-items", r.setItems);
            y.set(q + "worldguard.enabled", (Object)r.worldGuardEnabled);
            y.set(q + "worldguard.regions", r.worldGuardRegions);
            y.set(q + "actions", null);
            y.set(q + "commands", r.actions.stream().map(ListenerCommands::format).toList());
            y.set(q + "command-ids", r.actions.stream().map(a -> a.uuid.toString()).toList());
        }
        y.set(p + "recipe.enabled", (Object)this.recipeEnabled);
        y.set(p + "recipe.grid", this.recipe);
        y.set(p + "recipe.output", (Object)this.output);
        y.set(p + "exchange.enabled", (Object)this.exchangeEnabled);
        y.set(p + "exchange.cost", (Object)this.exchangeCost);
        y.set(p + "exchange.amount", (Object)this.exchangeAmount);
        y.set(p + "exchange.output", (Object)this.exchangeOutput);
        y.set(p + "loot.enabled", (Object)this.lootEnabled);
        y.set(p + "loot.entity", (Object)this.lootType);
        y.set(p + "loot.min", (Object)this.lootMin);
        y.set(p + "loot.max", (Object)this.lootMax);
        y.set(p + "loot.chance", (Object)this.lootChance);
        y.set(p + "reward.enabled", (Object)this.rewardEnabled);
        y.set(p + "reward.event", (Object)this.rewardEvent.name());
        y.set(p + "reward.filter", (Object)this.rewardFilter);
        y.set(p + "reward.goal", (Object)this.rewardGoal);
        y.set(p + "reward.amount", (Object)this.rewardAmount);
        y.set(p + "reward.once", (Object)this.rewardOnce);
        for (Station station : Station.values()) {
            StationRecipe recipe = this.stationRecipe(station);
            if (!recipe.enabled && recipe.output == 1 && recipe.inputs.stream().allMatch(String::isBlank)) {
                continue;
            }
            String q = p + "stations." + station.key + ".";
            y.set(q + "enabled", recipe.enabled);
            y.set(q + "inputs", recipe.inputs);
            y.set(q + "output", recipe.output);
        }
    }

    static void typed(ConfigurationSection s, Class<?> type, String ... paths) {
        for (String p : paths) {
            if (!s.contains(p) || type.isInstance(s.get(p))) continue;
            throw WorkshopOptions.error(p + " \u0438\u043c\u0435\u0435\u0442 \u043d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u0442\u0438\u043f");
        }
    }

    static void strings(ConfigurationSection s, String ... paths) {
        for (String p : paths) {
            List list;
            Object object;
            if (!s.contains(p) || (object = s.get(p)) instanceof List && !(list = (List)object).stream().anyMatch(v -> !(v instanceof String))) continue;
            throw WorkshopOptions.error(p + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0441\u043f\u0438\u0441\u043a\u043e\u043c \u0441\u0442\u0440\u043e\u043a");
        }
    }

    static void token(String t) {
        if (t.isEmpty()) {
            return;
        }
        if (t.startsWith("id:")) {
            if (!AuroraItems.validId(t.substring(3))) {
                throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 ID \u043a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442\u0430");
            }
        } else {
            Material m = Material.matchMaterial((String)t);
            if (m == null || !m.isItem() || m.isAir()) {
                throw WorkshopOptions.error("\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u043a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442\u0430 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d: " + t);
            }
        }
    }

    void validate() {
        EntityType t;
        if (!this.permission.isEmpty() && !this.permission.matches("[a-zA-Z0-9_.-]{1,128}")) {
            throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u043e\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u0435");
        }
        if (!Double.isFinite(this.itemCooldown) || this.itemCooldown < 0.0 || this.itemCooldown > 86400.0) {
            throw WorkshopOptions.error("\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: 0..86400 \u0441\u0435\u043a\u0443\u043d\u0434");
        }
        if (this.rules.size() > 35 || this.rules.stream().filter(r -> r.legacyTrigger.isEmpty()).count() > 32L) {
            throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 32 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435\u0439 \u043f\u043b\u044e\u0441 3 \u043f\u0435\u0440\u0435\u043d\u0435\u0441\u0451\u043d\u043d\u044b\u0445");
        }
        if (this.recipe.size() != 9) {
            throw WorkshopOptions.error("\u0421\u0435\u0442\u043a\u0430 \u0440\u0435\u0446\u0435\u043f\u0442\u0430 \u0434\u043e\u043b\u0436\u043d\u0430 \u0441\u043e\u0434\u0435\u0440\u0436\u0430\u0442\u044c 9 \u044f\u0447\u0435\u0435\u043a");
        }
        this.recipe.forEach(WorkshopOptions::token);
        for (Station station : Station.values()) {
            StationRecipe recipe = this.stationRecipe(station);
            if (recipe.inputs.size() != station.inputSlots) {
                throw WorkshopOptions.error("Рецепт " + station.label + ": укажите ровно " + station.inputSlots + " слотов входа");
            }
            recipe.inputs.forEach(WorkshopOptions::token);
            if (recipe.enabled && recipe.inputs.stream().allMatch(String::isBlank)) {
                throw WorkshopOptions.error("Рецепт " + station.label + " пуст");
            }
        }
        WorkshopOptions.token(this.exchangeCost);
        if (this.lootMin > this.lootMax) {
            throw WorkshopOptions.error("\u041c\u0438\u043d\u0438\u043c\u0430\u043b\u044c\u043d\u044b\u0439 \u0434\u0440\u043e\u043f \u0431\u043e\u043b\u044c\u0448\u0435 \u043c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u043e\u0433\u043e");
        }
        if (this.recipeEnabled && this.recipe.stream().allMatch(String::isBlank)) {
            throw WorkshopOptions.error("\u0420\u0435\u0446\u0435\u043f\u0442 \u043f\u0443\u0441\u0442");
        }
        if (this.exchangeEnabled && this.exchangeCost.isBlank()) {
            throw WorkshopOptions.error("\u041d\u0435 \u0437\u0430\u0434\u0430\u043d \u043a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442 \u043e\u0431\u043c\u0435\u043d\u0430");
        }
        if (this.lootEnabled && (!(t = ApiCompat.entityType(this.lootType)).isAlive() || t == EntityType.PLAYER)) {
            throw WorkshopOptions.error("\u0414\u0440\u043e\u043f \u043d\u0430\u0441\u0442\u0440\u0430\u0438\u0432\u0430\u0435\u0442\u0441\u044f \u0434\u043b\u044f \u043c\u043e\u0431\u043e\u0432");
        }
        if (this.rewardEnabled) {
            switch (this.rewardEvent.ordinal()) {
                case 0: {
                    ApiCompat.entityType(this.rewardFilter);
                    break;
                }
                case 1: {
                    if (Material.matchMaterial((String)this.rewardFilter) != null) break;
                    throw WorkshopOptions.error("\u0411\u043b\u043e\u043a \u043d\u0430\u0433\u0440\u0430\u0434\u044b \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d");
                }
                case 2: {
                    if (NamespacedKey.fromString((String)this.rewardFilter) != null) break;
                    throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u043a\u043b\u044e\u0447 \u0434\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u044f");
                }
            }
        }
        HashSet<String> ids = new HashSet<String>();
        for (Rule r2 : this.rules) {
            if (!Double.isFinite(r2.radius) || r2.radius < 0.5 || r2.radius > 64.0 || !Set.of("PLAYERS", "MOBS", "LIVING").contains(r2.radiusFilter)) {
                throw WorkshopOptions.error("\u0420\u0430\u0434\u0438\u0443\u0441: 0.5..64; \u0444\u0438\u043b\u044c\u0442\u0440 PLAYERS/MOBS/LIVING");
            }
            if (!Double.isFinite(r2.cooldown) || r2.cooldown < 0.0 || r2.cooldown > 86400.0) {
                throw WorkshopOptions.error("\u041a\u0414 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f: 0..86400 \u0441\u0435\u043a\u0443\u043d\u0434");
            }
            if (!r2.legacyTrigger.isEmpty()) {
                try {
                    Extras.Trigger.valueOf(r2.legacyTrigger);
                }
                catch (Exception ex) {
                    throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u043f\u0440\u0435\u0436\u043d\u0438\u0439 \u0442\u0440\u0438\u0433\u0433\u0435\u0440");
                }
            }
            if (r2.actions.stream().filter(a -> a.kind == Kind.STRUCTURE).count() > 1L) {
                throw WorkshopOptions.error("\u0412 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435 \u0434\u043e\u043f\u0443\u0441\u043a\u0430\u0435\u0442\u0441\u044f \u043e\u0434\u043d\u0430 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430");
            }
            if (!AuroraItems.validId(r2.id) || !ids.add(r2.id)) {
                throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u0438\u043b\u0438 \u043f\u043e\u0432\u0442\u043e\u0440\u044f\u044e\u0449\u0438\u0439\u0441\u044f ID \u043f\u0440\u0430\u0432\u0438\u043b\u0430");
            }
            if (!r2.permission.isEmpty() && !r2.permission.matches("[a-zA-Z0-9_.-]{1,128}")) {
                throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u043e\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u0435 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438");
            }
            if (r2.description.length() > 160 || r2.description.contains("\n") || r2.description.contains("\r")) {
                throw WorkshopOptions.error("\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435: \u0434\u043e 160 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432, \u043e\u0434\u043d\u0430 \u0441\u0442\u0440\u043e\u043a\u0430");
            }
            if (r2.name.length() > 80) {
                throw WorkshopOptions.error("\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0441\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u0438 \u0441\u043b\u0438\u0448\u043a\u043e\u043c \u0434\u043b\u0438\u043d\u043d\u043e\u0435");
            }
            if (!r2.group.isEmpty() && !AuroraItems.validId(r2.group)) {
                throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u0430\u044f \u0433\u0440\u0443\u043f\u043f\u0430 \u041a\u0414");
            }
            if (r2.healthMin > r2.healthMax || r2.targetMin > r2.targetMax) {
                throw WorkshopOptions.error("\u041c\u0438\u043d\u0438\u043c\u0443\u043c \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u044f \u0431\u043e\u043b\u044c\u0448\u0435 \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c\u0430");
            }
            WorkshopOptions.token(r2.resource);
            if (r2.actions.size() > 32) {
                throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 32 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439");
            }
            for (String b : r2.biomes) {
                Biome.valueOf((String)b);
            }
            if (r2.worldGuardRegions.size() > 32) {
                throw WorkshopOptions.error("WorldGuard: не более 32 регионов в одном правиле");
            }
            HashSet<String> regionIds = new HashSet<String>();
            for (String region : r2.worldGuardRegions) {
                if (region == null || !region.matches("[A-Za-z0-9_.:-]{1,128}")) {
                    throw WorkshopOptions.error("WorldGuard: ID региона должен содержать только буквы, цифры, _, ., : или -");
                }
                if (!regionIds.add(region.toLowerCase(Locale.ROOT))) {
                    throw WorkshopOptions.error("WorldGuard: ID региона указан повторно");
                }
            }
            for (String t2 : r2.types) {
                ApiCompat.entityType(t2);
            }
            for (String id : r2.setItems) {
                if (AuroraItems.validId(id)) continue;
                throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 ID \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0430");
            }
            if (r2.setItems.size() > 4) {
                throw WorkshopOptions.error("\u0412 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0435 \u043d\u0435 \u0431\u043e\u043b\u0435\u0435 \u0447\u0435\u0442\u044b\u0440\u0451\u0445 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432");
            }
            HashSet<UUID> au = new HashSet<UUID>();
            for (Action a2 : r2.actions) {
                if (!au.add(a2.uuid)) {
                    throw WorkshopOptions.error("\u041f\u043e\u0432\u0442\u043e\u0440 UUID \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f");
                }
                WorkshopOptions.validateAction(a2, r2);
            }
        }
    }

    static void validateAction(Action a, Rule r) {
        if (r.target == Target.RADIUS && r.passive()) {
            throw WorkshopOptions.error("\u0420\u0430\u0434\u0438\u0443\u0441 \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e \u0441\u043e\u0431\u044b\u0442\u0438\u044f, \u043d\u0435 HOLD/EQUIP/ARMOR_SET");
        }
        if (a.value.isBlank() || a.value.length() > 512 || a.value.contains("\n") || a.value.contains("\r")) {
            throw WorkshopOptions.error("\u041f\u0443\u0441\u0442\u043e\u0435 \u0438\u043b\u0438 \u0441\u043b\u0438\u0448\u043a\u043e\u043c \u0434\u043b\u0438\u043d\u043d\u043e\u0435 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435");
        }
        ActionVariables.validate(a.value);
        String sample = ActionVariables.sample(a.value);
        String[] v = sample.trim().split("\\s+");
        switch (a.kind.ordinal()) {
            case 9: {
                if (r.passive()) {
                    throw WorkshopOptions.error("\u0421\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430 \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e \u0441\u043e\u0431\u044b\u0442\u0438\u044f, \u043d\u0435 \u0443\u0434\u0435\u0440\u0436\u0430\u043d\u0438\u044f/\u0431\u0440\u043e\u043d\u0438");
                }
                TemporaryStructures.Spec.parse(sample);
                break;
            }
            case 10: 
            case 11: 
            case 13: 
            case 14: {
                break;
            }
            case 31: {
                if (r.passive()) {
                    throw WorkshopOptions.error("TAKE \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e \u0441\u043e\u0431\u044b\u0442\u0438\u044f");
                }
                Extras.integer(sample, 1, 64);
                break;
            }
            case 17: {
                Extras.integer(sample, 0, 20);
                break;
            }
            case 18: {
                Extras.decimal(sample, 0.0, 20.0);
                break;
            }
            case 19: {
                Extras.integer(sample, 1, 100000);
                break;
            }
            case 20: {
                Extras.integer(sample, 1, 1000);
                break;
            }
            case 21: {
                Extras.decimal(sample, 0.05, 60.0);
                break;
            }
            case 22: {
                Extras.integer(sample, 0, 600);
                break;
            }
            case 23: 
            case 24: 
            case 26: 
            case 27: 
            case 28: {
                if (sample.equals("-")) break;
                throw WorkshopOptions.error("\u042d\u0442\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u0431\u0435\u0437 \u043f\u0430\u0440\u0430\u043c\u0435\u0442\u0440\u043e\u0432: \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439\u0442\u0435 {-}");
            }
            case 25: {
                if (ApiCompat.effect(sample.toUpperCase(Locale.ROOT)) != null) break;
                throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442");
            }
            case 29: {
                Sound.valueOf((String)sample.toUpperCase(Locale.ROOT));
                break;
            }
            case 30: {
                if (v.length != 2) {
                    throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: DIAMOND 1");
                }
                Material m = Material.matchMaterial((String)v[0]);
                if (m == null || !m.isItem() || m.isAir()) {
                    throw WorkshopOptions.error("\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
                }
                Extras.integer(v[1], 1, Math.min(64, m.getMaxStackSize()));
                break;
            }
            case 12: 
            case 15: {
                String[] p = sample.split("\\|", -1);
                if (p.length != 5) {
                    throw WorkshopOptions.error("\u0417\u0430\u0433\u043e\u043b\u043e\u0432\u043e\u043a|\u043f\u043e\u0434\u0437\u0430\u0433\u043e\u043b\u043e\u0432\u043e\u043a|fadeIn|stay|fadeOut (\u0442\u0438\u043a\u0438)");
                }
                for (int i = 2; i < 5; ++i) {
                    Extras.integer(p[i], 0, 1200);
                }
                break;
            }
            case 0: {
                if (v.length != 3) {
                    throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: SPEED 1 3");
                }
                String key = v[0].equalsIgnoreCase("SLOWNESS") ? "SLOW" : v[0].replace("minecraft:", "");
                PotionEffectType t = ApiCompat.effect(key.toUpperCase(Locale.ROOT));
                if (t == null || t.isInstant() && r.legacyTrigger.isEmpty()) {
                    throw WorkshopOptions.error("\u041d\u0443\u0436\u0435\u043d \u043d\u0435\u043c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442");
                }
                Extras.integer(v[1], 1, 255);
                Extras.decimal(v[2], 0.05, 3600.0);
                break;
            }
            case 1: {
                Extras.decimal(sample, 0.1, 2048.0);
                break;
            }
            case 2: {
                if (v.length != 2) {
                    throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: \u0441\u0438\u043b\u0430 \u043f\u043e\u0434\u044a\u0451\u043c (0.8 0.25)");
                }
                Extras.decimal(v[0], 0.1, 3.0);
                Extras.decimal(v[1], 0.0, 1.5);
                break;
            }
            case 8: {
                if (!r.passive()) {
                    throw WorkshopOptions.error("\u0410\u0442\u0440\u0438\u0431\u0443\u0442: \u0442\u043e\u043b\u044c\u043a\u043e \u0443\u0434\u0435\u0440\u0436\u0430\u043d\u0438\u0435, \u044d\u043a\u0438\u043f\u0438\u0440\u043e\u0432\u043a\u0430 \u0438\u043b\u0438 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442");
                }
                if (!a.self) {
                    throw WorkshopOptions.error("\u041f\u0430\u0441\u0441\u0438\u0432\u043d\u044b\u0439 \u0430\u0442\u0440\u0438\u0431\u0443\u0442 \u0434\u043e\u043b\u0436\u0435\u043d \u0434\u0435\u0439\u0441\u0442\u0432\u043e\u0432\u0430\u0442\u044c \u043d\u0430 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430");
                }
                if (v.length != 3) {
                    throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: GENERIC_ARMOR 2 ADD_NUMBER");
                }
                ApiCompat.attribute(v[0]);
                AuroraItems.finiteAmount(v[1]);
                AttributeModifier.Operation.valueOf((String)v[2]);
                break;
            }
            case 4: {
                if (r.passive()) {
                    throw WorkshopOptions.error("\u041a\u043e\u043b\u044c\u0446\u043e \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e \u0441\u043e\u0431\u044b\u0442\u0438\u044f");
                }
                ParticleRings.Spec.parse(sample);
                break;
            }
            case 3: {
                Extras.validate(Extras.Kind.PARTICLE, sample);
                break;
            }
            case 5: 
            case 16: {
                Extras.validate(Extras.Kind.SOUND, sample);
                break;
            }
            case 6: {
                Extras.validate(Extras.Kind.PLAYER_COMMAND, sample);
                break;
            }
            case 7: {
                Extras.validate(Extras.Kind.CONSOLE_COMMAND, sample);
            }
        }
    }

    static List<String> csv(String text) {
        if (text.equals("-") || text.isBlank()) {
            return new ArrayList<String>();
        }
        return new ArrayList<String>(Arrays.stream(text.split(",")).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList());
    }

    static enum RewardEvent {
        KILL,
        BREAK,
        ADVANCEMENT;

    }

    enum Station {
        ANVIL("anvil", "Наковальня", 2),
        SMITHING("smithing", "Кузнечный стол", 3),
        GRINDSTONE("grindstone", "Точило", 2),
        STONECUTTER("stonecutter", "Камнерез", 1),
        CARTOGRAPHY("cartography", "Стол картографа", 2),
        LOOM("loom", "Ткацкий станок", 3);

        final String key;
        final String label;
        final int inputSlots;

        Station(String key, String label, int inputSlots) {
            this.key = key;
            this.label = label;
            this.inputSlots = inputSlots;
        }
    }

    static final class StationRecipe {
        final Station station;
        boolean enabled;
        List<String> inputs;
        int output = 1;

        StationRecipe(Station station) {
            this.station = station;
            this.inputs = new ArrayList<>(Collections.nCopies(station.inputSlots, ""));
        }

        StationRecipe copy() {
            StationRecipe copy = new StationRecipe(this.station);
            copy.enabled = this.enabled;
            copy.inputs = new ArrayList<>(this.inputs);
            copy.output = this.output;
            return copy;
        }
    }

    static final class Rule {
        double radius = 5.0;
        String radiusFilter = "LIVING";
        boolean radiusOwner = false;
        String id;
        String name = "\u041d\u043e\u0432\u044b\u0439 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c";
        String description = "";
        String permission = "";
        String group = "";
        String resource = "";
        String legacyTrigger = "";
        Event event = Event.RIGHT;
        Target target = Target.SELF;
        Weather weather = Weather.ANY;
        boolean enabled = false;
        boolean excludeAllies = true;
        boolean excludePets = true;
        double cooldown = 1.0;
        double healthMin = 0.0;
        double healthMax = 100.0;
        double targetMin = 0.0;
        double targetMax = 100.0;
        double regeneration = 30.0;
        int levels = 0;
        int resourceAmount = 1;
        int charges = 0;
        List<String> worlds = new ArrayList<String>();
        List<String> biomes = new ArrayList<String>();
        List<String> types = new ArrayList<String>();
        List<String> setItems = new ArrayList<String>();
        boolean worldGuardEnabled = false;
        List<String> worldGuardRegions = new ArrayList<String>();
        List<Action> actions = new ArrayList<Action>();

        Rule(String id) {
            this.id = id;
        }

        boolean passive() {
            return this.event == Event.HOLD || this.event == Event.EQUIP || this.event == Event.ARMOR_SET;
        }

        Rule copy() {
            Rule r = new Rule(this.id);
            r.radius = this.radius;
            r.radiusFilter = this.radiusFilter;
            r.radiusOwner = this.radiusOwner;
            r.name = this.name;
            r.description = this.description;
            r.legacyTrigger = this.legacyTrigger;
            r.permission = this.permission;
            r.group = this.group;
            r.resource = this.resource;
            r.event = this.event;
            r.target = this.target;
            r.weather = this.weather;
            r.enabled = this.enabled;
            r.excludeAllies = this.excludeAllies;
            r.excludePets = this.excludePets;
            r.cooldown = this.cooldown;
            r.healthMin = this.healthMin;
            r.healthMax = this.healthMax;
            r.targetMin = this.targetMin;
            r.targetMax = this.targetMax;
            r.regeneration = this.regeneration;
            r.levels = this.levels;
            r.resourceAmount = this.resourceAmount;
            r.charges = this.charges;
            r.worlds = new ArrayList<String>(this.worlds);
            r.biomes = new ArrayList<String>(this.biomes);
            r.types = new ArrayList<String>(this.types);
            r.setItems = new ArrayList<String>(this.setItems);
            r.worldGuardEnabled = this.worldGuardEnabled;
            r.worldGuardRegions = new ArrayList<String>(this.worldGuardRegions);
            for (Action a : this.actions) {
                r.actions.add(a.copy());
            }
            return r;
        }
    }

    static enum Event {
        RIGHT("\u041f\u041a\u041c"),
        LEFT("\u041b\u041a\u041c"),
        SHIFT_RIGHT("Shift + \u041f\u041a\u041c"),
        MELEE_HIT("\u0411\u043b\u0438\u0436\u043d\u0438\u0439 \u0443\u0434\u0430\u0440"),
        PROJECTILE_HIT("\u041f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0435 \u0441\u043d\u0430\u0440\u044f\u0434\u043e\u043c"),
        TAKE_DAMAGE("\u041f\u043e\u043b\u0443\u0447\u0435\u043d\u0438\u0435 \u0443\u0440\u043e\u043d\u0430"),
        KILL("\u0423\u0431\u0438\u0439\u0441\u0442\u0432\u043e"),
        SHIELD_BLOCK("\u0411\u043b\u043e\u043a \u0449\u0438\u0442\u043e\u043c"),
        EQUIP("\u041d\u0430\u0434\u0435\u0432\u0430\u043d\u0438\u0435 \u0431\u0440\u043e\u043d\u0438"),
        HOLD("\u0412 \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0440\u0443\u043a\u0435"),
        ARMOR_SET("\u041f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442"),
        SHIFT_LEFT("Shift + \u041b\u041a\u041c"),
        INTERACT_ENTITY("\u041f\u041a\u041c \u043f\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443"),
        BREAK_BLOCK("\u0420\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u0431\u043b\u043e\u043a\u0430"),
        PLACE_BLOCK("\u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u0431\u043b\u043e\u043a\u0430"),
        CONSUME("\u0423\u043f\u043e\u0442\u0440\u0435\u0431\u043b\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430"),
        SWAP_HANDS("\u0421\u043c\u0435\u043d\u0430 \u0440\u0443\u043a, F"),
        SNEAK("\u041d\u0430\u0447\u0430\u043b\u043e \u043f\u0440\u0438\u0441\u0435\u0434\u0430\u043d\u0438\u044f"),
        SPRINT("\u041d\u0430\u0447\u0430\u043b\u043e \u0431\u0435\u0433\u0430");

        final String label;

        private Event(String s) {
            this.label = s;
        }
    }

    static enum Target {
        SELF("\u0421\u0430\u043c \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446"),
        PLAYERS("\u0414\u0440\u0443\u0433\u0438\u0435 \u0438\u0433\u0440\u043e\u043a\u0438"),
        MOBS("\u041c\u043e\u0431\u044b"),
        LIVING("\u0418\u0433\u0440\u043e\u043a\u0438 \u0438 \u043c\u043e\u0431\u044b"),
        TYPES("\u0422\u0438\u043f\u044b \u0441\u0443\u0449\u0435\u0441\u0442\u0432"),
        ALLIES("\u0421\u043e\u044e\u0437\u043d\u044b\u0435 \u0438\u0433\u0440\u043e\u043a\u0438"),
        RADIUS("\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u0430 \u0432 \u0440\u0430\u0434\u0438\u0443\u0441\u0435");

        final String label;

        private Target(String s) {
            this.label = s;
        }
    }

    static enum Weather {
        ANY,
        WET,
        DRY,
        RAIN;

    }

    static final class Action {
        UUID uuid = UUID.randomUUID();
        Kind kind = Kind.POTION;
        boolean self = false;
        String value = "SPEED 1 3";

        Action() {
        }

        Action copy() {
            Action a = new Action();
            a.uuid = this.uuid;
            a.kind = this.kind;
            a.self = this.self;
            a.value = this.value;
            return a;
        }
    }

    static enum Kind {
        POTION("\u042d\u0444\u0444\u0435\u043a\u0442 \u0437\u0435\u043b\u044c\u044f"),
        HEAL("\u041b\u0435\u0447\u0435\u043d\u0438\u0435"),
        IMPULSE("\u0422\u043e\u043b\u0447\u043e\u043a"),
        PARTICLE("\u0427\u0430\u0441\u0442\u0438\u0446\u044b"),
        PARTICLE_RING("\u0420\u0430\u0441\u0448\u0438\u0440\u044f\u044e\u0449\u0435\u0435\u0441\u044f \u043a\u043e\u043b\u044c\u0446\u043e"),
        SOUND("\u0417\u0432\u0443\u043a"),
        PLAYER_COMMAND("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0438\u0433\u0440\u043e\u043a\u0430"),
        CONSOLE_COMMAND("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u043a\u043e\u043d\u0441\u043e\u043b\u0438"),
        ATTRIBUTE("\u041f\u0430\u0441\u0441\u0438\u0432\u043d\u044b\u0439 \u0430\u0442\u0440\u0438\u0431\u0443\u0442"),
        STRUCTURE("\u0412\u0440\u0435\u043c\u0435\u043d\u043d\u0430\u044f \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u0430"),
        MESSAGE("\u0421\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435"),
        ACTIONBAR("\u0421\u0442\u0440\u043e\u043a\u0430 \u043d\u0430\u0434 \u0445\u043e\u0442\u0431\u0430\u0440\u043e\u043c"),
        TITLE("\u0417\u0430\u0433\u043e\u043b\u043e\u0432\u043e\u043a \u044d\u043a\u0440\u0430\u043d\u0430"),
        MESSAGE_ALL("\u0421\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435 \u0432\u0441\u0435\u043c"),
        ACTIONBAR_ALL("Actionbar \u0432\u0441\u0435\u043c"),
        TITLE_ALL("\u0417\u0430\u0433\u043e\u043b\u043e\u0432\u043e\u043a \u0432\u0441\u0435\u043c"),
        SOUND_ALL("\u0417\u0432\u0443\u043a \u0432\u0441\u0435\u043c"),
        FOOD("\u0421\u044b\u0442\u043e\u0441\u0442\u044c"),
        SATURATION("\u041d\u0430\u0441\u044b\u0449\u0435\u043d\u0438\u0435"),
        EXPERIENCE("\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u043e\u043f\u044b\u0442"),
        LEVEL("\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0443\u0440\u043e\u0432\u043d\u0438"),
        FIRE("\u041f\u043e\u0434\u0436\u0435\u0447\u044c"),
        FREEZE("\u0417\u0430\u043c\u043e\u0440\u043e\u0437\u043a\u0430"),
        EXTINGUISH("\u041f\u043e\u0442\u0443\u0448\u0438\u0442\u044c"),
        CLEAR_EFFECTS("\u0423\u0431\u0440\u0430\u0442\u044c \u0432\u0441\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u044b"),
        REMOVE_EFFECT("\u0423\u0431\u0440\u0430\u0442\u044c \u044d\u0444\u0444\u0435\u043a\u0442"),
        REPAIR("\u041f\u043e\u0447\u0438\u043d\u0438\u0442\u044c \u0432 \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0440\u0443\u043a\u0435"),
        CLOSE_INVENTORY("\u0417\u0430\u043a\u0440\u044b\u0442\u044c \u0438\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u044c"),
        LIGHTNING_EFFECT("\u0412\u0438\u0437\u0443\u0430\u043b\u044c\u043d\u0430\u044f \u043c\u043e\u043b\u043d\u0438\u044f"),
        STOP_SOUND("\u041e\u0441\u0442\u0430\u043d\u043e\u0432\u0438\u0442\u044c \u0437\u0432\u0443\u043a"),
        GIVE_ITEM("\u0412\u044b\u0434\u0430\u0442\u044c \u043e\u0431\u044b\u0447\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442"),
        TAKE("\u0417\u0430\u0431\u0440\u0430\u0442\u044c \u0430\u043a\u0442\u0438\u0432\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442");

        final String label;

        private Kind(String label) {
            this.label = label;
        }
    }
}

