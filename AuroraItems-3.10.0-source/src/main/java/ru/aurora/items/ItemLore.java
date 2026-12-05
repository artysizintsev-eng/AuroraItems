
package ru.aurora.items;

import com.google.gson.Gson;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.aurora.items.CombatTalent;
import ru.aurora.items.Extras;
import ru.aurora.items.WorkshopOptions;

final class ItemLore {
    ItemLore() {
    }

    static String number(double d) {
        return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
    }

    static Map<String, String> variables(String id, String material, Extras e) {
        HashMap<String, String> v = new HashMap<String, String>();
        v.put("id", id);
        v.put("material", material);
        v.put("combat.effect.level", "" + e.combat.level);
        v.put("combat.effect.duration", ItemLore.number((double)e.combat.durationTicks / 20.0));
        v.put("combat.effect.cooldown", ItemLore.number(e.combat.cooldown));
        v.put("combat.damage.percent", ItemLore.number((e.combat.multiplier - 1.0) * 100.0));
        for (CombatTalent t : CombatTalent.values()) {
            CombatTalent.Settings s = e.combat.skills.get((Object)t);
            String p = "combat." + t.name().toLowerCase(Locale.ROOT) + ".";
            v.put(p + "amount", ItemLore.number(s.amount));
            v.put(p + "secondary", ItemLore.number(s.secondary));
            v.put(p + "cooldown", ItemLore.number(s.cooldown));
        }
        for (WorkshopOptions.Rule r : e.workshop.rules) {
            String p = "rule." + r.id + ".";
            v.put(p + "name", r.name);
            v.put(p + "cooldown", ItemLore.number(r.cooldown));
            v.put(p + "charges", "" + r.charges);
            v.put(p + "regeneration", ItemLore.number(r.regeneration));
            v.put(p + "levels", "" + r.levels);
            for (int i = 0; i < r.actions.size(); ++i) {
                v.put(p + "action." + (i + 1), r.actions.get((int)i).value);
            }
        }
        return v;
    }

    static String render(String source, Map<String, String> vars) {
        Matcher m = Pattern.compile("\\{([a-zA-Z0-9_.-]+)\\}").matcher(source);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(b, Matcher.quoteReplacement(vars.getOrDefault(m.group(1), m.group())));
        }
        m.appendTail(b);
        return b.toString();
    }

    static List<String> generated(Extras e) {
        ArrayList<String> l = new ArrayList<String>();
        if (e.combat.effectEnabled) {
            l.add("&b\u042d\u0444\u0444\u0435\u043a\u0442: &f" + e.combat.effect + " {combat.effect.level} &7\u043d\u0430 {combat.effect.duration} \u0441. \u2022 \u041a\u0414 {combat.effect.cooldown} \u0441.");
        }
        if (e.combat.damageEnabled) {
            l.add("&b\u041c\u043e\u043a\u0440\u0430\u044f \u0446\u0435\u043b\u044c: &f+{combat.damage.percent}% \u0443\u0440\u043e\u043d\u0430");
        }
        for (CombatTalent t : CombatTalent.values()) {
            if (!e.combat.skills.get((Object)((Object)t)).enabled) continue;
            String p = "{combat." + t.name().toLowerCase(Locale.ROOT) + ".";
            l.add("&b" + t.label + " &7\u2022 " + p + "amount}" + (t == CombatTalent.EXECUTE ? "% \u2022 \u043f\u043e\u0440\u043e\u0433 " + p + "secondary}%" : " \u2022 \u041a\u0414 " + p + "cooldown} \u0441."));
        }
        for (WorkshopOptions.Rule r : e.workshop.rules) {
            if (!r.enabled) continue;
            l.add("&b{rule." + r.id + ".name} &7\u2022 " + r.event.label + " \u2022 \u041a\u0414 {rule." + r.id + ".cooldown} \u0441.");
        }
        return l;
    }

    static Object canonical(Object o) {
        if (o instanceof Map) {
            Map m = (Map)o;
            TreeMap r = new TreeMap();
            m.forEach((k, v) -> r.put(k.toString(), ItemLore.canonical(v)));
            return r;
        }
        if (o instanceof List) {
            List a = (List)o;
            return a.stream().map(ItemLore::canonical).toList();
        }
        return o;
    }

    static String fingerprint(YamlConfiguration y) {
        TreeMap v = new TreeMap();
        y.getValues(true).forEach((k, x) -> {
            if (!(x instanceof ConfigurationSection)) {
                v.put(k, ItemLore.canonical(x));
            }
        });
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(new Gson().toJson(v).getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}

