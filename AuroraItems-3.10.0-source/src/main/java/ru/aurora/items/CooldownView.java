
package ru.aurora.items;

import java.util.HashSet;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.RuntimeFeatures;
import ru.aurora.items.WorkshopOptions;

final class CooldownView {
    CooldownView() {
    }

    static boolean actionbar(AuroraItems plugin) {
        return plugin.getConfig().getBoolean("cooldown.actionbar", true);
    }

    static void show(AuroraItems plugin, Player player, String id, long deadline) {
        Extras extra = plugin.extras(id);
        AuroraItems.ItemDef def = plugin.definitions().get(id);
        if (extra == null || def == null || !extra.workshop.visualCooldown) {
            return;
        }
        long remaining = deadline - System.currentTimeMillis();
        if (remaining <= 0L) {
            return;
        }
        int ticks = (int)Math.min(2.147483647E9, Math.ceil((double)remaining / 50.0));
        try {
            if (ticks > player.getCooldown(def.material)) {
                player.setCooldown(def.material, ticks);
            }
        }
        catch (RuntimeException ex) {
            plugin.getLogger().fine("Cooldown visual unavailable: " + ex.getClass().getSimpleName());
        }
    }

    static void restore(AuroraItems plugin, Player player, RuntimeFeatures runtime) {
        HashSet<String> seen = new HashSet<String>();
        for (ItemStack item : player.getInventory().getContents()) {
            Extras extra;
            String id = plugin.idOf(item);
            if (id == null || !seen.add(id) || (extra = plugin.extras(id)) == null) continue;
            long until = runtime.cooldowns.getOrDefault(CooldownView.itemKey(player, id), 0L);
            for (WorkshopOptions.Rule rule : extra.workshop.rules) {
                if (rule.passive()) continue;
                String key = String.valueOf(player.getUniqueId()) + "|" + (rule.group.isEmpty() ? id + "|" + (String)(rule.legacyTrigger.isEmpty() ? "rule-" + rule.id : rule.legacyTrigger) : "group-" + rule.group);
                until = Math.max(until, runtime.cooldowns.getOrDefault(key, 0L));
            }
            for (Extras.Trigger trigger : Extras.Trigger.values()) {
                until = Math.max(until, runtime.cooldowns.getOrDefault(String.valueOf(player.getUniqueId()) + "|" + id + "|" + trigger.name(), 0L));
            }
            CooldownView.show(plugin, player, id, until);
        }
    }

    static String itemKey(Player player, String id) {
        return String.valueOf(player.getUniqueId()) + "|" + id + "|item-cooldown";
    }
}

