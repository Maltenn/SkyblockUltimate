package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * Leaves players who stand in an NPC undrawn, so the NPC can be seen. Drawing only: the game still knows where they
 * are, and party members stay. Nobody is hidden before the party is known or a request for it had two seconds.
 */
@RegisterFeature(id = "performance.quiet_npcs", enabledByDefault = false)
public final class QuietNpcs implements Feature {
    public static final Setting<Long> DISTANCE = Setting.wholeNumber("performance.quiet_npcs.distance", 2, 1, 4);

    /** Source: live recordings 2026-12-17, the line below every NPC's name; VERIFIED */
    static final TextPattern CLICK = TextPattern.of("nametag.npc.click", "CLICK", "CLICK");

    /** Few strangers there, and those are guests or your team. */
    private static final Set<String> NOT_HERE = Set.of("private_island", "garden", "dungeon", "kuudras_hollow");
    private static final int WAIT_TICKS = 40;

    /** One matcher for all name tags of every read. */
    private final Matcher click = CLICK.compiled().matcher("");
    private Settings settings;
    private Values values;
    private Party party;
    private RenderLimits.Handle limits;
    private Limits applied;
    private Set<Vec3> npcs;
    private PartyInfo roster;
    private boolean asked, ready;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        party = context.service(Party.class);
        var mobs = context.service(Mobs.class);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        applied = Limits.NONE;
        npcs = Set.of();
        roster = context.service(SkyblockState.class).party().orElse(null);
        ready = roster != null;
        asked = ready;
        context.own(mobs.need());
        context.on(PartyChanged.class, event -> {
            roster = event.party();
            ready = true;
            apply();
        });
        context.on(MobsUpdated.class, ignored -> {
            boolean moved = read(mobs);
            if (!npcs.isEmpty() && !asked) {
                asked = true;
                // Hypixel's own party packet, never chat.
                if (party.available() && party.refresh()) context.scheduler().after(WAIT_TICKS, () -> {
                    ready = true;
                    apply();
                });
                else {
                    ready = true;
                    moved = true;
                }
            }
            // A party member can come into this lobby later: only then does the name have an answer.
            if (moved || roster != null && !roster.others().isEmpty()) apply();
        });
        context.own(settings.onChange(DISTANCE, ignored -> apply()));
    }

    /** Whether the NPCs in sight are others than before. */
    private boolean read(Mobs mobs) {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        Set<Vec3> found = Set.of();
        if (!island.isEmpty() && !NOT_HERE.contains(island)) {
            for (var tag : mobs.nameTags()) {
                if (!click.reset(tag.text()).matches()) continue;
                if (found.isEmpty()) found = new HashSet<>();
                found.add(tag.position());
            }
        }
        if (found.equals(npcs)) return false;
        npcs = found;
        return true;
    }

    private void apply() {
        Limits next = Limits.NONE;
        if (ready && !npcs.isEmpty()) {
            double far = settings.get(DISTANCE);
            // The line's own place is a quarter block below the NPC's feet.
            Set<Box> boxes = npcs.stream().map(at -> new Box(at.add(-far, -1, -far), at.add(far, 2, far)))
                    .collect(Collectors.toSet());
            Set<String> keep = roster == null ? Set.of() : roster.others().stream()
                    .flatMap(member -> party.name(member.uuid()).stream()).collect(Collectors.toSet());
            next = Limits.of(new Local(boxes, keep, Set.of(), Set.of()));
        }
        if (next.equals(applied)) return;
        applied = next;
        limits.set(next);
    }
}
