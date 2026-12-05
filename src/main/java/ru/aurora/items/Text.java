
package ru.aurora.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

final class Text {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('\u00a7').hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private static final String[] COLORS = new String[]{"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"};

    Text() {
    }

    static String format(String input) {
        return LEGACY.serialize((Component)MINI.deserialize(Text.legacyTags(input == null ? "" : input)));
    }

    static String legacyTags(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); ++i) {
            char c = text.charAt(i);
            if ((c == '&' || c == '\u00a7') && i + 1 < text.length()) {
                int color;
                char n = Character.toLowerCase(text.charAt(i + 1));
                if (n == '#' && i + 8 <= text.length() && text.substring(i + 2, i + 8).matches("[0-9a-fA-F]{6}")) {
                    out.append("<reset><#").append(text, i + 2, i + 8).append('>');
                    i += 7;
                    continue;
                }
                if (n == 'x' && i + 14 <= text.length()) {
                    StringBuilder hex = new StringBuilder();
                    for (int k = i + 2; k < i + 14 && (text.charAt(k) == '&' || text.charAt(k) == '\u00a7') && Character.digit(text.charAt(k + 1), 16) >= 0; k += 2) {
                        hex.append(text.charAt(k + 1));
                    }
                    if (hex.length() == 6) {
                        out.append("<reset><#").append((CharSequence)hex).append('>');
                        i += 13;
                        continue;
                    }
                }
                if ((color = "0123456789abcdef".indexOf(n)) >= 0) {
                    out.append("<reset><").append(COLORS[color]).append('>');
                    ++i;
                    continue;
                }
                String tag = switch (n) {
                    case 'k' -> "obfuscated";
                    case 'l' -> "bold";
                    case 'm' -> "strikethrough";
                    case 'n' -> "underlined";
                    case 'o' -> "italic";
                    case 'r' -> "reset";
                    default -> null;
                };
                if (tag != null) {
                    out.append('<').append(tag).append('>');
                    ++i;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }
}

