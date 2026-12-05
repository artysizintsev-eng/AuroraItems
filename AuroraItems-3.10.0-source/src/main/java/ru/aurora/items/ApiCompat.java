
package ru.aurora.items;

import java.util.Locale;
import java.util.Map;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.potion.PotionEffectType;

final class ApiCompat {
    private static final Map<String, String> EFFECTS = Map.ofEntries(Map.entry("SLOW", "SLOWNESS"), Map.entry("FAST_DIGGING", "HASTE"), Map.entry("SLOW_DIGGING", "MINING_FATIGUE"), Map.entry("INCREASE_DAMAGE", "STRENGTH"), Map.entry("HEAL", "INSTANT_HEALTH"), Map.entry("HARM", "INSTANT_DAMAGE"), Map.entry("JUMP", "JUMP_BOOST"), Map.entry("CONFUSION", "NAUSEA"), Map.entry("DAMAGE_RESISTANCE", "RESISTANCE"));

    private ApiCompat() {
    }

    private static String name(String text) {
        return text.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
    }

    static PotionEffectType effect(String text) {
        String n = ApiCompat.name(text);
        return PotionEffectType.getByName((String)EFFECTS.getOrDefault(n, n));
    }

    static String particleName(String text) {
        return switch (ApiCompat.name(text)) {
            case "EXPLOSION_NORMAL" -> "POOF";
            case "EXPLOSION_LARGE" -> "EXPLOSION";
            case "EXPLOSION_HUGE" -> "EXPLOSION_EMITTER";
            case "FIREWORKS_SPARK" -> "FIREWORK";
            case "WATER_BUBBLE" -> "BUBBLE";
            case "WATER_SPLASH" -> "SPLASH";
            case "WATER_WAKE" -> "FISHING";
            case "SUSPENDED", "SUSPENDED_DEPTH" -> "UNDERWATER";
            case "CRIT_MAGIC" -> "ENCHANTED_HIT";
            case "SMOKE_NORMAL" -> "SMOKE";
            case "SMOKE_LARGE" -> "LARGE_SMOKE";
            case "SPELL" -> "EFFECT";
            case "SPELL_INSTANT" -> "INSTANT_EFFECT";
            case "SPELL_MOB", "SPELL_MOB_AMBIENT" -> "ENTITY_EFFECT";
            case "SPELL_WITCH" -> "WITCH";
            case "DRIP_WATER" -> "DRIPPING_WATER";
            case "DRIP_LAVA" -> "DRIPPING_LAVA";
            case "VILLAGER_ANGRY" -> "ANGRY_VILLAGER";
            case "VILLAGER_HAPPY" -> "HAPPY_VILLAGER";
            case "TOWN_AURA" -> "MYCELIUM";
            case "ENCHANTMENT_TABLE" -> "ENCHANT";
            case "REDSTONE" -> "DUST";
            case "SNOWBALL", "SNOW_SHOVEL" -> "ITEM_SNOWBALL";
            case "SLIME" -> "ITEM_SLIME";
            case "ITEM_CRACK" -> "ITEM";
            case "BLOCK_CRACK", "BLOCK_DUST" -> "BLOCK";
            case "WATER_DROP" -> "RAIN";
            case "MOB_APPEARANCE" -> "ELDER_GUARDIAN";
            case "TOTEM" -> "TOTEM_OF_UNDYING";
            default -> ApiCompat.name(text);
        };
    }

    static Particle particle(String text) {
        return Particle.valueOf((String)ApiCompat.particleName(text));
    }

    static Attribute attribute(String text) {
        String n = ApiCompat.name(text);
        return Attribute.valueOf((String)(n.equals("HORSE_JUMP_STRENGTH") ? "GENERIC_JUMP_STRENGTH" : n));
    }

    static ItemFlag flag(String text) {
        String n = ApiCompat.name(text);
        return ItemFlag.valueOf((String)(n.equals("HIDE_POTION_EFFECTS") ? "HIDE_ADDITIONAL_TOOLTIP" : n));
    }

    static EntityType entityType(String text) {
        String n = switch (ApiCompat.name(text)) {
            case "DROPPED_ITEM" -> "ITEM";
            case "LEASH_HITCH" -> "LEASH_KNOT";
            case "ENDER_SIGNAL" -> "EYE_OF_ENDER";
            case "SPLASH_POTION" -> "POTION";
            case "THROWN_EXP_BOTTLE" -> "EXPERIENCE_BOTTLE";
            case "PRIMED_TNT" -> "TNT";
            case "FIREWORK" -> "FIREWORK_ROCKET";
            case "MINECART_COMMAND" -> "COMMAND_BLOCK_MINECART";
            case "MINECART_CHEST" -> "CHEST_MINECART";
            case "MINECART_FURNACE" -> "FURNACE_MINECART";
            case "MINECART_TNT" -> "TNT_MINECART";
            case "MINECART_HOPPER" -> "HOPPER_MINECART";
            case "MINECART_MOB_SPAWNER" -> "SPAWNER_MINECART";
            case "MUSHROOM_COW" -> "MOOSHROOM";
            case "SNOWMAN" -> "SNOW_GOLEM";
            case "ENDER_CRYSTAL" -> "END_CRYSTAL";
            case "FISHING_HOOK" -> "FISHING_BOBBER";
            case "LIGHTNING" -> "LIGHTNING_BOLT";
            default -> ApiCompat.name(text);
        };
        return EntityType.valueOf((String)n);
    }
}

