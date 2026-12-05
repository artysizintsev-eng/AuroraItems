
package ru.aurora.items;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.Text;
import ru.aurora.items.WorkshopFeatures;
import ru.aurora.items.WorkshopOptions;

final class ListenerActionExecutor {
    ListenerActionExecutor() {
    }

    static boolean execute(WorkshopFeatures f, WorkshopFeatures.Context c, WorkshopOptions.Rule r, WorkshopOptions.Action a, LivingEntity target, String value) {
        String[] v = value.trim().split("\\s+");
        switch (a.kind) {
            case MESSAGE_ALL: {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    AuroraItems.tell((CommandSender)p, value);
                }
                return !Bukkit.getOnlinePlayers().isEmpty();
            }
            case ACTIONBAR_ALL: {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.spigot().sendMessage(ChatMessageType.ACTION_BAR, (BaseComponent)new TextComponent(Text.format(value)));
                }
                return !Bukkit.getOnlinePlayers().isEmpty();
            }
            case TITLE_ALL: {
                String[] fields = a.value.split("\\|", -1);
                if (fields.length != 5) {
                    return false;
                }
                Map<String, String> vars = ActionVariables.values(f, c, r, (LivingEntity)(r.target == WorkshopOptions.Target.SELF ? c.owner() : c.target()));
                String title = Text.format(ActionVariables.render(fields[0], vars));
                String sub = Text.format(ActionVariables.render(fields[1], vars));
                int in = Extras.integer(ActionVariables.render(fields[2], vars), 0, 1200);
                int stay = Extras.integer(ActionVariables.render(fields[3], vars), 0, 1200);
                int out = Extras.integer(ActionVariables.render(fields[4], vars), 0, 1200);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle(title, sub, in, stay, out);
                }
                return !Bukkit.getOnlinePlayers().isEmpty();
            }
            case SOUND_ALL: {
                Extras.validate(Extras.Kind.SOUND, value);
                Sound sound = Sound.valueOf((String)v[0].toUpperCase(Locale.ROOT));
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.playSound(p.getLocation(), sound, Float.parseFloat(v[1].replace(',', '.')), Float.parseFloat(v[2].replace(',', '.')));
                }
                return !Bukkit.getOnlinePlayers().isEmpty();
            }
            case FIRE: {
                if (target.isDead()) {
                    return false;
                }
                int ticks = (int)Math.ceil(Extras.decimal(value, 0.05, 60.0) * 20.0);
                EntityCombustEvent e = new EntityCombustEvent((Entity)target, (int)Math.ceil((double)ticks / 20.0));
                Bukkit.getPluginManager().callEvent((Event)e);
                if (e.isCancelled() || !Float.isFinite(e.getDuration()) || e.getDuration() <= 0.0f) {
                    return false;
                }
                target.setFireTicks((int)Math.min(1200.0, Math.ceil((double)e.getDuration() * 20.0)));
                return true;
            }
            case FREEZE: {
                if (target.isDead()) {
                    return false;
                }
                int ticks = Extras.integer(value, 0, 600);
                if (target.getFreezeTicks() == ticks) {
                    return false;
                }
                target.setFreezeTicks(ticks);
                return true;
            }
            case EXTINGUISH: {
                if (target.getFireTicks() <= 0) {
                    return false;
                }
                target.setFireTicks(0);
                return true;
            }
            case CLEAR_EFFECTS: 
            case REMOVE_EFFECT: {
                ArrayList<PotionEffect> effects = new ArrayList<>(target.getActivePotionEffects());
                PotionEffectType wanted = a.kind == WorkshopOptions.Kind.REMOVE_EFFECT ? ApiCompat.effect(value.toUpperCase(Locale.ROOT)) : null;
                boolean changed = false;
                for (PotionEffect effect : effects) {
                    if ((wanted != null || a.kind != WorkshopOptions.Kind.CLEAR_EFFECTS) && !effect.getType().equals(wanted)) continue;
                    target.removePotionEffect(effect.getType());
                    changed |= !target.hasPotionEffect(effect.getType());
                }
                return changed;
            }
            case LIGHTNING_EFFECT: {
                target.getWorld().strikeLightningEffect(target.getLocation());
                return true;
            }
        }
        if (!(target instanceof Player)) {
            return false;
        }
        Player p = (Player)target;
        switch (a.kind) {
            case FOOD: {
                int n = Extras.integer(value, 0, 20);
                if (p.getFoodLevel() == n) {
                    return false;
                }
                p.setFoodLevel(n);
                if (p.getSaturation() > (float)n) {
                    p.setSaturation((float)n);
                }
                return true;
            }
            case SATURATION: {
                float n = (float)Math.min(Extras.decimal(value, 0.0, 20.0), (double)p.getFoodLevel());
                if (p.getSaturation() == n) {
                    return false;
                }
                p.setSaturation(n);
                return true;
            }
            case EXPERIENCE: {
                p.giveExp(Extras.integer(value, 1, 100000));
                return true;
            }
            case LEVEL: {
                int n = Extras.integer(value, 1, 1000);
                if (p.getLevel() > Integer.MAX_VALUE - n) {
                    return false;
                }
                p.giveExpLevels(n);
                return true;
            }
            case REPAIR: {
                Damageable meta;
                ItemMeta sub;
                ItemStack item = p.getInventory().getItemInMainHand();
                if (item == null || !((sub = item.getItemMeta()) instanceof Damageable) || (meta = (Damageable)sub).getDamage() <= 0) {
                    return false;
                }
                ItemStack repaired = item.clone();
                meta = (Damageable)repaired.getItemMeta();
                meta.setDamage(0);
                repaired.setItemMeta((ItemMeta)meta);
                p.getInventory().setItemInMainHand(repaired);
                return true;
            }
            case CLOSE_INVENTORY: {
                p.closeInventory();
                return true;
            }
            case STOP_SOUND: {
                p.stopSound(Sound.valueOf((String)value.toUpperCase(Locale.ROOT)));
                return true;
            }
            case GIVE_ITEM: {
                if (v.length != 2) {
                    throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: DIAMOND 1");
                }
                Material material = Material.matchMaterial((String)v[0]);
                if (material == null || !material.isItem() || material.isAir()) {
                    throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u043f\u0440\u0435\u0434\u043c\u0435\u0442");
                }
                int count = Extras.integer(v[1], 1, Math.min(64, material.getMaxStackSize()));
                ItemStack item = new ItemStack(material, count);
                for (ItemStack overflow : p.getInventory().addItem(new ItemStack[]{item}).values()) {
                    f.runtime.pending.computeIfAbsent(p.getUniqueId(), k -> new ArrayList()).add(overflow);
                    f.runtime.dirty = true;
                }
                return true;
            }
        }
        return false;
    }
}

