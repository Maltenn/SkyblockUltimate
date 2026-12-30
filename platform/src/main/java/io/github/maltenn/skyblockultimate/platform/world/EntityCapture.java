package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.zip.CRC32;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Reads the entities near the player into {@link Facts.Entities}, every few ticks and only while a
 * feature needs mobs ({@link MobState#wanted()}). Only what the vanilla client draws is read:
 * invisible bodies are skipped, and an invisible armor stand counts only for its displayed name or head.
 */
public final class EntityCapture {
    private static final Id COST = Id.of("reading.mobs");
    /** Ticks between reads: five times a second is enough for highlights and boss health. */
    private static final int EVERY = 4;
    /** Mobs farther away than this are not read. */
    private static final double RANGE = 48;
    private static final double GIANT_RANGE = 128;
    private static final double HUGE_WIDTH = 4;

    private final FactQueue queue;
    private final MobState mobs;
    private int ticks;
    private final BlockScan blocks = new BlockScan();
    private final List<Facts.SeenEntity> unloaded = new ArrayList<>();

    private final Function<String, Optional<String>> resolver;
    private record HeadTexture(String value, Optional<String> hash) {}
    private final Map<Integer, HeadTexture> hashes = new HashMap<>();
    private final Map<Integer, HeadTexture> heldHashes = new HashMap<>();

    /**
     * What a mob's name said at the last read. Most names stay for many reads, and the server's next one is a new
     * object. Every {@link #NAMES_ANEW} reads start from nothing, in case a mod or a new language changed one in place.
     */
    private record Name(Component component, String plain, String color) {}

    private static final int NAMES_ANEW = 25;
    private final Int2ObjectOpenHashMap<Name> names = new Int2ObjectOpenHashMap<>();

    private Name name(LivingEntity entity, Component component) {
        Name known = names.get(entity.getId());
        if (known != null && known.component() == component) return known;
        known = new Name(component, GameTexts.plain(component), entity instanceof ArmorStand ? color(component) : null);
        names.put(entity.getId(), known);
        return known;
    }

    private String color(Component name) {
        if (!mobs.tagColorsAvailable()) return null;
        try {
            var color = GameTexts.leadColor(name);
            return color.isEmpty() ? null : "color:" + java.util.HexFormat.of().toHexDigits(color.getAsInt(), 6);
        } catch (RuntimeException | LinkageError failure) {
            mobs.tagColorsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Name-tag colours unavailable this session", failure);
            return null;
        }
    }
    private ClientLevel world;
    private boolean readHeads = true;
    private boolean readMaps = true;

    public boolean mapsAvailable() {
        return readMaps;
    }

    private record Picture(Facts.SeenEntity fact, BlockPos block, Direction.Axis normal) {}

    private void disableMaps(Throwable failure) {
        readMaps = false;
        System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                "Tic Tac Toe board reading unavailable this session", failure);
    }

    private void captureMap(ClientLevel level, Entity entity, List<Picture> pictures, Set<BlockPos> pending) {
        try {
            if (!(entity instanceof ItemFrame frame) || !frame.getItem().is(Items.FILLED_MAP)) {
                return;
            }
            var id = frame.getItem().get(DataComponents.MAP_ID);
            var data = id == null ? null : level.getMapData(id);
            if (data == null) {
                // A lingering button here must not stand in for an unread mark.
                pending.add(frame.getPos());
                return;
            }
            var crc = new CRC32();
            crc.update(data.colors);
            BlockPos pos = frame.getPos();
            var fact = new Facts.SeenEntity(frame.getId(), Facts.SeenEntity.MAP_FRAME,
                    "map:" + Long.toHexString(crc.getValue()), pos.getX(), pos.getY(), pos.getZ(), 0, 0);
            pictures.add(new Picture(fact, pos, frame.getDirection().getAxis()));
        } catch (LinkageError | RuntimeException failure) {
            disableMaps(failure);
        }
    }

    private void appendBoard(ClientLevel level, List<Picture> pictures, Set<BlockPos> checked,
            List<Facts.SeenEntity> seen) {
        try {
            var board = new ArrayList<Facts.SeenEntity>();
            pictures.forEach(p -> board.add(p.fact()));
            if (pictures.size() <= 9) {
                int buttons = 0;
                search:
                for (var picture : pictures) {
                    if (picture.normal() == Direction.Axis.Y) {
                        continue;
                    }
                    boolean alongX = picture.normal() == Direction.Axis.Z;
                    for (int h = -2; h <= 2; h++) {
                        for (int y = -2; y <= 2; y++) {
                            var pos = picture.block().offset(alongX ? h : 0, y, alongX ? 0 : h);
                            if (checked.add(pos) && level.getBlockState(pos).is(BlockTags.BUTTONS)) {
                                board.add(new Facts.SeenEntity(0, Facts.SeenEntity.BUTTON, null,
                                        pos.getX(), pos.getY(), pos.getZ(), 0, 0));
                                if (++buttons == 64) {
                                    break search;
                                }
                            }
                        }
                    }
                }
            }
            seen.addAll(board);
        } catch (LinkageError | RuntimeException failure) {
            disableMaps(failure);
        }
    }

    private final Function<ItemStack, Optional<String>> skyblockId;

    public EntityCapture(FactQueue queue, MobState mobs, Function<String, Optional<String>> resolver,
                         Function<ItemStack, Optional<String>> skyblockId) {
        this.skyblockId = skyblockId;
        this.resolver = resolver;
        this.queue = queue;
        this.mobs = mobs;
        try {
            ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
                hashes.remove(entity.getId());
                heldHashes.remove(entity.getId());
                names.remove(entity.getId());
                displays.remove(entity.getId());
                if (mobs.wanted() && level == Minecraft.getInstance().level
                        && deadBody(entity)) {
                    unloaded.add(death(entity));
                }
            });
        } catch (LinkageError | RuntimeException unavailable) {
            // The regular scan still captures death animations and low-health disappearances.
        }
    }

    public boolean headsAvailable() {
        return readHeads;
    }

    private void captureHead(ArmorStand stand, List<Facts.SeenEntity> seen) {
        try {
            ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
            captureSkull(stand, head, Facts.SeenEntity.HEAD, hashes, seen);
            if (mobs.headNamesWatched() && head.is(Items.PLAYER_HEAD) && head.has(DataComponents.CUSTOM_NAME)) {
                seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.HEAD_NAME,
                        GameTexts.plain(head.getHoverName()), stand.getX(), stand.getY(), stand.getZ(), 0, 0));
            }
            captureSkull(stand, stand.getItemBySlot(EquipmentSlot.MAINHAND), Facts.SeenEntity.HELD_HEAD, heldHashes, seen);
        } catch (LinkageError | RuntimeException unavailable) {
            readHeads = false;
            mobs.headsAvailable(false);
            hashes.clear();
            heldHashes.clear();
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Worn and held skull detection unavailable this session.", unavailable);
        }
    }

    private void captureSkull(ArmorStand stand, ItemStack stack, String kind,
            Map<Integer, HeadTexture> cache, List<Facts.SeenEntity> seen) {
        if (!stack.is(Items.PLAYER_HEAD)) {
            return;
        }
        var profile = stack.get(DataComponents.PROFILE);
        if (profile == null) {
            return;
        }
        var textures = profile.partialProfile().properties().get("textures").iterator();
        String value = textures.hasNext() ? textures.next().value() : "";
        HeadTexture cached = cache.get(stand.getId());
        if (cached == null || !cached.value().equals(value)) {
            cached = new HeadTexture(value, ItemCatalog.textureHash(value));
            cache.put(stand.getId(), cached);
        }
        cached.hash().ifPresent(texture -> seen.add(new Facts.SeenEntity(stand.getId(), kind,
                resolver.apply(texture).orElse("texture:" + texture), stand.getX(), stand.getY(), stand.getZ(),
                stand.getBbWidth(), stand.getBbHeight(), texture, (long) stand.tickCount)));
    }

    private void captureWorn(ArmorStand stand, Set<String> watched, ClientLevel level, LocalPlayer player,
            List<Facts.SeenEntity> seen) {
        try {
            if (stand.isInvisible()) return;
            var head = stand.getItemBySlot(EquipmentSlot.HEAD);
            if (head.isEmpty()) return;
            String id = skyblockId.apply(head).orElse(null);
            if (id == null || !watched.contains(id)) return;
            seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.WORN_ITEM, id,
                    stand.getX(), stand.getY(), stand.getZ(), stand.getBbWidth(), stand.getBbHeight(),
                    StandSight.sees(level, player, stand.getX(), stand.getY(), stand.getZ()) ? "sight" : null, (long) stand.tickCount));
        } catch (RuntimeException | LinkageError failure) {
            mobs.wornItemsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Worn items unavailable this session", failure);
        }
    }

    private void captureCarrier(Enderman enderman, Set<String> watched, LocalPlayer player, List<Facts.SeenEntity> seen) {
        try {
            var state = enderman.getCarriedBlock();
            if (state == null) return;
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            if (!watched.contains(id)) return;
            seen.add(new Facts.SeenEntity(enderman.getId(), Facts.SeenEntity.CARRIER, id,
                    enderman.getX(), enderman.getY(), enderman.getZ(), enderman.getBbWidth(), enderman.getBbHeight(),
                    player.hasLineOfSight(enderman) ? "sight" : null, null));
        } catch (RuntimeException | LinkageError failure) {
            mobs.carriedBlocksAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Carried blocks unavailable this session", failure);
        }
    }

    private void captureFrame(Entity entity, Set<String> watched, List<Facts.SeenEntity> seen) {
        try {
            if (!(entity instanceof ItemFrame frame)) return;
            var stack = frame.getItem();
            if (stack.isEmpty() || stack.is(Items.FILLED_MAP)) return;
            String item = GameIds.of(stack.getItem());
            if (!watched.contains(item)) return;
            BlockPos pos = frame.getPos();
            String data = frame.getRotation() + ":" + frame.getDirection().getSerializedName();
            seen.add(new Facts.SeenEntity(frame.getId(), Facts.SeenEntity.ITEM_FRAME, item,
                    pos.getX(), pos.getY(), pos.getZ(), 0, 0, data, null));
        } catch (RuntimeException | LinkageError failure) {
            mobs.framedItemsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Framed items unavailable this session", failure);
        }
    }

    private void captureEncased(ArmorStand stand, Set<String> blocks, ClientLevel level, LocalPlayer player,
            List<Facts.SeenEntity> seen) {
        try {
            EncasedItems.read(stand, blocks, level, player, seen);
        } catch (RuntimeException | LinkageError failure) {
            mobs.encasedItemsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Items in ice unavailable this session", failure);
        }
    }

    /** A text that lies flat next to the player: standing texts (names, menus) have their top pointing up. */
    private void captureArrow(Display.TextDisplay text, Player player, List<Facts.SeenEntity> seen) {
        try {
            var state = text.renderState();
            if (state == null || text.isInvisible() || text.distanceToSqr(player) > 9) return;
            var top = FlatText.top(state.transformation().get(1).getMatrix(),
                    state.billboardConstraints() == Display.BillboardConstraints.FIXED, text.getYRot(), text.getXRot());
            if (top == null) return;
            seen.add(new Facts.SeenEntity(text.getId(), Facts.SeenEntity.ARROW, "text", text.getX(), text.getY(),
                    text.getZ(), 0, 0, null, null, top.x(), top.z()));
        } catch (RuntimeException | LinkageError failure) {
            mobs.arrowsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Flat texts unavailable this session", failure);
        }
    }

    private void captureText(Display.TextDisplay text, List<Facts.SeenEntity> seen) {
        try {
            var state = text.textRenderState();
            if (state == null || text.isInvisible()) return;
            seen.add(new Facts.SeenEntity(text.getId(), Facts.SeenEntity.TEXT, state.text().getString(), text.getX(),
                    text.getY(), text.getZ(), 0, 0));
        } catch (RuntimeException | LinkageError failure) {
            mobs.textsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Floating texts unavailable this session", failure);
        }
    }

    private static final String TEXTURE = "texture:";

    /** The watched id an item display draws, or null. The stack stays the same object until the server changes it. */
    private record Shown(ItemStack stack, String id) {}
    private final Map<Integer, Shown> displays = new HashMap<>();
    private Set<String> shownIds = Set.of();
    /** Far more than are ever in reach at once; ids of displays that are gone are never used again. */
    private static final int MOST_DISPLAYS = 1024;

    private void captureShown(Display.ItemDisplay display, Set<String> watched, List<Facts.SeenEntity> seen) {
        try {
            if (display.isInvisible()) return;
            var state = display.itemRenderState();
            if (state == null) return;
            var stack = state.itemStack();
            if (stack.isEmpty()) return;
            Shown known = displays.get(display.getId());
            if (known == null || known.stack() != stack) {
                String id = GameIds.of(stack.getItem());
                String match = watched.contains(id) ? id : skyblockId.apply(stack).filter(watched::contains)
                        .orElseGet(() -> skin(stack).filter(watched::contains).orElse(null));
                known = new Shown(stack, match);
                if (displays.size() >= MOST_DISPLAYS) displays.clear();
                displays.put(display.getId(), known);
            }
            if (known.id() == null) return;
            int glide = display.getPosRotInterpolationDuration();
            seen.add(new Facts.SeenEntity(display.getId(), Facts.SeenEntity.ITEM_DISPLAY, known.id(),
                    display.getX(), display.getY(), display.getZ(), 0, 0, glide <= 0 ? null : (long) glide));
        } catch (RuntimeException | LinkageError failure) {
            displays.clear();
            mobs.shownItemsAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Item displays unavailable this session", failure);
        }
    }

    /** A player head by its skin, as {@code texture:<hash>}. */
    private static Optional<String> skin(ItemStack stack) {
        var profile = stack.is(Items.PLAYER_HEAD) ? stack.get(DataComponents.PROFILE) : null;
        if (profile == null) return Optional.empty();
        return profile.partialProfile().properties().get("textures").stream().findFirst()
                .flatMap(property -> ItemCatalog.textureHash(property.value())).map(hash -> TEXTURE + hash);
    }

    private void captureRide(LivingEntity living, List<Facts.SeenEntity> seen) {
        try {
            Entity seat = living.getVehicle();
            if (seat != null) {
                seen.add(new Facts.SeenEntity(seat.getId(), Facts.SeenEntity.RIDE,
                        GameIds.of(seat.getType()),
                        seat.getX(), seat.getY(), seat.getZ(), seat.getBbWidth(), seat.getBbHeight(),
                        "rider:" + living.getId(), (long) seat.tickCount));
            }
        } catch (LinkageError | RuntimeException failure) {
            mobs.ridingAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Riding state unavailable this session", failure);
        }
    }

    /** Only the local player's own leash: the client draws it from their hand to this entity. */
    private void captureLeash(Leashable leashable, Entity entity, LocalPlayer player, List<Facts.SeenEntity> seen) {
        try {
            if (leashable.getLeashHolder() != player) return;
            seen.add(new Facts.SeenEntity(entity.getId(), Facts.SeenEntity.LEASH, "own",
                    entity.getX(), entity.getY(), entity.getZ(), entity.getBbWidth(), entity.getBbHeight()));
        } catch (LinkageError | RuntimeException failure) {
            mobs.leashesAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Leashes unavailable this session", failure);
        }
    }

    static String parrotVariant(java.util.function.Supplier<Parrot.Variant> read) {
        try {
            return read.get().getSerializedName();
        } catch (RuntimeException | LinkageError ignored) {
            return "";
        }
    }

    private void captureBody(LivingEntity living, Set<String> types, List<Facts.SeenEntity> seen) {
        try {
            String type = GameIds.of(living.getType());
            if (!types.contains(type)) return;
            if (deadBody(living)) {
                seen.add(death(living));
                return;
            }
            if (!living.isAlive()) return;
            String variant = living instanceof Shulker shulker
                    ? shulker.getVariant().map(dye -> dye.getSerializedName()).orElse(null) : null;
            if (living instanceof Parrot parrot) variant = parrotVariant(parrot::getVariant);
            if (living instanceof Player) {
                variant = "npc";
                try {
                    var uuid = living.getUUID();
                    var connection = Minecraft.getInstance().getConnection();
                    if (uuid.version() == 4 && connection != null && connection.getPlayerInfo(uuid) != null) {
                        variant = "real";
                    }
                } catch (RuntimeException | LinkageError ignored) {
                    // A failed player-list lookup cannot establish a real player.
                }
            }
            seen.add(new Facts.SeenEntity(living.getId(), Facts.SeenEntity.BODY, type,
                    living.getX(), living.getY(), living.getZ(), living.getBbWidth(), living.getBbHeight(),
                    variant, (long) living.tickCount, (double) living.getHealth(), (double) living.getMaxHealth()));
            if (mobs.hurtsWanted() && living.hurtTime > 0) captureHurt(living, type, seen);
            if (mobs.bodyArmorAvailable()) {
                try {
                    String equipment = worn(living, EquipmentSlot.HEAD) + "," + worn(living, EquipmentSlot.CHEST) + ","
                            + worn(living, EquipmentSlot.LEGS) + "," + worn(living, EquipmentSlot.FEET);
                    seen.add(new Facts.SeenEntity(living.getId(), "armor", type, living.getX(),
                            living.getY(), living.getZ(), 0, 0, equipment, null));
                } catch (RuntimeException | LinkageError failure) {
                    mobs.bodyArmorAvailable(false);
                    System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                            "Body armor unavailable this session", failure);
                }
            }
            if ("npc".equals(variant)) {
                String raw = living.getName().getString();
                String name = raw.strip();
                // Never record the name of a person: account names have no spaces and version 4 ids.
                if (!name.isEmpty() && (living.getUUID().version() != 4 || raw.indexOf(' ') >= 0)) {
                    seen.add(new Facts.SeenEntity(living.getId(), Facts.SeenEntity.NPC_NAME, name,
                            living.getX(), living.getY(), living.getZ(), 0, 0));
                }
            }
            if ("real".equals(variant) && living instanceof Player player && player != Minecraft.getInstance().player) {
                try {
                    seen.add(new Facts.SeenEntity(player.getId(), Facts.SeenEntity.PLAYER_PROFILE,
                            player.getGameProfile().name(), player.getX(), player.getY(), player.getZ(),
                            player.getBbWidth(), player.getBbHeight(), player.getUUID().toString(), null));
                } catch (RuntimeException | LinkageError ignored) {
                    // Profile access is optional. Keep the visible body.
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            mobs.bodiesAvailable(false);
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Visible body types unavailable this session", failure);
        }
    }

    private static void captureHurt(LivingEntity living, String type, List<Facts.SeenEntity> seen) {
        var source = living.getLastDamageSource();
        seen.add(new Facts.SeenEntity(living.getId(), Facts.SeenEntity.HURT, type, living.getX(), living.getY(), living.getZ(),
                0, 0, source == null ? null : source.getMsgId(), (long) living.tickCount + living.hurtTime));
    }

    private static boolean deadBody(Entity entity) {
        return entity instanceof LivingEntity living && !(entity instanceof ArmorStand)
                && !(entity instanceof Player) && !entity.isInvisible() && (living.getHealth() <= 0 || living.deathTime > 0);
    }

    private Facts.SeenEntity death(Entity entity) {
        String type = null;
        if (mobs.bodiesAvailable() && !mobs.watchedBodies().isEmpty()) {
            try {
                type = GameIds.of(entity.getType());
            } catch (RuntimeException | LinkageError failure) {
                mobs.bodiesAvailable(false);
                System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                        "Death body types unavailable this session", failure);
            }
        }
        return new Facts.SeenEntity(entity.getId(), Facts.SeenEntity.DEAD, null,
                entity.getX(), entity.getY(), entity.getZ(), 0, 0, type, (long) ticks);
    }

    /** Called once per client tick, before the queue is drained. */
    public void tick(Minecraft client) {
        Id before = CostMeter.enter(COST);
        try {
            tickMeasured(client);
        } finally {
            CostMeter.leave(before);
        }
    }

    private void tickMeasured(Minecraft client) {
        if (world != client.level) {
            world = client.level;
            hashes.clear();
            heldHashes.clear();
            names.clear();
            displays.clear();
            unloaded.clear();
            mobs.clear();
        }
        if (!mobs.wanted() || client.level == null || client.player == null) {
            unloaded.clear();
            return;
        }
        if (++ticks % EVERY != 0) {
            return;
        }
        if (ticks % (EVERY * NAMES_ANEW) == 0) names.clear();
        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        double range = RANGE * RANGE;
        List<Facts.SeenEntity> seen = new ArrayList<>(unloaded);
        unloaded.clear();
        var ids = mobs.watchedBlocks();
        var types = mobs.watchedBodies();
        var frameItems = mobs.watchedFrames();
        var worn = mobs.watchedWorn();
        var cases = mobs.watchedEncased();
        boolean arrows = mobs.arrowsWatched(), texts = mobs.textsWatched();
        var carried = mobs.watchedCarried();
        var shown = mobs.shownItemsAvailable() ? mobs.watchedShown() : Set.<String>of();
        if (!shown.equals(shownIds)) {
            shownIds = shown;
            displays.clear();
        }
        var pictures = new ArrayList<Picture>();
        var pending = new HashSet<BlockPos>();
        for (Entity entity : level.entitiesForRendering()) {
            if (!ids.isEmpty() && entity instanceof Giant giant && giant.isAlive()
                    && entity.distanceToSqr(player) <= GIANT_RANGE * GIANT_RANGE) {
                blocks.held(giant, ids, seen);
            }
            if (entity == player) continue;
            double distance = entity.distanceToSqr(player);
            if (distance > range) {
                if (distance <= GIANT_RANGE * GIANT_RANGE && !types.isEmpty() && mobs.bodiesAvailable()
                        && entity instanceof LivingEntity living && !(living instanceof ArmorStand)
                        && !(living instanceof Player) && !living.isInvisible()
                        && living.getBbWidth() >= HUGE_WIDTH) {
                    captureBody(living, types, seen);
                }
                continue;
            }
            if (deadBody(entity)) {
                seen.add(death(entity));
                continue;
            }
            if (!entity.isAlive()) continue;
            if (entity instanceof Leashable leashable && mobs.leashesAvailable()) {
                captureLeash(leashable, entity, player, seen);
            }
            if (entity instanceof ArmorStand stand) {
                Component name = stand.getCustomName();
                if (name != null && stand.isCustomNameVisible()) {
                    Name read = name(stand, name);
                    String texture = mobs.tagColorsAvailable() ? read.color() : null;
                    seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.NAME_TAG, read.plain(),
                            stand.getX(), stand.getY(), stand.getZ(), stand.getBbWidth(), stand.getBbHeight(),
                            texture, (long) stand.tickCount));
                } else {
                    if (!ids.isEmpty()) blocks.worn(stand, ids, seen);
                    if (readHeads) captureHead(stand, seen);
                    if (!cases.isEmpty() && mobs.encasedItemsAvailable()) captureEncased(stand, cases, level, player, seen);
                    if (name == null && !worn.isEmpty() && mobs.wornItemsAvailable()) {
                        captureWorn(stand, worn, level, player, seen);
                    }
                }
            } else if (entity instanceof LivingEntity living && !living.isInvisible()) {
                if (!ids.isEmpty()) blocks.carried(living, ids, seen);
                if (!carried.isEmpty() && living instanceof Enderman enderman && mobs.carriedBlocksAvailable()) {
                    captureCarrier(enderman, carried, player, seen);
                }
                Component name = living.hasCustomName() && living.isCustomNameVisible() ? living.getCustomName() : null;
                seen.add(new Facts.SeenEntity(living.getId(),
                        living instanceof Player ? Facts.SeenEntity.PLAYER : Facts.SeenEntity.MOB,
                        name == null ? null : name(living, name).plain(),
                        living.getX(), living.getY(), living.getZ(), living.getBbWidth(), living.getBbHeight()));
                if (!types.isEmpty() && mobs.bodiesAvailable()) captureBody(living, types, seen);
                if (mobs.ridingAvailable()) captureRide(living, seen);
            } else if (!(entity instanceof LivingEntity)) {
                if (entity instanceof FishingHook hook && types.contains("minecraft:fishing_bobber")
                        && mobs.bodiesAvailable()) {
                    try {
                        if (hook.isAlive()) {
                            Player owner = hook.getPlayerOwner();
                            String variant = null;
                            if (owner == player) variant = "own";
                            // Mobs hold rods too: the Allays of Torrhus, for one (Feesh, Apache-2.0).
                            else if (owner == null && hook.getOwner() != null) variant = "npc";
                            else if (owner != null) {
                                int version = owner.getUUID().version();
                                if (version != 4 && version != 1) variant = "npc";
                            }
                            seen.add(new Facts.SeenEntity(hook.getId(), Facts.SeenEntity.BODY,
                                    "minecraft:fishing_bobber", hook.getX(), hook.getY(), hook.getZ(),
                                    hook.getBbWidth(), hook.getBbHeight(), variant,
                                    (long) hook.tickCount));
                        }
                    } catch (RuntimeException | LinkageError failure) {
                        mobs.bodiesAvailable(false);
                        System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                                "Fishing bobber bodies unavailable this session", failure);
                    }
                }
                if (arrows && entity instanceof Display.TextDisplay text && mobs.arrowsWatched()) {
                    captureArrow(text, player, seen);
                }
                if (texts && entity instanceof Display.TextDisplay text && mobs.textsWatched()) captureText(text, seen);
                if (!shown.isEmpty() && entity instanceof Display.ItemDisplay display && mobs.shownItemsAvailable()) {
                    captureShown(display, shown, seen);
                }
                if (readMaps) captureMap(level, entity, pictures, pending);
                if (!frameItems.isEmpty() && mobs.framedItemsAvailable()) captureFrame(entity, frameItems, seen);
            }
        }
        blocks.areas(level, player.getX(), player.getY(), player.getZ(), seen, mobs);
        if (!ids.isEmpty()) blocks.placed(level, player.blockPosition(), ids, seen, mobs, mobs.wideReach());
        if (readMaps && !pictures.isEmpty()) {
            appendBoard(level, pictures, pending, seen);
        }
        queue.offer(new Facts.Entities(player.getName().getString(), player.getX(), player.getY(), player.getZ(),
                seen));
    }

    private static String worn(LivingEntity entity, EquipmentSlot slot) {
        var stack = entity.getItemBySlot(slot);
        return stack.isEmpty() ? "" : GameIds.of(stack.getItem());
    }
}
