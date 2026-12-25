package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.EntityLook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.world.LookNotes;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * While {@code /sbu record} runs, notes what named NPCs and bosses look like for the quest menus
 * (issue #95): entity type, skin id and item ids, never a picture. {@link LookNotes} keeps real players
 * out. Once a second, and nothing at all without a recording.
 */
public final class LookCapture {
    private static final int EVERY = 20;
    private static final double RANGE = 48;
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);

    private final FactQueue queue;
    private final LookNotes notes;
    private final Function<ItemStack, Optional<String>> skyblockId;
    private int ticks;
    private boolean wasOn;
    private boolean available = true;

    public LookCapture(FactQueue queue, PatternCatalog patterns, Function<ItemStack, Optional<String>> skyblockId) {
        this.queue = queue;
        this.notes = new LookNotes(patterns);
        this.skyblockId = skyblockId;
    }

    /** Called once per client tick. */
    public void tick(Minecraft client, boolean recording, boolean onSkyblock) {
        if (!recording) {
            if (wasOn) {
                notes.clear();
                wasOn = false;
            }
            return;
        }
        wasOn = true;
        if (!available || !onSkyblock || client.level == null || client.player == null || ++ticks % EVERY != 0) {
            return;
        }
        try {
            read(client).forEach(queue::offer);
        } catch (RuntimeException | LinkageError failure) {
            available = false;
            System.getLogger(LookCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Looks of NPCs and bosses are not recorded this session", failure);
        }
    }

    private List<EntityLook> read(Minecraft client) {
        var player = client.player;
        List<SeenEntity> seen = new ArrayList<>();
        Map<Integer, LivingEntity> bodies = new HashMap<>();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == player || !entity.isAlive() || !(entity instanceof LivingEntity living)
                    || entity.distanceToSqr(player) > RANGE * RANGE) {
                continue;
            }
            boolean stand = entity instanceof ArmorStand;
            if (!stand && living.isInvisible()) {
                continue;
            }
            boolean real = real(living);
            if (!real && living.isCustomNameVisible() && living.getCustomName() != null) {
                // A stand's name floats at its feet's height, as a tag does; a mob's own name is over its head.
                seen.add(new SeenEntity(living.getId(), SeenEntity.NAME_TAG, GameTexts.plain(living.getCustomName()),
                        living.getX(), stand ? living.getY() : living.getY() + living.getBbHeight(), living.getZ(),
                        living.getBbWidth(), living.getBbHeight()));
            }
            if (!stand) {
                seen.add(new SeenEntity(living.getId(), real ? SeenEntity.PLAYER : SeenEntity.MOB, null,
                        living.getX(), living.getY(), living.getZ(), living.getBbWidth(), living.getBbHeight()));
                if (!real) {
                    bodies.put(living.getId(), living);
                }
            }
        }
        return notes.note(new Facts.Entities(player.getName().getString(), player.getX(), player.getY(), player.getZ(),
                seen), id -> Optional.ofNullable(bodies.get(id)).flatMap(this::body), () -> people(client));
    }

    /**
     * Whether a person may be behind this model. Accounts have version 4 ids, nicked players version 1; the
     * models servers make for NPCs have neither. A mannequin that names an account shows that account.
     */
    private static boolean real(LivingEntity entity) {
        if (entity instanceof Player) {
            return account(entity.getUUID());
        }
        if (entity instanceof Mannequin mannequin) {
            var profile = mannequin.getProfile().partialProfile();
            return account(profile.id()) || !profile.name().isBlank();
        }
        return false;
    }

    private static boolean account(UUID id) {
        return id.version() == 4 || id.version() == 1;
    }

    /** What is drawn of a body; empty while its skin has not arrived. */
    private Optional<LookNotes.Body> body(LivingEntity entity) {
        String skin = null;
        boolean slim = false;
        if (entity instanceof ClientAvatarEntity avatar) {
            var worn = avatar.getSkin();
            var known = worn.body() instanceof ClientAsset.DownloadedTexture picture
                    ? NpcSkins.Skin.ofUrl(picture.url(), worn.model() == PlayerModelType.SLIM)
                    : Optional.<NpcSkins.Skin>empty();
            if (known.isEmpty()) {
                return Optional.empty();
            }
            skin = known.get().texture();
            slim = known.get().slim();
        }
        List<EntityLook.Worn> worn = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                var dye = stack.get(DataComponents.DYED_COLOR);
                worn.add(new EntityLook.Worn(slot.getName(), skyblockId.apply(stack)
                        .orElseGet(() -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()),
                        dye == null ? null : java.util.HexFormat.of().toHexDigits(dye.rgb() & 0xffffff, 6)));
            }
        }
        return Optional.of(new LookNotes.Body(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),
                skin, slim, head(entity.getItemBySlot(EquipmentSlot.HEAD)), worn));
    }

    private static String head(ItemStack stack) {
        var profile = stack.is(Items.PLAYER_HEAD) ? stack.get(DataComponents.PROFILE) : null;
        return profile == null ? null : texture(profile.partialProfile()).orElse(null);
    }

    private static Optional<String> texture(com.mojang.authlib.GameProfile profile) {
        return profile.properties().get("textures").stream().findFirst()
                .flatMap(property -> ItemCatalog.textureHash(property.value()))
                .filter(hash -> hash.matches("[0-9a-f]{40,64}"));
    }

    /** Everybody in the player list and in sight. Their skins are read from the profile, never loaded for this. */
    private static LookNotes.People people(Minecraft client) {
        Set<String> names = new HashSet<>();
        Set<String> skins = new HashSet<>();
        List<com.mojang.authlib.GameProfile> profiles = new ArrayList<>();
        profiles.add(client.player.getGameProfile());
        client.level.players().forEach(player -> profiles.add(player.getGameProfile()));
        if (client.getConnection() != null) {
            client.getConnection().getOnlinePlayers().forEach(info -> profiles.add(info.getProfile()));
        }
        for (var profile : profiles) {
            if (account(profile.id()) || profile == client.player.getGameProfile()) {
                names.add(profile.name());
                texture(profile).ifPresent(skins::add);
            }
        }
        return new LookNotes.People(names, skins);
    }
}
