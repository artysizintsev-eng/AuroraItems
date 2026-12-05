
package ru.aurora.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.ListenerMenus;
import ru.aurora.items.MenuHelp;
import ru.aurora.items.WorkshopOptions;

final class WorkshopMenus {
    final AuroraItems plugin;
    final int[] slots = new int[]{10, 12, 14, 16, 28, 30, 32, 34};

    WorkshopMenus(AuroraItems p) {
        this.plugin = p;
    }

    Field f(String n, String hint, Function<WorkshopOptions, Object> g, BiConsumer<WorkshopOptions, String> s) {
        return new Field(n, hint, o -> String.valueOf(g.apply((WorkshopOptions)o)), s);
    }

    Field toggle(String n, Function<WorkshopOptions, Boolean> g, BiConsumer<WorkshopOptions, Boolean> s) {
        return this.f(n, "toggle", o -> (Boolean)g.apply((WorkshopOptions)o) != false ? "\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "\u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e", (o, v) -> s.accept((WorkshopOptions)o, (Boolean)g.apply((WorkshopOptions)o) == false));
    }

    <E extends Enum<E>> Field cycle(String n, E[] values, Function<WorkshopOptions, E> g, BiConsumer<WorkshopOptions, E> s) {
        return this.f(n, "cycle", o -> g.apply(o).name(),
                (o, v) -> s.accept(o, values[(g.apply(o).ordinal() + 1) % values.length]));
    }

    void bottom(AuroraItems.Gui g, Consumer<Player> back) {
        g.fillBottom();
        g.button(36, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), back);
        g.button(40, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
    }

    void input(Player p, String hint, Runnable back, Consumer<String> apply) {
        this.plugin.ask(p, AuroraItems.msg("workshop-input", "hint", hint), back, apply, false);
    }

    void sheetPermission(Player p, String id) {
        if (this.plugin.options((String)id).rules.stream().anyMatch(r -> r.actions.stream().anyMatch(a -> a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND)) && !p.hasPermission("auroraitems.console-actions")) {
            throw WorkshopOptions.error("\u041d\u0443\u0436\u043d\u043e \u043f\u0440\u0430\u0432\u043e auroraitems.console-actions");
        }
    }

    void sheet(Player p, String id, String title, List<Field> fields, int requested, Consumer<Player> back) {
        int pages = Math.max(1, (fields.size() + 7) / 8);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75" + title + " \u2022 " + (page + 1) + "/" + pages);
        WorkshopOptions o = this.plugin.options(id);
        if (o.rules.stream().anyMatch(r -> r.actions.stream().anyMatch(a -> a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND))) {
            g.additionalPermission = "auroraitems.console-actions";
        }
        for (int i = 0; i < 8 && page * 8 + i < fields.size(); ++i) {
            Field a = fields.get(page * 8 + i);
            boolean instant = a.hint.equals("toggle") || a.hint.equals("cycle");
            g.button(this.slots[i], AuroraItems.icon(MenuHelp.fieldIcon(a.name), "&e" + a.name, "&7" + MenuHelp.description(a.name), "&8\u0421\u0435\u0439\u0447\u0430\u0441: &f" + a.get.apply(o), instant ? "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c" : "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0432\u0432\u0435\u0441\u0442\u0438 \u043d\u043e\u0432\u043e\u0435 \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435", "&8" + (instant ? "" : a.hint)), who -> {
                Runnable reopen = () -> this.sheet((Player)who, id, title, fields, page, back);
                if (instant) {
                    this.sheetPermission((Player)who, id);
                    this.plugin.editWorkshop(id, x -> a.set.accept((WorkshopOptions)x, ""));
                    reopen.run();
                } else {
                    this.input((Player)who, a.hint, reopen, v -> {
                        this.sheetPermission((Player)who, id);
                        this.plugin.editWorkshop(id, x -> a.set.accept((WorkshopOptions)x, (String)v));
                        reopen.run();
                    });
                }
            });
        }
        this.bottom(g, back);
        if (page > 0) {
            g.button(38, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.sheet((Player)who, id, title, fields, page - 1, back));
        }
        if (page + 1 < pages) {
            g.button(44, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.sheet((Player)who, id, title, fields, page + 1, back));
        }
        this.plugin.openMenu(p, g);
    }

    void access(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0414\u043e\u0441\u0442\u0443\u043f \u0438 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f");
        g.button(10, AuroraItems.icon(Material.IRON_BARS, "&e\u0417\u0430\u043f\u0440\u0435\u0442\u044b \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439", new String[0]), who -> this.plugin.openRules((Player)who, id));
        g.button(12, AuroraItems.icon(Material.GRASS_BLOCK, "&e\u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u0431\u043b\u043e\u043a\u0430", "&7\u0420\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0430: " + this.plugin.definitions().get((Object)id).allowPlacement), who -> {
            this.plugin.togglePlacement(id);
            this.access((Player)who, id);
        });
        g.button(14, AuroraItems.icon(Material.TRIPWIRE_HOOK, "&e\u041f\u0440\u0430\u0432\u043e \u0438 \u043c\u0438\u0440\u044b", new String[0]), who -> this.sheet((Player)who, id, "\u041f\u0440\u0430\u0432\u043e \u0438 \u043c\u0438\u0440\u044b", List.of(this.f("\u0420\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u0435", "aurora.item.use \u0438\u043b\u0438 -", o -> o.permission, (o, v) -> {
            o.permission = WorkshopMenus.clear(v);
        }), this.f("\u0420\u0430\u0437\u0440\u0435\u0448\u0451\u043d\u043d\u044b\u0435 \u043c\u0438\u0440\u044b", "world,world_nether \u0438\u043b\u0438 - = \u0432\u0441\u0435", o -> o.worlds, (o, v) -> {
            o.worlds = WorkshopOptions.csv(v);
        })), 0, w -> this.access((Player)w, id)));
        g.button(16, AuroraItems.icon(Material.RECOVERY_COMPASS, "&e\u0410\u0432\u0442\u043e\u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u043f\u0440\u0438 \u0432\u0445\u043e\u0434\u0435", "&7\u0421\u0435\u0439\u0447\u0430\u0441: " + this.plugin.getConfig().getBoolean("auto-update-on-join", true)), who -> {
            this.plugin.getConfig().set("auto-update-on-join", (Object)(!this.plugin.getConfig().getBoolean("auto-update-on-join", true) ? 1 : 0));
            this.plugin.saveConfig();
            this.access((Player)who, id);
        });
        this.bottom(g, who -> this.plugin.editorHome((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    static String clear(String v) {
        return v.equals("-") ? "" : v;
    }

    static int integer(String v, int a, int b) {
        return Extras.integer(v, a, b);
    }

    static double num(String v, double a, double b) {
        return Extras.decimal(v, a, b);
    }

    void rules(Player p, String id, int requested) {
        new ListenerMenus(this.plugin, this).list(p, id, requested);
    }

    void rule(Player p, String id, String rid) {
        new ListenerMenus(this.plugin, this).rule(p, id, rid);
    }

    void conditions(Player p, String id, String r) {
        this.sheet(p, id, "\u0423\u0441\u043b\u043e\u0432\u0438\u044f", List.of(this.f("\u041c\u0438\u0440\u044b", "world,world_nether \u0438\u043b\u0438 -", o -> o.rule((String)r).worlds, (o, v) -> {
            o.rule((String)r).worlds = WorkshopOptions.csv(v);
        }), this.f("\u0411\u0438\u043e\u043c\u044b", "OCEAN,RIVER \u0438\u043b\u0438 -", o -> o.rule((String)r).biomes, (o, v) -> {
            o.rule((String)r).biomes = WorkshopOptions.csv(v.toUpperCase(Locale.ROOT));
        }), this.cycle("\u0412\u043e\u0434\u0430 / \u0434\u043e\u0436\u0434\u044c", WorkshopOptions.Weather.values(), o -> o.rule((String)r).weather, (o, v) -> {
            o.rule((String)r).weather = v;
        }), this.f("\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430: \u043c\u0438\u043d\u0438\u043c\u0443\u043c %", "0..100", o -> o.rule((String)r).healthMin, (o, v) -> {
            o.rule((String)r).healthMin = WorkshopMenus.num(v, 0.0, 100.0);
        }), this.f("\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430: \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c %", "0..100", o -> o.rule((String)r).healthMax, (o, v) -> {
            o.rule((String)r).healthMax = WorkshopMenus.num(v, 0.0, 100.0);
        }), this.f("\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0446\u0435\u043b\u0438: \u043c\u0438\u043d\u0438\u043c\u0443\u043c %", "0..100", o -> o.rule((String)r).targetMin, (o, v) -> {
            o.rule((String)r).targetMin = WorkshopMenus.num(v, 0.0, 100.0);
        }), this.f("\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0446\u0435\u043b\u0438: \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c %", "0..100", o -> o.rule((String)r).targetMax, (o, v) -> {
            o.rule((String)r).targetMax = WorkshopMenus.num(v, 0.0, 100.0);
        })), 0, w -> this.rule((Player)w, id, r));
    }

    void costs(Player p, String id, String r) {
        this.sheet(p, id, "\u041a\u0414 \u0438 \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c", List.of(this.f("\u041f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430, \u0441\u0435\u043a\u0443\u043d\u0434", "0..86400", o -> o.rule((String)r).cooldown, (o, v) -> {
            o.rule((String)r).cooldown = WorkshopMenus.num(v, 0.0, 86400.0);
        }), this.f("\u041e\u0431\u0449\u0430\u044f \u0433\u0440\u0443\u043f\u043f\u0430 \u041a\u0414", "sea_power \u0438\u043b\u0438 -", o -> o.rule((String)r).group, (o, v) -> {
            o.rule((String)r).group = WorkshopMenus.clear(v);
        }), this.f("\u041c\u0430\u043a\u0441\u0438\u043c\u0443\u043c \u0437\u0430\u0440\u044f\u0434\u043e\u0432", "0 = \u0431\u0435\u0437 \u0437\u0430\u0440\u044f\u0434\u043e\u0432; \u0434\u043e 100", o -> o.rule((String)r).charges, (o, v) -> {
            o.rule((String)r).charges = WorkshopMenus.integer(v, 0, 100);
        }), this.f("\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u0437\u0430\u0440\u044f\u0434\u0430, \u0441\u0435\u043a\u0443\u043d\u0434", "0.05..86400", o -> o.rule((String)r).regeneration, (o, v) -> {
            o.rule((String)r).regeneration = WorkshopMenus.num(v, 0.05, 86400.0);
        }), this.f("\u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c \u0432 \u0443\u0440\u043e\u0432\u043d\u044f\u0445 \u043e\u043f\u044b\u0442\u0430", "0..10000", o -> o.rule((String)r).levels, (o, v) -> {
            o.rule((String)r).levels = WorkshopMenus.integer(v, 0, 10000);
        }), this.f("\u041a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442 \u0440\u0430\u0441\u0445\u043e\u0434\u0430", "DIAMOND \u0438\u043b\u0438 id:gem \u0438\u043b\u0438 -", o -> o.rule((String)r).resource, (o, v) -> {
            o.rule((String)r).resource = WorkshopMenus.clear(v);
        }), this.f("\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u043a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442\u043e\u0432", "1..2304", o -> o.rule((String)r).resourceAmount, (o, v) -> {
            o.rule((String)r).resourceAmount = WorkshopMenus.integer(v, 1, 2304);
        })), 0, w -> this.rule((Player)w, id, r));
    }

    void actions(Player p, String id, String rid, int requested) {
        new ListenerMenus(this.plugin, this).actions(p, id, rid, requested);
    }

    void consolePermission(Player p, WorkshopOptions.Action a) {
        if (a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND && !p.hasPermission("auroraitems.console-actions")) {
            throw WorkshopOptions.error("\u041d\u0443\u0436\u043d\u043e \u043f\u0440\u0430\u0432\u043e auroraitems.console-actions");
        }
    }

    void chooseAction(Player p, String id, String rid, int page) {
        new ListenerMenus(this.plugin, this).choose(p, id, rid, page);
    }

    WorkshopOptions.Action find(WorkshopOptions o, String rid, UUID uuid) {
        return o.rule((String)rid).actions.stream().filter(a -> a.uuid.equals(uuid)).findFirst().orElseThrow(() -> WorkshopOptions.error("\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u0443\u0436\u0435 \u0443\u0434\u0430\u043b\u0435\u043d\u043e"));
    }

    void action(Player p, String id, String rid, UUID uuid) {
        new ListenerMenus(this.plugin, this).action(p, id, rid, uuid);
    }

    String example(WorkshopOptions.Kind k) {
        return ListenerMenus.defaultValue(k);
    }

    void confirm(Player p, Runnable yes, Runnable no) {
        AuroraItems.Gui g = new AuroraItems.Gui(27, "\u00a74\u041f\u043e\u0434\u0442\u0432\u0435\u0440\u0434\u0438\u0442\u0435 \u0443\u0434\u0430\u043b\u0435\u043d\u0438\u0435");
        g.button(11, AuroraItems.icon(Material.RED_CONCRETE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c", new String[0]), who -> yes.run());
        g.button(15, AuroraItems.icon(Material.LIME_CONCRETE, "&a\u041e\u0442\u043c\u0435\u043d\u0430", new String[0]), who -> no.run());
        this.plugin.openMenu(p, g);
    }

    void supply(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041f\u043e\u043b\u0443\u0447\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
        g.button(10, AuroraItems.icon(Material.CRAFTING_TABLE, "&e\u0420\u0435\u0446\u0435\u043f\u0442", new String[0]), who -> this.recipe((Player)who, id));
        g.button(12, AuroraItems.icon(Material.EMERALD, "&e\u041e\u0431\u043c\u0435\u043d", new String[0]), who -> this.sheet((Player)who, id, "\u041e\u0431\u043c\u0435\u043d", List.of(this.toggle("\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c", o -> o.exchangeEnabled, (o, v) -> {
            o.exchangeEnabled = v;
        }), this.f("\u041a\u043e\u043c\u043f\u043e\u043d\u0435\u043d\u0442", "DIAMOND \u0438\u043b\u0438 id:gem", o -> o.exchangeCost, (o, v) -> {
            o.exchangeCost = WorkshopMenus.clear(v);
        }), this.f("\u0426\u0435\u043d\u0430", "1..2304", o -> o.exchangeAmount, (o, v) -> {
            o.exchangeAmount = WorkshopMenus.integer(v, 1, 2304);
        }), this.f("\u0412\u044b\u0445\u043e\u0434", "1..64", o -> o.exchangeOutput, (o, v) -> {
            o.exchangeOutput = WorkshopMenus.integer(v, 1, 64);
        })), 0, w -> this.supply((Player)w, id)));
        g.button(14, AuroraItems.icon(Material.ROTTEN_FLESH, "&e\u0414\u0440\u043e\u043f \u0441 \u043c\u043e\u0431\u043e\u0432", new String[0]), who -> this.sheet((Player)who, id, "\u0414\u0440\u043e\u043f", List.of(this.toggle("\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c", o -> o.lootEnabled, (o, v) -> {
            o.lootEnabled = v;
        }), this.f("\u0422\u0438\u043f \u043c\u043e\u0431\u0430", "ZOMBIE", o -> o.lootType, (o, v) -> {
            o.lootType = v.toUpperCase(Locale.ROOT);
        }), this.f("\u0428\u0430\u043d\u0441 %", "0..100", o -> o.lootChance, (o, v) -> {
            o.lootChance = WorkshopMenus.num(v, 0.0, 100.0);
        }), this.f("\u041c\u0438\u043d\u0438\u043c\u0443\u043c", "1..64", o -> o.lootMin, (o, v) -> {
            o.lootMin = WorkshopMenus.integer(v, 1, 64);
        }), this.f("\u041c\u0430\u043a\u0441\u0438\u043c\u0443\u043c", "1..64", o -> o.lootMax, (o, v) -> {
            o.lootMax = WorkshopMenus.integer(v, 1, 64);
        })), 0, w -> this.supply((Player)w, id)));
        g.button(16, AuroraItems.icon(Material.EXPERIENCE_BOTTLE, "&e\u041d\u0430\u0433\u0440\u0430\u0434\u0430 \u0437\u0430 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f", new String[0]), who -> this.sheet((Player)who, id, "\u041d\u0430\u0433\u0440\u0430\u0434\u0430", List.of(this.toggle("\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c", o -> o.rewardEnabled, (o, v) -> {
            o.rewardEnabled = v;
        }), this.cycle("\u0421\u043e\u0431\u044b\u0442\u0438\u0435", WorkshopOptions.RewardEvent.values(), o -> o.rewardEvent, (o, v) -> {
            o.rewardEvent = v;
            o.rewardFilter = switch (v) {
                default -> throw new MatchException(null, null);
                case WorkshopOptions.RewardEvent.KILL -> "ZOMBIE";
                case WorkshopOptions.RewardEvent.BREAK -> "STONE";
                case WorkshopOptions.RewardEvent.ADVANCEMENT -> "minecraft:story/mine_stone";
            };
        }), this.f("\u0424\u0438\u043b\u044c\u0442\u0440 \u0441\u043e\u0431\u044b\u0442\u0438\u044f", "ZOMBIE / STONE / minecraft:story/mine_stone", o -> o.rewardFilter, (o, v) -> {
            o.rewardFilter = o.rewardEvent == WorkshopOptions.RewardEvent.ADVANCEMENT ? v : v.toUpperCase(Locale.ROOT);
        }), this.f("\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439", "1..1000000", o -> o.rewardGoal, (o, v) -> {
            o.rewardGoal = WorkshopMenus.integer(v, 1, 1000000);
        }), this.f("\u0420\u0430\u0437\u043c\u0435\u0440 \u043d\u0430\u0433\u0440\u0430\u0434\u044b", "1..64", o -> o.rewardAmount, (o, v) -> {
            o.rewardAmount = WorkshopMenus.integer(v, 1, 64);
        }), this.toggle("\u0422\u043e\u043b\u044c\u043a\u043e \u043e\u0434\u0438\u043d \u0440\u0430\u0437", o -> o.rewardOnce, (o, v) -> {
            o.rewardOnce = v;
        })), 0, w -> this.supply((Player)w, id)));
        g.button(28, AuroraItems.icon(Material.SMITHING_TABLE, "&e\u0420\u0435\u0446\u0435\u043f\u0442\u044b \u0432 \u0431\u043b\u043e\u043a\u0430\u0445", "&7\u041d\u0430\u043a\u043e\u0432\u0430\u043b\u044c\u043d\u044f, \u043a\u0443\u0437\u043d\u0435\u0447\u043d\u044b\u0439 \u0441\u0442\u043e\u043b, \u0442\u043e\u0447\u0438\u043b\u043e \u0438 \u0434\u0440\u0443\u0433\u0438\u0435"), who -> this.stations((Player)who, id));
        this.bottom(g, who -> this.plugin.editorHome((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void stations(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0420\u0435\u0446\u0435\u043f\u0442\u044b \u0432 \u0431\u043b\u043e\u043a\u0430\u0445");
        WorkshopOptions options = this.plugin.options(id);
        int[] slots = new int[]{10, 12, 14, 16, 28, 30};
        Material[] icons = new Material[]{Material.ANVIL, Material.SMITHING_TABLE, Material.GRINDSTONE,
                Material.STONECUTTER, Material.CARTOGRAPHY_TABLE, Material.LOOM};
        for (int i = 0; i < WorkshopOptions.Station.values().length; i++) {
            WorkshopOptions.Station station = WorkshopOptions.Station.values()[i];
            WorkshopOptions.StationRecipe recipe = options.stationRecipe(station);
            String status = recipe.enabled ? "&aВключён" : "&7Выключен";
            String inputs = String.join(", ", recipe.inputs.stream().map(input -> input.isBlank() ? "-" : input).toList());
            g.button(slots[i], AuroraItems.icon(icons[i], "&e" + station.label, status, "&7Вход: " + inputs,
                    "&7Выход: " + recipe.output, "&eНажмите для настройки"), who -> this.stationEditor((Player)who, id, station));
        }
        this.bottom(g, who -> this.supply((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void stationEditor(Player p, String id, WorkshopOptions.Station station) {
        WorkshopOptions.StationRecipe recipe = this.plugin.options(id).stationRecipe(station);
        ArrayList<Field> fields = new ArrayList<>();
        fields.add(this.toggle("\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c", o -> o.stationRecipe(station).enabled,
                (o, value) -> o.stationRecipe(station).enabled = value));
        for (int slot = 0; slot < station.inputSlots; slot++) {
            int index = slot;
            fields.add(this.f("\u0412\u0445\u043e\u0434 " + (slot + 1), "DIAMOND / id:gem / -",
                    o -> o.stationRecipe(station).inputs.get(index).isBlank() ? "-" : o.stationRecipe(station).inputs.get(index),
                    (o, value) -> {
                        String token = WorkshopMenus.clear(value.startsWith("id:") ? value : value.toUpperCase(Locale.ROOT));
                        WorkshopOptions.token(token);
                        o.stationRecipe(station).inputs.set(index, token);
                    }));
        }
        fields.add(this.f("\u0412\u044b\u0445\u043e\u0434", "1..64",
                o -> o.stationRecipe(station).output,
                (o, value) -> o.stationRecipe(station).output = WorkshopMenus.integer(value, 1, 64)));
        this.sheet(p, id, "\u0420\u0435\u0446\u0435\u043f\u0442: " + station.label, fields, 0,
                who -> this.stations((Player)who, id));
    }

    void recipe(Player p, String id) {
        WorkshopOptions o = this.plugin.options(id);
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0420\u0435\u0446\u0435\u043f\u0442 \u203a \u0441\u0435\u0442\u043a\u0430 3\u00d73");
        int[] grid = new int[]{10, 11, 12, 19, 20, 21, 28, 29, 30};
        for (int i = 0; i < 9; ++i) {
            int index = i;
            String token = o.recipe.get(i);
            Material mat = token.isBlank() ? Material.GRAY_STAINED_GLASS_PANE : (token.startsWith("id:") ? (this.plugin.definitions().containsKey(token.substring(3)) ? this.plugin.definitions().get((Object)token.substring((int)3)).material : Material.BARRIER) : Material.matchMaterial((String)token));
            g.button(grid[i], AuroraItems.icon(mat == null ? Material.BARRIER : mat, "&e\u042f\u0447\u0435\u0439\u043a\u0430 " + (i + 1), "&7" + token, "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b / id:... / -"), who -> this.input((Player)who, "DIAMOND / id:gem / -", () -> this.recipe((Player)who, id), v -> {
                this.plugin.editWorkshop(id, x -> x.recipe.set(index, WorkshopMenus.clear(v.startsWith("id:") ? v : v.toUpperCase(Locale.ROOT))));
                this.recipe((Player)who, id);
            }));
        }
        g.button(15, AuroraItems.icon(o.recipeEnabled ? Material.LIME_DYE : Material.GRAY_DYE, "&e\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u0440\u0435\u0446\u0435\u043f\u0442", "&7\u0421\u0435\u0439\u0447\u0430\u0441: " + o.recipeEnabled), who -> {
            this.plugin.editWorkshop(id, x -> {
                x.recipeEnabled = !x.recipeEnabled;
            });
            this.recipe((Player)who, id);
        });
        g.button(24, AuroraItems.icon(Material.CHEST, "&e\u0412\u044b\u0445\u043e\u0434: " + o.output, "&7\u041e\u0431\u044b\u0447\u043d\u044b\u0439 \u043a\u043b\u0438\u043a, \u0431\u0435\u0437 shift-\u043a\u0440\u0430\u0444\u0442\u0430"), who -> this.input((Player)who, "1..\u0440\u0430\u0437\u043c\u0435\u0440 \u0441\u0442\u0430\u043a\u0430 \u0440\u0435\u0437\u0443\u043b\u044c\u0442\u0430\u0442\u0430", () -> this.recipe((Player)who, id), v -> {
            this.plugin.editWorkshop(id, x -> {
                x.output = WorkshopMenus.integer(v, 1, 64);
            });
            this.recipe((Player)who, id);
        }));
        this.bottom(g, who -> this.supply((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void diagnostics(Player p, String id) {
        this.diagnostics(p, id, 0);
    }

    void diagnostics(Player p, String id, int requested) {
        List<String> lines = this.plugin.workshop.diagnose(p, id);
        int pages = Math.max(1, (lines.size() + 7) / 8);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0414\u0438\u0430\u0433\u043d\u043e\u0441\u0442\u0438\u043a\u0430 \u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < 8 && page * 8 + i < lines.size(); ++i) {
            String text = lines.get(page * 8 + i);
            ArrayList<String> lore = new ArrayList<>();
            for (int x = 0; x < text.length(); x += 45) {
                lore.add("&7" + text.substring(x, Math.min(x + 45, text.length())));
            }
            g.button(this.slots[i], AuroraItems.icon(Material.PAPER, "&e\u041f\u0440\u043e\u0432\u0435\u0440\u043a\u0430 " + (page * 8 + i + 1), (String[])lore.toArray(String[]::new)), who -> {});
        }
        this.bottom(g, who -> this.plugin.editorHome((Player)who, id));
        g.button(37, AuroraItems.icon(Material.COMPASS, "&b\u041f\u0440\u043e\u0432\u0435\u0440\u0438\u0442\u044c \u0441\u043d\u043e\u0432\u0430", "&7\u0412\u043e\u0437\u044c\u043c\u0438\u0442\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438 \u043f\u043e\u0441\u043c\u043e\u0442\u0440\u0438\u0442\u0435 \u043d\u0430 \u0446\u0435\u043b\u044c"), who -> this.diagnostics((Player)who, id, page));
        if (page > 0) {
            g.button(38, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f", new String[0]), who -> this.diagnostics((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(44, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f", new String[0]), who -> this.diagnostics((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    record Field(String name, String hint, Function<WorkshopOptions, String> get, BiConsumer<WorkshopOptions, String> set) {
    }
}

