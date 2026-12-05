
package ru.aurora.items;

import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import ru.aurora.items.UserMessageException;

final class HeadTexture {
    HeadTexture() {
    }

    static String normalize(String input) {
        String value = input.trim();
        if (value.startsWith("basehead-")) {
            value = value.substring("basehead-".length());
        }
        if (value.isEmpty() || value.length() > 16000) {
            throw new UserMessageException("error-texture-required", new Object[0]);
        }
        HeadTexture.url(value);
        return value;
    }

    static URL url(String base64) {
        try {
            String json = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
            String skin = JsonParser.parseString((String)json).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
            URI uri = URI.create(skin);
            if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()) || !"textures.minecraft.net".equalsIgnoreCase(uri.getHost()) || uri.getUserInfo() != null || uri.getPort() != -1 || uri.getRawQuery() != null || uri.getRawFragment() != null || !uri.getPath().matches("/texture/[a-fA-F0-9]+")) {
                throw new IllegalArgumentException();
            }
            return new URI("https", "textures.minecraft.net", uri.getPath(), null).toURL();
        }
        catch (Exception ex) {
            throw new UserMessageException("error-invalid-head-texture", new Object[0]);
        }
    }
}

