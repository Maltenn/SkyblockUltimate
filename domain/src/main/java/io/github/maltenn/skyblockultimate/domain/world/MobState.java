package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.CarriedBlock;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EncasedItem;
import io.github.maltenn.skyblockultimate.api.world.FloatingArrow;
import io.github.maltenn.skyblockultimate.api.world.FramedItem;
import io.github.maltenn.skyblockultimate.api.world.WornItem;
import io.github.maltenn.skyblockultimate.api.world.ShownItem;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.LeashEnd;
import io.github.maltenn.skyblockultimate.api.world.MapFrame;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.BodyDeath;
import io.github.maltenn.skyblockultimate.api.world.BodyHurt;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.PlayerProfile;
import io.github.maltenn.skyblockultimate.api.world.Ride;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;

/**
 * The {@link Mobs} service: counts the features that need mobs (so {@code platform} reads entities
 * only then) and keeps the latest read.
 */
public final class MobState implements Mobs {
    private final MobReader reader;
    private final SimpleEventBus events;
    private final KillCredits credits;
    private int needed;
    private final HashMap<String, Integer> watches = new HashMap<>();
    private List<BlockSeen> blocks = List.of();
    private boolean available = true;
    private final Map<Vec3, String> above = new HashMap<>();
    private boolean aboveAvailable = true;
    private final Map<Vec3, Integer> counts = new HashMap<>();
    private boolean countAvailable = true;
    private static final List<String> DIRECTIONS = List.of("north", "east", "south", "west");
    private final Map<Vec3, String> facings = new HashMap<>();
    private final Map<Integer, Double> holderYaws = new HashMap<>();
    private boolean facingAvailable = true;
    private final Map<Vec3, Boolean> powered = new HashMap<>();
    private boolean areaAvailable = true;
    private final List<AreaRequest> requests = new ArrayList<>();
    private List<BlockArea> areas = List.of();

    public record AreaRequest(Vec3 min, int x, int y, int z, boolean far) {
        boolean matches(BlockArea area) {
            return min.equals(area.min()) && x == area.sizeX() && y == area.sizeY() && z == area.sizeZ();
        }
    }

    private static int length(double lo, double hi) {
        return lo == (int) lo && hi == (int) hi && hi >= lo && hi - lo < 1024 ? (int) (hi - lo) + 1 : 0;
    }

    @Override
    public Subscription watchArea(Vec3 min, Vec3 max) {
        var box = new AreaRequest(min, length(min.x(), max.x()), length(min.y(), max.y()), length(min.z(), max.z()), false);
        int cells = box.x * box.y * box.z;
        if (cells == 0 || cells > 1024) return () -> {};
        for (var other : requests) if (!other.far) cells += other.x * other.y * other.z;
        if (cells > 2048) return () -> {};
        return request(box);
    }

    @Override
    public Subscription watchColumn(Vec3 corner) { return far(corner, 2); }

    @Override
    public Subscription watchBlock(Vec3 corner) { return far(corner, 1); }

    private Subscription far(Vec3 corner, int height) {
        if (corner.x() != (int) corner.x() || corner.y() != (int) corner.y()
                || corner.z() != (int) corner.z() || corner.y() == Integer.MAX_VALUE
                || requests.stream().filter(AreaRequest::far).count() >= 32) return () -> {};
        return request(new AreaRequest(corner, 1, height, 1, true));
    }

    private Subscription request(AreaRequest box) {
        requests.add(box);
        return () -> {
            if (requests.removeIf(item -> item == box) && !requests.contains(box)) {
                areas = areas.stream().filter(a -> !box.matches(a)).toList();
            }
        };
    }

    public List<AreaRequest> areaRequests() { return List.copyOf(requests); }
    @Override public List<BlockArea> areas() { return areas; }
    @Override public boolean areasAvailable() { return areaAvailable; }
    public void areasAvailable(boolean enabled) {
        areaAvailable = enabled;
        if (!enabled) areas = List.of();
    }

    private boolean poweredAvailable = true;

    @Override
    public Optional<Boolean> blockPowered(Vec3 position) {
        return blockPoweredAvailable() ? Optional.ofNullable(powered.get(position)) : Optional.empty();
    }

    @Override
    public boolean blockPoweredAvailable() {
        return poweredAvailable && available;
    }

    public void blockPoweredAvailable(boolean enabled) {
        poweredAvailable = enabled;
    }

    @Override
    public Optional<String> blockFacing(Vec3 position) {
        return blockFacingAvailable() ? Optional.ofNullable(facings.get(position)) : Optional.empty();
    }

    @Override
    public boolean blockFacingAvailable() {
        return facingAvailable && available;
    }

    public void blockFacingAvailable(boolean enabled) {
        facingAvailable = enabled;
    }

    @Override
    public OptionalInt blockCount(Vec3 position) {
        Integer count = blockCountAvailable() ? counts.get(position) : null;
        return count == null ? OptionalInt.empty() : OptionalInt.of(count);
    }

    @Override
    public boolean blockCountAvailable() {
        return countAvailable && available;
    }

    public void blockCountAvailable(boolean enabled) {
        countAvailable = enabled;
    }

    @Override
    public Optional<String> blockAbove(Vec3 position) {
        return blockAboveAvailable() ? Optional.ofNullable(above.get(position)) : Optional.empty();
    }

    @Override
    public boolean blockAboveAvailable() {
        return aboveAvailable && available;
    }

    public void blockAboveAvailable(boolean enabled) {
        aboveAvailable = enabled;
    }

    @Override
    public Subscription watchBlocks(Set<String> blockIds) {
        var ids = Set.copyOf(blockIds);
        ids.forEach(id -> watches.merge(id, 1, Integer::sum));
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                ids.forEach(id -> watches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
                for (var block : blocks) {
                    if (block.holder() == BlockSeen.Holder.PLACED && !watches.containsKey(block.block())) {
                        above.remove(block.position());
                        counts.remove(block.position());
                        facings.remove(block.position());
                        powered.remove(block.position());
                        lit.remove(block.position());
                    }
                }
                blocks = blocks.stream().filter(b -> watches.containsKey(b.block())).toList();
            }
        };
    }

    public record Wide(Set<String> ids, int horizontal, int vertical) {}

    private final List<Wide> wide = new ArrayList<>();

    @Override
    public Subscription watchBlocks(Set<String> blockIds, int horizontal, int vertical) {
        var request = new Wide(Set.copyOf(blockIds), Math.clamp(horizontal, 12, 32), Math.clamp(vertical, 0, 12));
        var normal = watchBlocks(request.ids());
        wide.add(request);
        return () -> {
            if (wide.removeIf(item -> item == request)) normal.close();
        };
    }

    public Optional<Wide> wideReach() {
        if (wide.isEmpty()) return Optional.empty();
        var ids = new HashSet<String>();
        int horizontal = 0;
        int vertical = 0;
        for (var request : wide) {
            ids.addAll(request.ids());
            horizontal = Math.max(horizontal, request.horizontal());
            vertical = Math.max(vertical, request.vertical());
        }
        return Optional.of(new Wide(Set.copyOf(ids), horizontal, vertical));
    }

    public Set<String> watchedBlocks() {
        return watches.isEmpty() ? Set.of() : Set.copyOf(watches.keySet());
    }

    @Override
    public OptionalDouble holderYaw(int entityId) {
        var yaw = holderYaws.get(entityId);
        return yaw == null ? OptionalDouble.empty() : OptionalDouble.of(yaw);
    }

    @Override
    public List<BlockSeen> blocks() {
        return blocks;
    }

    @Override
    public boolean blocksAvailable() {
        return available;
    }

    public void blocksAvailable(boolean available) {
        this.available = available;
    }

    private final Map<String, Integer> bodyWatches = new HashMap<>();
    private List<BodySeen> bodies = List.of();
    private boolean bodiesAvailable = true;

    @Override
    public Subscription watchBodies(Set<String> typeIds) {
        var ids = new HashSet<>(Set.copyOf(typeIds));
        ids.forEach(id -> bodyWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> bodyWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            if (!profilesAvailable()) forgetProfiles();
            for (var body : bodies) if (!bodyWatches.containsKey(body.type())) armor.remove(body.id());
            bodies = bodies.stream().filter(b -> bodyWatches.containsKey(b.type())).toList();
        };
    }

    private int hurtWatches;
    /** The last flash of each body, by the tick it began. */
    private final Map<Integer, Long> hurts = new HashMap<>();

    @Override
    public Subscription watchHurts() {
        hurtWatches++;
        return new Subscription() {
            private boolean open = true;

            @Override
            public void close() {
                if (!open) return;
                open = false;
                if (--hurtWatches == 0) hurts.clear();
            }
        };
    }

    public boolean hurtsWanted() { return hurtWatches > 0; }

    private void hurt(List<Facts.SeenEntity> rows) {
        var still = new HashSet<Integer>();
        for (var row : rows) {
            still.add(row.id());
            Long before = hurts.put(row.id(), row.age());
            if (before == null || !before.equals(row.age()))
                events.post(new BodyHurt(row.id(), row.name(), Objects.requireNonNullElse(row.texture(), "")));
        }
        hurts.keySet().retainAll(still);
    }

    public Set<String> watchedBodies() {
        return bodyWatches.isEmpty() ? Set.of() : Set.copyOf(bodyWatches.keySet());
    }

    @Override
    public List<BodySeen> bodies() {
        return bodies;
    }

    @Override
    public boolean bodiesAvailable() {
        return bodiesAvailable;
    }

    public void bodiesAvailable(boolean available) {
        bodiesAvailable = available;
        if (!available) forgetProfiles();
        if (!available) { bodies = List.of(); armor.clear(); }
    }

    private final Map<String, Integer> frameWatches = new HashMap<>();
    private List<FramedItem> items = List.of();
    private boolean framesAvailable = true;

    @Override
    public Subscription watchFrames(Set<String> itemIds) {
        var ids = new HashSet<>(Set.copyOf(itemIds));
        ids.forEach(id -> frameWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> frameWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            items = items.stream().filter(item -> frameWatches.containsKey(item.item())).toList();
        };
    }

    public Set<String> watchedFrames() {
        return Set.copyOf(frameWatches.keySet());
    }

    @Override
    public List<FramedItem> framedItems() {
        return items;
    }

    @Override
    public boolean framedItemsAvailable() {
        return framesAvailable;
    }

    public void framedItemsAvailable(boolean available) {
        framesAvailable = available;
        if (!available) items = List.of();
    }

    private final Map<String, Integer> wornWatches = new HashMap<>();
    private List<WornItem> worn = List.of();
    private boolean wornAvailable = true;

    @Override
    public Subscription watchWorn(Set<String> itemIds) {
        var ids = new HashSet<>(Set.copyOf(itemIds));
        ids.forEach(id -> wornWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> wornWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            worn = worn.stream().filter(item -> wornWatches.containsKey(item.item())).toList();
        };
    }

    public Set<String> watchedWorn() {
        return wornWatches.isEmpty() ? Set.of() : Set.copyOf(wornWatches.keySet());
    }

    @Override
    public List<WornItem> wornItems() {
        return worn;
    }

    @Override
    public boolean wornItemsAvailable() {
        return wornAvailable;
    }

    public void wornItemsAvailable(boolean available) {
        wornAvailable = available;
        if (!available) worn = List.of();
    }

    private final Map<String, Integer> shownWatches = new HashMap<>();
    private List<ShownItem> shown = List.of();
    private boolean shownAvailable = true;

    @Override
    public Subscription watchShown(Set<String> itemIds) {
        var ids = new HashSet<>(Set.copyOf(itemIds));
        ids.forEach(id -> shownWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> shownWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            shown = shown.stream().filter(item -> shownWatches.containsKey(item.item())).toList();
        };
    }

    public Set<String> watchedShown() {
        return shownWatches.isEmpty() ? Set.of() : Set.copyOf(shownWatches.keySet());
    }

    @Override public List<ShownItem> shownItems() { return shown; }
    @Override public boolean shownItemsAvailable() { return shownAvailable; }

    public void shownItemsAvailable(boolean available) {
        shownAvailable = available;
        if (!available) shown = List.of();
    }

    private boolean headsAvailable = true;

    @Override public boolean headsAvailable() { return headsAvailable; }

    public void headsAvailable(boolean available) { headsAvailable = available; }

    private int arrowWatches;
    private List<FloatingArrow> arrows = List.of();
    private boolean arrowsAvailable = true;

    @Override
    public Subscription watchArrows() {
        arrowWatches++;
        var open = new boolean[] {true};
        return () -> {
            if (!open[0]) return;
            open[0] = false;
            if (--arrowWatches == 0) arrows = List.of();
        };
    }

    public boolean arrowsWatched() {
        return arrowsAvailable && arrowWatches > 0;
    }

    public void arrowsAvailable(boolean available) {
        arrowsAvailable = available;
        if (!available) arrows = List.of();
    }

    @Override public List<FloatingArrow> arrows() { return arrows; }

    private int textWatches;
    private List<NameTag> texts = List.of();
    private boolean textsAvailable = true;

    @Override
    public Subscription watchTexts() {
        textWatches++;
        var open = new boolean[] {true};
        return () -> {
            if (!open[0]) return;
            open[0] = false;
            if (--textWatches == 0) texts = List.of();
        };
    }

    public boolean textsWatched() {
        return textsAvailable && textWatches > 0;
    }

    public void textsAvailable(boolean available) {
        textsAvailable = available;
        if (!available) texts = List.of();
    }

    @Override public List<NameTag> texts() { return texts; }

    private final Map<String, Integer> encasedWatches = new HashMap<>();
    private List<EncasedItem> encased = List.of();
    private boolean encasedAvailable = true;

    @Override
    public Subscription watchEncased(Set<String> blockIds) {
        var ids = new HashSet<>(Set.copyOf(blockIds));
        ids.forEach(id -> encasedWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> encasedWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            encased = encased.stream().filter(item -> encasedWatches.containsKey(item.block())).toList();
        };
    }

    public Set<String> watchedEncased() {
        return encasedWatches.isEmpty() ? Set.of() : Set.copyOf(encasedWatches.keySet());
    }

    @Override public List<EncasedItem> encasedItems() { return encased; }
    @Override public boolean encasedItemsAvailable() { return encasedAvailable; }

    public void encasedItemsAvailable(boolean available) {
        encasedAvailable = available;
        if (!available) encased = List.of();
    }

    private final Map<String, Integer> carriedWatches = new HashMap<>();
    private List<CarriedBlock> carried = List.of();
    private boolean carriedAvailable = true;

    @Override
    public Subscription watchCarried(Set<String> blockIds) {
        var ids = new HashSet<>(Set.copyOf(blockIds));
        ids.forEach(id -> carriedWatches.merge(id, 1, Integer::sum));
        return () -> {
            if (ids.isEmpty()) return;
            ids.forEach(id -> carriedWatches.computeIfPresent(id, (key, n) -> n == 1 ? null : n - 1));
            ids.clear();
            carried = carried.stream().filter(item -> carriedWatches.containsKey(item.block())).toList();
        };
    }

    public Set<String> watchedCarried() {
        return carriedWatches.isEmpty() ? Set.of() : Set.copyOf(carriedWatches.keySet());
    }

    @Override public List<CarriedBlock> carriedBlocks() { return carried; }
    @Override public boolean carriedBlocksAvailable() { return carriedAvailable; }

    public void carriedBlocksAvailable(boolean available) {
        carriedAvailable = available;
        if (!available) carried = List.of();
    }

    private void readFrame(Facts.SeenEntity e, List<FramedItem> result) {
        if (!framesAvailable || !frameWatches.containsKey(e.name())) return;
        String data = e.texture();
        if (data == null || data.length() < 3 || data.charAt(1) != ':') return;
        int rotation = data.charAt(0) - '0';
        if (rotation < 0 || rotation > 7) return;
        String facing = data.substring(2);
        switch (facing) {
            case "north", "south", "east", "west", "up", "down" ->
                    result.add(new FramedItem(e.id(), e.name(), rotation, new Vec3(e.x(), e.y(), e.z()), facing));
            default -> { /* Ignore damaged recording rows. */ }
        }
    }

    private static BlockSeen.Holder holder(String kind) {
        return switch (kind) {
            case Facts.SeenEntity.BLOCK -> BlockSeen.Holder.PLACED;
            case Facts.SeenEntity.WORN_BLOCK -> BlockSeen.Holder.WORN;
            case Facts.SeenEntity.CARRIED_BLOCK -> BlockSeen.Holder.CARRIED;
            default -> null;
        };
    }

    private List<Mob> nearby = List.of();

    private List<NameTag> tags = List.of();
    private List<HeadStand> heads = List.of();
    private List<HeadStand> heldHeads = List.of();
    private List<MapFrame> frames = List.of();
    private List<Vec3> buttons = List.of();
    private Optional<Vec3> player = Optional.empty();

    @Override
    public List<NameTag> nameTags() {
        return tags;
    }

    @Override
    public List<HeadStand> heads() {
        return heads;
    }

    private final Map<Integer, String> headNames = new HashMap<>();
    private int headNameWatches;

    @Override
    public Subscription watchHeadNames() {
        headNameWatches++;
        return new Subscription() {
            private boolean open = true;

            @Override
            public void close() {
                if (!open) return;
                open = false;
                if (--headNameWatches == 0) headNames.clear();
            }
        };
    }

    public boolean headNamesWatched() {
        return headNameWatches > 0;
    }

    @Override
    public Optional<String> headName(int standId) {
        return Optional.ofNullable(headNames.get(standId));
    }

    @Override
    public List<HeadStand> heldHeads() {
        return heldHeads;
    }

    @Override
    public Optional<Vec3> player() {
        return player;
    }

    @Override
    public List<MapFrame> mapFrames() {
        return frames;
    }

    @Override
    public List<Vec3> buttons() {
        return buttons;
    }

    private final Map<Integer, Integer> colors = new HashMap<>();
    private boolean tagColorsAvailable = true;

    @Override
    public OptionalInt tagColor(int mobId) {
        Integer rgb = tagColorsAvailable ? colors.get(mobId) : null;
        return rgb == null ? OptionalInt.empty() : OptionalInt.of(rgb);
    }

    @Override
    public boolean tagColorsAvailable() {
        return tagColorsAvailable;
    }

    public void tagColorsAvailable(boolean available) {
        tagColorsAvailable = available;
    }

    private final Map<Integer, Ride> rides = new HashMap<>();
    private boolean ridingAvailable = true;

    @Override
    public Optional<Ride> riding(int mobId) {
        return Optional.ofNullable(rides.get(mobId));
    }

    @Override
    public boolean hasRider(int bodyId) {
        for (var ride : rides.values()) if (ride.vehicleId() == bodyId) return true;
        return false;
    }

    @Override
    public boolean ridingAvailable() {
        return ridingAvailable;
    }

    public void ridingAvailable(boolean available) {
        ridingAvailable = available;
    }

    private void readRide(Facts.SeenEntity seat) {
        String key = seat.texture();
        if (key == null || !key.startsWith("rider:") || seat.age() == null || seat.age() < 0) return;
        try {
            int rider = Integer.parseInt(key.substring("rider:".length()));
            rides.put(rider, new Ride(seat.id(), seat.name(), seat.age()));
        } catch (NumberFormatException ignored) {
            // An invalid rider link cannot identify a mob.
        }
    }

    private List<LeashEnd> leashed = List.of();
    private boolean leashesAvailable = true;
    private final Map<Integer, Vec3> blankTags = new HashMap<>();

    @Override public List<LeashEnd> leashed() { return leashed; }
    @Override public boolean leashesAvailable() { return leashesAvailable; }

    public void leashesAvailable(boolean available) {
        leashesAvailable = available;
        if (!available) leashed = List.of();
    }

    @Override
    public Optional<Vec3> tagPosition(int entityId) {
        Vec3 blank = blankTags.get(entityId);
        return blank != null ? Optional.of(blank) : Mobs.super.tagPosition(entityId);
    }

    private final Set<Integer> dying = new HashSet<>();

    private List<Facts.SeenEntity> latestRows = List.of();

    @Override
    public Optional<Box> headBox(int standId) {
        for (var row : latestRows) {
            if (row.id() == standId && (Facts.SeenEntity.HEAD.equals(row.kind())
                    || Facts.SeenEntity.HELD_HEAD.equals(row.kind())) && row.width() > 0 && row.height() > 0) {
                return Optional.of(Box.around(new Vec3(row.x(), row.y(), row.z()), row.width(), row.height()));
            }
        }
        return Optional.empty();
    }

    private void reset() {
        credits.clear();
        latestRows = List.of();
        dying.clear();
        hurts.clear();
        forgetProfiles();
        colors.clear();
        above.clear();
        counts.clear();
        facings.clear();
        holderYaws.clear();
        powered.clear();
        lit.clear();
        armor.clear();
        bodies = List.of();
        rides.clear();
        leashed = List.of();
        blankTags.clear();
        areas = List.of();
        blocks = List.of();
        frames = List.of();
        items = List.of();
        buttons = List.of();
        nearby = List.of();
        tags = List.of();
        heads = List.of();
        headNames.clear();
        heldHeads = List.of();
        worn = List.of();
        shown = List.of();
        arrows = List.of();
        texts = List.of();
        encased = List.of();
        carried = List.of();
        player = Optional.empty();
        gone.clear();
    }

    public MobState(MobReader reader, SimpleEventBus events) {
        this.reader = Objects.requireNonNull(reader);
        this.events = Objects.requireNonNull(events);
        this.credits = new KillCredits(events::post);
    }

    /** The player attacked this body with a left click. */
    public void attacked(int id) {
        if (wanted()) credits.attacked(id);
    }

    /** The action bar shows Combat XP, new or still on screen. */
    public void combatXpShown() {
        if (wanted()) credits.combatXp();
    }

    @Override
    public Subscription need() {
        needed++;
        boolean[] closed = {false};
        return () -> {
            if (!closed[0]) {
                closed[0] = true;
                needed--;
                if (needed == 0) {
                    reset();
                }
            }
        };
    }

    /** True while some feature needs mobs: {@code platform} reads entities only then. */
    public boolean wanted() {
        return needed > 0;
    }

    @Override
    public List<Mob> nearby() {
        return nearby;
    }

    public void accept(Facts.Entities seen) {
        if (!wanted()) {
            return;
        }
        var found = new ArrayList<BlockSeen>();
        above.clear();
        counts.clear();
        facings.clear();
        holderYaws.clear();
        powered.clear();
        lit.clear();
        armor.clear();
        var visible = new ArrayList<BodySeen>();
        forgetProfiles();
        List<NameTag> lastTags = tags;
        var names = new ArrayList<NameTag>(lastTags.size());
        var skulls = new ArrayList<HeadStand>();
        headNames.clear();
        var held = new ArrayList<HeadStand>();
        var maps = new ArrayList<MapFrame>();
        var framed = new ArrayList<FramedItem>();
        List<WornItem> equipment = null;
        List<ShownItem> displays = null;
        List<FloatingArrow> flat = null;
        List<NameTag> words = null;
        List<EncasedItem> cased = null;
        List<CarriedBlock> carriers = null;
        var switches = new ArrayList<Vec3>();
        rides.clear();
        blankTags.clear();
        List<LeashEnd> ends = null;
        List<Facts.SeenEntity> deadBodies = null, struck = null;
        List<BlockArea> reads = null;
        for (var e : seen.entities()) {
            if (Facts.SeenEntity.BLOCK_AREA.equals(e.kind())) {
                if (areaAvailable && !requests.isEmpty()) {
                    var area = AreaFact.decode(e);
                    if (requests.stream().anyMatch(box -> box.matches(area))) {
                        if (reads == null) reads = new ArrayList<>();
                        reads.add(area);
                    }
                }
                continue;
            }
            if (Facts.SeenEntity.DEAD.equals(e.kind())) {
                if (bodiesAvailable && !bodyWatches.isEmpty()) {
                    if (deadBodies == null) deadBodies = new ArrayList<>();
                    deadBodies.add(e);
                }
                continue;
            }
            if (Facts.SeenEntity.HURT.equals(e.kind())) {
                if (hurtWatches > 0 && e.age() != null && e.name() != null && bodyWatches.containsKey(e.name())) {
                    if (struck == null) struck = new ArrayList<>();
                    struck.add(e);
                }
                continue;
            }
            if (Facts.SeenEntity.BUTTON.equals(e.kind())) {
                switches.add(new Vec3(e.x(), e.y(), e.z()));
                continue;
            }
            if (e.name() == null || e.name().isBlank()) {
                if (e.name() != null && Facts.SeenEntity.NAME_TAG.equals(e.kind())) {
                    blankTags.put(e.id(), new Vec3(e.x(), e.y(), e.z()));
                }
                continue;
            }
            if (Facts.SeenEntity.LEASH.equals(e.kind())) {
                if (leashesAvailable) {
                    if (ends == null) ends = new ArrayList<>();
                    ends.add(new LeashEnd(e.id(), new Vec3(e.x(), e.y(), e.z())));
                }
                continue;
            }
            if (Facts.SeenEntity.HEAD_NAME.equals(e.kind())) {
                if (headNameWatches > 0) headNames.put(e.id(), e.name().strip());
                continue;
            }
            if (Facts.SeenEntity.PLAYER_PROFILE.equals(e.kind())) {
                if (profilesAvailable()) readProfile(e);
                continue;
            }
            if (Facts.SeenEntity.NPC_NAME.equals(e.kind())) {
                if (profilesAvailable()) npcNames.put(e.id(), e.name().strip());
                continue;
            }
            // Supplemental rows preserve the existing BODY variant and BLOCK power fields in replays.
            if ("lit".equals(e.kind()) && !found.isEmpty() && watches.containsKey(e.name())) {
                var block = found.getLast();
                var pos = new Vec3(e.x(), e.y(), e.z());
                if (block.holder() == BlockSeen.Holder.PLACED && block.block().equals(e.name())
                        && block.position().equals(pos)) lit.put(pos, e.id() == 1);
                continue;
            }
            if ("armor".equals(e.kind()) && e.texture() != null && !visible.isEmpty()
                    && visible.getLast().id() == e.id() && visible.getLast().type().equals(e.name())) {
                String[] slots = e.texture().split(",", -1);
                if (slots.length == 4) armor.put(e.id(), List.of(slots));
                continue;
            }
            if (Facts.SeenEntity.ITEM_DISPLAY.equals(e.kind())) {
                if (shownAvailable && shownWatches.containsKey(e.name())) {
                    long glide = e.age() == null ? 0 : e.age();
                    if (displays == null) displays = new ArrayList<>();
                    displays.add(new ShownItem(e.id(), e.name(), new Vec3(e.x(), e.y(), e.z()), glide));
                }
                continue;
            }
            if (Facts.SeenEntity.ARROW.equals(e.kind())) {
                if (arrowsWatched() && e.health() != null && e.maxHealth() != null) {
                    if (flat == null) flat = new ArrayList<>();
                    flat.add(new FloatingArrow(e.id(), new Vec3(e.x(), e.y(), e.z()),
                            new Vec3(e.health(), 0, e.maxHealth())));
                }
                continue;
            }
            if (Facts.SeenEntity.TEXT.equals(e.kind())) {
                if (textsWatched()) {
                    if (words == null) words = new ArrayList<>();
                    words.add(new NameTag(e.id(), e.name().replace('\n', ' '), new Vec3(e.x(), e.y(), e.z())));
                }
                continue;
            }
            if (Facts.SeenEntity.ENCASED_ITEM.equals(e.kind())) {
                if (encasedAvailable && e.texture() != null && encasedWatches.containsKey(e.texture())) {
                    if (cased == null) cased = new ArrayList<>();
                    cased.add(new EncasedItem(e.id(), e.name(), new Vec3(e.x(), e.y(), e.z()), e.texture()));
                }
                continue;
            }
            if (Facts.SeenEntity.CARRIER.equals(e.kind())) {
                if (carriedAvailable && carriedWatches.containsKey(e.name())) {
                    if (carriers == null) carriers = new ArrayList<>();
                    var feet = new Vec3(e.x(), e.y(), e.z());
                    carriers.add(new CarriedBlock(e.id(), e.name(), feet, Box.around(feet, e.width(), e.height()),
                            "sight".equals(e.texture())));
                }
                continue;
            }
            var holder = holder(e.kind());
            if (holder != null) {
                var position = new Vec3(e.x(), e.y(), e.z());
                if (holder == BlockSeen.Holder.PLACED && e.maxHealth() != null && watches.containsKey(e.name())
                        && (e.maxHealth() == 0 || e.maxHealth() == 1)) {
                    powered.put(position, e.maxHealth() == 1);
                }
                if (holder == BlockSeen.Holder.PLACED && e.health() != null && watches.containsKey(e.name())) {
                    int index = e.health().intValue();
                    if (index >= 0 && index < DIRECTIONS.size() && index == e.health()) {
                        facings.put(position, DIRECTIONS.get(index));
                    }
                }
                if (holder == BlockSeen.Holder.CARRIED && e.health() != null) holderYaws.put(e.id(), e.health());
                // BLOCK rows reuse age for the block count. Older recordings leave it null.
                if (holder == BlockSeen.Holder.PLACED && e.age() != null) {
                    counts.put(position, e.age().intValue());
                }
                // BLOCK rows reuse texture for the id above. Older recordings leave it null.
                if (holder == BlockSeen.Holder.PLACED && e.texture() != null) {
                    above.put(position, e.texture());
                }
                found.add(new BlockSeen(e.name(), position, holder,
                        holder == BlockSeen.Holder.PLACED ? OptionalInt.empty() : OptionalInt.of(e.id())));
            } else if (Facts.SeenEntity.BODY.equals(e.kind()) && bodiesAvailable && bodyWatches.containsKey(e.name())) {
                var feet = new Vec3(e.x(), e.y(), e.z());
                visible.add(new BodySeen(e.id(), e.name(), Objects.requireNonNullElse(e.texture(), ""),
                        feet, Box.around(feet, e.width(), e.height()),
                        e.health() == null ? OptionalDouble.empty() : OptionalDouble.of(e.health()),
                        e.maxHealth() == null ? OptionalDouble.empty() : OptionalDouble.of(e.maxHealth())));
            } else if (Facts.SeenEntity.WORN_ITEM.equals(e.kind())) {
                if (wornAvailable && wornWatches.containsKey(e.name())) {
                    if (equipment == null) equipment = new ArrayList<>();
                    equipment.add(new WornItem(e.id(), e.name(), new Vec3(e.x(), e.y(), e.z()),
                            "sight".equals(e.texture()), e.age() == null ? OptionalLong.empty() : OptionalLong.of(e.age())));
                }
            } else if (Facts.SeenEntity.ITEM_FRAME.equals(e.kind())) {
                readFrame(e, framed);
            } else if (Facts.SeenEntity.MAP_FRAME.equals(e.kind())) {
                maps.add(new MapFrame(e.id(), e.name(), new Vec3(e.x(), e.y(), e.z())));
            } else if (Facts.SeenEntity.NAME_TAG.equals(e.kind())) {
                // Most tags neither move nor change, and they come in the same order.
                var last = names.size() < lastTags.size() ? lastTags.get(names.size()) : null;
                names.add(last != null && same(last, e) ? last
                        : new NameTag(e.id(), e.name(), new Vec3(e.x(), e.y(), e.z())));
            } else if (Facts.SeenEntity.RIDE.equals(e.kind())) {
                readRide(e);
            } else if (Facts.SeenEntity.HEAD.equals(e.kind()) || Facts.SeenEntity.HELD_HEAD.equals(e.kind())) {
                boolean unknown = e.name().startsWith("texture:");
                String hash = unknown ? e.name().substring(8) : Objects.requireNonNullElse(e.texture(), "");
                var slot = Facts.SeenEntity.HEAD.equals(e.kind()) ? skulls : held;
                slot.add(new HeadStand(e.id(), unknown ? Optional.empty() : Optional.of(e.name()), hash,
                        new Vec3(e.x(), e.y(), e.z()), e.age() == null ? OptionalLong.empty() : OptionalLong.of(e.age())));
            }
        }
        leashed = ends == null ? List.of() : List.copyOf(ends);
        frames = List.copyOf(maps);
        buttons = List.copyOf(switches);
        tags = names.equals(lastTags) ? lastTags : List.copyOf(names);
        latestRows = seen.entities();
        heads = List.copyOf(skulls);
        heldHeads = List.copyOf(held);
        player = Optional.of(new Vec3(seen.x(), seen.y(), seen.z()));
        framed.sort(Comparator.comparingDouble(item -> item.block().distanceTo(player.orElseThrow())));
        items = List.copyOf(framed);
        arrows = flat == null ? List.of() : List.copyOf(flat);
        texts = words == null ? List.of() : List.copyOf(words);
        if (displays == null) {
            shown = List.of();
        } else {
            displays.sort(Comparator.comparingDouble(item -> item.position().distanceTo(player.orElseThrow())));
            shown = List.copyOf(displays);
        }
        if (cased == null) {
            encased = List.of();
        } else {
            cased.sort(Comparator.comparingDouble(item -> item.corner().distanceTo(player.orElseThrow())));
            encased = List.copyOf(cased);
        }
        if (carriers == null) {
            carried = List.of();
        } else {
            carriers.sort(Comparator.comparingDouble(item -> item.position().distanceTo(player.orElseThrow())));
            carried = List.copyOf(carriers);
        }
        if (equipment == null) {
            worn = List.of();
        } else {
            equipment.sort(Comparator.comparingDouble(item -> item.position().distanceTo(player.orElseThrow())));
            worn = List.copyOf(equipment);
        }
        found.sort(Comparator.comparingDouble(b -> b.position().distanceTo(player.orElseThrow())));
        areas = reads == null ? List.of() : List.copyOf(reads);
        blocks = List.copyOf(found);
        visible.sort(Comparator.comparingDouble(b -> b.position().distanceTo(player.orElseThrow())));
        if (!profiles.isEmpty()) {
            for (var body : visible) {
                if (!"real".equals(body.variant())) profiles.remove(body.id());
            }
        }
        if (deadBodies == null) dying.clear();
        else watchedDeaths(deadBodies);
        bodies = List.copyOf(visible);
        List<Mob> previous = nearby;
        colors.clear();
        List<Mob> read = reader.read(seen, colors);
        MobReader.keepOwners(read, previous, seen.self());
        nearby = List.copyOf(read);
        credits.nextRead();
        readCount++;
        if (!gone.isEmpty()) gone.removeIf(body -> readCount - body.read > TAG_READS);
        if (!previous.isEmpty()) {
            deaths(previous, seen);
        }
        events.post(new MobsUpdated(nearby, seen.self()));
        if (struck != null) hurt(struck);
        else if (!hurts.isEmpty()) hurts.clear();
    }

    private static boolean same(NameTag tag, Facts.SeenEntity e) {
        Vec3 at = tag.position();
        return tag.id() == e.id() && at.x() == e.x() && at.y() == e.y() && at.z() == e.z()
                && tag.text().equals(e.name());
    }

    // DEAD carries the vanilla type and capture tick in the optional texture and age
    // fields. Older recordings can still identify the body from the preceding scan.
    private void watchedDeaths(List<Facts.SeenEntity> deadBodies) {
        var current = new HashSet<Integer>();
        for (var row : deadBodies) {
            String type = row.texture();
            if (type == null) {
                for (var body : bodies) {
                    if (body.id() == row.id()) type = body.type();
                }
            }
            if (type == null || !bodyWatches.containsKey(type)) continue;
            if (current.add(row.id()) && !dying.contains(row.id())) {
                events.post(new BodyDeath(row.id(), type, row.age() == null ? -1 : row.age()));
            }
        }
        dying.clear();
        dying.addAll(current);
    }

    /** The ids of one read, for {@link #deaths}. */
    private int[] ids = {};

    /** A body that was there and is gone, for {@link #leftOver}. */
    private record Gone(String name, Vec3 position, long read) {}

    /** Two seconds of reads: a tag lasts about one after its body. */
    private static final int TAG_READS = 10;
    /** How far a tag floats from where the body stood, with some room for the last steps. */
    private static final double TAG_BLOCKS = 4;
    private final List<Gone> gone = new ArrayList<>();
    private long readCount;

    @Override
    public boolean leftOver(Mob mob) {
        if (mob.box().isPresent()) return false;
        if (mob.health().orElse(1) <= 0) return true;
        for (Gone body : gone) {
            if (body.name.equalsIgnoreCase(mob.name()) && body.position.distanceTo(mob.position()) <= TAG_BLOCKS) return true;
        }
        return false;
    }

    private void deaths(List<Mob> previous, Facts.Entities seen) {
        Set<Integer> dead = Set.of();
        int[] present = ids.length < seen.entities().size() ? ids = new int[seen.entities().size()] : ids;
        int here = 0;
        for (var entity : seen.entities()) {
            if ("lit".equals(entity.kind()) || "armor".equals(entity.kind())) continue;
            if (Facts.SeenEntity.RIDE.equals(entity.kind()) || Facts.SeenEntity.LEASH.equals(entity.kind())) continue;
            if (Facts.SeenEntity.BODY.equals(entity.kind()) || Facts.SeenEntity.HURT.equals(entity.kind())) continue;
            if (Facts.SeenEntity.PLAYER_PROFILE.equals(entity.kind())) continue;
            if (Facts.SeenEntity.NPC_NAME.equals(entity.kind())) continue;
            if (Facts.SeenEntity.HEAD_NAME.equals(entity.kind())) continue;
            if (Facts.SeenEntity.ITEM_FRAME.equals(entity.kind())) continue;
            if (Facts.SeenEntity.WORN_ITEM.equals(entity.kind())) continue;
            if (Facts.SeenEntity.ITEM_DISPLAY.equals(entity.kind())) continue;
            if (Facts.SeenEntity.ENCASED_ITEM.equals(entity.kind())) continue;
            if (Facts.SeenEntity.ARROW.equals(entity.kind()) || Facts.SeenEntity.TEXT.equals(entity.kind())) continue;
            if (Facts.SeenEntity.CARRIER.equals(entity.kind())) continue;
            if (holder(entity.kind()) != null || Facts.SeenEntity.BUTTON.equals(entity.kind()) || Facts.SeenEntity.MAP_FRAME.equals(entity.kind())) {
                continue;
            }
            if (Facts.SeenEntity.DEAD.equals(entity.kind())) {
                if (dead.isEmpty()) dead = new HashSet<>();
                dead.add(entity.id());
            } else {
                present[here++] = entity.id();
            }
        }
        Arrays.sort(present, 0, here);
        var player = new Vec3(seen.x(), seen.y(), seen.z());
        HashSet<Integer> tagged = null;
        for (Mob mob : previous) {
            // Only bodies. A tag can linger after death or change id when it attaches to a body.
            if (mob.box().isEmpty() || Arrays.binarySearch(present, 0, here, mob.id()) >= 0) {
                continue;
            }
            gone.add(new Gone(mob.name(), mob.position(), readCount));
            long hp = mob.health().orElse(-1);
            long max = mob.maxHealth().orElse(0);
            boolean vanishedLow = hp >= 0 && hp <= max / 20 && mob.position().distanceTo(player) <= 16;
            if (dead.contains(mob.id()) || vanishedLow) {
                var death = new MobDied(mob.id(), mob.name(), mob.maxHealth(), mob.lines(),
                        credits.hit(mob.id()), dead.contains(mob.id()));
                events.post(death);
                if (tagged == null) {
                    tagged = new HashSet<>();
                    for (Mob other : nearby) if (other.maxHealth().isPresent()) tagged.add(other.id());
                }
                credits.died(death, mob.position(), seen, tagged);
            }
        }
    }

    /** Leaving SkyBlock or the server forgets every mob. */
    public void clear() {
        if (player.isPresent()) {
            reset();
            events.post(new MobsUpdated(nearby));
        }
    }

    private final Map<Integer, PlayerProfile> profiles = new HashMap<>();

    private final Map<Integer, String> npcNames = new HashMap<>();

    private void forgetProfiles() {
        profiles.clear();
        npcNames.clear();
    }

    @Override
    public Optional<String> npcName(int bodyId) {
        return Optional.ofNullable(npcNames.get(bodyId));
    }

    private void readProfile(Facts.SeenEntity row) {
        try {
            profiles.put(row.id(), new PlayerProfile(row.id(), row.name(), row.texture()));
        } catch (IllegalArgumentException ignored) {
            // Ignore malformed profiles in recordings.
        }
    }

    @Override
    public Optional<PlayerProfile> profile(int entityId) {
        return Optional.ofNullable(profiles.get(entityId));
    }

    @Override
    public boolean profilesAvailable() {
        return wanted() && bodiesAvailable && bodyWatches.containsKey("minecraft:player");
    }

    private final Map<Vec3, Boolean> lit = new HashMap<>();
    private final Map<Integer, List<String>> armor = new HashMap<>();
    private boolean litAvailable = true;
    private boolean armorAvailable = true;

    @Override public boolean blockLitAvailable() { return available && litAvailable; }
    @Override public boolean bodyArmorAvailable() { return bodiesAvailable && armorAvailable; }
    public void blockLitAvailable(boolean enabled) { litAvailable = enabled; }
    public void bodyArmorAvailable(boolean enabled) { armorAvailable = enabled; }

    @Override public Optional<Boolean> blockLit(Vec3 position) {
        return blockLitAvailable() ? Optional.ofNullable(lit.get(position)) : Optional.empty();
    }

    @Override public List<String> bodyArmor(int id) {
        return bodyArmorAvailable() ? armor.getOrDefault(id, List.of()) : List.of();
    }
}
