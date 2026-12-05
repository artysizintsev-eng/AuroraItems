
package ru.aurora.items;

import java.lang.invoke.LambdaMetafactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.CooldownView;
import ru.aurora.items.ListenerCommands;
import ru.aurora.items.MenuHelp;
import ru.aurora.items.StructureSettings;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.WorkshopMenus;
import ru.aurora.items.WorkshopOptions;

final class ListenerMenus {
    final AuroraItems plugin;
    final WorkshopMenus menus;
    final int[] slots = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    ListenerMenus(AuroraItems plugin, WorkshopMenus menus) {
        this.plugin = plugin;
        this.menus = menus;
    }

    void footer(AuroraItems.Gui g, String id, Consumer<Player> back) {
        g.fillBottom();
        int row = g.inventory.getSize() - 9;
        g.button(row, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434 \u00b7 \u0440\u0430\u0437\u0434\u0435\u043b \u0432\u044b\u0448\u0435", "&7\u0412\u0435\u0440\u043d\u0443\u0442\u044c\u0441\u044f \u043d\u0430 \u043f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0438\u0439 \u0443\u0440\u043e\u0432\u0435\u043d\u044c", "&8\u041f\u0440\u0435\u0434\u043c\u0435\u0442: " + id), back);
        g.button(row + 1, AuroraItems.icon(Material.COMPASS, "&b\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", "&7\u0413\u043b\u0430\u0432\u043d\u044b\u0439 \u0440\u0435\u0434\u0430\u043a\u0442\u043e\u0440: " + id), who -> this.plugin.editorHome((Player)who, id));
        g.button(row + 2, AuroraItems.icon(Material.WRITABLE_BOOK, "&b\u0412\u0441\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438", "&7\u0421\u043f\u0438\u0441\u043e\u043a \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 " + id), who -> this.list((Player)who, id, 0));
        g.button(row + 8, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c \u043c\u0435\u043d\u044e", "&7\u0411\u0435\u0437 \u043e\u0442\u043c\u0435\u043d\u044b \u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d\u043d\u044b\u0445 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043a"), HumanEntity::closeInventory);
    }

    int pageOf(String id, String rid) {
        List<WorkshopOptions.Rule> rules = this.plugin.options((String)id).rules;
        for (int i = 0; i < rules.size(); ++i) {
            if (!rules.get((int)i).id.equals(rid)) continue;
            return i / 21;
        }
        return 0;
    }

    static String[] summary(WorkshopOptions.Rule r) {
        return new String[]{"&7" + (r.description.isBlank() ? r.name : r.description), "&7\u0421\u043e\u0431\u044b\u0442\u0438\u0435: &f" + r.event.label, "&7\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u0439: " + r.actions.size() + " \u00b7 \u041a\u0414: " + ActionVariables.n(r.cooldown) + " \u0441.", "&7WorldGuard: " + (r.worldGuardEnabled ? "&a" + (r.worldGuardRegions.isEmpty() ? "\u043d\u0435\u0442 \u0440\u0435\u0433\u0438\u043e\u043d\u043e\u0432" : String.join(", ", r.worldGuardRegions)) : "&7\u043e\u0442\u043a\u043b\u044e\u0447\u0451\u043d"), r.enabled ? "&a\u0417\u0430\u043f\u0443\u0441\u043a \u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "&c\u0417\u0430\u043f\u0443\u0441\u043a \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d", "&e\u041b\u041a\u041c: \u043d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c \u00b7 \u041f\u041a\u041c: \u0432\u043a\u043b/\u0432\u044b\u043a\u043b"};
    }

    static List<String> wrap(String text, int width) {
        ArrayList<String> result = new ArrayList<String>();
        for (int i = 0; i < text.length(); i += width) {
            result.add((i == 0 ? "" : "&7  ") + text.substring(i, Math.min(i + width, text.length())));
        }
        return result;
    }

    static Material eventIcon(WorkshopOptions.Event event) {
        return switch (event) {
            default -> throw new MatchException(null, null);
            case WorkshopOptions.Event.RIGHT, WorkshopOptions.Event.SHIFT_RIGHT -> Material.CARROT_ON_A_STICK;
            case WorkshopOptions.Event.LEFT, WorkshopOptions.Event.SHIFT_LEFT -> Material.STICK;
            case WorkshopOptions.Event.MELEE_HIT -> Material.IRON_SWORD;
            case WorkshopOptions.Event.PROJECTILE_HIT -> Material.ARROW;
            case WorkshopOptions.Event.TAKE_DAMAGE -> Material.REDSTONE;
            case WorkshopOptions.Event.KILL -> Material.SKELETON_SKULL;
            case WorkshopOptions.Event.SHIELD_BLOCK -> Material.SHIELD;
            case WorkshopOptions.Event.EQUIP, WorkshopOptions.Event.ARMOR_SET -> Material.IRON_CHESTPLATE;
            case WorkshopOptions.Event.HOLD -> Material.BLAZE_ROD;
            case WorkshopOptions.Event.INTERACT_ENTITY -> Material.VILLAGER_SPAWN_EGG;
            case WorkshopOptions.Event.BREAK_BLOCK -> Material.IRON_PICKAXE;
            case WorkshopOptions.Event.PLACE_BLOCK -> Material.GRASS_BLOCK;
            case WorkshopOptions.Event.CONSUME -> Material.APPLE;
            case WorkshopOptions.Event.SWAP_HANDS -> Material.TOTEM_OF_UNDYING;
            case WorkshopOptions.Event.SNEAK -> Material.LEATHER_BOOTS;
            case WorkshopOptions.Event.SPRINT -> Material.SUGAR;
        };
    }

    static Material actionIcon(WorkshopOptions.Kind k) {
        return switch (k) {
            default -> throw new MatchException(null, null);
            case WorkshopOptions.Kind.PLAYER_COMMAND -> Material.NAME_TAG;
            case WorkshopOptions.Kind.CONSOLE_COMMAND -> Material.COMMAND_BLOCK;
            case WorkshopOptions.Kind.MESSAGE, WorkshopOptions.Kind.MESSAGE_ALL -> Material.PAPER;
            case WorkshopOptions.Kind.ACTIONBAR, WorkshopOptions.Kind.ACTIONBAR_ALL -> Material.OAK_SIGN;
            case WorkshopOptions.Kind.TITLE, WorkshopOptions.Kind.TITLE_ALL -> Material.PAINTING;
            case WorkshopOptions.Kind.SOUND, WorkshopOptions.Kind.SOUND_ALL, WorkshopOptions.Kind.STOP_SOUND -> Material.NOTE_BLOCK;
            case WorkshopOptions.Kind.POTION -> Material.POTION;
            case WorkshopOptions.Kind.HEAL -> Material.GOLDEN_APPLE;
            case WorkshopOptions.Kind.IMPULSE -> Material.FEATHER;
            case WorkshopOptions.Kind.PARTICLE_RING -> Material.ENDER_EYE;
            case WorkshopOptions.Kind.PARTICLE -> Material.FIREWORK_STAR;
            case WorkshopOptions.Kind.ATTRIBUTE -> Material.DIAMOND_CHESTPLATE;
            case WorkshopOptions.Kind.STRUCTURE -> Material.IRON_BARS;
            case WorkshopOptions.Kind.FOOD, WorkshopOptions.Kind.SATURATION -> Material.COOKED_BEEF;
            case WorkshopOptions.Kind.EXPERIENCE, WorkshopOptions.Kind.LEVEL -> Material.EXPERIENCE_BOTTLE;
            case WorkshopOptions.Kind.FIRE -> Material.FLINT_AND_STEEL;
            case WorkshopOptions.Kind.FREEZE -> Material.POWDER_SNOW_BUCKET;
            case WorkshopOptions.Kind.EXTINGUISH -> Material.WATER_BUCKET;
            case WorkshopOptions.Kind.CLEAR_EFFECTS -> Material.MILK_BUCKET;
            case WorkshopOptions.Kind.REMOVE_EFFECT -> Material.GLASS_BOTTLE;
            case WorkshopOptions.Kind.REPAIR -> Material.ANVIL;
            case WorkshopOptions.Kind.CLOSE_INVENTORY -> Material.BARRIER;
            case WorkshopOptions.Kind.LIGHTNING_EFFECT -> Material.LIGHTNING_ROD;
            case WorkshopOptions.Kind.GIVE_ITEM -> Material.CHEST;
            case WorkshopOptions.Kind.TAKE -> Material.HOPPER;
        };
    }

    void check(Player p, WorkshopOptions.Rule r) {
        if (r.actions.stream().anyMatch(a -> a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND) && !p.hasPermission("auroraitems.console-actions")) {
            throw WorkshopOptions.error("\u0418\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u0435 \u044d\u0442\u043e\u0433\u043e \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f \u0442\u0440\u0435\u0431\u0443\u0435\u0442 auroraitems.console-actions");
        }
    }

    void edit(Player p, String id, String rid, Consumer<WorkshopOptions.Rule> change) {
        this.check(p, this.plugin.options(id).rule(rid));
        this.plugin.editWorkshop(id, o -> change.accept(o.rule(rid)));
    }

    void list(Player p, String id, int requested) {
        WorkshopOptions opts = this.plugin.options(id);
        int pages = Math.max(1, (opts.rules.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438 \u00a78\u2022 " + (page + 1) + "/" + pages);
        g.button(4, AuroraItems.icon(Material.OBSERVER, "&d\u0421\u043e\u0431\u044b\u0442\u0438\u0435 \u2192 \u0443\u0441\u043b\u043e\u0432\u0438\u044f \u2192 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f", "&7\u041f\u0440\u0435\u0434\u043c\u0435\u0442: &f" + id, "&7\u041e\u0431\u0449\u0438\u0439 \u041a\u0414: &f" + ActionVariables.n(opts.itemCooldown) + " \u0441.", "&7\u041d\u043e\u0432\u044b\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438 \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u044b \u0434\u043e \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438"), who -> this.help((Player)who, id, 0));
        for (int i = 0; i < this.slots.length && page * 21 + i < opts.rules.size(); ++i) {
            WorkshopOptions.Rule r = opts.rules.get(page * 21 + i);
            g.button(this.slots[i], AuroraItems.icon(ListenerMenus.eventIcon(r.event), (r.enabled ? "&a" : "&7") + r.name, ListenerMenus.summary(r)), who -> this.rule((Player)who, id, r.id));
            g.rightActions.put(this.slots[i], who -> {
                this.toggle((Player)who, id, r.id);
                this.list((Player)who, id, page);
            });
        }
        if (opts.rules.isEmpty()) {
            g.button(22, AuroraItems.icon(Material.PAPER, "&e\u0428\u0430\u0433 1. \u0421\u043e\u0437\u0434\u0430\u0439\u0442\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c", "&7\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 \u0441\u043e\u0431\u044b\u0442\u0438\u0435, \u0437\u0430\u0442\u0435\u043c \u0434\u043e\u0431\u0430\u0432\u044c\u0442\u0435 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f", "&7\u0418\u043b\u0438 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439\u0442\u0435 \u0433\u043e\u0442\u043e\u0432\u044b\u0439 \u043f\u0440\u0435\u0441\u0435\u0442 \u043a\u043b\u0435\u0442\u043a\u0438"), who -> this.events((Player)who, id, null));
        }
        this.footer(g, id, who -> this.plugin.editorHome((Player)who, id));
        g.button(45, AuroraItems.icon(Material.ARROW, "&e\u041a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443", "&7\u0413\u043b\u0430\u0432\u043d\u044b\u0439 \u0440\u0435\u0434\u0430\u043a\u0442\u043e\u0440: " + id), who -> this.plugin.editorHome((Player)who, id));
        g.button(46, AuroraItems.icon(Material.EMERALD, "&a\u0421\u043e\u0437\u0434\u0430\u0442\u044c \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c", "&7\u0412\u044b\u0431\u0440\u0430\u0442\u044c, \u043d\u0430 \u043a\u0430\u043a\u043e\u0435 \u0441\u043e\u0431\u044b\u0442\u0438\u0435 \u0440\u0435\u0430\u0433\u0438\u0440\u043e\u0432\u0430\u0442\u044c"), who -> this.events((Player)who, id, null));
        g.button(47, AuroraItems.icon(Material.IRON_BARS, "&b\u041f\u0440\u0435\u0441\u0435\u0442\u044b", "&7\u0413\u043e\u0442\u043e\u0432\u0430\u044f \u043a\u043b\u0435\u0442\u043a\u0430 \u0438 \u043f\u0440\u043e\u0441\u0442\u044b\u0435 \u043f\u0440\u0438\u043c\u0435\u0440\u044b"), who -> this.presets((Player)who, id));
        g.button(49, AuroraItems.icon(Material.BOOK, "&b\u041f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0435 \u0438 \u043f\u043e\u043c\u043e\u0449\u044c", "&7[PLAYER], [TARGET], [ITEM_ID] \u0438 \u0434\u0440\u0443\u0433\u0438\u0435"), who -> this.help((Player)who, id, 0));
        g.button(50, AuroraItems.icon(Material.NOTE_BLOCK, "&d\u0418\u043d\u0442\u0435\u0440\u0444\u0435\u0439\u0441", "&7\u0417\u0432\u0443\u043a\u0438, \u0433\u0440\u043e\u043c\u043a\u043e\u0441\u0442\u044c \u0438 \u043a\u0430\u0441\u0442\u043e\u043c\u043d\u044b\u0435 \u0433\u043e\u043b\u043e\u0432\u044b"), who -> this.interfaceSettings((Player)who, id));
        if (page > 0) {
            g.button(51, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.list((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(52, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.list((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    void toggle(Player p, String id, String rid) {
        this.edit(p, id, rid, x -> {
            if (!x.enabled && x.actions.isEmpty()) {
                throw WorkshopOptions.error("\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0434\u043e\u0431\u0430\u0432\u044c\u0442\u0435 \u043a\u043e\u043c\u0430\u043d\u0434\u0443");
            }
            x.enabled = !x.enabled;
        });
    }

    String nextId(String id, String prefix) {
        String candidate = prefix;
        int i = 2;
        HashSet<String> names = new HashSet<>();
        this.plugin.options((String)id).rules.forEach(r -> names.add(r.id));
        while (names.contains(candidate)) {
            candidate = prefix + "_" + i++;
        }
        return candidate;
    }

    void events(Player p, String id, String rid) {
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041a\u043e\u0433\u0434\u0430 \u0441\u0440\u0430\u0431\u0430\u0442\u044b\u0432\u0430\u0435\u0442 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c?");
        WorkshopOptions.Event[] events = WorkshopOptions.Event.values();
        for (int i = 0; i < events.length; ++i) {
            WorkshopOptions.Event event = events[i];
            g.button(this.slots[i], AuroraItems.icon(ListenerMenus.eventIcon(event), "&e" + event.label, "&7" + ListenerMenus.eventHint(event), "&8" + event.name()), who -> {
                if (rid == null) {
                    String name = this.nextId(id, event.name().toLowerCase(Locale.ROOT));
                    this.plugin.editWorkshop(id, o -> {
                        WorkshopOptions.Rule r = new WorkshopOptions.Rule(name);
                        r.event = event;
                        r.name = event.label;
                        o.rules.add(r);
                    });
                    this.rule((Player)who, id, name);
                } else {
                    this.edit((Player)who, id, rid, r -> {
                        r.event = event;
                    });
                    this.rule((Player)who, id, rid);
                }
            });
        }
        this.footer(g, id, who -> {
            if (rid == null) {
                this.list((Player)who, id, 0);
            } else {
                this.rule((Player)who, id, rid);
            }
        });
        this.plugin.openMenu(p, g);
    }

    static String eventHint(WorkshopOptions.Event e) {
        return switch (e) {
            default -> throw new MatchException(null, null);
            case WorkshopOptions.Event.RIGHT, WorkshopOptions.Event.SHIFT_RIGHT, WorkshopOptions.Event.LEFT, WorkshopOptions.Event.SHIFT_LEFT -> "\u041a\u043b\u0438\u043a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u043c \u0432 \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0440\u0443\u043a\u0435";
            case WorkshopOptions.Event.INTERACT_ENTITY -> "\u041f\u041a\u041c \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0440\u0443\u043a\u043e\u0439 \u043f\u043e \u0438\u0433\u0440\u043e\u043a\u0443/\u043c\u043e\u0431\u0443";
            case WorkshopOptions.Event.MELEE_HIT, WorkshopOptions.Event.PROJECTILE_HIT -> "\u0422\u043e\u043b\u044c\u043a\u043e \u043f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0451\u043d\u043d\u043e\u0435 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0435 \u0441 \u0443\u0440\u043e\u043d\u043e\u043c";
            case WorkshopOptions.Event.TAKE_DAMAGE -> "\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0432 \u0440\u0443\u043a\u0435 \u0438\u043b\u0438 \u043d\u0430\u0434\u0435\u0442\u043e\u0439 \u0431\u0440\u043e\u043d\u0435";
            case WorkshopOptions.Event.SHIELD_BLOCK -> "\u041f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0451\u043d\u043d\u043e\u0435 \u0431\u043b\u043e\u043a\u0438\u0440\u043e\u0432\u0430\u043d\u0438\u0435 \u0449\u0438\u0442\u043e\u043c";
            case WorkshopOptions.Event.KILL -> "\u0423\u0431\u0438\u0439\u0441\u0442\u0432\u043e \u043f\u043e\u0441\u043b\u0435 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u044f \u044d\u0442\u0438\u043c \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u043c";
            case WorkshopOptions.Event.BREAK_BLOCK, WorkshopOptions.Event.PLACE_BLOCK -> "\u041f\u043e\u0441\u043b\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d\u043d\u043e\u0433\u043e \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f \u0431\u043b\u043e\u043a\u0430";
            case WorkshopOptions.Event.CONSUME -> "\u041f\u043e\u0441\u043b\u0435 \u0440\u0430\u0437\u0440\u0435\u0448\u0451\u043d\u043d\u043e\u0433\u043e \u0443\u043f\u043e\u0442\u0440\u0435\u0431\u043b\u0435\u043d\u0438\u044f \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430";
            case WorkshopOptions.Event.SWAP_HANDS -> "F: \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u0437 \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0440\u0443\u043a\u0438 \u043f\u0435\u0440\u0435\u0445\u043e\u0434\u0438\u0442 \u0432\u043e \u0432\u0442\u043e\u0440\u0443\u044e";
            case WorkshopOptions.Event.SNEAK, WorkshopOptions.Event.SPRINT -> "\u041d\u0430\u0447\u0430\u043b\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u0441 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u043c \u0432 \u0440\u0443\u043a\u0435";
            case WorkshopOptions.Event.HOLD -> "\u041f\u0440\u043e\u0432\u0435\u0440\u043a\u0430 \u0440\u0430\u0437 \u0432 \u0441\u0435\u043a\u0443\u043d\u0434\u0443, \u043f\u043e\u043a\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0432 \u0440\u0443\u043a\u0435";
            case WorkshopOptions.Event.EQUIP -> "\u041f\u0440\u0438 \u043d\u0430\u0434\u0435\u0432\u0430\u043d\u0438\u0438 \u0431\u0440\u043e\u043d\u0438, \u0441 \u043f\u0440\u043e\u0432\u0435\u0440\u043a\u043e\u0439 \u0443\u0441\u043b\u043e\u0432\u0438\u0439";
            case WorkshopOptions.Event.ARMOR_SET -> "\u041f\u0440\u043e\u0432\u0435\u0440\u043a\u0430 \u043f\u043e\u043b\u043d\u043e\u0433\u043e \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0430 \u0440\u0430\u0437 \u0432 \u0441\u0435\u043a\u0443\u043d\u0434\u0443";
        };
    }

    void rule(Player p, String id, String rid) {
        WorkshopOptions.Rule r = this.plugin.options(id).rule(rid);
        org.bukkit.plugin.Plugin worldGuard = this.plugin.getServer().getPluginManager().getPlugin("WorldGuard");
        String worldGuardStatus = worldGuard != null && worldGuard.isEnabled() ? "&aWorldGuard найден" : "&cWorldGuard не найден";
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0421\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c \u00a78\u2022 " + rid.substring(0, Math.min(16, rid.length())));
        g.button(4, AuroraItems.icon(ListenerMenus.eventIcon(r.event), "&d" + r.name, ListenerMenus.summary(r)), who -> {});
        g.button(10, AuroraItems.icon(Material.OBSERVER, "&e1. \u041a\u043e\u0433\u0434\u0430 \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0442\u044c", "&f" + r.event.label, "&7\u041a\u0430\u043a\u043e\u0435 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u0438\u0433\u0440\u043e\u043a\u0430 \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0435\u0442 \u043a\u043e\u043c\u0430\u043d\u0434\u044b"), who -> this.events((Player)who, id, rid));
        g.button(12, AuroraItems.icon(Material.SPYGLASS, "&e2. \u041a\u043e\u0433\u0434\u0430 \u0440\u0430\u0437\u0440\u0435\u0448\u0430\u0442\u044c \u0437\u0430\u043f\u0443\u0441\u043a", "&7\u0412\u0441\u0435 \u0443\u0441\u043b\u043e\u0432\u0438\u044f \u0434\u043e\u043b\u0436\u043d\u044b \u0432\u044b\u043f\u043e\u043b\u043d\u044f\u0442\u044c\u0441\u044f \u043e\u0434\u043d\u043e\u0432\u0440\u0435\u043c\u0435\u043d\u043d\u043e", "&7\u041c\u0438\u0440, \u0431\u0438\u043e\u043c, \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0438 \u043f\u043e\u0433\u043e\u0434\u0430"), who -> {
            this.check((Player)who, r);
            this.menus.conditions((Player)who, id, rid);
        });
        g.button(14, AuroraItems.icon(Material.TARGET, "&e3. \u041a\u043e\u0433\u043e \u0441\u0447\u0438\u0442\u0430\u0442\u044c \u0446\u0435\u043b\u044c\u044e", "&f" + r.target.label, "&7\u0414\u043b\u044f \u044d\u0444\u0444\u0435\u043a\u0442\u043e\u0432 \u0438 \u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u043e\u0439 {target}"), who -> this.targets((Player)who, id, rid));
        g.button(16, AuroraItems.icon(Material.CHEST, "&e4. \u0427\u0442\u043e \u0441\u0434\u0435\u043b\u0430\u0442\u044c \u043f\u0440\u0438 \u0437\u0430\u043f\u0443\u0441\u043a\u0435", "&7\u0421\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435, \u043a\u043b\u0435\u0442\u043a\u0430, \u044d\u0444\u0444\u0435\u043a\u0442, \u043a\u043e\u043c\u0430\u043d\u0434\u0430\u2026", "&7\u041d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439: " + r.actions.size()), who -> this.actions((Player)who, id, rid, 0));
        g.button(18, AuroraItems.icon(r.worldGuardEnabled ? Material.LIME_DYE : Material.GRAY_DYE, r.worldGuardEnabled ? "&aWorldGuard: включён" : "&7WorldGuard: выключен", "&7Ограничивает запуск слушателя", "&7по списку разрешённых регионов.", "&fРегионов: " + r.worldGuardRegions.size(), r.worldGuardRegions.isEmpty() ? "&cСписок пуст: запуск заблокирован" : "&7" + String.join(", ", r.worldGuardRegions), worldGuardStatus, "&eНажмите: переключить фильтр"), who -> {
            this.edit((Player)who, id, rid, x -> {
                x.worldGuardEnabled = !x.worldGuardEnabled;
            });
            this.rule((Player)who, id, rid);
        });
        g.button(26, AuroraItems.icon(Material.MAP, "&bРазрешённые регионы", r.worldGuardRegions.isEmpty() ? "&7Сейчас: список пуст" : "&fСейчас: " + String.join(", ", r.worldGuardRegions), "&7Через запятую: spawn, arena", "&7Проверяются место события и цель.", "&8Введите - чтобы очистить список", "&eНажмите: изменить список"), who -> {
            this.check((Player)who, r);
            this.menus.input((Player)who, r.worldGuardRegions.isEmpty() ? "spawn, arena или -" : String.join(", ", r.worldGuardRegions), () -> this.rule((Player)who, id, rid), v -> {
                this.edit((Player)who, id, rid, x -> {
                    x.worldGuardRegions = WorkshopOptions.csv(v);
                });
                this.rule((Player)who, id, rid);
            });
        });
        g.button(28, AuroraItems.icon(r.enabled ? Material.LIME_DYE : Material.GRAY_DYE, r.enabled ? "&a\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438\u0439 \u0437\u0430\u043f\u0443\u0441\u043a: \u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "&c\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438\u0439 \u0437\u0430\u043f\u0443\u0441\u043a: \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c"), who -> {
            this.toggle((Player)who, id, rid);
            this.rule((Player)who, id, rid);
        });
        g.button(30, AuroraItems.icon(Material.CLOCK, "&e\u041f\u0430\u0443\u0437\u0430 \u0438 \u0446\u0435\u043d\u0430 \u044d\u0442\u043e\u0433\u043e \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f", "&f\u041f\u0430\u0443\u0437\u0430: " + ActionVariables.n(r.cooldown) + " \u0441.", "&7\u041d\u0435 \u043f\u0443\u0442\u0430\u0442\u044c \u0441 \u043e\u0431\u0449\u0438\u043c \u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "&7\u0417\u0430\u0440\u044f\u0434\u044b, \u043e\u043f\u044b\u0442 \u0438 \u0440\u0430\u0441\u0445\u043e\u0434\u0443\u0435\u043c\u044b\u0435 \u0440\u0435\u0441\u0443\u0440\u0441\u044b"), who -> {
            this.check((Player)who, r);
            this.menus.costs((Player)who, id, rid);
        });
        g.button(32, AuroraItems.icon(Material.NAME_TAG, "&e\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435, \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u0435 \u0438 \u0434\u043e\u0441\u0442\u0443\u043f", "&7\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0432\u0438\u0434\u043d\u043e \u0442\u043e\u043b\u044c\u043a\u043e \u0432 \u0440\u0435\u0434\u0430\u043a\u0442\u043e\u0440\u0435"), who -> {
            this.check((Player)who, r);
            this.menus.sheet((Player)who, id, "\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0438 \u0434\u043e\u0441\u0442\u0443\u043f", List.of(this.menus.f("\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435", "\u041c\u043e\u044f \u043a\u043b\u0435\u0442\u043a\u0430", o -> o.rule((String)rid).name, (o, v) -> {
                o.rule((String)rid).name = v;
            }), this.menus.f("\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435", "\u0414\u043e 160 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432 \u0438\u043b\u0438 -", o -> o.rule((String)rid).description, (o, v) -> {
                o.rule((String)rid).description = WorkshopMenus.clear(v);
            }), this.menus.f("\u0420\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u0435", "aurora.skill.use \u0438\u043b\u0438 -", o -> o.rule((String)rid).permission, (o, v) -> {
                o.rule((String)rid).permission = WorkshopMenus.clear(v);
            })), 0, w -> this.rule((Player)w, id, rid));
        });
        g.button(34, AuroraItems.icon(Material.LAVA_BUCKET, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c", "&7\u041f\u043e\u0442\u0440\u0435\u0431\u0443\u0435\u0442\u0441\u044f \u043f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0435\u043d\u0438\u0435"), who -> {
            this.check((Player)who, r);
            this.menus.confirm((Player)who, () -> {
                this.check((Player)who, this.plugin.options(id).rule(rid));
                this.plugin.editWorkshop(id, o -> o.rules.removeIf(x -> x.id.equals(rid)));
                this.list((Player)who, id, 0);
            }, () -> this.rule((Player)who, id, rid));
        });
        if (r.event == WorkshopOptions.Event.ARMOR_SET) {
            g.button(22, AuroraItems.icon(Material.DIAMOND_CHESTPLATE, "&eID \u0447\u0435\u0442\u044b\u0440\u0451\u0445 \u0447\u0430\u0441\u0442\u0435\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0430", "&7" + String.valueOf(r.setItems)), who -> this.menus.input((Player)who, "helmet,chest,legs,boots", () -> this.rule((Player)who, id, rid), v -> {
                this.edit((Player)who, id, rid, x -> {
                    x.setItems = WorkshopOptions.csv(v);
                });
                this.rule((Player)who, id, rid);
            }));
        }
        this.footer(g, id, who -> this.list((Player)who, id, this.pageOf(id, rid)));
        g.button(49, AuroraItems.icon(Material.BOOK, "&b\u0421\u043f\u0440\u0430\u0432\u043e\u0447\u043d\u0438\u043a \u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0445", new String[0]), who -> this.help((Player)who, id, 0, w -> this.rule((Player)w, id, rid)));
        this.plugin.openMenu(p, g);
    }

    void targets(Player p, String id, String rid) {
        WorkshopOptions.Rule r = this.plugin.options(id).rule(rid);
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041d\u0430 \u043a\u043e\u0433\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0443\u0435\u0442 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c?");
        WorkshopOptions.Target[] values = WorkshopOptions.Target.values();
        for (int i = 0; i < values.length; ++i) {
            WorkshopOptions.Target target = values[i];
            g.button(i == 6 ? 22 : this.menus.slots[i], AuroraItems.icon(Material.TARGET, "&e" + target.label, target == r.target ? "&a\u0412\u044b\u0431\u0440\u0430\u043d\u043e" : "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u0432\u044b\u0431\u0440\u0430\u0442\u044c", target == WorkshopOptions.Target.RADIUS ? "&7\u0420\u0430\u0434\u0438\u0443\u0441 \u0438 \u0442\u0438\u043f \u0441\u0443\u0449\u0435\u0441\u0442\u0432 \u0437\u0430\u0434\u0430\u044e\u0442\u0441\u044f \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e" : "&7\u0414\u043b\u044f \u043a\u043b\u0438\u043a\u0430 \u0446\u0435\u043b\u044c \u0438\u0449\u0435\u0442\u0441\u044f \u0432 \u043f\u0440\u0435\u0434\u0435\u043b\u0430\u0445 12 \u0431\u043b\u043e\u043a\u043e\u0432"), who -> {
                this.edit((Player)who, id, rid, x -> {
                    x.target = target;
                    if (target == WorkshopOptions.Target.RADIUS) {
                        for (WorkshopOptions.Action a : x.actions) {
                            if (!ListenerCommands.usesRecipient(a.kind) || a.kind == WorkshopOptions.Kind.ATTRIBUTE) continue;
                            a.self = false;
                        }
                    }
                });
                if (target == WorkshopOptions.Target.RADIUS) {
                    this.radius((Player)who, id, rid);
                } else {
                    this.rule((Player)who, id, rid);
                }
            });
        }
        if (r.target == WorkshopOptions.Target.RADIUS) {
            g.button(24, AuroraItems.icon(Material.ENDER_EYE, "&e\u0420\u0430\u0434\u0438\u0443\u0441: " + r.radius + " \u0431\u043b\u043e\u043a\u043e\u0432", "&7\u041d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c \u0434\u0430\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u0438 \u043a\u043e\u0433\u043e \u0437\u0430\u0442\u0440\u0430\u0433\u0438\u0432\u0430\u0442\u044c"), who -> this.radius((Player)who, id, rid));
        }
        g.button(32, AuroraItems.icon(Material.COMPARATOR, "&e\u0424\u0438\u043b\u044c\u0442\u0440\u044b \u0446\u0435\u043b\u0438", "&7\u0421\u043e\u044e\u0437\u043d\u0438\u043a\u0438, \u043f\u0438\u0442\u043e\u043c\u0446\u044b, \u0442\u0438\u043f\u044b \u0441\u0443\u0449\u0435\u0441\u0442\u0432"), who -> {
            this.check((Player)who, r);
            this.menus.sheet((Player)who, id, "\u0424\u0438\u043b\u044c\u0442\u0440\u044b \u0446\u0435\u043b\u0438", List.of(this.menus.toggle("\u0418\u0441\u043a\u043b\u044e\u0447\u0430\u0442\u044c \u0441\u043e\u044e\u0437\u043d\u0438\u043a\u043e\u0432", (WorkshopOptions o) -> o.rule((String)rid).excludeAllies, (WorkshopOptions o, Boolean v) -> {
                o.rule((String)rid).excludeAllies = v;
            }), this.menus.toggle("\u0418\u0441\u043a\u043b\u044e\u0447\u0430\u0442\u044c \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u0432", (WorkshopOptions o) -> o.rule((String)rid).excludePets, (WorkshopOptions o, Boolean v) -> {
                o.rule((String)rid).excludePets = v;
            }), this.menus.f("\u0422\u0438\u043f\u044b \u0441\u0443\u0449\u0435\u0441\u0442\u0432", "ZOMBIE,SKELETON \u0438\u043b\u0438 -", o -> o.rule((String)rid).types, (o, v) -> {
                o.rule((String)rid).types = WorkshopOptions.csv(v.toUpperCase(Locale.ROOT));
            })), 0, w -> this.targets((Player)w, id, rid));
        });
        this.footer(g, id, who -> this.rule((Player)who, id, rid));
        this.plugin.openMenu(p, g);
    }

    void radius(Player p, String id, String rid) {
        this.menus.sheet(p, id, "\u0426\u0435\u043b\u0438 \u0432 \u0440\u0430\u0434\u0438\u0443\u0441\u0435", List.of(this.menus.f("\u0420\u0430\u0434\u0438\u0443\u0441, \u0431\u043b\u043e\u043a\u043e\u0432", "0.5..64", o -> o.rule((String)rid).radius, (o, v) -> {
            o.rule((String)rid).radius = WorkshopMenus.num(v, 0.5, 64.0);
        }), this.menus.f("\u041a\u043e\u0433\u043e \u0437\u0430\u0442\u0440\u0430\u0433\u0438\u0432\u0430\u0442\u044c", "PLAYERS / MOBS / LIVING", o -> o.rule((String)rid).radiusFilter, (o, v) -> {
            String value = v.toUpperCase(Locale.ROOT);
            if (!Set.of("PLAYERS", "MOBS", "LIVING").contains(value)) {
                throw WorkshopOptions.error("PLAYERS, MOBS \u0438\u043b\u0438 LIVING");
            }
            o.rule((String)rid).radiusFilter = value;
        }), this.menus.toggle("\u0412\u043a\u043b\u044e\u0447\u0430\u0442\u044c \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430", (WorkshopOptions o) -> o.rule((String)rid).radiusOwner, (WorkshopOptions o, Boolean v) -> {
            o.rule((String)rid).radiusOwner = v;
        })), 0, w -> this.targets((Player)w, id, rid));
    }

    void actions(Player p, String id, String rid, int requested) {
        WorkshopOptions.Rule r = this.plugin.options(id).rule(rid);
        int pages = Math.max(1, (r.actions.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041a\u043e\u043c\u0430\u043d\u0434\u044b \u00a78\u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < this.slots.length && page * 21 + i < r.actions.size(); ++i) {
            int index = page * 21 + i;
            WorkshopOptions.Action a = r.actions.get(index);
            g.button(this.slots[i], AuroraItems.icon(ListenerMenus.actionIcon(a.kind), "&e" + (index + 1) + ". [" + ListenerCommands.tag(a.kind) + "]", (String[])ListenerMenus.wrap("&f" + ListenerCommands.format(a), 55).toArray(String[]::new)), who -> this.action((Player)who, id, rid, a.uuid));
        }
        this.footer(g, id, who -> this.rule((Player)who, id, rid));
        g.button(48, AuroraItems.icon(Material.EMERALD, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0447\u0435\u0440\u0435\u0437 \u043a\u0430\u0442\u0430\u043b\u043e\u0433", "&7\u0412\u044b\u0431\u0440\u0430\u0442\u044c \u043a\u043b\u0430\u0441\u0441 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f"), who -> this.choose((Player)who, id, rid, 0));
        g.button(50, AuroraItems.icon(Material.WRITABLE_BOOK, "&a\u0412\u0432\u0435\u0441\u0442\u0438 [\u041a\u041b\u0410\u0421\u0421] {\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435}", "&7\u041d\u0430\u043f\u0440\u0438\u043c\u0435\u0440: [MESSAGE] {\u041f\u0440\u0438\u0432\u0435\u0442, {player}!}", "&7\u0414\u043e\u0431\u0430\u0432\u043b\u044f\u0435\u0442 \u043e\u0434\u043d\u0443 \u0438\u043b\u0438 \u043d\u0435\u0441\u043a\u043e\u043b\u044c\u043a\u043e \u043a\u043e\u043c\u0430\u043d\u0434"), who -> this.commandInput((Player)who, id, rid));
        g.button(49, AuroraItems.icon(Material.BOOK, "&b\u041f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0435", new String[0]), who -> this.help((Player)who, id, 0, w -> this.actions((Player)w, id, rid, page)));
        if (page > 0) {
            g.button(51, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f", new String[0]), who -> this.actions((Player)who, id, rid, page - 1));
        }
        if (page + 1 < pages) {
            g.button(52, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f", new String[0]), who -> this.actions((Player)who, id, rid, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    static String defaultValue(WorkshopOptions.Kind kind) {
        return switch (kind) {
            default -> throw new MatchException(null, null);
            case WorkshopOptions.Kind.POTION -> "SPEED 1 3";
            case WorkshopOptions.Kind.HEAL -> "2";
            case WorkshopOptions.Kind.IMPULSE -> "0.8 0.25";
            case WorkshopOptions.Kind.PARTICLE_RING -> "FLAME {radius} 1 48 0.2";
            case WorkshopOptions.Kind.PARTICLE -> "FLAME 10";
            case WorkshopOptions.Kind.SOUND -> "ENTITY_PLAYER_LEVELUP 1 1";
            case WorkshopOptions.Kind.ATTRIBUTE -> "GENERIC_ARMOR 2 ADD_NUMBER";
            case WorkshopOptions.Kind.STRUCTURE -> "cage.schem 15 0 -1 0 CLEAR_SAFE PUSH_INSIDE";
            case WorkshopOptions.Kind.MESSAGE -> "&a[PLAYER], \u0441\u0440\u0430\u0431\u043e\u0442\u0430\u043b \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c [LISTENER_NAME]!";
            case WorkshopOptions.Kind.ACTIONBAR -> "&e[ITEM_ID] &7\u2022 &f\u041a\u0414: [COOLDOWN] \u0441.";
            case WorkshopOptions.Kind.TITLE -> "&d[ITEM_NAME]|&f[PLAYER]|10|40|10";
            case WorkshopOptions.Kind.PLAYER_COMMAND, WorkshopOptions.Kind.CONSOLE_COMMAND -> "say [PLAYER] \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043b [ITEM_ID]";
            case WorkshopOptions.Kind.MESSAGE_ALL -> "&e{player} \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043b {item_name}!";
            case WorkshopOptions.Kind.ACTIONBAR_ALL -> "&e{player}: {listener_name}";
            case WorkshopOptions.Kind.TITLE_ALL -> "&d\u0421\u043e\u0431\u044b\u0442\u0438\u0435|&f{player}|10|40|10";
            case WorkshopOptions.Kind.SOUND_ALL -> "ENTITY_PLAYER_LEVELUP 1 1";
            case WorkshopOptions.Kind.FOOD -> "20";
            case WorkshopOptions.Kind.SATURATION -> "10";
            case WorkshopOptions.Kind.EXPERIENCE -> "10";
            case WorkshopOptions.Kind.LEVEL -> "1";
            case WorkshopOptions.Kind.FIRE -> "3";
            case WorkshopOptions.Kind.FREEZE -> "100";
            case WorkshopOptions.Kind.REMOVE_EFFECT -> "SLOW";
            case WorkshopOptions.Kind.STOP_SOUND -> "ENTITY_PLAYER_LEVELUP";
            case WorkshopOptions.Kind.GIVE_ITEM -> "DIAMOND 1";
            case WorkshopOptions.Kind.TAKE -> "1";
            case WorkshopOptions.Kind.EXTINGUISH, WorkshopOptions.Kind.CLEAR_EFFECTS, WorkshopOptions.Kind.REPAIR, WorkshopOptions.Kind.CLOSE_INVENTORY, WorkshopOptions.Kind.LIGHTNING_EFFECT -> "-";
        };
    }

    void choose(Player p, String id, String rid, int requested) {
        WorkshopOptions.Kind[] kinds = WorkshopOptions.Kind.values();
        int pages = (kinds.length + 20) / 21;
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041a\u043b\u0430\u0441\u0441\u044b \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0439 \u00a78\u2022 " + (page + 1) + "/" + pages);
        g.button(4, AuroraItems.icon(Material.BOOK, "&b\u041a\u0430\u0442\u0430\u043b\u043e\u0433 \u043a\u043b\u0430\u0441\u0441\u043e\u0432", "&7\u0412\u0441\u0435\u0433\u043e: " + kinds.length, "&7[PLAYER] \u2014 \u043a\u043e\u043c\u0430\u043d\u0434\u0430 \u043e\u0442 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430", "&7[MESSAGE] \u2014 \u0442\u0435\u043a\u0441\u0442 \u043f\u043e\u043b\u0443\u0447\u0430\u0442\u0435\u043b\u044e", "&7\u0412\u043d\u0443\u0442\u0440\u0438 \u0442\u0435\u043a\u0441\u0442\u0430: {player} \u0438\u043b\u0438 [PLAYER]"), who -> {});
        for (int i = 0; i < this.slots.length && page * 21 + i < kinds.length; ++i) {
            WorkshopOptions.Kind kind = kinds[page * 21 + i];
            g.button(this.slots[i], AuroraItems.icon(ListenerMenus.actionIcon(kind), "&e[" + ListenerCommands.tag(kind) + "] &7" + kind.label, "&f[" + ListenerCommands.tag(kind) + "] {" + ListenerMenus.defaultValue(kind) + "}", "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c"), who -> {
                WorkshopOptions.Action a = new WorkshopOptions.Action();
                a.kind = kind;
                a.value = ListenerMenus.defaultValue(kind);
                a.self = true;
                this.menus.consolePermission((Player)who, a);
                this.edit((Player)who, id, rid, r -> {
                    r.actions.add(a);
                    if (kind == WorkshopOptions.Kind.STRUCTURE && r.actions.size() == 1) {
                        r.cooldown = 15.0;
                    }
                });
                this.action((Player)who, id, rid, a.uuid);
            });
        }
        this.footer(g, id, who -> this.actions((Player)who, id, rid, 0));
        if (page > 0) {
            g.button(51, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.choose((Player)who, id, rid, page - 1));
        }
        if (page + 1 < pages) {
            g.button(52, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.choose((Player)who, id, rid, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    void commandInput(Player p, String id, String rid) {
        this.menus.input(p, "[MESSAGE] {\u041f\u0440\u0438\u0432\u0435\u0442, {player}!}; \u043d\u0435\u0441\u043a\u043e\u043b\u044c\u043a\u043e \u043a\u043e\u043c\u0430\u043d\u0434 \u0440\u0430\u0437\u0434\u0435\u043b\u0438\u0442\u0435 \u043f\u0440\u043e\u0431\u0435\u043b ;; \u043f\u0440\u043e\u0431\u0435\u043b", () -> this.actions(p, id, rid, 0), v -> {
            this.appendCommands(p, id, rid, (String)v);
            this.actions(p, id, rid, (this.plugin.options((String)id).rule((String)rid).actions.size() - 1) / 21);
        });
    }

    void appendCommands(Player p, String id, String rid, String input) {
        List<WorkshopOptions.Action> parsed = ListenerCommands.batch(input);
        parsed.forEach(a -> {
            this.menus.consolePermission(p, (WorkshopOptions.Action)a);
            if (a.kind == WorkshopOptions.Kind.STRUCTURE) {
                a.value = StructureSettings.checked(this.plugin, a.value);
            }
        });
        this.edit(p, id, rid, r -> r.actions.addAll(parsed));
    }

    void replaceCommand(Player p, String id, String rid, UUID uuid, String input) {
        WorkshopOptions.Action parsed = ListenerCommands.parse(input);
        this.menus.consolePermission(p, parsed);
        if (parsed.kind == WorkshopOptions.Kind.STRUCTURE) {
            parsed.value = StructureSettings.checked(this.plugin, parsed.value);
        }
        parsed.uuid = uuid;
        this.edit(p, id, rid, r -> {
            for (int i = 0; i < r.actions.size(); ++i) {
                if (!r.actions.get((int)i).uuid.equals(uuid)) continue;
                r.actions.set(i, parsed);
                return;
            }
            throw WorkshopOptions.error("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0443\u0436\u0435 \u0443\u0434\u0430\u043b\u0435\u043d\u0430");
        });
    }

    void action(Player p, String id, String rid, UUID uuid) {
        WorkshopOptions.Action a = this.menus.find(this.plugin.options(id), rid, uuid);
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u00a78\u2022 " + a.kind.label);
        g.button(4, AuroraItems.icon(ListenerMenus.actionIcon(a.kind), "&d[" + ListenerCommands.tag(a.kind) + "] " + a.kind.label, (String[])ListenerMenus.wrap("&f" + ListenerCommands.format(a), 55).toArray(String[]::new)), who -> {});
        g.button(10, AuroraItems.icon(Material.WRITABLE_BOOK, a.kind == WorkshopOptions.Kind.STRUCTURE ? "&e\u041d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c \u043f\u043e\u0441\u0442\u0440\u043e\u0439\u043a\u0443 \u0438 \u0440\u0430\u0441\u0447\u0438\u0441\u0442\u043a\u0443" : "&e\u0427\u0442\u043e \u0434\u0435\u043b\u0430\u0435\u0442 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435: \u043f\u0430\u0440\u0430\u043c\u0435\u0442\u0440\u044b", MenuHelp.parameters(a)), who -> {
            if (a.kind == WorkshopOptions.Kind.STRUCTURE) {
                try {
                    TemporaryStructures.Spec.parse(a.value);
                    this.structure((Player)who, id, rid, uuid);
                }
                catch (IllegalArgumentException ex) {
                    this.rawStructure((Player)who, id, rid, uuid);
                }
            } else if (a.kind == WorkshopOptions.Kind.PARTICLE_RING) {
                this.ring((Player)who, id, rid, uuid);
            } else {
                this.menus.input((Player)who, ListenerMenus.defaultValue(a.kind), () -> this.action((Player)who, id, rid, uuid), v -> {
                    this.menus.consolePermission((Player)who, a);
                    this.edit((Player)who, id, rid, r -> {
                        r.actions.stream().filter(action -> action.uuid.equals(uuid)).findFirst().orElseThrow().value = v;
                    });
                    this.action((Player)who, id, rid, uuid);
                });
            }
        });
        String[] stringArray = new String[2];
        stringArray[0] = "&f" + (!ListenerCommands.usesRecipient(a.kind) ? (a.kind == WorkshopOptions.Kind.PARTICLE_RING ? "\u041a\u043e\u043b\u044c\u0446\u043e \u043e\u0442 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430" : (a.kind == WorkshopOptions.Kind.TAKE ? "\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u0430\u0446\u0438\u0438 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430" : (a.kind == WorkshopOptions.Kind.PLAYER_COMMAND ? "\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u043e\u0442 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430" : (a.kind == WorkshopOptions.Kind.CONSOLE_COMMAND ? "\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u043e\u0442 \u043a\u043e\u043d\u0441\u043e\u043b\u0438" : "\u0412\u0441\u0435 \u0438\u0433\u0440\u043e\u043a\u0438 \u043e\u043d\u043b\u0430\u0439\u043d")))) : (a.self ? "\u0412\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430" : "\u0426\u0435\u043b\u044c \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f"));
        stringArray[1] = "&7\u041f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u0430\u044f [TARGET] \u2014 \u0446\u0435\u043b\u044c \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f";
        g.button(12, AuroraItems.icon(Material.TARGET, "&e\u041f\u043e\u043b\u0443\u0447\u0430\u0442\u0435\u043b\u044c \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f", stringArray), who -> {
            if (!ListenerCommands.usesRecipient(a.kind)) {
                return;
            }
            this.menus.consolePermission((Player)who, a);
            this.edit((Player)who, id, rid, r -> {
                WorkshopOptions.Action x = r.actions.stream().filter(v -> v.uuid.equals(uuid)).findFirst().orElseThrow();
                x.self = !x.self;
            });
            this.action((Player)who, id, rid, uuid);
        });
        g.button(14, AuroraItems.icon(Material.ARROW, "&e\u0420\u0430\u043d\u044c\u0448\u0435 \u0432 \u0441\u043f\u0438\u0441\u043a\u0435", new String[0]), who -> this.move((Player)who, id, rid, uuid, -1));
        g.button(16, AuroraItems.icon(Material.ARROW, "&e\u041f\u043e\u0437\u0436\u0435 \u0432 \u0441\u043f\u0438\u0441\u043a\u0435", new String[0]), who -> this.move((Player)who, id, rid, uuid, 1));
        g.button(22, AuroraItems.icon(Material.WRITABLE_BOOK, "&b\u0420\u0435\u0434\u0430\u043a\u0442\u0438\u0440\u043e\u0432\u0430\u0442\u044c \u043a\u043e\u043c\u0430\u043d\u0434\u0443 \u0446\u0435\u043b\u0438\u043a\u043e\u043c", "&7\u041c\u043e\u0436\u043d\u043e \u043f\u043e\u043c\u0435\u043d\u044f\u0442\u044c \u043a\u043b\u0430\u0441\u0441 \u0438 \u043f\u0430\u0440\u0430\u043c\u0435\u0442\u0440\u044b", "&f" + ListenerCommands.format(a)), who -> this.menus.input((Player)who, ListenerCommands.format(a), () -> this.action((Player)who, id, rid, uuid), v -> {
            this.replaceCommand((Player)who, id, rid, uuid, (String)v);
            this.action((Player)who, id, rid, uuid);
        }));
        g.button(34, AuroraItems.icon(Material.LAVA_BUCKET, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435", new String[0]), who -> {
            this.menus.consolePermission((Player)who, a);
            this.menus.confirm((Player)who, () -> {
                this.edit((Player)who, id, rid, r -> r.actions.removeIf(x -> x.uuid.equals(uuid)));
                this.actions((Player)who, id, rid, 0);
            }, () -> this.action((Player)who, id, rid, uuid));
        });
        this.footer(g, id, who -> this.actions((Player)who, id, rid, 0));
        g.button(49, AuroraItems.icon(Material.BOOK, "&b\u0412\u0441\u0442\u0430\u0432\u043b\u044f\u0435\u043c\u044b\u0435 \u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0435", "&7[PLAYER], [TARGET], [WORLD], [COOLDOWN]\u2026"), who -> this.help((Player)who, id, 0, w -> this.action((Player)w, id, rid, uuid)));
        this.plugin.openMenu(p, g);
    }

    String ringField(WorkshopOptions o, String rid, UUID uuid, int index) {
        return this.menus.find((WorkshopOptions)o, (String)rid, (UUID)uuid).value.trim().split("\\s+")[index];
    }

    void ringSet(WorkshopOptions o, String rid, UUID uuid, int index, String value) {
        if (value.isBlank() || value.trim().matches(".*\\s+.*")) {
            throw WorkshopOptions.error("\u041d\u0443\u0436\u043d\u043e \u043e\u0434\u043d\u043e \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435 \u0431\u0435\u0437 \u043f\u0440\u043e\u0431\u0435\u043b\u043e\u0432");
        }
        WorkshopOptions.Action a = this.menus.find(o, rid, uuid);
        ArrayList<String> fields = new ArrayList<String>(Arrays.asList(a.value.trim().split("\\s+")));
        if (fields.size() < 5) {
            throw WorkshopOptions.error("\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0438\u0441\u043f\u0440\u0430\u0432\u044c\u0442\u0435 \u043a\u043e\u043c\u0430\u043d\u0434\u0443 \u043a\u043e\u043b\u044c\u0446\u0430 \u0446\u0435\u043b\u0438\u043a\u043e\u043c");
        }
        while (fields.size() <= index) {
            fields.add("#55FFFF");
        }
        fields.set(index, value.trim());
        if (ApiCompat.particle(((String)fields.getFirst()).toUpperCase(Locale.ROOT)) == Particle.DUST) {
            if (fields.size() == 5) {
                fields.add("#55FFFF");
            }
        } else if (fields.size() == 6) {
            fields.removeLast();
        }
        a.value = String.join((CharSequence)" ", fields);
    }

    void ring(Player p, String id, String rid, UUID uuid) {
        ArrayList<WorkshopMenus.Field> fields = new ArrayList<WorkshopMenus.Field>();
        String[] names = new String[]{"\u0427\u0430\u0441\u0442\u0438\u0446\u044b \u043a\u043e\u043b\u044c\u0446\u0430", "\u0420\u0430\u0434\u0438\u0443\u0441 \u043a\u043e\u043b\u044c\u0446\u0430", "\u0412\u0440\u0435\u043c\u044f \u0440\u0430\u0441\u0448\u0438\u0440\u0435\u043d\u0438\u044f, \u0441\u0435\u043a\u0443\u043d\u0434", "\u0422\u043e\u0447\u0435\u043a \u0432 \u043a\u043e\u043b\u044c\u0446\u0435", "\u0412\u044b\u0441\u043e\u0442\u0430 \u043a\u043e\u043b\u044c\u0446\u0430"};
        String[] hints = new String[]{"FLAME, SOUL_FIRE_FLAME, END_ROD, DUST", "0.5..64 \u0438\u043b\u0438 {radius}", "0.1..10", "8..96", "-2..5"};
        for (int i = 0; i < names.length; ++i) {
            int n = i;
            fields.add(this.menus.f(names[i], hints[i], o -> this.ringField((WorkshopOptions)o, rid, uuid, n), (o, v) -> this.ringSet((WorkshopOptions)o, rid, uuid, n, (String)v)));
        }
        if (ApiCompat.particle(this.ringField(this.plugin.options(id), rid, uuid, 0).toUpperCase(Locale.ROOT)) == Particle.DUST) {
            fields.add(this.menus.f("\u0426\u0432\u0435\u0442 \u043a\u043e\u043b\u044c\u0446\u0430", "#55FFFF", o -> this.ringField((WorkshopOptions)o, rid, uuid, 5), (o, v) -> this.ringSet((WorkshopOptions)o, rid, uuid, 5, (String)v)));
        }
        this.menus.sheet(p, id, "\u0420\u0430\u0441\u0448\u0438\u0440\u044f\u044e\u0449\u0435\u0435\u0441\u044f \u043a\u043e\u043b\u044c\u0446\u043e", fields, 0, who -> this.action((Player)who, id, rid, uuid));
    }

    void move(Player p, String id, String rid, UUID uuid, int direction) {
        this.edit(p, id, rid, r -> {
            int i;
            for (i = 0; i < r.actions.size() && !r.actions.get((int)i).uuid.equals(uuid); ++i) {
            }
            int to = i + direction;
            if (i < r.actions.size() && to >= 0 && to < r.actions.size()) {
                Collections.swap(r.actions, i, to);
            }
        });
        this.action(p, id, rid, uuid);
    }

    void itemCooldown(Player p, String id) {
        WorkshopOptions opts = this.plugin.options(id);
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041a\u0414 \u0438 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430");
        g.button(10, AuroraItems.icon(Material.CLOCK, "&e\u041f\u0430\u0443\u0437\u0430 \u0432\u0441\u0435\u0433\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: " + ActionVariables.n(opts.itemCooldown) + " \u0441.", "&7\u0411\u043b\u043e\u043a\u0438\u0440\u0443\u0435\u0442 \u0432\u0441\u0435 \u0430\u043a\u0442\u0438\u0432\u043d\u044b\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438 \u044d\u0442\u043e\u0433\u043e ID", "&70 \u0432\u044b\u043a\u043b\u044e\u0447\u0430\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043e\u0431\u0449\u0438\u0439 \u041a\u0414"), who -> this.menus.input((Player)who, "0..86400 \u0441\u0435\u043a\u0443\u043d\u0434", () -> this.itemCooldown((Player)who, id), v -> {
            this.menus.sheetPermission((Player)who, id);
            this.plugin.editWorkshop(id, o -> {
                o.itemCooldown = WorkshopMenus.num(v, 0.0, 86400.0);
            });
            this.itemCooldown((Player)who, id);
        }));
        g.button(12, AuroraItems.icon(Material.LIME_DYE, "&e\u0417\u0430\u0442\u0435\u043c\u043d\u0435\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + opts.visualCooldown, "&7\u0412 1.21.1 \u043c\u0430\u0441\u043a\u0430 \u043e\u0431\u0449\u0430\u044f \u0434\u043b\u044f \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u0430"), who -> {
            this.menus.sheetPermission((Player)who, id);
            this.plugin.editWorkshop(id, o -> {
                o.visualCooldown = !o.visualCooldown;
            });
            this.itemCooldown((Player)who, id);
        });
        g.button(16, AuroraItems.icon(Material.OAK_SIGN, "&e\u0422\u0435\u043a\u0441\u0442 \u041a\u0414 \u043d\u0430\u0434 \u0445\u043e\u0442\u0431\u0430\u0440\u043e\u043c", "&7\u041d\u0430 \u0432\u0441\u0451\u043c \u0441\u0435\u0440\u0432\u0435\u0440\u0435: " + (CooldownView.actionbar(this.plugin) ? "\u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d"), "&7\u041d\u0435 \u043e\u0442\u043a\u043b\u044e\u0447\u0430\u0435\u0442 \u0441\u0430\u043c \u041a\u0414 \u0438 \u0441\u0435\u0440\u0443\u044e \u043c\u0430\u0441\u043a\u0443", "&8config.yml \u2192 cooldown.actionbar"), who -> {
            this.plugin.getConfig().set("cooldown.actionbar", (Object)(!CooldownView.actionbar(this.plugin) ? 1 : 0));
            this.plugin.saveConfig();
            this.itemCooldown((Player)who, id);
        });
        int uses = this.plugin.extras((String)id).maxUses;
        g.button(14, AuroraItems.icon(Material.REPEATER, "&e\u041b\u0438\u043c\u0438\u0442 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0439: " + uses, "&70 = \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u043d\u0435 \u0440\u0430\u0441\u0445\u043e\u0434\u0443\u0435\u0442\u0441\u044f", "&7\u041e\u0434\u0438\u043d \u0443\u0441\u043f\u0435\u0448\u043d\u044b\u0439 \u0430\u043a\u0442\u0438\u0432\u043d\u044b\u0439 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044c \u2014 \u043e\u0434\u0438\u043d \u0437\u0430\u0440\u044f\u0434"), who -> this.menus.input((Player)who, "0..1000000; 0 = \u0431\u0435\u0437 \u043b\u0438\u043c\u0438\u0442\u0430", () -> this.itemCooldown((Player)who, id), v -> {
            this.menus.sheetPermission((Player)who, id);
            this.plugin.setUseLimit(id, WorkshopMenus.integer(v, 0, 1000000));
            this.itemCooldown((Player)who, id);
        }));
        g.button(30, AuroraItems.icon(Material.BOOK, "&b\u0412\u0430\u0436\u043d\u043e \u0434\u043b\u044f Paper 1.21.1", "&7\u0423 \u043e\u0434\u0438\u043d\u0430\u043a\u043e\u0432\u044b\u0445 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u043e\u0432 \u043e\u0431\u0449\u0430\u044f \u043c\u0430\u0441\u043a\u0430 \u041a\u0414", "&7\u041e\u043d\u0430 \u0442\u0430\u043a\u0436\u0435 \u0437\u0430\u0442\u0440\u0430\u0433\u0438\u0432\u0430\u0435\u0442 \u043e\u0431\u044b\u0447\u043d\u043e\u0435 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435", "&7\u0414\u043b\u044f \u043d\u0435\u0437\u0430\u0432\u0438\u0441\u0438\u043c\u043e\u0433\u043e \u043e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u044f \u2014 \u0440\u0430\u0437\u043d\u044b\u0435 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u044b", "&7\u041a\u0414 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0435\u0439 \u043d\u0430\u0441\u0442\u0440\u0430\u0438\u0432\u0430\u0435\u0442\u0441\u044f \u0432\u043d\u0443\u0442\u0440\u0438 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f"), who -> {});
        this.footer(g, id, who -> this.list((Player)who, id, 0));
        this.plugin.openMenu(p, g);
    }

    void help(Player p, String id, int requested) {
        this.help(p, id, requested, who -> this.list((Player)who, id, 0));
    }

    void help(Player p, String id, int requested, Consumer<Player> back) {
        ArrayList<Map.Entry<String, String>> entries = new ArrayList<Map.Entry<String, String>>(ActionVariables.HELP.entrySet());
        int pages = (entries.size() + 20) / 21;
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0435 \u00a78\u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < this.slots.length && page * 21 + i < entries.size(); ++i) {
            Map.Entry<String, String> entry = entries.get(page * 21 + i);
            g.button(this.slots[i], AuroraItems.icon(Material.PAPER, "&b[" + entry.getKey() + "]", "&7" + entry.getValue(), "&7\u0422\u0430\u043a\u0436\u0435: {" + entry.getKey().toLowerCase(Locale.ROOT) + "}", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0432\u044b\u0432\u0435\u0441\u0442\u0438 \u0442\u043e\u043a\u0435\u043d \u0432 \u0447\u0430\u0442"), who -> who.sendMessage("\u00a7b[" + (String)entry.getKey() + "] \u00a77\u2014 " + (String)entry.getValue()));
        }
        g.button(4, AuroraItems.icon(Material.BOOK, "&e\u041a\u0430\u043a \u044d\u0442\u043e \u0440\u0430\u0431\u043e\u0442\u0430\u0435\u0442", "&7\u0421\u043e\u0431\u044b\u0442\u0438\u0435 \u2192 \u0443\u0441\u043b\u043e\u0432\u0438\u044f \u2192 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f", "&7\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u0432\u044b\u043f\u043e\u043b\u043d\u044f\u044e\u0442\u0441\u044f \u0441\u0432\u0435\u0440\u0445\u0443 \u0432\u043d\u0438\u0437", "&7[PLAYER] \u2014 \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446, [TARGET] \u2014 \u0446\u0435\u043b\u044c", "&7\u041c\u0430\u0441\u043a\u0430 \u041a\u0414 1.21.1 \u043e\u0431\u0449\u0430\u044f \u0434\u043b\u044f \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u0430"), who -> {});
        this.footer(g, id, back);
        if (page > 0) {
            g.button(51, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f", new String[0]), who -> this.help((Player)who, id, page - 1, back));
        }
        if (page + 1 < pages) {
            g.button(52, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f", new String[0]), who -> this.help((Player)who, id, page + 1, back));
        }
        this.plugin.openMenu(p, g);
    }

    void presets(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0413\u043e\u0442\u043e\u0432\u044b\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438");
        g.button(11, AuroraItems.icon(Material.IRON_BARS, "&bPvP-\u043a\u043b\u0435\u0442\u043a\u0430", "&7\u041f\u041a\u041c \u2192 \u043a\u043b\u0435\u0442\u043a\u0430 \u0432\u043e\u043a\u0440\u0443\u0433 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430", "&715 \u0441\u0435\u043a\u0443\u043d\u0434; \u043e\u0431\u044a\u0451\u043c \u0440\u0430\u0441\u0447\u0438\u0449\u0430\u0435\u0442\u0441\u044f \u0438 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u0430\u0432\u043b\u0438\u0432\u0430\u0435\u0442\u0441\u044f", "&7\u0423 \u0441\u0442\u0435\u043d \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0438 \u0441\u0434\u0432\u0438\u0433\u0430\u044e\u0442\u0441\u044f \u0432\u043d\u0443\u0442\u0440\u044c"), who -> this.preset((Player)who, id, "cage", WorkshopOptions.Event.RIGHT, WorkshopOptions.Kind.STRUCTURE));
        g.button(13, AuroraItems.icon(Material.GOLDEN_APPLE, "&a\u041b\u0435\u0447\u0435\u043d\u0438\u0435 \u0437\u0430 \u0443\u0434\u0430\u0440", "&7\u041f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0451\u043d\u043d\u044b\u0439 \u0443\u0434\u0430\u0440 \u2192 +1 HP \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0443"), who -> this.preset((Player)who, id, "heal_hit", WorkshopOptions.Event.MELEE_HIT, WorkshopOptions.Kind.HEAL));
        g.button(15, AuroraItems.icon(Material.PAPER, "&e\u0421\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435 \u043f\u0440\u0438 \u041f\u041a\u041c", "&7\u041f\u0440\u0438\u043c\u0435\u0440 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f [PLAYER]"), who -> this.preset((Player)who, id, "message", WorkshopOptions.Event.RIGHT, WorkshopOptions.Kind.MESSAGE));
        this.footer(g, id, who -> this.list((Player)who, id, 0));
        this.plugin.openMenu(p, g);
    }

    void preset(Player p, String id, String prefix, WorkshopOptions.Event event, WorkshopOptions.Kind kind) {
        String rid = this.nextId(id, prefix);
        this.plugin.editWorkshop(id, o -> {
            WorkshopOptions.Rule r = new WorkshopOptions.Rule(rid);
            r.event = event;
            r.enabled = true;
            String string = kind == WorkshopOptions.Kind.STRUCTURE ? "PvP-\u043a\u043b\u0435\u0442\u043a\u0430" : (r.name = kind == WorkshopOptions.Kind.HEAL ? "\u041b\u0435\u0447\u0435\u043d\u0438\u0435 \u0437\u0430 \u0443\u0434\u0430\u0440" : "\u0421\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435");
            r.cooldown = kind == WorkshopOptions.Kind.STRUCTURE ? 15.0 : (kind == WorkshopOptions.Kind.HEAL ? 3.0 : 1.0);
            WorkshopOptions.Action a = new WorkshopOptions.Action();
            a.kind = kind;
            a.self = true;
            a.value = kind == WorkshopOptions.Kind.HEAL ? "1" : ListenerMenus.defaultValue(kind);
            r.actions.add(a);
            o.rules.add(r);
            if (kind == WorkshopOptions.Kind.STRUCTURE && o.itemCooldown == 0.0) {
                o.itemCooldown = 15.0;
            }
        });
        this.rule(p, id, rid);
    }

    static String terrainLabel(String key) {
        return switch (key) {
            case "KEEP" -> "\u0421\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u0435 \u0431\u043b\u043e\u043a\u0438";
            case "REPLACE_SAFE" -> "\u0417\u0430\u043c\u0435\u043d\u0438\u0442\u044c \u0442\u043e\u043b\u044c\u043a\u043e \u043e\u0431\u043e\u043b\u043e\u0447\u043a\u0443";
            case "CLEAR_SAFE" -> "\u0420\u0430\u0441\u0447\u0438\u0441\u0442\u0438\u0442\u044c \u0438 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u0438\u0442\u044c \u0432\u0435\u0441\u044c \u043e\u0431\u044a\u0451\u043c";
            default -> "\u041f\u043e \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0435 config.yml";
        };
    }

    static String entityLabel(String key) {
        return switch (key) {
            case "PUSH_INSIDE" -> "\u0411\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u044b\u0439 \u0441\u0434\u0432\u0438\u0433 \u0432\u043d\u0443\u0442\u0440\u044c";
            case "SKIP" -> "\u041f\u0440\u043e\u043f\u0443\u0441\u043a \u0431\u043b\u043e\u043a\u043e\u0432 \u0443 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0435\u0439";
            case "DENY" -> "\u041e\u0442\u043a\u0430\u0437 \u043f\u0440\u0438 \u043f\u0435\u0440\u0435\u0441\u0435\u0447\u0435\u043d\u0438\u0438";
            default -> "\u041f\u043e \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0435 config.yml";
        };
    }

    void structure(Player p, String id, String rid, UUID uuid) {
        WorkshopOptions.Action a = this.menus.find(this.plugin.options(id), rid, uuid);
        TemporaryStructures.Spec spec = TemporaryStructures.Spec.parse(a.value);
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041f\u0430\u0440\u0430\u043c\u0435\u0442\u0440\u044b \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b");
        g.button(10, AuroraItems.icon(Material.CHEST, "&e1. \u041a\u0430\u043a\u0430\u044f \u043f\u043e\u0441\u0442\u0440\u043e\u0439\u043a\u0430 \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f", "&f" + spec.file(), "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0432\u044b\u0431\u0440\u0430\u0442\u044c \u0444\u0430\u0439\u043b .schem \u0438\u0437 \u043f\u0430\u043f\u043a\u0438"), who -> this.files((Player)who, id, rid, uuid, 0));
        g.button(12, AuroraItems.icon(Material.CLOCK, "&e2. \u0427\u0435\u0440\u0435\u0437 \u0441\u043a\u043e\u043b\u044c\u043a\u043e \u0443\u0431\u0440\u0430\u0442\u044c: " + ActionVariables.n(spec.seconds()) + " \u0441.", "&7\u042d\u0442\u043e \u0441\u0440\u043e\u043a \u0436\u0438\u0437\u043d\u0438 \u043a\u043b\u0435\u0442\u043a\u0438, \u043d\u0435 \u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430", "&7\u0412\u043e\u0437\u0432\u0440\u0430\u0442 \u043c\u0438\u0440\u0430 \u043f\u0440\u0438 \u0438\u0441\u0447\u0435\u0437\u043d\u043e\u0432\u0435\u043d\u0438\u0438 \u043a\u043b\u0435\u0442\u043a\u0438"), who -> this.structureInput((Player)who, id, rid, uuid, "seconds", "0.05..3600 \u0441\u0435\u043a\u0443\u043d\u0434"));
        g.button(14, AuroraItems.icon(Material.COMPASS, "&e3. \u041f\u043e\u043b\u043e\u0436\u0435\u043d\u0438\u0435 \u043e\u0442\u043d\u043e\u0441\u0438\u0442\u0435\u043b\u044c\u043d\u043e \u0438\u0433\u0440\u043e\u043a\u0430", "&fX=" + spec.dx() + " Y=" + spec.dy() + " Z=" + spec.dz(), "&7Y=-1 \u0441\u0442\u0430\u0432\u0438\u0442 \u043d\u0438\u0436\u043d\u0438\u0439 \u0441\u043b\u043e\u0439 \u043f\u043e\u0434 \u043d\u043e\u0433\u0438", "&7X/Z \u2014 \u043f\u043e \u043e\u0441\u044f\u043c \u043c\u0438\u0440\u0430, \u043d\u0435 \u043f\u043e \u0432\u0437\u0433\u043b\u044f\u0434\u0443"), who -> this.structureInput((Player)who, id, rid, uuid, "offset", "0 -1 0; \u043a\u0430\u0436\u0434\u043e\u0435 \u0447\u0438\u0441\u043b\u043e -32..32"));
        g.button(28, AuroraItems.icon(Material.GRASS_BLOCK, "&e4. \u0427\u0442\u043e \u0434\u0435\u043b\u0430\u0442\u044c \u0441 \u0431\u043b\u043e\u043a\u0430\u043c\u0438 \u043c\u0438\u0440\u0430", "&f" + ListenerMenus.terrainLabel(spec.terrain()), "&7\u0420\u0430\u0441\u0447\u0438\u0441\u0442\u0438\u0442\u044c: \u0443\u0431\u0440\u0430\u0442\u044c \u043f\u0440\u0435\u043f\u044f\u0442\u0441\u0442\u0432\u0438\u044f \u0432\u043e \u0432\u0441\u0451\u043c \u043e\u0431\u044a\u0451\u043c\u0435", "&7\u0421\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c: \u043e\u0441\u0442\u0430\u0432\u0438\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u0435 \u0431\u043b\u043e\u043a\u0438", "&7\u0417\u0430\u043c\u0435\u043d\u0438\u0442\u044c: \u0442\u043e\u043b\u044c\u043a\u043e \u043d\u0430 \u043c\u0435\u0441\u0442\u0435 \u0441\u0442\u0435\u043d/\u043f\u043e\u043b\u0430 \u0441\u0445\u0435\u043c\u044b"), who -> {
            String next = switch (spec.terrain()) {
                case "KEEP" -> "REPLACE_SAFE";
                case "REPLACE_SAFE" -> "CLEAR_SAFE";
                default -> "KEEP";
            };
            this.setStructure((Player)who, id, rid, uuid, new TemporaryStructures.Spec(spec.file(), spec.seconds(), spec.dx(), spec.dy(), spec.dz(), next, spec.entities()));
        });
        g.button(30, AuroraItems.icon(Material.PLAYER_HEAD, "&e5. \u0418\u0433\u0440\u043e\u043a\u0438 \u0438 \u043c\u043e\u0431\u044b \u043d\u0430 \u043c\u0435\u0441\u0442\u0435 \u0441\u0442\u0435\u043d\u044b", "&f" + ListenerMenus.entityLabel(spec.entities()), "&7\u0421\u0434\u0432\u0438\u0433: \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e \u043f\u0435\u0440\u0435\u043c\u0435\u0441\u0442\u0438\u0442\u044c \u0432\u043d\u0443\u0442\u0440\u044c", "&7\u0411\u0435\u0437 \u043f\u0440\u043e\u043f\u0443\u0441\u043a\u043e\u0432 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e: \u0440\u0435\u0436\u0438\u043c\u044b SKIP/DENY \u0438\u0433\u043d\u043e\u0440\u0438\u0440\u0443\u044e\u0442\u0441\u044f", "&c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u0434\u0432\u0438\u043d\u0443\u0442\u044c \u2014 \u0441\u0442\u0435\u043d\u0430 \u0432\u0441\u0451 \u0440\u0430\u0432\u043d\u043e \u0441\u0442\u0430\u0432\u0438\u0442\u0441\u044f"), who -> {
            String next = switch (spec.entities()) {
                case "PUSH_INSIDE" -> "SKIP";
                case "SKIP" -> "DENY";
                default -> "PUSH_INSIDE";
            };
            this.setStructure((Player)who, id, rid, uuid, new TemporaryStructures.Spec(spec.file(), spec.seconds(), spec.dx(), spec.dy(), spec.dz(), spec.terrain(), next));
        });
        g.button(16, AuroraItems.icon(Material.CLOCK, "&e\u041a\u0414 \u0438 \u0432\u043e\u0437\u0432\u0440\u0430\u0442 \u0438\u0441\u0445\u043e\u0434\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432", "&7\u041a\u0414 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f: " + ActionVariables.n(this.plugin.options((String)id).rule((String)rid).cooldown) + " \u0441.", "&7\u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430: " + ActionVariables.n(this.plugin.options((String)id).itemCooldown) + " \u0441.", "&7\u0412\u043e\u0437\u0432\u0440\u0430\u0442 \u043d\u0430\u0447\u0438\u043d\u0430\u0435\u0442\u0441\u044f \u043f\u0440\u0438 \u0438\u0441\u0447\u0435\u0437\u043d\u043e\u0432\u0435\u043d\u0438\u0438 \u043a\u043b\u0435\u0442\u043a\u0438", "&7\u0418\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u043e\u0431\u0449\u0438\u0439 \u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430"), who -> this.itemCooldown((Player)who, id));
        g.button(24, AuroraItems.icon(Material.WRITABLE_BOOK, "&e\u0418\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0432\u0441\u044e \u043a\u043e\u043c\u0430\u043d\u0434\u0443 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440\u044b", "&7\u0424\u0430\u0439\u043b, \u0441\u0435\u043a\u0443\u043d\u0434\u044b, \u0441\u043c\u0435\u0449\u0435\u043d\u0438\u0435 \u0438 \u0440\u0435\u0436\u0438\u043c\u044b", "&7\u0418\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f \u0441\u0440\u0430\u0437\u0443 \u0441\u043e\u0445\u0440\u0430\u043d\u044f\u044e\u0442\u0441\u044f \u0432 items.yml"), who -> this.rawStructure((Player)who, id, rid, uuid));
        g.button(33, AuroraItems.icon(Material.REPEATER, "&e\u041e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f \u0438 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435", "&7\u0413\u043b\u043e\u0431\u0430\u043b\u044c\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0432\u0441\u0435\u0445 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440", "&7\u0421\u0442\u0435\u043d\u044b \u0431\u0435\u0437 \u0434\u044b\u0440 \u0438 \u0432\u043e\u0437\u0432\u0440\u0430\u0442 \u0438\u0441\u0445\u043e\u0434\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432"), who -> this.restrictions((Player)who, id, rid, uuid));
        g.button(32, AuroraItems.icon(Material.BOOK, "&b\u0427\u0442\u043e \u043f\u0440\u043e\u0438\u0437\u043e\u0439\u0434\u0451\u0442 \u0441 \u043c\u0438\u0440\u043e\u043c", "&7\u0420\u0430\u0441\u0447\u0438\u0441\u0442\u043a\u0430 \u043d\u0435 \u0441\u043e\u0437\u0434\u0430\u0451\u0442 \u0434\u0440\u043e\u043f \u0438\u043b\u0438 \u043e\u043f\u044b\u0442", "&7\u041e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f: \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u0430\u044f \u043a\u043d\u043e\u043f\u043a\u0430 \u043d\u0438\u0436\u0435", "&7\u041e\u0442\u043c\u0435\u043d\u0451\u043d\u043d\u044b\u0439 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442 \u043d\u0435 \u043e\u0431\u0445\u043e\u0434\u0438\u0442\u0441\u044f", "&7\u0421\u0442\u0435\u043d\u044b \u0431\u0435\u0437 \u043f\u0440\u043e\u043f\u0443\u0441\u043a\u043e\u0432: " + this.plugin.getConfig().getBoolean("structures.always-place", true), "&c\u0415\u0441\u043b\u0438 \u0441\u0434\u0432\u0438\u0433 \u043d\u0435\u0432\u043e\u0437\u043c\u043e\u0436\u0435\u043d, \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c \u043c\u043e\u0436\u0435\u0442 \u0437\u0430\u0441\u0442\u0440\u044f\u0442\u044c"), who -> {});
        this.footer(g, id, who -> this.action((Player)who, id, rid, uuid));
        this.plugin.openMenu(p, g);
    }

    void restrictions(Player p, String id, String rid, UUID uuid) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041f\u0440\u0430\u0432\u0438\u043b\u0430 \u043a\u043b\u0435\u0442\u043a\u0438");
        g.button(10, AuroraItems.icon(Material.IRON_BARS, "&e\u0421\u0442\u0435\u043d\u044b \u0431\u0435\u0437 \u043f\u0440\u043e\u043f\u0443\u0441\u043a\u043e\u0432", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + this.plugin.getConfig().getBoolean("structures.always-place", true), "&7\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u043f\u043e\u043f\u044b\u0442\u043a\u0430 \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e \u0441\u0434\u0432\u0438\u043d\u0443\u0442\u044c \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c", "&c\u0415\u0441\u043b\u0438 \u043d\u0435\u043b\u044c\u0437\u044f \u2014 \u0431\u043b\u043e\u043a \u0432\u0441\u0451 \u0440\u0430\u0432\u043d\u043e \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f"), who -> {
            String key = "structures.always-place";
            this.plugin.getConfig().set(key, (Object)(!this.plugin.getConfig().getBoolean(key, true) ? 1 : 0));
            this.plugin.saveConfig();
            this.restrictions((Player)who, id, rid, uuid);
        });
        g.button(12, AuroraItems.icon(Material.REDSTONE_BLOCK, "&e\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u044b \u0431\u0435\u0437 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u0439", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + this.plugin.getConfig().getBoolean("structures.restrictions.unrestricted-materials", true), "&7\u041e\u0442\u043a\u043b\u044e\u0447\u0430\u0435\u0442 \u0431\u0435\u043b\u044b\u0435 \u0441\u043f\u0438\u0441\u043a\u0438 \u0438 \u0437\u0430\u043f\u0440\u0435\u0442\u044b \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u043e\u0432"), who -> {
            String key = "structures.restrictions.unrestricted-materials";
            this.plugin.getConfig().set(key, (Object)(!this.plugin.getConfig().getBoolean(key, true) ? 1 : 0));
            this.plugin.saveConfig();
            this.restrictions((Player)who, id, rid, uuid);
        });
        g.button(14, AuroraItems.icon(Material.CLOCK, "&e\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u043c\u0438\u0440\u0430", "&7\u0412\u043e\u0437\u0432\u0440\u0430\u0442 \u043f\u043e\u0441\u043b\u0435 \u041a\u0414, \u043e\u0436\u0438\u0434\u0430\u043d\u0438\u0435 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0435\u0439", "&7\u0418 \u043f\u0440\u0438\u043d\u0443\u0434\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0439 \u043e\u0442\u043a\u0430\u0442 \u0447\u0443\u0436\u0438\u0445 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u0439"), who -> this.restoration((Player)who, id, rid, uuid));
        g.button(16, AuroraItems.icon(Material.COMPARATOR, "&e\u0414\u043e\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0435 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u044f", "&7\u041a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440\u044b, \u0436\u0438\u0434\u043a\u043e\u0441\u0442\u0438 \u0438 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u044b\u0435 \u0437\u0430\u043f\u0440\u0435\u0442\u044b", "&7\u041d\u0435 \u043d\u0443\u0436\u043d\u044b \u0434\u043b\u044f \u043e\u0431\u044b\u0447\u043d\u043e\u0439 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u043a\u043b\u0435\u0442\u043a\u0438"), who -> this.materialRules((Player)who, id, rid, uuid));
        this.footer(g, id, who -> this.structure((Player)who, id, rid, uuid));
        this.plugin.openMenu(p, g);
    }

    void restoration(Player p, String id, String rid, UUID uuid) {
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0412\u043e\u0437\u0432\u0440\u0430\u0442 \u0438\u0441\u0445\u043e\u0434\u043d\u043e\u0433\u043e \u043c\u0438\u0440\u0430");
        String[] keys = new String[]{"force", "wait-for-entities"};
        String[] names = new String[]{"\u041f\u0440\u0438\u043d\u0443\u0434\u0438\u0442\u0435\u043b\u044c\u043d\u043e \u0432\u043e\u0437\u0432\u0440\u0430\u0449\u0430\u0442\u044c \u0438\u0441\u0445\u043e\u0434\u043d\u044b\u0435 \u0431\u043b\u043e\u043a\u0438", "\u0416\u0434\u0430\u0442\u044c \u0432\u044b\u0445\u043e\u0434\u0430 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u0438 \u0438\u0437 \u0431\u043b\u043e\u043a\u0430"};
        String[] hints = new String[]{"\u041c\u043e\u0436\u0435\u0442 \u0437\u0430\u0442\u0435\u0440\u0435\u0442\u044c \u043f\u043e\u0437\u0434\u043d\u0438\u0435 \u043f\u043e\u0441\u0442\u0440\u043e\u0439\u043a\u0438", "\u0411\u0435\u0437 \u043e\u0436\u0438\u0434\u0430\u043d\u0438\u044f \u0432\u043e\u0437\u043c\u043e\u0436\u043d\u043e \u0443\u0434\u0443\u0448\u044c\u0435"};
        for (int i = 0; i < keys.length; ++i) {
            String key = "structures.restoration." + keys[i];
            g.button(10 + 2 * i, AuroraItems.icon(Material.CLOCK, "&e" + names[i], "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + this.plugin.getConfig().getBoolean(key, true), "&7" + hints[i]), who -> {
                this.plugin.getConfig().set(key, (Object)(!this.plugin.getConfig().getBoolean(key, true) ? 1 : 0));
                this.plugin.saveConfig();
                this.restoration((Player)who, id, rid, uuid);
            });
        }
        this.footer(g, id, who -> this.restrictions((Player)who, id, rid, uuid));
        this.plugin.openMenu(p, g);
    }

    void materialRules(Player p, String id, String rid, UUID uuid) {
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0413\u043b\u043e\u0431\u0430\u043b\u044c\u043d\u044b\u0435 \u043f\u0440\u0430\u0432\u0438\u043b\u0430 \u0441\u0442\u0440\u0443\u043a\u0442\u0443\u0440");
        String[] paths = new String[]{"check-schematic-materials", "check-world-materials", "deny-liquids", "deny-gravity", "deny-waterlogged", "deny-bedrock", "deny-barrier"};
        String[] names = new String[]{"\u0411\u0435\u043b\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a \u0431\u043b\u043e\u043a\u043e\u0432 \u0441\u0445\u0435\u043c\u044b", "\u0411\u0435\u043b\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a \u0437\u0430\u043c\u0435\u043d\u044f\u0435\u043c\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432", "\u0417\u0430\u043f\u0440\u0435\u0449\u0430\u0442\u044c \u0436\u0438\u0434\u043a\u043e\u0441\u0442\u0438", "\u0417\u0430\u043f\u0440\u0435\u0449\u0430\u0442\u044c \u043f\u0430\u0434\u0430\u044e\u0449\u0438\u0435 \u0431\u043b\u043e\u043a\u0438", "\u0417\u0430\u043f\u0440\u0435\u0449\u0430\u0442\u044c waterlogged", "\u0417\u0430\u043f\u0440\u0435\u0449\u0430\u0442\u044c \u0437\u0430\u043c\u0435\u043d\u0443 \u0431\u0435\u0434\u0440\u043e\u043a\u0430", "\u0417\u0430\u043f\u0440\u0435\u0449\u0430\u0442\u044c \u0437\u0430\u043c\u0435\u043d\u0443 \u0431\u0430\u0440\u044c\u0435\u0440\u043e\u0432"};
        for (int i = 0; i < paths.length; ++i) {
            String key = "structures.restrictions." + paths[i];
            String name = names[i];
            boolean fallback = i >= 2;
            g.button(this.slots[i], AuroraItems.icon(Material.LEVER, "&e" + name, "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + this.plugin.getConfig().getBoolean(key, fallback), "&7\u0414\u0435\u0439\u0441\u0442\u0432\u0443\u0435\u0442, \u043a\u043e\u0433\u0434\u0430 \u0440\u0435\u0436\u0438\u043c \u0431\u0435\u0437 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d\u0438\u0439 \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u0434\u043b\u044f \u0432\u0441\u0435\u0445 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432"), who -> {
                this.plugin.getConfig().set(key, (Object)(!this.plugin.getConfig().getBoolean(key, fallback) ? 1 : 0));
                this.plugin.saveConfig();
                this.restrictions((Player)who, id, rid, uuid);
            });
        }
        g.button(19, AuroraItems.icon(Material.CHEST, "&e\u041a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440\u044b \u043c\u0438\u0440\u0430", "&7" + this.plugin.getConfig().getString("structures.restrictions.block-entities", "PRESERVE"), "&7PRESERVE: \u043d\u0435 \u0442\u0440\u043e\u0433\u0430\u0442\u044c \u0438 \u043d\u0435 \u0432\u043a\u043b\u044e\u0447\u0430\u0442\u044c \u0432 \u043e\u0442\u043a\u0430\u0442", "&7REJECT: \u043e\u0442\u043a\u043b\u043e\u043d\u044f\u0442\u044c \u0432\u0441\u044e \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0443"), who -> {
            String key = "structures.restrictions.block-entities";
            this.plugin.getConfig().set(key, (Object)(this.plugin.getConfig().getString(key, "PRESERVE").equals("PRESERVE") ? "REJECT" : "PRESERVE"));
            this.plugin.saveConfig();
            this.restrictions((Player)who, id, rid, uuid);
        });
        g.button(31, AuroraItems.icon(Material.BOOK, "&b\u0421\u043f\u0438\u0441\u043a\u0438 \u0438 \u0442\u0435\u0445\u043d\u0438\u0447\u0435\u0441\u043a\u0438\u0435 \u043f\u0440\u0435\u0434\u0435\u043b\u044b", "&7config.yml \u2192 structures.restrictions", "&7allowed-materials \u0438 blocked-materials", "&7NBT, \u0436\u0443\u0440\u043d\u0430\u043b, \u0440\u0430\u0437\u043c\u0435\u0440\u044b \u0438 \u0437\u0430\u0449\u0438\u0442\u044b \u043d\u0435 \u043e\u0431\u0445\u043e\u0434\u044f\u0442\u0441\u044f"), who -> {});
        this.footer(g, id, who -> this.restrictions((Player)who, id, rid, uuid));
        this.plugin.openMenu(p, g);
    }

    void setStructure(Player p, String id, String rid, UUID uuid, TemporaryStructures.Spec spec) {
        String checked = StructureSettings.checked(this.plugin, spec.line());
        this.edit(p, id, rid, r -> {
            r.actions.stream().filter(action -> action.uuid.equals(uuid)).findFirst().orElseThrow().value = checked;
        });
        this.structure(p, id, rid, uuid);
    }

    void rawStructure(Player p, String id, String rid, UUID uuid) {
        this.menus.input(p, "cage.schem 15 0 -1 0 CLEAR_SAFE PUSH_INSIDE \u0438\u043b\u0438 [STRUCTURE] {\u0442\u0430 \u0436\u0435 \u0441\u0442\u0440\u043e\u043a\u0430}", () -> this.action(p, id, rid, uuid), v -> {
            this.saveStructureText(p, id, rid, uuid, (String)v);
            this.action(p, id, rid, uuid);
        });
    }

    void saveStructureText(Player p, String id, String rid, UUID uuid, String input) {
        String raw = input.trim();
        if (raw.startsWith("[STRUCTURE")) {
            this.replaceCommand(p, id, rid, uuid, raw);
        } else {
            String value = StructureSettings.checked(this.plugin, raw);
            this.edit(p, id, rid, r -> {
                r.actions.stream().filter(action -> action.uuid.equals(uuid)).findFirst().orElseThrow().value = value;
            });
        }
        AuroraItems.tell((CommandSender)p, "&a\u0421\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u043e \u0432 items.yml: &f" + this.menus.find((WorkshopOptions)this.plugin.options((String)id), (String)rid, (UUID)uuid).value);
    }

    void interfaceSettings(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0438\u043d\u0442\u0435\u0440\u0444\u0435\u0439\u0441\u0430");
        g.button(10, AuroraItems.icon(Material.PLAYER_HEAD, "&e\u041a\u0430\u0441\u0442\u043e\u043c\u043d\u044b\u0435 \u0433\u043e\u043b\u043e\u0432\u044b", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u044b: " + this.plugin.getConfig().getBoolean("interface.heads", true)), who -> {
            this.plugin.getConfig().set("interface.heads", (Object)(!this.plugin.getConfig().getBoolean("interface.heads", true) ? 1 : 0));
            this.plugin.saveConfig();
            this.interfaceSettings((Player)who, id);
        });
        g.button(12, AuroraItems.icon(Material.NOTE_BLOCK, "&e\u0417\u0432\u0443\u043a\u0438 \u0438\u043d\u0442\u0435\u0440\u0444\u0435\u0439\u0441\u0430", "&7\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u044b: " + this.plugin.getConfig().getBoolean("interface.sounds.enabled", true)), who -> {
            this.plugin.getConfig().set("interface.sounds.enabled", (Object)(!this.plugin.getConfig().getBoolean("interface.sounds.enabled", true) ? 1 : 0));
            this.plugin.saveConfig();
            this.interfaceSettings((Player)who, id);
        });
        g.button(14, AuroraItems.icon(Material.JUKEBOX, "&e\u0413\u0440\u043e\u043c\u043a\u043e\u0441\u0442\u044c", "&7" + this.plugin.getConfig().getDouble("interface.sounds.volume", 0.35)), who -> this.menus.input((Player)who, "\u0413\u0440\u043e\u043c\u043a\u043e\u0441\u0442\u044c 0..1", () -> this.interfaceSettings((Player)who, id), v -> {
            this.plugin.getConfig().set("interface.sounds.volume", (Object)WorkshopMenus.num(v, 0.0, 1.0));
            this.plugin.saveConfig();
            this.interfaceSettings((Player)who, id);
        }));
        String[] roles = new String[]{"open", "click", "back", "success", "error", "delete"};
        String[] names = new String[]{"\u041e\u0442\u043a\u0440\u044b\u0442\u0438\u0435", "\u041d\u0430\u0436\u0430\u0442\u0438\u0435", "\u041d\u0430\u0437\u0430\u0434", "\u0421\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0438\u0435", "\u041e\u0448\u0438\u0431\u043a\u0430", "\u0423\u0434\u0430\u043b\u0435\u043d\u0438\u0435"};
        for (int i = 0; i < roles.length; ++i) {
            String role = roles[i];
            String name = names[i];
            g.button(19 + i, AuroraItems.icon(Material.NOTE_BLOCK, "&e" + name, "&7" + this.plugin.getConfig().getString("interface.sounds." + role, "UI_BUTTON_CLICK")), who -> this.menus.input((Player)who, "\u041a\u043b\u044e\u0447 Sound, \u043d\u0430\u043f\u0440\u0438\u043c\u0435\u0440 UI_BUTTON_CLICK", () -> this.interfaceSettings((Player)who, id), v -> {
                String sound = v.trim().toUpperCase(Locale.ROOT);
                Sound.valueOf((String)sound);
                this.plugin.getConfig().set("interface.sounds." + role, (Object)sound);
                this.plugin.saveConfig();
                this.interfaceSettings((Player)who, id);
            }));
        }
        g.button(32, AuroraItems.icon(Material.BOOK, "&b\u0421\u0432\u043e\u0438 \u0442\u0435\u043a\u0441\u0442\u0443\u0440\u044b \u0433\u043e\u043b\u043e\u0432", "&7config.yml \u2192 interface.textures", "&7back, next, help (\u043d\u0430\u0432\u0438\u0433\u0430\u0446\u0438\u044f \u0438 \u043f\u043e\u043c\u043e\u0449\u044c)", "&7\u0417\u043d\u0430\u0447\u0435\u043d\u0438\u0435 \u2014 base64 \u0442\u0435\u043a\u0441\u0442\u0443\u0440\u044b"), who -> {});
        this.footer(g, id, who -> this.list((Player)who, id, 0));
        this.plugin.openMenu(p, g);
    }

    void structureInput(Player p, String id, String rid, UUID uuid, String field, String hint) {
        this.menus.input(p, hint, () -> this.structure(p, id, rid, uuid), v -> {
            TemporaryStructures.Spec s = TemporaryStructures.Spec.parse(this.menus.find((WorkshopOptions)this.plugin.options((String)id), (String)rid, (UUID)uuid).value);
            if (field.equals("seconds")) {
                this.setStructure(p, id, rid, uuid, new TemporaryStructures.Spec(s.file(), WorkshopMenus.num(v, 0.05, 3600.0), s.dx(), s.dy(), s.dz(), s.terrain(), s.entities()));
            } else {
                String[] a = v.trim().split("\\s+");
                if (a.length != 3) {
                    throw WorkshopOptions.error("\u0422\u0440\u0438 \u0446\u0435\u043b\u044b\u0445 \u0447\u0438\u0441\u043b\u0430: 0 -1 0");
                }
                this.setStructure(p, id, rid, uuid, new TemporaryStructures.Spec(s.file(), s.seconds(), WorkshopMenus.integer(a[0], -32, 32), WorkshopMenus.integer(a[1], -32, 32), WorkshopMenus.integer(a[2], -32, 32), s.terrain(), s.entities()));
            }
        });
    }

    void files(Player p, String id, String rid, UUID uuid, int requested) {
        List<String> files = this.plugin.structures.schematicNames();
        int pages = Math.max(1, (files.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 .schem \u00a78\u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < this.slots.length && page * 21 + i < files.size(); ++i) {
            String file = files.get(page * 21 + i);
            g.button(this.slots[i], AuroraItems.icon(Material.PAPER, "&e" + file, new String[0]), who -> {
                TemporaryStructures.Spec s = TemporaryStructures.Spec.parse(this.menus.find((WorkshopOptions)this.plugin.options((String)id), (String)rid, (UUID)uuid).value);
                this.setStructure((Player)who, id, rid, uuid, new TemporaryStructures.Spec(file, s.seconds(), s.dx(), s.dy(), s.dz(), s.terrain(), s.entities()));
            });
        }
        this.footer(g, id, who -> this.structure((Player)who, id, rid, uuid));
        g.button(49, AuroraItems.icon(Material.BOOK, "&b\u041a\u0430\u0442\u0430\u043b\u043e\u0433 \u0444\u0430\u0439\u043b\u043e\u0432", "&7plugins/AuroraItems/schematics/", "&7\u041d\u043e\u0432\u044b\u0439 \u0444\u0430\u0439\u043b \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f \u043f\u043e\u0441\u043b\u0435 \u043e\u0442\u043a\u0440\u044b\u0442\u0438\u044f \u0441\u043f\u0438\u0441\u043a\u0430"), who -> {});
        if (page > 0) {
            g.button(51, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f", new String[0]), who -> this.files((Player)who, id, rid, uuid, page - 1));
        }
        if (page + 1 < pages) {
            g.button(52, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f", new String[0]), who -> this.files((Player)who, id, rid, uuid, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

}

