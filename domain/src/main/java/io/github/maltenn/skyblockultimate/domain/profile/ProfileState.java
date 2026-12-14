package io.github.maltenn.skyblockultimate.domain.profile;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.Objects;
import java.util.Optional;

/**
 * The SkyBlock profile: its name from the join message or the tab list, and its UUID from the
 * {@code Profile ID:} line. Posts {@link ProfileChanged} when the name changes.
 *
 * <p>The join messages arrive before the Hypixel Mod API reports the SkyBlock location, so the
 * profile is remembered at once and published as a value when SkyBlock is entered.
 */
public final class ProfileState {
    /** Owner id for chat registrations and error reports. */
    public static final Id OWNER = Id.of("domain.profile");

    public static final TextPattern JOINED = TextPattern.anchored(
            "chat.profile.joined", "You are playing on profile: ",
            "You are playing on profile: (?<profile>\\w+)(?: \\((?<kind>Co-op|Island|Ironman|Stranded|Bingo)\\))?",
            "You are playing on profile: Banana", "You are playing on profile: Apple (Co-op)");
    public static final TextPattern PROFILE_ID = TextPattern.anchored(
            "chat.profile.id", "Profile ID: ",
            "Profile ID: (?<id>[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})",
            "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");

    private final PublishedValues values;
    private final SimpleEventBus events;
    private String name;
    private String id;
    private boolean onSkyblock;

    public ProfileState(PublishedValues values, SimpleEventBus events) {
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
    }

    public static void register(PatternCatalog catalog) {
        for (TextPattern pattern : new TextPattern[] {JOINED, PROFILE_ID}) {
            String key = pattern.key().value();
            catalog.add(pattern, LiveEvidence.confidence(key, Confidence.OBSERVED),
                    LiveEvidence.source(key, "reference-mod pattern tests"));
        }
    }

    /** Listens for the join lines. The subscriptions live as long as the session. */
    public void listen(ChatPatterns chat) {
        chat.on(OWNER, JOINED, match -> seen(match.group("profile")));
        chat.on(OWNER, PROFILE_ID, match -> {
            id = match.group("id");
            if (onSkyblock) {
                values.set(SkyblockValues.PROFILE_ID, id);
            }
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
        }
        name = profileName;
        if (onSkyblock) {
            values.set(SkyblockValues.PROFILE, name);
        }
        events.post(new ProfileChanged(previous, name));
    }

    public Optional<String> name() {
        return Optional.ofNullable(name);
    }

    public void enterSkyblock() {
        onSkyblock = true;
        if (name != null) {
            values.set(SkyblockValues.PROFILE, name);
        }
        if (id != null) {
            values.set(SkyblockValues.PROFILE_ID, id);
        }
    }

    public void leaveSkyblock() {
        onSkyblock = false;
        values.withdrawAll();
    }

    /** Disconnected: the next join may be another account. */
    public void disconnect() {
        leaveSkyblock();
        name = null;
        id = null;
    }
}
