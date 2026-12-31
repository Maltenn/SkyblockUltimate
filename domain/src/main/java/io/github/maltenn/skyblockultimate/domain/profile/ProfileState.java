package io.github.maltenn.skyblockultimate.domain.profile;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * The SkyBlock profile: its name from the join message or the tab list, and its UUID from the
 * {@code Profile ID:} line. Posts {@link ProfileChanged} when the name changes.
 *
 * <p>The join messages arrive before the Hypixel Mod API reports the SkyBlock location, so the
 * profile is remembered at once and published as a value when SkyBlock is entered.
 *
 * <p>On a warp the {@code Profile ID:} line comes about 3.4 seconds after the connection, the name in the tab list after
 * less than one (live recordings of 2026-12-14 and 2026-12-29). So the id a name had last is taken until the line says
 * it: a menu opened right after a warp then counts. A name that never had an id waits for the line, as before.
 */
public final class ProfileState {
    /** Owner id for chat registrations and error reports. */
    public static final Id OWNER = Id.of("domain.profile");

    /** Source: live recording 2026-12-14; SkyHanni HypixelData.kt; VERIFIED */
    public static final TextPattern JOINED = TextPattern.anchored(
            "chat.profile.joined", "You are playing on profile: ",
            "You are playing on profile: (?<profile>\\w+)(?: \\((?<kind>Co-op|Island|Ironman|Stranded|Bingo)\\))?",
            "You are playing on profile: Banana", "You are playing on profile: Apple (Co-op)",
            "You are playing on profile: Blueberry (Co-op)");
    /** Source: live recording 2026-12-14; SkyHanni HypixelData.kt, ChatFilter.kt; VERIFIED */
    public static final TextPattern PROFILE_ID = TextPattern.anchored(
            "chat.profile.id", "Profile ID: ",
            "Profile ID: (?<id>[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})",
            "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");

    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private final PublishedValues values;
    private final SimpleEventBus events;
    private String name;
    private String id;
    private boolean onSkyblock;
    private boolean alpha;
    /** From the join line. Null when it does not tell. */
    private Boolean coop;
    private UnaryOperator<String> keys = UnaryOperator.identity();
    private Consumer<Runnable> later = again -> { };
    private boolean asking;
    private UnaryOperator<String> remembered = name -> null;
    private BiConsumer<String, String> remember = (name, id) -> { };

    public ProfileState(PublishedValues values, SimpleEventBus events) {
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni HypixelData.kt", JOINED, PROFILE_ID);
    }

    /** Listens for the join lines. The subscriptions live as long as the session. */
    public void listen(ChatPatterns chat) {
        chat.on(OWNER, JOINED, match -> {
            seen(match.group("profile"));
            String kind = match.group("kind");
            // An Ironman co-op may well say "Ironman" here, so another word leaves it open.
            coop = kind == null ? Boolean.FALSE : kind.equals("Co-op") ? Boolean.TRUE : null;
            publishCoop();
        });
        chat.on(OWNER, PROFILE_ID, match -> {
            id = match.group("id");
            publishId();
        });
    }

    /** The profile name, as read anywhere. */
    public void seen(String profileName) {
        Objects.requireNonNull(profileName);
        if (profileName.equals(name)) {
            return;
        }
        Optional<String> previous = Optional.ofNullable(name);
        if (previous.isPresent()) {
            id = null;
            values.clear(SkyblockValues.PROFILE_ID);
            coop = null;
            publishCoop();
        }
        name = profileName;
        if (onSkyblock) {
            values.set(SkyblockValues.PROFILE, name);
        }
        events.post(new ProfileChanged(previous, name));
        if (id == null) {
            String last = remembered.apply(rememberedName());
            if (last != null && UUID.matcher(last).matches()) {
                id = last;
                publishId();
            }
        }
    }

    /** A profile copied to the Alpha network keeps its name, one made there may have a name of the main network. */
    private String rememberedName() {
        return alpha ? Profiles.ALPHA_PREFIX + name : name;
    }

    public Optional<String> name() {
        return Optional.ofNullable(name);
    }

    public void enterSkyblock() {
        onSkyblock = true;
        if (name != null) {
            values.set(SkyblockValues.PROFILE, name);
        }
        publishCoop();
        publishId();
    }

    /**
     * Turns the id into the key everything of this player is kept under. Set it before the first join.
     *
     * @param next gives null while it cannot tell. The id stays unknown then
     * @param soon runs a task in a moment, to ask again
     */
    public void keys(UnaryOperator<String> next, Consumer<Runnable> soon) {
        keys = Objects.requireNonNull(next);
        later = Objects.requireNonNull(soon);
    }

    /**
     * Where the id of each profile name is kept, for the account that plays.
     *
     * @param recall gives null for a name without one
     */
    public void memory(UnaryOperator<String> recall, BiConsumer<String, String> save) {
        remembered = Objects.requireNonNull(recall);
        remember = Objects.requireNonNull(save);
    }

    private void publishCoop() {
        if (onSkyblock && coop != null) values.set(SkyblockValues.COOP, coop);
        else values.clear(SkyblockValues.COOP);
    }

    public void network(boolean alpha) {
        if (this.alpha != alpha) {
            this.alpha = alpha;
            publishId();
        }
    }

    private void publishId() {
        if (!onSkyblock || id == null) return;
        String key = keys.apply(alpha ? Profiles.ALPHA_PREFIX + id : id);
        if (key != null) {
            values.set(SkyblockValues.PROFILE_ID, key);
            return;
        }
        values.clear(SkyblockValues.PROFILE_ID);
        if (asking) return;
        asking = true;
        later.accept(() -> {
            asking = false;
            publishId();
        });
    }

    public void leaveSkyblock() {
        // Not when the line comes: the sidebar may name the Alpha network after it.
        if (onSkyblock && name != null && id != null) remember.accept(rememberedName(), id);
        onSkyblock = false;
        values.withdrawAll();
    }

    /** Disconnected: the next join may be another account. */
    public void disconnect() {
        leaveSkyblock();
        name = null;
        alpha = false;
        coop = null;
        id = null;
    }
}
