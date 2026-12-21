package io.github.maltenn.skyblockultimate.core.item;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Head textures of items the game has shown this session, by icon id ({@code PET:GUARDIAN}). Hypixel's
 * item list has one plain head for every pet, so the picture comes from the pet itself. Client thread only.
 */
public final class SeenSkins {
    static final int LIMIT = 512;

    private final Map<String, String> skins = new LinkedHashMap<>();
    private int revision;

    /** Remembers the first texture seen for {@code iconId}: animated skins send a new one every few ticks. */
    public void put(String iconId, String texture) {
        Objects.requireNonNull(iconId, "iconId");
        if (texture.isEmpty() || skins.putIfAbsent(iconId, texture) != null) {
            return;
        }
        if (skins.size() > LIMIT) {
            skins.remove(skins.keySet().iterator().next());
        }
        revision++;
    }

    /** The base64 {@code textures} value for the icon, if the item has been seen. */
    public Optional<String> skin(String iconId) {
        return Optional.ofNullable(skins.get(iconId));
    }

    /** Changes whenever a texture is added, so built icons can be dropped. */
    public int revision() {
        return revision;
    }
}
