package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The SkyBlock mobs near the player, read every few ticks while some feature needs them. Obtain
 * it with {@code context.service(Mobs.class)} and call {@link #need()} in {@code activate}
 * ({@code context.own(mobs.need())}); reading entities costs time, so nothing is read while no
 * feature needs it. Each read posts {@link MobsUpdated}.
 *
 * <p>Only entities the vanilla client shows are read: invisible bodies are left out.
 */
@Experimental
public interface Mobs {
    /** Turns reading on until the returned subscription is closed. */
    Subscription need();

    /** The mobs from the latest read, nearest first. Empty while nothing needs them or outside SkyBlock. */
    List<Mob> nearby();

    /** Request nearby vanilla block ids while holding need(). Close to release this request. */
    default Subscription watchBlocks(Set<String> blockIds) {
        return () -> {};
    }

    /** Request every vanilla block id, air included, in min..max (inclusive integer corners)
     * while holding need(). At most 1024 cells per request and 2048 in all. Larger requests
     * are ignored. Boxes centred over 40 blocks away or touching unloaded chunks are omitted
     * from that read, never partial. Close to release. */
    @Experimental
    default Subscription watchArea(Vec3 min, Vec3 max) { return () -> {}; }

    /** Request a 1x2x1 area at an integer corner in a loaded chunk at any distance while
     * holding need(). Only for validating candidate burrow surfaces. Never display, list or
     * reveal unseen blocks. At most 32 columns total, extras ignored. Unloaded columns are
     * absent from areas(). Close to release. */
    @Experimental
    default Subscription watchColumn(Vec3 corner) { return () -> {}; }

    /** Request the one block at an integer corner in a loaded chunk at any distance while holding need(), as a 1x1x1
     * area. Only for a fixed part of the room the player is in, such as a corner of its roof. Never display, list or
     * reveal unseen blocks. Shares the limit and rules of watchColumn. Close to release. */
    @Experimental
    default Subscription watchBlock(Vec3 corner) { return () -> {}; }

    /** Latest reads of the requested areas. */
    @Experimental
    default List<BlockArea> areas() { return List.of(); }

    /** Whether complete area reads are supported. */
    @Experimental
    default boolean areasAvailable() { return false; }

    /** Like {@link #watchBlocks(Set)}, also requesting placed blocks of these ids within
     * horizontal blocks sideways (clamped to 12..32) and vertical blocks up or down
     * (clamped to 0..12) from the player. Older readers retain their normal range. */
    @Experimental
    default Subscription watchBlocks(Set<String> blockIds, int horizontal, int vertical) {
        return watchBlocks(blockIds);
    }

    /** Latest watched blocks, nearest first. */
    default List<BlockSeen> blocks() {
        return List.of();
    }

    /** Way the body of a watched block's holder faces in the latest read, in degrees as the game counts them
     * (0 south, 90 west). Known for what giants hold. Empty for other holders and older recordings. */
    @Experimental
    default OptionalDouble holderYaw(int entityId) {
        return OptionalDouble.empty();
    }

    /** Whether placed blocks can be read. */
    default boolean blocksAvailable() {
        return false;
    }

    /** Vanilla id directly above a watched placed block at its integer corner, including
     * {@code minecraft:air}. Empty for unreported positions or unavailable reads. */
    @Experimental
    default Optional<String> blockAbove(Vec3 position) {
        return Optional.empty();
    }

    /** Whether the placed scan can read blocks above matches this session. */
    @Experimental
    default boolean blockAboveAvailable() {
        return false;
    }

    /** Powered state of a watched placed block at its integer corner, for blocks with a
     * powered state such as {@code minecraft:lever}. Empty for other blocks, unreported
     * positions or unavailable reads. */
    @Experimental
    default Optional<Boolean> blockPowered(Vec3 position) {
        return Optional.empty();
    }

    /** Whether the placed scan can read powered states this session. */
    @Experimental
    default boolean blockPoweredAvailable() {
        return false;
    }

    /** Lowercase horizontal facing (north, east, south, west) of a watched placed block at its
     * integer corner, for blocks with a horizontal facing state such as glazed terracotta.
     * Empty for other blocks, unreported positions or unavailable reads. */
    @Experimental
    default Optional<String> blockFacing(Vec3 position) {
        return Optional.empty();
    }

    /** Whether the placed scan can read horizontal facings this session. */
    @Experimental
    default boolean blockFacingAvailable() {
        return false;
    }

    /** Count held in a watched placed block's state at its integer corner, for blocks that stack
     * in one space: {@code pickles} of {@code minecraft:sea_pickle} (1–4). Empty for other blocks,
     * unreported positions or unavailable reads. */
    @Experimental
    default OptionalInt blockCount(Vec3 position) {
        return OptionalInt.empty();
    }

    /** Whether the placed scan can read block counts this session. */
    @Experimental
    default boolean blockCountAvailable() {
        return false;
    }

    /** Watch vanilla types while holding {@link #need()}. Also accepts the non-living
     * minecraft:fishing_bobber within 48 blocks. Otherwise only visible living entities qualify,
     * never invisible entities or armour stands. Watched bodies at least 4 blocks wide are also
     * read up to 128 blocks away. Close to release the request. */
    @Experimental
    default Subscription watchBodies(Set<String> typeIds) {
        return () -> {};
    }

    /** Also post {@link BodyHurt} for the bodies asked for with {@link #watchBodies}. Close to release the request. */
    @Experimental
    default Subscription watchHurts() {
        return () -> {};
    }

    /** Watched visible living bodies, nearest first, only while someone holds {@link #need()}. */
    @Experimental
    default List<BodySeen> bodies() {
        return List.of();
    }

    /** Whether visible living body types can be read. */
    @Experimental
    default boolean bodiesAvailable() {
        return false;
    }

    /** All names including non-mobs. Filled only while someone holds {@link #need()}. */
    default List<NameTag> nameTags() {
        return List.of();
    }

    /** Unnamed head stands. Filled only while someone holds {@link #need()}. */
    default List<HeadStand> heads() {
        return List.of();
    }

    /** Whether heads can be read this session. Where they cannot, an empty {@link #heads()} proves nothing. */
    @Experimental
    default boolean headsAvailable() {
        return true;
    }

    /** Also read the item names of the heads in {@link #heads()} while holding {@link #need()}. Close to release. */
    @Experimental
    default Subscription watchHeadNames() {
        return () -> {};
    }

    /** Plain name of the head a stand from {@link #heads()} wears, by its id in the latest read. Empty
     * for a head without a name of its own, an unknown id or while nobody watches names. */
    @Experimental
    default Optional<String> headName(int standId) {
        return Optional.empty();
    }

    /** Unnamed stands holding a player head in the main hand. Filled only while someone holds {@link #need()}. */
    @Experimental
    default List<HeadStand> heldHeads() {
        return List.of();
    }

    /** Box of a stand from {@link #heads()} or {@link #heldHeads()} in the latest read.
     * Empty for a marker stand with no size, an unknown id or an unreported stand. */
    @Experimental
    default Optional<Box> headBox(int standId) {
        return Optional.empty();
    }

    /** Read frames holding these vanilla item ids while holding {@link #need()}. Close to release. */
    @Experimental
    default Subscription watchFrames(Set<String> itemIds) {
        return () -> {};
    }

    /** Watched framed items from the latest read, nearest first. */
    @Experimental
    default List<FramedItem> framedItems() {
        return List.of();
    }

    /** Whether framed items can be read this session. */
    @Experimental
    default boolean framedItemsAvailable() {
        return false;
    }

    /** Read unnamed visible stands whose head slot holds these SkyBlock item ids while holding
     * {@link #need()}. Close to release. */
    @Experimental
    default Subscription watchWorn(Set<String> skyblockIds) {
        return () -> {};
    }

    /** Watched worn items from the latest read, nearest first. */
    @Experimental
    default List<WornItem> wornItems() {
        return List.of();
    }

    /** Whether worn items can be read this session. */
    @Experimental
    default boolean wornItemsAvailable() {
        return false;
    }

    /** Read item displays showing these vanilla or SkyBlock item ids within 48 blocks while holding
     * {@link #need()}. {@code texture:<hash>} matches a player head by its skin. Close to release. */
    @Experimental
    default Subscription watchShown(Set<String> itemIds) {
        return () -> {};
    }

    /** Watched item displays from the latest read, nearest first. */
    @Experimental
    default List<ShownItem> shownItems() {
        return List.of();
    }

    /** Whether item displays can be read this session. */
    @Experimental
    default boolean shownItemsAvailable() {
        return false;
    }

    /** Read texts lying flat within 3 blocks while holding {@link #need()}. Close to release. */
    @Experimental
    default Subscription watchArrows() {
        return () -> {};
    }

    /** Flat texts from the latest read, only while someone watches them. */
    @Experimental
    default List<FloatingArrow> arrows() {
        return List.of();
    }

    /** Read the words of floating text displays while holding {@link #need()}. Close to release. */
    @Experimental
    default Subscription watchTexts() {
        return () -> {};
    }

    /** Floating text displays from the latest read, line breaks as spaces, only while someone watches them. */
    @Experimental
    default List<NameTag> texts() {
        return List.of();
    }

    /** Read items that unnamed stands show inside these vanilla blocks while holding {@link #need()}: stands
     * with nothing but the item on their head. Only items the player can see right now, through air and
     * see-through blocks, are read: never one behind or inside an opaque block. Close to release. */
    @Experimental
    default Subscription watchEncased(Set<String> blockIds) {
        return () -> {};
    }

    /** Watched encased items from the latest read, nearest first. */
    @Experimental
    default List<EncasedItem> encasedItems() {
        return List.of();
    }

    /** Whether encased items can be read this session. */
    @Experimental
    default boolean encasedItemsAvailable() {
        return false;
    }

    /** Read Endermen carrying these vanilla blocks while holding {@link #need()}. Unlike {@link #watchBlocks}
     * this never looks at placed blocks, so it costs next to nothing. Close to release. */
    @Experimental
    default Subscription watchCarried(Set<String> blockIds) {
        return () -> {};
    }

    /** Watched carried blocks from the latest read, nearest first. */
    @Experimental
    default List<CarriedBlock> carriedBlocks() {
        return List.of();
    }

    /** Whether carried blocks can be read this session. */
    @Experimental
    default boolean carriedBlocksAvailable() {
        return false;
    }

    /** Item frames with loaded map pictures in the latest scan. */
    default List<MapFrame> mapFrames() {
        return List.of();
    }

    /** Button block positions near framed maps in the latest scan. */
    default List<Vec3> buttons() {
        return List.of();
    }

    /** Position at the same read. Filled only while someone holds {@link #need()}. */
    default Optional<Vec3> player() {
        return Optional.empty();
    }

    /**
     * Colour (0xRRGGBB) of the first character that is neither blank nor one of Hypixel's icons on the
     * tag line that names the mob, in the latest read. Empty for an unknown mob, an uncoloured character or unavailable colours.
     * Filled only while someone holds {@link #need()}.
     */
    @Experimental
    default OptionalInt tagColor(int mobId) {
        return OptionalInt.empty();
    }

    /** Whether name-tag colours can be read this session. */
    @Experimental
    default boolean tagColorsAvailable() {
        return false;
    }

    /** What the mob with this id is riding in the latest read. Filled only while someone holds {@link #need()}. */
    default Optional<Ride> riding(int mobId) {
        return Optional.empty();
    }

    /** Whether a visible rider sits on this body in the latest read. */
    default boolean hasRider(int bodyId) {
        return false;
    }

    /** Whether riding can be read at all. */
    default boolean ridingAvailable() {
        return false;
    }

    /** What the player holds on a leash in the latest read, within 48 blocks. Other players' leashes
     * are left out. Filled only while someone holds {@link #need()}. */
    @Experimental
    default List<LeashEnd> leashed() {
        return List.of();
    }

    /** Whether leashes can be read this session. */
    @Experimental
    default boolean leashesAvailable() {
        return false;
    }

    /** Place of a shown name tag by its entity id, also one whose text is only spaces and that
     * {@link #nameTags()} therefore leaves out, such as a coloured bar. */
    @Experimental
    default Optional<Vec3> tagPosition(int entityId) {
        return nameTags().stream().filter(tag -> tag.id() == entityId).map(NameTag::position).findFirst();
    }

    /**
     * Whether this is only the name tag of a mob that just died. The tag stays for about a second under an id of its
     * own, first with the old health and then with none. Ask before you call a mob new.
     */
    @Experimental
    default boolean leftOver(Mob mob) {
        return false;
    }

    /** Your own slayer boss, if one is near. */
    default Optional<Mob> ownBoss() {
        return nearby().stream().filter(m -> m.boss() && m.ownedByPlayer()).findFirst();
    }

    /** Real player by {@link BodySeen#id()}, only with {@link #need()} and
     * {@code watchBodies(Set.of("minecraft:player"))}. */
    @Experimental
    default Optional<PlayerProfile> profile(int entityId) {
        return Optional.empty();
    }

    /** Trimmed name of an NPC drawn as a player, by {@link BodySeen#id()}, as Hypixel writes it on
     * the NPC's own profile. Empty for real players. Needs the same requests as {@link #profile}. */
    @Experimental
    default Optional<String> npcName(int bodyId) {
        return Optional.empty();
    }

    /** Whether visible real player profiles are available under the current body watch and demand. */
    @Experimental
    default boolean profilesAvailable() {
        return false;
    }

    /** Visible equipment of watched bodies, head to feet. Empty slots use "", unavailable reads an empty list. */
    @Experimental
    default List<String> bodyArmor(int bodyId) { return List.of(); }

    @Experimental
    default boolean bodyArmorAvailable() { return false; }

    /** The lit property of a watched placed block, if present. */
    @Experimental
    default Optional<Boolean> blockLit(Vec3 position) { return Optional.empty(); }

    @Experimental
    default boolean blockLitAvailable() { return false; }
}
