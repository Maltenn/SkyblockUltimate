package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** A friend's rare catch or cocoon, read from the line their mod writes to the party. Nothing is sent. */
@RegisterFeature(id = "fishing.party_catches")
public final class PartyCatches implements Feature {
    private static final String PREFIX = "fishing.party_catches.";
    public static final Setting<Boolean> COCOONS = Setting.toggle(PREFIX + "cocoons", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    /** Two mods of one friend can both write a line. */
    private static final Duration REPEAT = Duration.ofSeconds(5);
    /** No sea creature, but Feesh writes it to the party like one, unless its user turns that off. Source: Feesh
     * SeaCreatures.kt and AlertableSeaCreatureTypes.kt. */
    private static final Species VANQUISHER = new Species("vanquisher", "Vanquisher", "crimson", "epic", true, List.of());

    private final Map<String, Instant> last = new HashMap<>();
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Party party;
    private PlayerPosition position;
    private InstantSource clock;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        party = context.service(Party.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        settings.get(COCOONS);
        settings.get(SOUND);
        ChatPatterns chat = context.service(ChatPatterns.class);
        for (TextPattern pattern : PartyCatchPatterns.ALL) {
            context.own(chat.on(context.featureId(), pattern, match -> line(pattern, match)));
        }
    }

    private void line(TextPattern pattern, TextMatch match) {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (island.equals("dungeon") || island.equals("kuudra") || island.equals("kuudras_hollow")) return;
        String player = match.group("player");
        if (party.localName().filter(player::equalsIgnoreCase).isPresent()) return;
        boolean cocoon = pattern == PartyCatchPatterns.SKYHANNI_COCOON
                || (pattern == PartyCatchPatterns.FEESH || pattern == PartyCatchPatterns.RFU) && match.group("cocoon") != null;
        boolean doubled = pattern != PartyCatchPatterns.SKYHANNI_COCOON && match.group("double") != null;
        Species species = species(match.group("creature"), doubled).orElse(null);
        if (species == null || cocoon && !settings.get(COCOONS)) return;
        Instant now = clock.instant();
        last.values().removeIf(at -> !now.isBefore(at.plus(REPEAT)));
        if (last.putIfAbsent(player.toLowerCase(Locale.ROOT) + " " + species.key() + " " + cocoon, now) != null) return;

        var friend = party.uuid(player);
        Optional<Vec3> place = pattern == PartyCatchPatterns.OURS
                ? Optional.of(new Vec3(match.number("x"), match.number("y"), match.number("z")))
                : friend.flatMap(party::position);
        // Coordinates of someone on another island say nothing about how far that is.
        boolean here = friend.isPresent() || !party.available();
        long distance = here && place.isPresent() && position.feet().isPresent()
                ? Math.round(position.feet().get().distanceTo(place.get())) : -1;
        triggers.fire(Id.of("fishing.party_catch"), Map.of("species", species.key(), "name", species.name(),
                "rarity", species.rarity(), "count", doubled ? 2 : 1, "cocooned", cocoon, "distance", distance));
        String text = player + (cocoon ? " cocooned " : " caught ") + (doubled ? "2x " : "") + species.name()
                + (distance >= 0 ? " · " + distance + " m" : "");
        // A catch in another lobby is never the creature that comes into view here.
        boolean news = !here || cocoon || SameCatch.of(values).news(SameCatch.Source.PARTY, species.key(), doubled ? 2 : 1, now);
        if (here && news) {
            alerts.notice("minecraft:prismarine_crystals", text, 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
        } else {
            alerts.line(text, 3);
        }
    }

    /** Only creatures worth running for. SkyHanni calls the Loch Emperor "The Sea Emperor" (Feesh maps it too). */
    static Optional<Species> species(String name, boolean plural) {
        String wanted = name.strip();
        if (wanted.equalsIgnoreCase("The Sea Emperor")) wanted = "The Loch Emperor";
        if (wanted.equalsIgnoreCase(VANQUISHER.name())) return Optional.of(VANQUISHER);
        var found = SeaCreatureCatalog.rareByName(wanted);
        return found.isPresent() || !plural || !wanted.endsWith("s") ? found
                : species(wanted.substring(0, wanted.length() - 1), false);
    }
}
