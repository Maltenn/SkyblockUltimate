package io.github.maltenn.skyblockultimate.core.dialogue;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Which skin each SkyBlock NPC wears, by name: the id of its picture on Minecraft's own skin host
 * (textures.minecraft.net), never the picture itself. Bundled as {@code npc-skins.json}, which
 * {@code tools/npc-skins/build.py} writes; a name ending in {@code @rift} is the Rift's version of
 * somebody who also lives elsewhere.
 */
public final class NpcSkins {
    /** One skin: the texture id, and whether the model has slim (3 pixel) arms. */
    public record Skin(String texture, boolean slim) {
        private static final Pattern ID = Pattern.compile("[0-9a-f]{50,64}");

        public Skin {
            if (!ID.matcher(texture).matches()) {
                throw new IllegalArgumentException("Not a skin id: " + texture);
            }
        }

        /** The address the game loads it from, as servers send it. */
        public String url() {
            return HOST + texture;
        }

        /** The skin behind a skin address, or empty when it is not one of Minecraft's own. */
        public static Optional<Skin> ofUrl(String url, boolean slim) {
            String path = url == null ? "" : url.replaceFirst("^https?://textures\\.minecraft\\.net/texture/", "");
            return ID.matcher(path).matches() ? Optional.of(new Skin(path, slim)) : Optional.empty();
        }

        @Override
        public String toString() {
            return texture + (slim ? SLIM : "");
        }

        static Skin parse(String text) {
            boolean slim = text.endsWith(SLIM);
            return new Skin(slim ? text.substring(0, text.length() - SLIM.length()) : text, slim);
        }
    }

    private static final String HOST = "https://textures.minecraft.net/texture/";
    private static final String SLIM = ":slim";
    private static final String RIFT = "@rift";
    private static final Pattern CODES = Pattern.compile("\u00a7.");
    /** "Wizard (Rift)": the chat never says the part in brackets. */
    private static final Pattern BRACKETS = Pattern.compile("\\s*\\([^)]*\\)\\s*$");
    /** Signs around a name, such as the phone of an Abiphone call; quotes and dots belong to names. */
    private static final Pattern SIGNS = Pattern.compile("^[^\\p{L}\\p{N}\"]+|[^\\p{L}\\p{N}\".!?]+$");
    /** What Hypixel puts before a name for a while, such as the elected mayor. */
    private static final Pattern TITLE = Pattern.compile("^(?:\\[lv ?\\d+\\] |special mayor |mayor |minister )");

    private final Map<String, Skin> skins;

    private NpcSkins(Map<String, Skin> skins) {
        this.skins = skins;
    }

    /** The table that ships with the mod; empty (with the stand-ins as before) if it cannot be read. */
    public static NpcSkins bundled() {
        try (InputStream in = NpcSkins.class.getResourceAsStream("/skyblockultimate/npc-skins.json")) {
            return in == null ? new NpcSkins(Map.of())
                    : parse(JsonParser.parseReader(new InputStreamReader(in, UTF_8)).getAsJsonObject());
        } catch (IOException | RuntimeException e) {
            return new NpcSkins(Map.of());
        }
    }

    static NpcSkins parse(JsonObject json) {
        Map<String, Skin> skins = new HashMap<>();
        for (var entry : json.getAsJsonObject("npcs").entrySet()) {
            boolean rift = entry.getKey().endsWith(RIFT);
            String name = rift ? entry.getKey().substring(0, entry.getKey().length() - RIFT.length()) : entry.getKey();
            skins.put(key(name, rift), Skin.parse(entry.getValue().getAsString()));
        }
        return new NpcSkins(Map.copyOf(skins));
    }

    /** How many NPCs it knows. */
    public int size() {
        return skins.size();
    }

    /** The skin of the NPC the chat calls {@code speaker}, on this island. */
    public Optional<Skin> find(String speaker, boolean rift) {
        return find(skins, speaker, rift);
    }

    static Optional<Skin> find(Map<String, Skin> skins, String speaker, boolean rift) {
        String name = fold(speaker);
        Optional<Skin> found = exact(skins, name, rift);
        String untitled = TITLE.matcher(name).replaceFirst("");
        return found.isPresent() || untitled.equals(name) ? found : exact(skins, untitled, rift);
    }

    private static Optional<Skin> exact(Map<String, Skin> skins, String name, boolean rift) {
        // The island's own version first, then the only one there is.
        Skin skin = skins.get(rift ? name + RIFT : name);
        return Optional.ofNullable(skin != null ? skin : skins.get(rift ? name : name + RIFT));
    }

    static String key(String name, boolean rift) {
        return fold(name) + (rift ? RIFT : "");
    }

    /** A name as it is compared: no colours, signs, brackets or case, and one kind of apostrophe. */
    static String fold(String name) {
        String plain = CODES.matcher(name).replaceAll("").replace('\u2019', '\'')
                .replaceAll("\\p{Zs}+", " ").strip();
        String unbracketed = BRACKETS.matcher(plain).replaceFirst("");
        plain = unbracketed.isEmpty() ? plain : unbracketed;
        String level = plain.startsWith("[") ? plain : SIGNS.matcher(plain).replaceAll("");
        return level.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
