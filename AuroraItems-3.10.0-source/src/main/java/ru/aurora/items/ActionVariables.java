
package ru.aurora.items;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.Text;
import ru.aurora.items.WorkshopFeatures;
import ru.aurora.items.WorkshopOptions;

final class ActionVariables {
    private static final Pattern TOKENS;
    static final Map<String, String> HELP;

    ActionVariables() {
    }

    static void validate(String template) {
        Matcher m = TOKENS.matcher(template);
        while (m.find()) {
            if (m.group(1) == null || HELP.containsKey(m.group(1))) continue;
            throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u0430\u044f \u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d\u0430\u044f: " + m.group());
        }
    }

    static String render(String template, Map<String, String> values) {
        Matcher m = TOKENS.matcher(template);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String key = m.group(1) != null ? m.group(1) : (m.group(2) != null ? "%" + m.group(2) + "%" : m.group(3).toUpperCase(Locale.ROOT));
            String value = values.get(key);
            m.appendReplacement(out, Matcher.quoteReplacement(value == null ? m.group() : value.replace('\n', ' ').replace('\r', ' ')));
        }
        return m.appendTail(out).toString();
    }

    static String sample(String template) {
        ActionVariables.validate(template);
        HashMap<String, String> map = new HashMap<String, String>();
        for (String k : HELP.keySet()) {
            map.put(k, "1");
        }
        map.put("PLAYER", "Steve");
        map.put("ITEM_ID", "cage");
        map.put("ITEM_MATERIAL", "STONE");
        map.put("WORLD", "world");
        map.put("TARGET", "Alex");
        return ActionVariables.render(template, map);
    }

    static String n(double n) {
        return BigDecimal.valueOf(n).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    static Map<String, String> values(WorkshopFeatures features, WorkshopFeatures.Context c, WorkshopOptions.Rule r, LivingEntity target) {
        Player p = c.owner();
        LivingEntity t = target == null ? p : target;
        Location l = p.getLocation();
        Location tl = t.getLocation();
        HashMap<String, String> v = new HashMap<String, String>();
        v.put("PLAYER", p.getName());
        v.put("UUID", p.getUniqueId().toString());
        v.put("PLAYER_UUID", (String)v.get("UUID"));
        v.put("WORLD", p.getWorld().getName());
        v.put("X", ActionVariables.n(l.getBlockX()));
        v.put("Y", ActionVariables.n(l.getBlockY()));
        v.put("Z", ActionVariables.n(l.getBlockZ()));
        v.put("YAW", ActionVariables.n(l.getYaw()));
        v.put("PITCH", ActionVariables.n(l.getPitch()));
        v.put("TARGET", t.getName());
        v.put("TARGET_UUID", t.getUniqueId().toString());
        v.put("TARGET_TYPE", t.getType().name());
        v.put("TARGET_WORLD", t.getWorld().getName());
        v.put("TARGET_X", ActionVariables.n(tl.getBlockX()));
        v.put("TARGET_Y", ActionVariables.n(tl.getBlockY()));
        v.put("TARGET_Z", ActionVariables.n(tl.getBlockZ()));
        v.put("TARGET_HEALTH", ActionVariables.n(t.getHealth()));
        v.put("HEALTH", ActionVariables.n(p.getHealth()));
        v.put("MAX_HEALTH", ActionVariables.n(WorkshopFeatures.maxHealth((LivingEntity)p)));
        v.put("HEALTH_PERCENT", ActionVariables.n(p.getHealth() / WorkshopFeatures.maxHealth((LivingEntity)p) * 100.0));
        v.put("LEVEL", ActionVariables.n(p.getLevel()));
        v.put("FOOD", ActionVariables.n(p.getFoodLevel()));
        v.put("SNEAKING", Boolean.toString(p.isSneaking()));
        v.put("SPRINTING", Boolean.toString(p.isSprinting()));
        AuroraItems.ItemDef def = features.plugin.definitions().get(c.id());
        Extras extra = features.plugin.extras(c.id());
        ItemStack item = c.item();
        v.put("ITEM_ID", c.id());
        v.put("ITEM_NAME", def == null ? c.id() : ChatColor.stripColor((String)Text.format(def.name.isBlank() ? c.id() : def.name)));
        v.put("ITEM_MATERIAL", def == null ? "AIR" : def.material.name());
        v.put("AMOUNT", ActionVariables.n(item == null ? 1.0 : (double)item.getAmount()));
        int maximum = extra == null ? 0 : extra.maxUses;
        v.put("MAX_USES", ActionVariables.n(maximum));
        v.put("USES", ActionVariables.n(item != null && item.hasItemMeta() ? (double)item.getItemMeta().getPersistentDataContainer().getOrDefault(features.runtime.usesKey, PersistentDataType.INTEGER, maximum) : (double)maximum));
        v.put("LISTENER", r.id);
        v.put("LISTENER_ID", r.id);
        v.put("LISTENER_NAME", ChatColor.stripColor((String)Text.format(r.name)));
        v.put("EVENT", c.event().name());
        v.put("RADIUS", ActionVariables.n(r.radius));
        v.put("COOLDOWN", ActionVariables.n(r.cooldown));
        v.put("ITEM_COOLDOWN", ActionVariables.n(extra == null ? 0.0 : extra.workshop.itemCooldown));
        v.put("COOLDOWN_LEFT", ActionVariables.n((double)Math.max(0L, features.runtime.cooldowns.getOrDefault(features.key(c, r), 0L) - System.currentTimeMillis()) / 1000.0));
        v.put("HAND", c.slot());
        v.put("BLOCK", c.blockType());
        Location b = c.block() == null ? l : c.block().getLocation();
        v.put("BLOCK_X", ActionVariables.n(b.getBlockX()));
        v.put("BLOCK_Y", ActionVariables.n(b.getBlockY()));
        v.put("BLOCK_Z", ActionVariables.n(b.getBlockZ()));
        v.put("DAMAGE", ActionVariables.n(c.damage() == null ? 0.0 : c.damage().getFinalDamage()));
        v.put("BIOME", l.getBlock().getBiome().name());
        v.put("TIME", ActionVariables.n(p.getWorld().getTime()));
        v.put("ONLINE", ActionVariables.n(Bukkit.getOnlinePlayers().size()));
        for (String[] pair : new String[][]{{"player", "PLAYER"}, {"uuid", "UUID"}, {"id", "ITEM_ID"}, {"target", "TARGET"}, {"target_uuid", "TARGET_UUID"}, {"world", "WORLD"}, {"x", "TARGET_X"}, {"y", "TARGET_Y"}, {"z", "TARGET_Z"}}) {
            v.put("%" + pair[0] + "%", (String)v.get(pair[1]));
        }
        return v;
    }

    static {
        String[][] entries;
        TOKENS = Pattern.compile("\\[([A-Z][A-Z0-9_]*)\\]|%([a-z_]+)%|\\{([a-z][a-z0-9_]*)\\}");
        HELP = new LinkedHashMap<String, String>();
        for (String[] e : entries = new String[][]{{"PLAYER", "\u0418\u043c\u044f \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"UUID", "UUID \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"PLAYER_UUID", "UUID \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"WORLD", "\u041c\u0438\u0440 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"X", "X \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"Y", "Y \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"Z", "Z \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"YAW", "\u041f\u043e\u0432\u043e\u0440\u043e\u0442 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"PITCH", "\u041d\u0430\u043a\u043b\u043e\u043d \u0432\u0437\u0433\u043b\u044f\u0434\u0430"}, {"TARGET", "\u0418\u043c\u044f \u0432\u044b\u0431\u0440\u0430\u043d\u043d\u043e\u0439 \u0446\u0435\u043b\u0438"}, {"TARGET_UUID", "UUID \u0446\u0435\u043b\u0438"}, {"TARGET_TYPE", "\u0422\u0438\u043f \u0446\u0435\u043b\u0438"}, {"TARGET_WORLD", "\u041c\u0438\u0440 \u0446\u0435\u043b\u0438"}, {"TARGET_X", "X \u0446\u0435\u043b\u0438"}, {"TARGET_Y", "Y \u0446\u0435\u043b\u0438"}, {"TARGET_Z", "Z \u0446\u0435\u043b\u0438"}, {"TARGET_HEALTH", "\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0446\u0435\u043b\u0438"}, {"HEALTH", "\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"MAX_HEALTH", "\u041c\u0430\u043a\u0441\u0438\u043c\u0443\u043c \u0437\u0434\u043e\u0440\u043e\u0432\u044c\u044f \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"HEALTH_PERCENT", "\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430, %"}, {"LEVEL", "\u0423\u0440\u043e\u0432\u043d\u0438 \u043e\u043f\u044b\u0442\u0430"}, {"FOOD", "\u0421\u044b\u0442\u043e\u0441\u0442\u044c"}, {"SNEAKING", "\u041a\u0440\u0430\u0434\u0443\u0449\u0438\u0439\u0441\u044f: true/false"}, {"SPRINTING", "\u0411\u0435\u0436\u0438\u0442: true/false"}, {"ITEM_ID", "ID \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 AuroraItems"}, {"ITEM_NAME", "\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 \u0431\u0435\u0437 \u0446\u0432\u0435\u0442\u0430"}, {"ITEM_MATERIAL", "\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430"}, {"AMOUNT", "\u0420\u0430\u0437\u043c\u0435\u0440 \u0441\u0442\u0430\u043a\u0430 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"USES", "\u041e\u0441\u0442\u0430\u0432\u0448\u0438\u0435\u0441\u044f \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u044f \u0434\u043e \u044d\u0442\u043e\u0433\u043e \u0437\u0430\u043f\u0443\u0441\u043a\u0430"}, {"MAX_USES", "\u041b\u0438\u043c\u0438\u0442 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0439; 0 = \u043d\u0435\u0442 \u043b\u0438\u043c\u0438\u0442\u0430"}, {"LISTENER", "ID \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f"}, {"LISTENER_ID", "ID \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f"}, {"LISTENER_NAME", "\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f"}, {"EVENT", "\u041a\u043b\u044e\u0447 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"RADIUS", "\u041d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u043d\u044b\u0439 \u0440\u0430\u0434\u0438\u0443\u0441 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f, \u0431\u043b\u043e\u043a\u043e\u0432"}, {"COOLDOWN", "\u041a\u0414 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f, \u0441\u0435\u043a\u0443\u043d\u0434"}, {"ITEM_COOLDOWN", "\u041e\u0431\u0449\u0438\u0439 \u041a\u0414 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430, \u0441\u0435\u043a\u0443\u043d\u0434"}, {"COOLDOWN_LEFT", "\u041e\u0441\u0442\u0430\u0442\u043e\u043a \u041a\u0414 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f, \u0441\u0435\u043a\u0443\u043d\u0434"}, {"HAND", "\u0421\u043b\u043e\u0442 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"BLOCK", "\u041c\u0430\u0442\u0435\u0440\u0438\u0430\u043b \u0431\u043b\u043e\u043a\u0430 \u0441\u043e\u0431\u044b\u0442\u0438\u044f; AIR \u0435\u0441\u043b\u0438 \u0435\u0433\u043e \u043d\u0435\u0442"}, {"BLOCK_X", "X \u0431\u043b\u043e\u043a\u0430 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"BLOCK_Y", "Y \u0431\u043b\u043e\u043a\u0430 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"BLOCK_Z", "Z \u0431\u043b\u043e\u043a\u0430 \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"DAMAGE", "\u041f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0451\u043d\u043d\u044b\u0439 \u0438\u0442\u043e\u0433\u043e\u0432\u044b\u0439 \u0443\u0440\u043e\u043d \u0441\u043e\u0431\u044b\u0442\u0438\u044f"}, {"BIOME", "\u0411\u0438\u043e\u043c \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430"}, {"TIME", "\u0412\u0440\u0435\u043c\u044f \u043c\u0438\u0440\u0430, \u0442\u0438\u043a\u0438"}, {"ONLINE", "\u0418\u0433\u0440\u043e\u043a\u043e\u0432 \u043e\u043d\u043b\u0430\u0439\u043d"}}) {
            HELP.put(e[0], e[1]);
        }
    }
}

