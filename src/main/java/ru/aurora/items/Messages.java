
package ru.aurora.items;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Text;
import ru.aurora.items.UserMessageException;

final class Messages {
    private final AuroraItems plugin;
    private final YamlConfiguration defaults;
    private volatile YamlConfiguration config;
    private final Map<UUID, Long> visibleBars = new HashMap<UUID, Long>();

    Messages(AuroraItems plugin) throws Exception {
        this.plugin = plugin;
        this.defaults = new YamlConfiguration();
        try (InputStream in = Objects.requireNonNull(plugin.getResource("messages.yml"));
             InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8);){
            this.defaults.load((Reader)reader);
        }
        if (!new File(plugin.getDataFolder(), "messages.yml").exists()) {
            plugin.saveResource("messages.yml", false);
        }
        this.reload();
    }

    void reload() throws Exception {
        YamlConfiguration candidate = new YamlConfiguration();
        candidate.load(new File(this.plugin.getDataFolder(), "messages.yml"));
        this.validate(candidate);
        this.config = candidate;
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : this.visibleBars.entrySet()) {
            Player p = Bukkit.getPlayer((UUID)entry.getKey());
            if (p == null || now - entry.getValue() >= 4000L) continue;
            p.spigot().sendMessage(ChatMessageType.ACTION_BAR, (BaseComponent)new TextComponent(""));
        }
        this.visibleBars.clear();
    }

    private void validate(YamlConfiguration y) {
        for (String key : List.of("enabled", "chat-enabled", "actionbar-enabled")) {
            if (!y.contains(key) || y.get(key) instanceof Boolean) continue;
            throw new IllegalArgumentException(key + " must be true or false");
        }
        if (y.contains("prefix") && !(y.get("prefix") instanceof String)) {
            throw new IllegalArgumentException("prefix must be text");
        }
        if (y.contains("messages") && !y.isConfigurationSection("messages")) {
            throw new IllegalArgumentException("messages must be a section");
        }
        ConfigurationSection section = y.getConfigurationSection("messages");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            Object text;
            ConfigurationSection node = section.getConfigurationSection(key);
            if (node == null) {
                throw new IllegalArgumentException("messages." + key + " must be a section");
            }
            for (String flag : List.of("enabled", "prefix")) {
                if (!node.contains(flag) || node.get(flag) instanceof Boolean) continue;
                throw new IllegalArgumentException("messages." + key + "." + flag + " must be true or false");
            }
            if (!node.contains("text") || (text = node.get("text")) instanceof String) continue;
            if (text instanceof List) {
                List list = (List)text;
                if (list.stream().allMatch(String.class::isInstance)) continue;
            }
            throw new IllegalArgumentException("messages." + key + ".text must be text or a list of lines");
        }
    }

    boolean enabled(String key, boolean actionbar) {
        YamlConfiguration c = this.config;
        return c.getBoolean("enabled", true) && c.getBoolean(actionbar ? "actionbar-enabled" : "chat-enabled", true) && c.getBoolean("messages." + key + ".enabled", this.defaults.getBoolean("messages." + key + ".enabled", true));
    }

    private String template(String key) {
        Object value;
        String path = "messages." + key + ".text";
        Object object = value = this.config.contains(path) ? this.config.get(path) : this.defaults.get(path);
        if (value instanceof List) {
            List list = (List)value;
            return String.join((CharSequence)"\n", list.stream().map(Object::toString).toList());
        }
        return value == null ? "" : value.toString();
    }

    static String substitute(String text, Object ... args) {
        HashMap<String, String> values = new HashMap<>();
        int i = 0;
        while (i + 1 < args.length) {
            values.put("{" + String.valueOf(args[i]) + "}", Objects.toString(args[i + 1], ""));
            i += 2;
        }
        Matcher matcher = Pattern.compile("\\{[a-zA-Z0-9_-]+\\}").matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(values.getOrDefault(matcher.group(), matcher.group())));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    String part(String key, Object ... args) {
        if (!this.enabled(key, true)) {
            return "";
        }
        String text = this.template(key);
        return text.isEmpty() ? "" : Text.format(Messages.substitute(text, args));
    }

    boolean send(CommandSender sender, Request request) {
        return this.send(sender, request, false);
    }

    boolean literal(CommandSender sender, Request request) {
        return this.send(sender, request, true);
    }

    private boolean send(CommandSender sender, Request r, boolean literalArguments) {
        String rendered;
        if (!this.enabled(r.key(), false)) {
            return false;
        }
        String text = this.template(r.key());
        if (text.isEmpty()) {
            return false;
        }
        String prefix = this.config.getBoolean("messages." + r.key() + ".prefix", true) ? this.config.getString("prefix", this.defaults.getString("prefix", "")) : "";
        String string = rendered = literalArguments ? Messages.substitute(Text.format(prefix + text), r.arguments()) : Text.format(Messages.substitute(prefix + text, r.arguments()));
        if (rendered.isBlank()) {
            return false;
        }
        sender.sendMessage(rendered.split("\n", -1));
        return true;
    }

    void bar(Player player, String key, Object ... args) {
        if (!this.enabled(key, true)) {
            return;
        }
        String text = this.template(key);
        if (text.isEmpty()) {
            return;
        }
        String prefix = this.config.getBoolean("messages." + key + ".prefix", false) ? this.config.getString("prefix", "") : "";
        String rendered = Text.format(Messages.substitute(prefix + text, args));
        if (rendered.isBlank()) {
            return;
        }
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, (BaseComponent)new TextComponent(rendered.replace('\n', ' ')));
        this.visibleBars.put(player.getUniqueId(), System.currentTimeMillis());
    }

    void error(CommandSender sender, IllegalArgumentException error, boolean retry) {
        Request request;
        if (error instanceof UserMessageException userMessage) {
            request = userMessage.request;
        } else {
            request = new Request("error-generic",
                    new Object[]{"reason", Objects.toString(error.getMessage(), "Invalid input")});
        }
        if (this.send(sender, request) && retry) {
            this.send(sender, new Request("retry-input", new Object[0]));
        }
    }

    void forget(UUID player) {
        this.visibleBars.remove(player);
    }

    record Request(String key, Object[] arguments) {
    }
}

