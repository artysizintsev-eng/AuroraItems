
package ru.aurora.items;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.PotionSettings;
import ru.aurora.items.TntSettings;
import ru.aurora.items.WorkshopOptions;

final class SpecialMenus {
    private final AuroraItems plugin;

    SpecialMenus(AuroraItems p) {
        this.plugin = p;
    }

    private Extras extra(String id) {
        Extras e = this.plugin.extras(id);
        if (e == null) {
            throw WorkshopOptions.error("\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0443\u0436\u0435 \u0443\u0434\u0430\u043b\u0451\u043d");
        }
        return e;
    }

    private void input(Player p, String hint, Runnable back, Consumer<String> apply) {
        this.plugin.ask(p, AuroraItems.msg("workshop-input", "hint", hint), back, apply, false);
    }

    private void bottom(AuroraItems.Gui g, Consumer<Player> back) {
        g.fillBottom();
        g.button(g.inventory.getSize() - 9, AuroraItems.icon(Material.ARROW, "&e\u041d\u0430\u0437\u0430\u0434", new String[0]), back);
        g.button(g.inventory.getSize() - 5, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
    }

    private String state(boolean b) {
        return b ? "&a\u0412\u043a\u043b\u044e\u0447\u0435\u043d\u043e" : "&c\u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e";
    }

    private void potionEdit(String id, Consumer<PotionSettings> edit) {
        this.plugin.editSpecial(id, e -> edit.accept(e.potion));
    }

    private void tntEdit(String id, Consumer<TntSettings> edit) {
        this.plugin.editSpecial(id, e -> edit.accept(e.tnt));
    }

    void potion(Player p, String id) {
        if (!PotionSettings.supports(this.plugin.definitions().get((Object)id).material)) {
            throw WorkshopOptions.error("\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 POTION, SPLASH_POTION, LINGERING_POTION \u0438\u043b\u0438 TIPPED_ARROW");
        }
        PotionSettings s = this.extra((String)id).potion;
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0417\u0435\u043b\u044c\u0435 \u0438 \u044d\u0444\u0444\u0435\u043a\u0442\u044b");
        g.button(4, AuroraItems.icon(Material.POTION, "&d\u041d\u0430\u0442\u0438\u0432\u043d\u044b\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u044b Minecraft", "&7\u041f\u0438\u0442\u044c\u0435\u0432\u043e\u0435: \u043f\u0440\u0438 \u0437\u0430\u0432\u0435\u0440\u0448\u0435\u043d\u0438\u0438 \u043f\u0438\u0442\u044c\u044f", "&7\u0412\u0437\u0440\u044b\u0432\u043d\u043e\u0435: \u043f\u0440\u0438 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0438", "&7\u041e\u0441\u0435\u0434\u0430\u044e\u0449\u0435\u0435: \u043e\u0431\u043b\u0430\u043a\u043e; \u0441\u0442\u0440\u0435\u043b\u044b: \u043f\u0440\u0438 \u043f\u043e\u043f\u0430\u0434\u0430\u043d\u0438\u0438", "&7\u0421\u0438\u043b\u0443 \u0438 \u0434\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u043c\u0430\u0441\u0448\u0442\u0430\u0431\u0438\u0440\u0443\u0435\u0442 \u0441\u0430\u043c\u0430 \u0438\u0433\u0440\u0430"), who -> {});
        g.button(10, AuroraItems.icon(Material.LEVER, "&e\u0421\u0432\u043e\u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438: " + this.state(s.enabled), new String[0]), who -> {
            this.potionEdit(id, x -> {
                x.enabled = !x.enabled;
            });
            this.potion((Player)who, id);
        });
        g.button(12, AuroraItems.icon(Material.BREWING_STAND, "&e\u0411\u0430\u0437\u043e\u0432\u043e\u0435 \u0437\u0435\u043b\u044c\u0435", "&f" + s.base.name(), "&7WATER \u2014 \u0442\u043e\u043b\u044c\u043a\u043e \u0441\u0432\u043e\u0438 \u044d\u0444\u0444\u0435\u043a\u0442\u044b", "&7\u0418\u043d\u0430\u0447\u0435 \u0434\u0435\u0439\u0441\u0442\u0432\u0443\u044e\u0442 \u0438 \u044d\u0444\u0444\u0435\u043a\u0442\u044b \u0431\u0430\u0437\u044b"), who -> this.base((Player)who, id, 0));
        g.button(14, AuroraItems.icon(Material.MAGENTA_DYE, "&e\u0426\u0432\u0435\u0442 \u0436\u0438\u0434\u043a\u043e\u0441\u0442\u0438", "&f" + (s.color == null ? "\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438\u0439" : String.format("#%06X", s.color)), "&7#RRGGBB \u0438\u043b\u0438 - \u0434\u043b\u044f \u0441\u0431\u0440\u043e\u0441\u0430"), who -> this.input((Player)who, "#FF55AA \u0438\u043b\u0438 -", () -> this.potion((Player)who, id), text -> {
            Integer c = PotionSettings.parseColor(text);
            this.potionEdit(id, x -> {
                x.color = c;
            });
            this.potion((Player)who, id);
        }));
        g.button(16, AuroraItems.icon(Material.BLAZE_POWDER, "&e\u0421\u043f\u0438\u0441\u043e\u043a \u044d\u0444\u0444\u0435\u043a\u0442\u043e\u0432", "&7\u0414\u043e\u0431\u0430\u0432\u043b\u0435\u043d\u043e: " + s.effects.size(), "&7\u041d\u0435\u0441\u043a\u043e\u043b\u044c\u043a\u043e \u044d\u0444\u0444\u0435\u043a\u0442\u043e\u0432 \u0432 \u043e\u0434\u043d\u043e\u043c \u0437\u0435\u043b\u044c\u0435"), who -> this.effects((Player)who, id, 0));
        g.button(28, AuroraItems.icon(Material.BOOK, "&b\u041a\u0430\u043a \u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c\u0441\u044f", "&7\u0414\u043e\u0431\u0430\u0432\u044c\u0442\u0435 \u044d\u0444\u0444\u0435\u043a\u0442 \u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u0442\u0435 \u0435\u0433\u043e", "&7\u0412\u044b\u0434\u0430\u0439\u0442\u0435 \u043d\u043e\u0432\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u043b\u0438 \u043e\u0431\u043d\u043e\u0432\u0438\u0442\u0435 \u0441\u0442\u0430\u0440\u044b\u0439", "&7\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b: \u0432 \u0440\u0430\u0437\u0434\u0435\u043b\u0435 \u00ab\u041e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u0435\u00bb", "&7\u0414\u043b\u044f \u043c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0445 \u044d\u0444\u0444\u0435\u043a\u0442\u043e\u0432 \u0432\u0440\u0435\u043c\u044f \u043d\u0435 \u0432\u043b\u0438\u044f\u0435\u0442"), who -> {});
        g.button(30, AuroraItems.icon(Material.MILK_BUCKET, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0432\u0441\u0435 \u0441\u0432\u043e\u0438 \u044d\u0444\u0444\u0435\u043a\u0442\u044b", "&7\u0411\u0430\u0437\u043e\u0432\u043e\u0435 \u0437\u0435\u043b\u044c\u0435 \u043d\u0435 \u043c\u0435\u043d\u044f\u0435\u0442\u0441\u044f"), who -> this.confirmClear((Player)who, id));
        this.bottom(g, who -> this.plugin.openEditor((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    private void confirmClear(Player p, String id) {
        AuroraItems.Gui g = new AuroraItems.Gui(27, "\u00a75\u041e\u0447\u0438\u0441\u0442\u0438\u0442\u044c \u044d\u0444\u0444\u0435\u043a\u0442\u044b?");
        g.button(11, AuroraItems.icon(Material.RED_DYE, "&c\u0414\u0430, \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0432\u0441\u0435", new String[0]), who -> {
            this.potionEdit(id, x -> x.effects.clear());
            this.potion((Player)who, id);
        });
        g.button(15, AuroraItems.icon(Material.LIME_DYE, "&a\u041d\u0435\u0442, \u0432\u0435\u0440\u043d\u0443\u0442\u044c\u0441\u044f", new String[0]), who -> this.potion((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void base(Player p, String id, int requested) {
        PotionType[] all = PotionType.values();
        int pages = Math.max(1, (all.length + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0411\u0430\u0437\u043e\u0432\u043e\u0435 \u0437\u0435\u043b\u044c\u0435 \u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < all.length; ++i) {
            PotionType t = all[page * 21 + i];
            g.button(i, AuroraItems.icon(Material.POTION, "&e" + t.name(), "&7\u0412\u044b\u0431\u0440\u0430\u0442\u044c; WATER \u2014 \u0431\u0435\u0437 \u0431\u0430\u0437\u043e\u0432\u044b\u0445 \u044d\u0444\u0444\u0435\u043a\u0442\u043e\u0432"), who -> {
                this.potionEdit(id, x -> {
                    x.base = t;
                    x.enabled = true;
                });
                this.potion((Player)who, id);
            });
        }
        this.bottom(g, who -> this.potion((Player)who, id));
        if (page > 0) {
            g.button(47, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.base((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(53, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.base((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    void effects(Player p, String id, int requested) {
        List<PotionSettings.Effect> all = List.copyOf(this.extra((String)id).potion.effects);
        int pages = Math.max(1, (all.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u042d\u0444\u0444\u0435\u043a\u0442\u044b \u0437\u0435\u043b\u044c\u044f \u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < all.size(); ++i) {
            PotionSettings.Effect e = all.get(page * 21 + i);
            g.button(i, AuroraItems.icon(Material.POTION, "&e" + SpecialMenus.label(e.type()), new String[]{"&7\u0423\u0440\u043e\u0432\u0435\u043d\u044c: " + e.level(), e.type().isInstant() ? "&7\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442" : "&7\u0421\u0435\u043a\u0443\u043d\u0434: " + (double)e.ticks() / 20.0, "&8" + String.valueOf(e.type().getKey()), "&e\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438"}), who -> this.effect((Player)who, id, e.type()));
        }
        this.bottom(g, who -> this.potion((Player)who, id));
        g.button(48, AuroraItems.icon(Material.LIME_DYE, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u044d\u0444\u0444\u0435\u043a\u0442", new String[0]), who -> this.chooseEffect((Player)who, id, 0));
        if (page > 0) {
            g.button(47, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.effects((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(53, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.effects((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    void chooseEffect(Player p, String id, int requested) {
        List<PotionEffectType> all = Arrays.stream(PotionEffectType.values()).sorted(Comparator.comparing(t -> t.getKey().toString())).toList();
        int pages = Math.max(1, (all.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0412\u044b\u0431\u043e\u0440 \u044d\u0444\u0444\u0435\u043a\u0442\u0430 \u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < all.size(); ++i) {
            PotionEffectType t2 = all.get(page * 21 + i);
            g.button(i, AuroraItems.icon(Material.POTION, "&e" + SpecialMenus.label(t2), "&8" + String.valueOf(t2.getKey()), t2.isInstant() ? "&7\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442" : "&7\u0414\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442"), who -> {
                this.potionEdit(id, x -> {
                    x.add(t2);
                    x.enabled = true;
                });
                this.effect((Player)who, id, t2);
            });
        }
        this.bottom(g, who -> this.effects((Player)who, id, 0));
        if (page > 0) {
            g.button(47, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.chooseEffect((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(53, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.chooseEffect((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    void effect(Player p, String id, PotionEffectType type) {
        PotionSettings.Effect e = this.extra((String)id).potion.effect(type);
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430 \u044d\u0444\u0444\u0435\u043a\u0442\u0430");
        g.button(4, AuroraItems.icon(Material.POTION, "&e" + SpecialMenus.label(type), "&8" + String.valueOf(type.getKey())), who -> {});
        g.button(10, AuroraItems.icon(Material.GLOWSTONE_DUST, "&e\u0423\u0440\u043e\u0432\u0435\u043d\u044c: " + e.level(), "&7\u041e\u0442 1 \u0434\u043e 255; 1 \u2014 \u043f\u0435\u0440\u0432\u044b\u0439 \u0443\u0440\u043e\u0432\u0435\u043d\u044c"), who -> this.input((Player)who, "\u0423\u0440\u043e\u0432\u0435\u043d\u044c: 1\u2013255", () -> this.effect((Player)who, id, type), v -> {
            int n = Extras.integer(v, 1, 255);
            this.potionEdit(id, x -> x.update(type, old -> old.level(n)));
            this.effect((Player)who, id, type);
        }));
        g.button(12, AuroraItems.icon(Material.CLOCK, (String)(type.isInstant() ? "&7\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0439 \u044d\u0444\u0444\u0435\u043a\u0442" : "&e\u0414\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c: " + (double)e.ticks() / 20.0 + " \u0441\u0435\u043a."), type.isInstant() ? "&7\u0414\u043b\u0438\u0442\u0435\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u043d\u0435 \u043f\u0440\u0438\u043c\u0435\u043d\u044f\u0435\u0442\u0441\u044f" : "&7\u041e\u0442 0.05 \u0434\u043e 3600 \u0441\u0435\u043a\u0443\u043d\u0434"), who -> {
            if (!type.isInstant()) {
                this.input((Player)who, "\u0421\u0435\u043a\u0443\u043d\u0434\u044b: 0.05\u20133600", () -> this.effect((Player)who, id, type), v -> {
                    this.potionEdit(id, x -> x.update(type, old -> old.duration((String)v)));
                    this.effect((Player)who, id, type);
                });
            }
        });
        g.button(14, AuroraItems.icon(Material.FIREWORK_STAR, "&e\u0427\u0430\u0441\u0442\u0438\u0446\u044b: " + this.state(e.particles()), new String[0]), who -> {
            this.potionEdit(id, x -> x.update(type, a -> new PotionSettings.Effect(type, a.level(), a.ticks(), a.ambient(), !a.particles(), a.icon())));
            this.effect((Player)who, id, type);
        });
        g.button(16, AuroraItems.icon(Material.PAINTING, "&e\u0418\u043a\u043e\u043d\u043a\u0430 \u044d\u0444\u0444\u0435\u043a\u0442\u0430: " + this.state(e.icon()), new String[0]), who -> {
            this.potionEdit(id, x -> x.update(type, a -> new PotionSettings.Effect(type, a.level(), a.ticks(), a.ambient(), a.particles(), !a.icon())));
            this.effect((Player)who, id, type);
        });
        g.button(28, AuroraItems.icon(Material.BEACON, "&e\u041d\u0435\u043d\u0430\u0432\u044f\u0437\u0447\u0438\u0432\u044b\u0435 \u0447\u0430\u0441\u0442\u0438\u0446\u044b: " + this.state(e.ambient()), new String[0]), who -> {
            this.potionEdit(id, x -> x.update(type, a -> new PotionSettings.Effect(type, a.level(), a.ticks(), !a.ambient(), a.particles(), a.icon())));
            this.effect((Player)who, id, type);
        });
        g.button(30, AuroraItems.icon(Material.RED_DYE, "&c\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u044d\u0442\u043e\u0442 \u044d\u0444\u0444\u0435\u043a\u0442", new String[0]), who -> {
            this.potionEdit(id, x -> x.effects.removeIf(a -> a.type().equals(type)));
            this.effects((Player)who, id, 0);
        });
        this.bottom(g, who -> this.effects((Player)who, id, 0));
        this.plugin.openMenu(p, g);
    }

    void tnt(Player p, String id) {
        if (this.plugin.definitions().get((Object)id).material != Material.TNT) {
            throw WorkshopOptions.error("\u0414\u043b\u044f \u044d\u0442\u0438\u0445 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043a \u0432\u044b\u0431\u0435\u0440\u0438\u0442\u0435 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b TNT");
        }
        TntSettings s = this.extra((String)id).tnt;
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 TNT");
        g.button(4, AuroraItems.icon(Material.TNT, "&c\u041e\u0441\u0442\u043e\u0440\u043e\u0436\u043d\u043e: \u0432\u0437\u0440\u044b\u0432\u0447\u0430\u0442\u043a\u0430", "&7\u041e\u0431\u044b\u0447\u043d\u044b\u0439 TNT: \u0441\u0438\u043b\u0430 4, \u0437\u0430\u043f\u0430\u043b 4 \u0441\u0435\u043a\u0443\u043d\u0434\u044b", "&7\u0418\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f \u043e\u0442\u043d\u043e\u0441\u044f\u0442\u0441\u044f \u043a \u043d\u043e\u0432\u044b\u043c \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430\u043c", "&7\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0435\u0442\u0441\u044f \u043d\u0430\u0442\u0438\u0432\u043d\u044b\u0439 \u0432\u0437\u0440\u044b\u0432 Minecraft", "&7\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u043d\u0435 \u043e\u0431\u0445\u043e\u0434\u044f\u0442 \u043e\u0442\u043c\u0435\u043d\u0443 \u0441\u043e\u0431\u044b\u0442\u0438\u0439"), who -> {});
        g.button(10, AuroraItems.icon(Material.FIRE_CHARGE, "&e\u0421\u0438\u043b\u0430 \u0432\u0437\u0440\u044b\u0432\u0430: " + s.power, "&7\u0424\u0430\u043a\u0442\u0438\u0447\u0435\u0441\u043a\u0430\u044f \u0441\u0438\u043b\u0430: " + this.plugin.specialItems.limits.power(s), "&7\u0423\u043f\u0440\u0430\u0432\u043b\u044f\u0435\u0442 \u043e\u0441\u043d\u043e\u0432\u043d\u044b\u043c \u0432\u0437\u0440\u044b\u0432\u043e\u043c \u0432\u043e \u0432\u0441\u0435\u0445 \u0440\u0435\u0436\u0438\u043c\u0430\u0445", "&7\u041d\u0435 \u0437\u0430\u0432\u0438\u0441\u0438\u0442 \u043e\u0442 \u0440\u0430\u0434\u0438\u0443\u0441\u0430 \u043f\u0440\u043e\u0431\u0438\u0442\u0438\u044f", "&7\u041f\u0440\u0435\u0434\u0435\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430: " + this.plugin.specialItems.limits.maxPower(), "&7\u041f\u043e\u0441\u043b\u0435 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f \u043f\u043e\u0441\u0442\u0430\u0432\u044c\u0442\u0435 \u043d\u043e\u0432\u044b\u0439 TNT"), who -> this.input((Player)who, "\u0421\u0438\u043b\u0430 \u0432\u0437\u0440\u044b\u0432\u0430: 0\u2013" + this.plugin.specialItems.limits.maxPower(), () -> this.tnt((Player)who, id), v -> {
            double n = Extras.decimal(v, 0.0, this.plugin.specialItems.limits.maxPower());
            this.tntEdit(id, x -> {
                x.power = n;
            });
            this.tnt((Player)who, id);
        }));
        g.button(12, AuroraItems.icon(Material.CLOCK, "&e\u0417\u0430\u043f\u0430\u043b: " + (double)s.fuse / 20.0 + " \u0441\u0435\u043a.", "&7\u041e\u0442 0.05 \u0434\u043e 3600 \u0441\u0435\u043a\u0443\u043d\u0434"), who -> this.input((Player)who, "\u0417\u0430\u043f\u0430\u043b \u0432 \u0441\u0435\u043a\u0443\u043d\u0434\u0430\u0445: 0.05\u20133600", () -> this.tnt((Player)who, id), v -> {
            int ticks = (int)Math.round(Extras.decimal(v, 0.05, 3600.0) * 20.0);
            this.tntEdit(id, x -> {
                x.fuse = ticks;
            });
            this.tnt((Player)who, id);
        }));
        g.button(14, AuroraItems.icon(Material.FLINT_AND_STEEL, "&e\u041f\u043e\u0434\u0436\u043e\u0433: " + this.state(s.fire), new String[0]), who -> {
            this.tntEdit(id, x -> {
                x.fire = !x.fire;
            });
            this.tnt((Player)who, id);
        });
        g.button(16, AuroraItems.icon(Material.COBBLESTONE, "&e\u0420\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u0431\u043b\u043e\u043a\u043e\u0432: " + this.state(s.breakBlocks), new String[0]), who -> {
            this.tntEdit(id, x -> {
                x.breakBlocks = !x.breakBlocks;
            });
            this.tnt((Player)who, id);
        });
        g.button(28, AuroraItems.icon(Material.FEATHER, "&e\u0413\u0440\u0430\u0432\u0438\u0442\u0430\u0446\u0438\u044f TNT: " + this.state(s.gravity), new String[0]), who -> {
            this.tntEdit(id, x -> {
                x.gravity = !x.gravity;
            });
            this.tnt((Player)who, id);
        });
        g.button(30, AuroraItems.icon(Material.DIAMOND_SWORD, "&e\u041c\u043d\u043e\u0436\u0438\u0442\u0435\u043b\u044c \u0443\u0440\u043e\u043d\u0430: " + s.damage, "&7\u041e\u0442 0 \u0434\u043e 10; 0 \u2014 \u0431\u0435\u0437 \u043f\u0440\u044f\u043c\u043e\u0433\u043e \u0443\u0440\u043e\u043d\u0430 \u0432\u0437\u0440\u044b\u0432\u043e\u043c", "&7\u041e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u043d\u0438\u0435 \u0440\u0435\u0433\u0443\u043b\u0438\u0440\u0443\u0435\u0442 \u0441\u0430\u043c\u0430 \u0438\u0433\u0440\u0430"), who -> this.input((Player)who, "\u041c\u043d\u043e\u0436\u0438\u0442\u0435\u043b\u044c \u0443\u0440\u043e\u043d\u0430: 0\u201310", () -> this.tnt((Player)who, id), v -> {
            double n = Extras.decimal(v, 0.0, 10.0);
            this.tntEdit(id, x -> {
                x.damage = n;
            });
            this.tnt((Player)who, id);
        }));
        g.button(32, AuroraItems.icon(Material.CHEST, "&e\u0412\u044b\u043f\u0430\u0434\u0435\u043d\u0438\u0435 \u0431\u043b\u043e\u043a\u043e\u0432: " + s.drops + "%", "&7\u041e\u0442 0 \u0434\u043e 100; \u043f\u0440\u0438\u043c\u0435\u043d\u044f\u0435\u0442\u0441\u044f \u043f\u0440\u0438 \u0440\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0438"), who -> this.input((Player)who, "\u041f\u0440\u043e\u0446\u0435\u043d\u0442 \u0432\u044b\u043f\u0430\u0434\u0435\u043d\u0438\u044f \u0431\u043b\u043e\u043a\u043e\u0432: 0\u2013100", () -> this.tnt((Player)who, id), v -> {
            double n = Extras.decimal(v, 0.0, 100.0);
            this.tntEdit(id, x -> {
                x.drops = n;
            });
            this.tnt((Player)who, id);
        }));
        g.button(22, AuroraItems.icon(Material.OBSIDIAN, "&d\u041a\u0430\u043a\u0438\u0435 \u0431\u043b\u043e\u043a\u0438 \u0440\u0430\u0437\u0440\u0443\u0448\u0430\u0442\u044c", "&7\u0420\u0435\u0436\u0438\u043c: " + String.valueOf((Object)s.blockMode), "&7\u0422\u0438\u043f\u043e\u0432 \u0432 \u0441\u043f\u0438\u0441\u043a\u0435: " + s.materials.size(), "&7\u041e\u0431\u0441\u0438\u0434\u0438\u0430\u043d, \u0440\u0430\u0434\u0438\u0443\u0441 \u0438 \u0443\u0441\u0438\u043b\u0435\u043d\u043d\u043e\u0435 \u0440\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0435"), who -> this.terrain((Player)who, id));
        g.button(34, AuroraItems.icon(Material.LEVER, "&e\u0421\u0432\u043e\u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 TNT: " + this.state(s.enabled), "&7\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u0435 \u043f\u0435\u0440\u0435\u0434 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u043e\u0439 TNT", "&7\u0420\u0430\u0431\u043e\u0442\u0430\u0435\u0442 \u0441 \u043e\u0433\u043d\u0438\u0432\u043e\u043c, \u0440\u0435\u0434\u0441\u0442\u043e\u0443\u043d\u043e\u043c \u0438 \u0446\u0435\u043f\u044c\u044e", "&7\u0420\u0430\u0437\u0434\u0430\u0442\u0447\u0438\u043a \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0435\u0442 \u0441\u043e \u0432\u0441\u0435\u043c\u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430\u043c\u0438", "&7\u041f\u0435\u0440\u0435\u043c\u0435\u0449\u0435\u043d\u0438\u0435 \u0442\u0430\u043a\u043e\u0433\u043e TNT \u043f\u043e\u0440\u0448\u043d\u0435\u043c \u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u043e"), who -> {
            this.tntEdit(id, x -> {
                x.enabled = !x.enabled;
            });
            this.tnt((Player)who, id);
        });
        this.bottom(g, who -> this.plugin.openEditor((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void terrain(Player p, String id) {
        TntSettings s = this.extra((String)id).tnt;
        AuroraItems.Gui g = new AuroraItems.Gui(45, "\u00a75\u0420\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u0431\u043b\u043e\u043a\u043e\u0432 TNT");
        g.button(4, AuroraItems.icon(Material.BEDROCK, "&c\u0411\u0435\u0434\u0440\u043e\u043a \u043d\u0435 \u0440\u0430\u0437\u0440\u0443\u0448\u0430\u0435\u0442\u0441\u044f \u043d\u0438\u043a\u043e\u0433\u0434\u0430", "&7ALL \u2014 \u0432\u0441\u0435 \u0432\u0430\u043d\u0438\u043b\u044c\u043d\u044b\u0435 \u043a\u0430\u043d\u0434\u0438\u0434\u0430\u0442\u044b", "&7WHITELIST \u2014 \u0442\u043e\u043b\u044c\u043a\u043e \u0431\u043b\u043e\u043a\u0438 \u0438\u0437 \u0441\u043f\u0438\u0441\u043a\u0430", "&7BLACKLIST \u2014 \u0432\u0441\u0451, \u043a\u0440\u043e\u043c\u0435 \u0441\u043f\u0438\u0441\u043a\u0430", "&7VANILLA_PLUS_LIST \u2014 \u0432\u0430\u043d\u0438\u043b\u044c\u043d\u044b\u0435 + \u0441\u043f\u0438\u0441\u043e\u043a"), who -> {});
        g.button(10, AuroraItems.icon(Material.COMPARATOR, "&e\u0420\u0435\u0436\u0438\u043c: " + String.valueOf((Object)s.blockMode), new String[0]), who -> {
            this.tntEdit(id, x -> {
                x.blockMode = TntSettings.BlockMode.values()[(x.blockMode.ordinal() + 1) % TntSettings.BlockMode.values().length];
            });
            this.terrain((Player)who, id);
        });
        g.button(12, AuroraItems.icon(Material.OBSIDIAN, "&e\u0421\u043f\u0438\u0441\u043e\u043a \u0431\u043b\u043e\u043a\u043e\u0432: " + s.materials.size(), "&7\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0438\u043b\u0438 \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0442\u0438\u043f\u044b"), who -> this.materials((Player)who, id, 0));
        g.button(14, AuroraItems.icon(Material.ENDER_EYE, "&e\u041f\u0440\u0435\u0434\u0435\u043b \u0440\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u044f: " + s.blockRadius, "&7-1 \u2014 \u0431\u0435\u0437 \u043e\u0431\u0440\u0435\u0437\u043a\u0438, 0\u2013128 \u2014 \u043f\u0440\u0435\u0434\u0435\u043b \u0431\u043b\u043e\u043a\u043e\u0432", "&7\u041d\u0435 \u0443\u0441\u0438\u043b\u0438\u0432\u0430\u0435\u0442 \u0432\u0437\u0440\u044b\u0432, \u0442\u043e\u043b\u044c\u043a\u043e \u043e\u0431\u0440\u0435\u0437\u0430\u0435\u0442 \u0441\u043f\u0438\u0441\u043e\u043a", "&7\u041d\u0435 \u0438\u0437\u043c\u0435\u043d\u044f\u0435\u0442 \u0440\u0430\u0434\u0438\u0443\u0441 \u0443\u0440\u043e\u043d\u0430 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044f\u043c"), who -> this.input((Player)who, "\u0420\u0430\u0434\u0438\u0443\u0441 \u0431\u043b\u043e\u043a\u043e\u0432: -1 \u0438\u043b\u0438 0\u2013128", () -> this.terrain((Player)who, id), v -> {
            double n = Double.parseDouble(v.trim().replace(',', '.'));
            if (n != -1.0) {
                Extras.decimal("" + n, 0.0, 128.0);
            }
            this.tntEdit(id, x -> {
                x.blockRadius = n;
            });
            this.terrain((Player)who, id);
        }));
        g.button(16, AuroraItems.icon(Material.SLIME_BLOCK, "&e\u0424\u043e\u0440\u043c\u0430: " + String.valueOf((Object)s.shape), "&7SPHERE \u2014 \u0441\u0444\u0435\u0440\u0430, CUBE \u2014 \u043a\u0443\u0431"), who -> {
            this.tntEdit(id, x -> {
                x.shape = x.shape == TntSettings.Shape.SPHERE ? TntSettings.Shape.CUBE : TntSettings.Shape.SPHERE;
            });
            this.terrain((Player)who, id);
        });
        g.button(28, AuroraItems.icon(Material.NETHERITE_PICKAXE, (String)(s.blockMode == TntSettings.BlockMode.VANILLA_PLUS_LIST ? "&a\u0414\u043e\u043f\u043e\u043b\u043d\u0435\u043d\u0438\u0435 \u0441\u043f\u0438\u0441\u043a\u0430 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e \u0440\u0435\u0436\u0438\u043c\u043e\u043c" : "&e\u041f\u0440\u043e\u0431\u0438\u0432\u0430\u0442\u044c \u0431\u0435\u043b\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a: " + this.state(s.forceBreak)), "&7WHITELIST: \u043f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0430\u0435\u0442\u0441\u044f \u044d\u0442\u043e\u0439 \u043a\u043d\u043e\u043f\u043a\u043e\u0439", "&7VANILLA_PLUS_LIST: \u0441\u043f\u0438\u0441\u043e\u043a \u0434\u043e\u0431\u0430\u0432\u043b\u044f\u0435\u0442\u0441\u044f \u0441\u0430\u043c", "&7\u0422\u043e\u043b\u044c\u043a\u043e \u043f\u0440\u0438 \u0432\u043a\u043b\u044e\u0447\u0451\u043d\u043d\u043e\u043c \u0440\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0438 \u0431\u043b\u043e\u043a\u043e\u0432", "&7\u0420\u0430\u0434\u0438\u0443\u0441, \u0432\u043e\u0434\u0430 \u0438 \u043b\u0438\u043c\u0438\u0442\u044b \u0441\u0435\u0440\u0432\u0435\u0440\u0430 \u0443\u0447\u0438\u0442\u044b\u0432\u0430\u044e\u0442\u0441\u044f", "&7\u041c\u043e\u0436\u0435\u0442 \u043f\u0440\u043e\u0431\u0438\u0432\u0430\u0442\u044c \u0441\u0442\u0435\u043d\u044b; \u0431\u0435\u0434\u0440\u043e\u043a \u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d"), who -> {
            if (this.extra((String)id).tnt.blockMode != TntSettings.BlockMode.VANILLA_PLUS_LIST) {
                this.tntEdit(id, x -> {
                    x.forceBreak = !x.forceBreak;
                });
            }
            this.terrain((Player)who, id);
        });
        g.button(22, AuroraItems.icon(Material.FIRE_CHARGE, "&e\u041e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0432\u0437\u0440\u044b\u0432: \u0441\u0438\u043b\u0430 " + this.plugin.specialItems.limits.power(s), "&7\u041d\u0430\u0442\u0438\u0432\u043d\u044b\u0439 \u0432\u0437\u0440\u044b\u0432 Minecraft, \u043d\u0435 \u043f\u0440\u043e\u0431\u0438\u0442\u0438\u0435", "&7\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0438\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0441\u0438\u043b\u0443 \u0432\u0437\u0440\u044b\u0432\u0430", "&7\u0420\u0430\u0434\u0438\u0443\u0441 \u043f\u0440\u043e\u0431\u0438\u0442\u0438\u044f \u0434\u0435\u0439\u0441\u0442\u0432\u0443\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043d\u0430 \u0441\u043f\u0438\u0441\u043e\u043a"), who -> this.tnt((Player)who, id));
        g.button(30, AuroraItems.icon(Material.TARGET, "&e\u0420\u0430\u0434\u0438\u0443\u0441 \u043f\u0440\u043e\u0431\u0438\u0442\u0438\u044f \u0441\u043f\u0438\u0441\u043a\u0430: " + s.effectiveForceRadius(this.plugin.specialItems.limits), "&7\u0417\u0430\u0434\u0430\u043d\u043e: " + s.forceRadius, "&7\u0422\u043e\u043b\u044c\u043a\u043e \u0434\u043e\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0435 \u0431\u043b\u043e\u043a\u0438 \u0438\u0437 \u0441\u043f\u0438\u0441\u043a\u0430", "&7\u041d\u0435 \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0438\u0432\u0430\u0435\u0442 \u043e\u0441\u043d\u043e\u0432\u043d\u043e\u0439 \u0432\u0437\u0440\u044b\u0432 TNT", "&7\u041f\u0440\u0435\u0434\u0435\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430: " + this.plugin.specialItems.limits.maxForceRadius()), who -> this.input((Player)who, "\u0420\u0430\u0434\u0438\u0443\u0441 \u043f\u0440\u043e\u0431\u0438\u0442\u0438\u044f \u0441\u043f\u0438\u0441\u043a\u0430: 0\u2013" + this.plugin.specialItems.limits.maxForceRadius(), () -> this.terrain((Player)who, id), v -> {
            double n = Extras.decimal(v, 0.0, this.plugin.specialItems.limits.maxForceRadius());
            this.tntEdit(id, x -> {
                x.forceRadius = n;
            });
            this.terrain((Player)who, id);
        }));
        g.button(32, AuroraItems.icon(Material.WATER_BUCKET, "&e\u041f\u0440\u043e\u0431\u0438\u0442\u0438\u0435 \u0438\u0437 \u0432\u043e\u0434\u044b: " + this.state(s.forceInWater), "&7\u0412\u043b\u0438\u044f\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043d\u0430 \u0434\u043e\u043f\u043e\u043b\u043d\u0435\u043d\u0438\u0435 \u0431\u0435\u043b\u043e\u0433\u043e \u0441\u043f\u0438\u0441\u043a\u0430"), who -> {
            this.tntEdit(id, x -> {
                x.forceInWater = !x.forceInWater;
            });
            this.terrain((Player)who, id);
        });
        g.button(34, AuroraItems.icon(Material.BOOK, "&b\u041b\u0438\u043c\u0438\u0442\u044b \u0438 \u0437\u0430\u0449\u0438\u0442\u0430", "&7\u0414\u043e\u0431\u0430\u0432\u043b\u044f\u0435\u0442\u0441\u044f \u0431\u043b\u043e\u043a\u043e\u0432: \u0434\u043e " + this.plugin.specialItems.limits.maxForcedBlocks(), "&7\u0417\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u043d\u044b\u0435 \u0447\u0430\u043d\u043a\u0438; \u0431\u0435\u0437 \u0440\u0443\u0447\u043d\u043e\u0433\u043e breakNaturally", "&7\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u043a\u0430\u043d\u0434\u0438\u0434\u0430\u0442\u044b, \u0437\u0430\u0442\u0435\u043c \u043e\u0431\u0440\u0430\u0431\u043e\u0442\u0447\u0438\u043a\u0438 \u0437\u0430\u0449\u0438\u0442", "&7\u0411\u043e\u043b\u044c\u0448\u0430\u044f \u0441\u0438\u043b\u0430 \u0432\u0437\u0440\u044b\u0432\u0430 \u043c\u043e\u0436\u0435\u0442 \u0432\u044b\u0437\u044b\u0432\u0430\u0442\u044c \u043b\u0430\u0433\u0438"), who -> {});
        this.bottom(g, who -> this.tnt((Player)who, id));
        this.plugin.openMenu(p, g);
    }

    void materials(Player p, String id, int requested) {
        List<Material> all = this.extra((String)id).tnt.materials.stream().sorted(Comparator.comparing(Enum::name)).toList();
        int pages = Math.max(1, (all.size() + 20) / 21);
        int page = Math.max(0, Math.min(requested, pages - 1));
        AuroraItems.Gui g = new AuroraItems.Gui(54, "\u00a75\u0411\u043b\u043e\u043a\u0438 TNT \u2022 " + (page + 1) + "/" + pages);
        for (int i = 0; i < 21 && page * 21 + i < all.size(); ++i) {
            Material m = all.get(page * 21 + i);
            g.button(i, AuroraItems.icon(m.isItem() ? m : Material.PAPER, "&e" + m.name(), "&c\u041d\u0430\u0436\u043c\u0438\u0442\u0435: \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0438\u0437 \u0441\u043f\u0438\u0441\u043a\u0430"), who -> {
                this.tntEdit(id, x -> x.materials.remove(m));
                this.materials((Player)who, id, page);
            });
        }
        this.bottom(g, who -> this.terrain((Player)who, id));
        g.button(48, AuroraItems.icon(Material.LIME_DYE, "&a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0431\u043b\u043e\u043a\u0438", "&7\u041d\u0430\u043f\u0440\u0438\u043c\u0435\u0440: obsidian crying_obsidian", "&7\u041c\u043e\u0436\u043d\u043e \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c minecraft:stone", "&7\u0411\u0435\u0434\u0440\u043e\u043a \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u043d\u0435\u043b\u044c\u0437\u044f"), who -> this.input((Player)who, "\u0411\u043b\u043e\u043a\u0438 \u0447\u0435\u0440\u0435\u0437 \u043f\u0440\u043e\u0431\u0435\u043b/\u0437\u0430\u043f\u044f\u0442\u0443\u044e; \u043d\u0430\u043f\u0440\u0438\u043c\u0435\u0440 obsidian stone", () -> this.materials((Player)who, id, page), v -> {
            this.tntEdit(id, x -> x.addMaterials((String)v));
            this.materials((Player)who, id, page);
        }));
        if (page > 0) {
            g.button(47, AuroraItems.icon(Material.ARROW, "&e\u041f\u0440\u0435\u0434\u044b\u0434\u0443\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.materials((Player)who, id, page - 1));
        }
        if (page + 1 < pages) {
            g.button(53, AuroraItems.icon(Material.ARROW, "&e\u0421\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f \u0441\u0442\u0440\u0430\u043d\u0438\u0446\u0430", new String[0]), who -> this.materials((Player)who, id, page + 1));
        }
        this.plugin.openMenu(p, g);
    }

    static String label(PotionEffectType type) {
        return switch (type.getKey().getKey()) {
            case "speed" -> "\u0421\u043a\u043e\u0440\u043e\u0441\u0442\u044c";
            case "slowness" -> "\u0417\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435";
            case "haste" -> "\u0421\u043f\u0435\u0448\u043a\u0430";
            case "mining_fatigue" -> "\u0423\u0441\u0442\u0430\u043b\u043e\u0441\u0442\u044c";
            case "strength" -> "\u0421\u0438\u043b\u0430";
            case "instant_health" -> "\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u043e\u0435 \u043b\u0435\u0447\u0435\u043d\u0438\u0435";
            case "instant_damage" -> "\u041c\u0433\u043d\u043e\u0432\u0435\u043d\u043d\u044b\u0439 \u0443\u0440\u043e\u043d";
            case "jump_boost" -> "\u041f\u0440\u044b\u0433\u0443\u0447\u0435\u0441\u0442\u044c";
            case "nausea" -> "\u0422\u043e\u0448\u043d\u043e\u0442\u0430";
            case "regeneration" -> "\u0420\u0435\u0433\u0435\u043d\u0435\u0440\u0430\u0446\u0438\u044f";
            case "resistance" -> "\u0421\u043e\u043f\u0440\u043e\u0442\u0438\u0432\u043b\u0435\u043d\u0438\u0435";
            case "fire_resistance" -> "\u041e\u0433\u043d\u0435\u0441\u0442\u043e\u0439\u043a\u043e\u0441\u0442\u044c";
            case "water_breathing" -> "\u041f\u043e\u0434\u0432\u043e\u0434\u043d\u043e\u0435 \u0434\u044b\u0445\u0430\u043d\u0438\u0435";
            case "invisibility" -> "\u041d\u0435\u0432\u0438\u0434\u0438\u043c\u043e\u0441\u0442\u044c";
            case "blindness" -> "\u0421\u043b\u0435\u043f\u043e\u0442\u0430";
            case "night_vision" -> "\u041d\u043e\u0447\u043d\u043e\u0435 \u0437\u0440\u0435\u043d\u0438\u0435";
            case "hunger" -> "\u0413\u043e\u043b\u043e\u0434";
            case "weakness" -> "\u0421\u043b\u0430\u0431\u043e\u0441\u0442\u044c";
            case "poison" -> "\u041e\u0442\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435";
            case "wither" -> "\u0418\u0441\u0441\u0443\u0448\u0435\u043d\u0438\u0435";
            case "health_boost" -> "\u041f\u0440\u0438\u043b\u0438\u0432 \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u044f";
            case "absorption" -> "\u041f\u043e\u0433\u043b\u043e\u0449\u0435\u043d\u0438\u0435";
            case "saturation" -> "\u041d\u0430\u0441\u044b\u0449\u0435\u043d\u0438\u0435";
            case "glowing" -> "\u0421\u0432\u0435\u0447\u0435\u043d\u0438\u0435";
            case "levitation" -> "\u041b\u0435\u0432\u0438\u0442\u0430\u0446\u0438\u044f";
            case "luck" -> "\u0423\u0434\u0430\u0447\u0430";
            case "unluck" -> "\u041d\u0435\u0432\u0435\u0437\u0435\u043d\u0438\u0435";
            case "slow_falling" -> "\u041f\u043b\u0430\u0432\u043d\u043e\u0435 \u043f\u0430\u0434\u0435\u043d\u0438\u0435";
            case "conduit_power" -> "\u0421\u0438\u043b\u0430 \u043c\u043e\u0440\u0441\u043a\u043e\u0433\u043e \u0438\u0441\u0442\u043e\u0447\u043d\u0438\u043a\u0430";
            case "dolphins_grace" -> "\u0413\u0440\u0430\u0446\u0438\u044f \u0434\u0435\u043b\u044c\u0444\u0438\u043d\u0430";
            case "bad_omen" -> "\u0414\u0443\u0440\u043d\u043e\u0435 \u0437\u043d\u0430\u043c\u0435\u043d\u0438\u0435";
            case "hero_of_the_village" -> "\u0413\u0435\u0440\u043e\u0439 \u0434\u0435\u0440\u0435\u0432\u043d\u0438";
            case "darkness" -> "\u0422\u044c\u043c\u0430";
            case "trial_omen" -> "\u0417\u043d\u0430\u043c\u0435\u043d\u0438\u0435 \u0438\u0441\u043f\u044b\u0442\u0430\u043d\u0438\u044f";
            case "raid_omen" -> "\u0417\u043d\u0430\u043c\u0435\u043d\u0438\u0435 \u0440\u0435\u0439\u0434\u0430";
            case "wind_charged" -> "\u0417\u0430\u0440\u044f\u0434 \u0432\u0435\u0442\u0440\u0430";
            case "weaving" -> "\u041f\u043b\u0435\u0442\u0435\u043d\u0438\u0435";
            case "oozing" -> "\u0421\u043b\u0438\u0437\u0438\u0441\u0442\u043e\u0441\u0442\u044c";
            case "infested" -> "\u0417\u0430\u0440\u0430\u0436\u0435\u043d\u0438\u0435";
            default -> type.getKey().getKey();
        };
    }
}

