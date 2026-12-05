
package ru.aurora.items;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.HeadTexture;
import ru.aurora.items.StructureRules;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.Text;

final class MenuTheme {
    final AuroraItems plugin;
    final Map<String, String> textures = new HashMap<String, String>();
    final Map<String, PlayerProfile> profiles = new HashMap<String, PlayerProfile>();

    MenuTheme(AuroraItems plugin) throws Exception {
        this.plugin = plugin;
        MenuTheme.validate((ConfigurationSection)plugin.getConfig());
        YamlConfiguration y = new YamlConfiguration();
        try (InputStream in = Objects.requireNonNull(plugin.getResource("menu-heads.yml"));
             InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8);){
            y.load((Reader)reader);
        }
        for (String key : y.getKeys(false)) {
            this.textures.put(key, HeadTexture.normalize(y.getString(key)));
        }
    }

    static void validate(ConfigurationSection settings) {
        String path;
        for (String path2 : List.of("interface.heads", "interface.sounds.enabled", "cooldown.actionbar")) {
            if (!settings.contains(path2) || settings.get(path2) instanceof Boolean) continue;
            throw new IllegalArgumentException(path2 + " \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c true/false");
        }
        if (settings.contains("interface.sounds.volume") && !(settings.get("interface.sounds.volume") instanceof Number)) {
            throw new IllegalArgumentException("interface.sounds.volume \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0447\u0438\u0441\u043b\u043e\u043c");
        }
        double volume = settings.getDouble("interface.sounds.volume", 0.35);
        if (!Double.isFinite(volume) || volume < 0.0 || volume > 1.0) {
            throw new IllegalArgumentException("\u0413\u0440\u043e\u043c\u043a\u043e\u0441\u0442\u044c \u0438\u043d\u0442\u0435\u0440\u0444\u0435\u0439\u0441\u0430: 0..1");
        }
        for (String role : List.of("open", "click", "back", "success", "error", "delete")) {
            path = "interface.sounds." + role;
            if (!settings.contains(path)) continue;
            Sound.valueOf((String)settings.getString(path));
        }
        for (String role : List.of("back", "next", "help", "event", "actions")) {
            path = "interface.textures." + role;
            if (!settings.contains(path)) continue;
            HeadTexture.normalize(settings.getString(path));
        }
        StructureRules.read(settings);
        TemporaryStructures.TerrainMode.valueOf(settings.getString("structures.terrain-mode", "KEEP"));
        TemporaryStructures.EntityMode.valueOf(settings.getString("structures.entity-mode", "PUSH_INSIDE"));
    }

    String role(Material material, String title) {
        String t = ChatColor.stripColor((String)Text.format(title)).toLowerCase(Locale.ROOT);
        if (material == Material.ARROW) {
            if (t.contains("\u0441\u043b\u0435\u0434") || t.contains("\u0434\u0430\u043b\u044c\u0448\u0435") || t.contains("\u0432\u043f\u0435\u0440\u0451\u0434") || t.contains("\u043f\u043e\u0437\u0436\u0435")) {
                return "next";
            }
            if (t.contains("\u043d\u0430\u0437\u0430\u0434") || t.startsWith("\u043a ") || t.contains("\u043f\u0440\u0435\u0434\u044b\u0434\u0443\u0449") || t.contains("\u0440\u0430\u043d\u044c\u0448\u0435")) {
                return "back";
            }
        }
        if ((material == Material.BOOK || material == Material.KNOWLEDGE_BOOK) && (t.contains("\u043f\u043e\u043c\u043e\u0449") || t.contains("\u0441\u043f\u0440\u0430\u0432") || t.contains("\u043f\u0435\u0440\u0435\u043c\u0435\u043d\u043d") || t.contains("\u043a\u0430\u0442\u0430\u043b\u043e\u0433 \u043a\u043b\u0430\u0441\u0441\u043e\u0432"))) {
            return "help";
        }
        return null;
    }

    ItemStack decorate(ItemStack original, Material material, String title) {
        if (!this.plugin.getConfig().getBoolean("interface.heads", true)) {
            return original;
        }
        String role = this.role(material, title);
        if (role == null) {
            return original;
        }
        try {
            String texture = HeadTexture.normalize(this.plugin.getConfig().getString("interface.textures." + role, this.textures.get(role)));
            PlayerProfile profile = this.profiles.computeIfAbsent(texture, key -> {
                PlayerProfile p = Bukkit.createPlayerProfile((UUID)UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)), (String)"AuroraUI");
                PlayerTextures skin = p.getTextures();
                skin.setSkin(HeadTexture.url(key));
                p.setTextures(skin);
                return p;
            });
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta)head.getItemMeta();
            meta.setOwnerProfile(profile);
            meta.setDisplayName(original.getItemMeta().getDisplayName());
            meta.setLore(original.getItemMeta().getLore());
            head.setItemMeta((ItemMeta)meta);
            return head;
        }
        catch (RuntimeException ex) {
            return original;
        }
    }

    void sound(Player player, String type) {
        if (!this.plugin.getConfig().getBoolean("interface.sounds.enabled", true)) {
            return;
        }
        String fallback = switch (type) {
            case "error" -> "BLOCK_NOTE_BLOCK_BASS";
            case "success" -> "ENTITY_EXPERIENCE_ORB_PICKUP";
            case "delete" -> "BLOCK_NOTE_BLOCK_PLING";
            default -> "UI_BUTTON_CLICK";
        };
        try {
            Sound sound = Sound.valueOf((String)this.plugin.getConfig().getString("interface.sounds." + type, fallback));
            double volume = this.plugin.getConfig().getDouble("interface.sounds.volume", 0.35);
            if (!Double.isFinite(volume)) {
                volume = 0.35;
            }
            player.playSound(player.getLocation(), sound, (float)Math.max(0.0, Math.min(1.0, volume)), type.equals("back") ? 0.8f : (type.equals("success") ? 1.4f : 1.0f));
        }
        catch (IllegalArgumentException ex) {
            this.plugin.getLogger().fine("Unknown menu sound: " + type);
        }
    }
}

