package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Loads an NPC's skin from its id exactly as the game loads the skin of a player or a player head:
 * the game's own skin manager fetches it from Minecraft's skin host off the render thread and keeps
 * it in its own cache. We ask no other host and ship no picture.
 */
final class NpcSkinLoader {
    private NpcSkinLoader() {
    }

    /** The skin, once loaded; empty when it cannot be. Never fails and never blocks. */
    static CompletableFuture<Optional<PlayerSkin>> load(Minecraft client, NpcSkins.Skin skin) {
        try {
            // Only the skin's id names the profile: nothing here belongs to an account.
            UUID id = UUID.nameUUIDFromBytes(("sbu-skin:" + skin).getBytes(StandardCharsets.UTF_8));
            return client.getSkinManager().get(new GameProfile(id, "npc",
                    new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", textures(skin))))))
                    .exceptionally(failure -> Optional.empty());
        } catch (RuntimeException | LinkageError e) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** The "textures" value servers send with a profile: base64 JSON with the address and the arms. */
    private static String textures(NpcSkins.Skin skin) {
        JsonObject picture = new JsonObject();
        picture.addProperty("url", skin.url());
        if (skin.slim()) {
            JsonObject metadata = new JsonObject();
            metadata.addProperty("model", "slim");
            picture.add("metadata", metadata);
        }
        JsonObject byKind = new JsonObject();
        byKind.add("SKIN", picture);
        JsonObject json = new JsonObject();
        json.add("textures", byKind);
        return Base64.getEncoder().encodeToString(json.toString().getBytes(StandardCharsets.UTF_8));
    }
}
