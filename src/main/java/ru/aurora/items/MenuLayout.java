
package ru.aurora.items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Consumer;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.aurora.items.AuroraItems;

final class MenuLayout {
    static final int[] CONTENT = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    MenuLayout() {
    }

    static String text(ItemStack icon) {
        return icon == null || !icon.hasItemMeta() ? "" : ChatColor.stripColor((String)icon.getItemMeta().getDisplayName());
    }

    static int nav(Entry e, int row) {
        String n = MenuLayout.text(e.icon).toLowerCase(Locale.ROOT);
        if (n.startsWith("\u0437\u0430\u043a\u0440\u044b\u0442\u044c")) {
            return row + 7;
        }
        if (n.contains("\u043f\u0440\u0435\u0434\u044b\u0434\u0443\u0449")) {
            return row + 2;
        }
        if (n.contains("\u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0430\u044f") || n.equals("\u0432\u043f\u0435\u0440\u0451\u0434") || n.equals("\u0432\u043f\u0435\u0440\u0435\u0434")) {
            return row + 6;
        }
        if (n.equals("\u043a \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0443")) {
            return row + 3;
        }
        if (n.equals("\u0432\u0441\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u0438")) {
            return row + 5;
        }
        if (n.startsWith("\u043d\u0430\u0437\u0430\u0434") || n.startsWith("\u043a \u0441\u043f\u0438\u0441\u043a\u0443") || n.startsWith("\u043a ")) {
            return row + 1;
        }
        return -1;
    }

    
    static void apply(AuroraItems.Gui g) {
        int[] nArray;
        int var10_20 = 0;
        int n;
        int var12_28 = 0;
        int n32;
        if (g.rendered) {
            return;
        }
        g.rendered = true;
        int size = g.inventory.getSize();
        int row = size - 9;
        ArrayList<Entry> entries = new ArrayList<Entry>();
        for (int old : new TreeSet<Integer>(g.actions.keySet())) {
            entries.add(new Entry(old, g.inventory.getItem(old), g.actions.get(old), g.rightActions.get(old), g.shiftRightActions.get(old)));
        }
        boolean dense = entries.stream().anyMatch(e -> e.old < 9 && e.old != 4);
        boolean recipe = g.title.contains("\u0420\u0435\u0446\u0435\u043f\u0442");
        g.inventory.clear();
        g.actions.clear();
        g.rightActions.clear();
        g.shiftRightActions.clear();
        ArrayList<Entry> body = new ArrayList<Entry>();
        ArrayList<Entry> tools = new ArrayList<Entry>();
        HashSet<Integer> used = new HashSet<Integer>();
        for (Entry entry : entries) {
            int n2 = n32 = entry.old >= row ? MenuLayout.nav(entry, row) : -1;
            if (n32 >= 0 && !used.contains(n32)) {
                MenuLayout.put(g, n32, entry);
                used.add(n32);
                continue;
            }
            if (!dense && entry.old == 4 && !used.contains(4)) {
                MenuLayout.put(g, 4, entry);
                used.add(4);
                continue;
            }
            if (entry.old >= row) {
                tools.add(entry);
                continue;
            }
            body.add(entry);
        }
        if (recipe) {
            for (Entry entry : body) {
                if (!used.add(entry.old)) {
                    throw new IllegalStateException("Menu cell collision");
                }
                MenuLayout.put(g, entry.old, entry);
            }
            body.clear();
        }
        ArrayList<Integer> cells = new ArrayList<Integer>();
        int[] nArray2 = CONTENT;
        n32 = nArray2.length;
        boolean bl = false;
        while (var12_28 < n32) {
            n = nArray2[var12_28];
            if (n < row && !used.contains(n)) {
                cells.add(n);
            }
            ++var12_28;
        }
        if (body.size() <= 8 && !recipe) {
            int[] nArray3 = new int[]{10, 12, 14, 16, 28, 30, 32, 34, 19, 21, 23, 25};
            cells.clear();
            for (int n5 : nArray3) {
                if (n5 >= row || used.contains(n5) || cells.contains(n5)) continue;
                cells.add(n5);
            }
        }
        if (body.size() > cells.size()) {
            int var12_31 = 0;
            cells.clear();
            int[] nArray4 = CONTENT;
            n32 = nArray4.length;
            boolean bl2 = false;
            while (var12_31 < n32) {
                n = nArray4[var12_31];
                if (n < row && !used.contains(n)) {
                    cells.add(n);
                }
                ++var12_31;
            }
        }
        if (size == 27 && body.size() == 2) {
            cells.clear();
            cells.add(11);
            cells.add(15);
        }
        if (body.size() > cells.size()) {
            throw new IllegalStateException("Too many menu entries: " + g.title + " / " + body.size());
        }
        boolean bl3 = false;
        while (var10_20 < body.size()) {
            int n6 = (Integer)cells.get((int)var10_20);
            MenuLayout.put(g, n6, (Entry)body.get((int)var10_20));
            used.add(n6);
            ++var10_20;
        }
        if (size >= 54) {
            int[] nArray5 = new int[4];
            nArray5[0] = 37;
            nArray5[1] = 39;
            nArray5[2] = 41;
            nArray = nArray5;
            nArray5[3] = 43;
        } else {
            int[] nArray6 = new int[8];
            nArray6[0] = 28;
            nArray6[1] = 30;
            nArray6[2] = 32;
            nArray6[3] = 34;
            nArray6[4] = 19;
            nArray6[5] = 21;
            nArray6[6] = 23;
            nArray = nArray6;
            nArray6[7] = 25;
        }
        int[] nArray7 = nArray;
        for (Entry entry : tools) {
            int slot = -1;
            for (int n7 : nArray7) {
                if (n7 >= row || used.contains(n7)) continue;
                slot = n7;
                break;
            }
            if (slot < 0) {
                for (int n3 : CONTENT) {
                    if (n3 >= row || used.contains(n3)) continue;
                    slot = n3;
                    break;
                }
            }
            if (slot < 0) {
                throw new IllegalStateException("No room for menu tool: " + g.title);
            }
            MenuLayout.put(g, slot, entry);
            used.add(slot);
        }
        if (!used.contains(row + 7)) {
            g.button(row + 7, AuroraItems.icon(Material.BARRIER, "&c\u0417\u0430\u043a\u0440\u044b\u0442\u044c", new String[0]), HumanEntity::closeInventory);
        }
        g.inventory.setItem(row, AuroraItems.icon(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]));
        g.inventory.setItem(row + 8, AuroraItems.icon(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]));
    }

    private static void put(AuroraItems.Gui g, int slot, Entry e) {
        List<String> full;
        if (e.icon == null) {
            throw new IllegalStateException("Missing icon");
        }
        ItemStack display = e.icon.clone();
        ItemMeta meta = display.getItemMeta();
        String title = MenuLayout.text(display);
        full = meta.hasLore() ? new ArrayList<>(meta.getLore()) : List.of();
        if (g.itemPreviews.contains(e.old)) {
            MenuLayout.install(g, slot, e, display, full);
            return;
        }
        String accent = title.toLowerCase(Locale.ROOT).contains("\u0443\u0434\u0430\u043b") || title.equals("\u0417\u0430\u043a\u0440\u044b\u0442\u044c") ? "\u00a7c\u00a7l" : "\u00a7b\u00a7l";
        meta.setDisplayName(accent + title);
        ArrayList<String> shortLore = new ArrayList<>();
        boolean clipped = false;
        for (String line : full) {
            if (line.isBlank()) continue;
            String raw = ChatColor.stripColor((String)line);
            if (raw.length() > 46) {
                for (int at = 0; at < raw.length(); at += 46) {
                    if (shortLore.size() == 4) {
                        clipped = true;
                        break;
                    }
                    shortLore.add("\u00a77" + raw.substring(at, Math.min(at + 46, raw.length())));
                }
            } else if (shortLore.size() < 4) {
                shortLore.add(line);
            } else {
                clipped = true;
            }
            if (!clipped) continue;
            break;
        }
        if (clipped) {
            shortLore.add("\u00a78Shift + \u041f\u041a\u041c \u2014 \u043f\u043e\u043b\u043d\u0430\u044f \u043f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0430");
        }
        meta.setLore(shortLore);
        display.setItemMeta(meta);
        MenuLayout.install(g, slot, e, display, full);
    }

    private static void install(AuroraItems.Gui g, int slot, Entry e, ItemStack display, List<String> full) {
        g.inventory.setItem(slot, display);
        g.actions.put(slot, e.left);
        if (e.right != null) {
            g.rightActions.put(slot, e.right);
        }
        if (e.shiftRight != null) {
            g.shiftRightActions.put(slot, e.shiftRight);
        }
        g.details.put(slot, full);
        g.renderedSlots.put(e.old, slot);
    }

    record Entry(int old, ItemStack icon, Consumer<Player> left, Consumer<Player> right, Consumer<Player> shiftRight) {
    }
}

