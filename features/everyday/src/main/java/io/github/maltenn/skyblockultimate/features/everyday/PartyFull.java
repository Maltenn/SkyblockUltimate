package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/** Says once that the group from the Party Finder is complete, for whoever waits in another menu or window. */
@RegisterFeature(id = "everyday.party_full")
public final class PartyFull implements Feature {
    public static final Setting<Boolean> FLASH = Setting.toggle("everyday.party_full.flash", false);
    private static final int CATACOMBS = 5, KUUDRA = 4;
    /** Without news from the Party Finder for this long, the group is no longer waiting. */
    static final long OPEN_MILLIS = 60 * 60_000;

    /** A warp in between changes nothing about the group. */
    private static final class Group {
        /** Players it needs, 0 while no group is open. */
        int size;
        long heard;
        boolean told;
    }

    private static final AcrossWarps<Group> GROUP = new AcrossWarps<>(Group::new);
    private Group group;
    private InstantSource clock;
    private Party party;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var settings = context.service(Settings.class);
        var alerts = context.service(Alerts.class);
        var chat = context.service(ChatPatterns.class);
        clock = context.service(InstantSource.class);
        party = context.service(Party.class);
        group = GROUP.of(values);
        var owner = context.featureId();
        context.own(chat.on(owner, PartyPatterns.FINDER_QUEUED, line -> {
            group.told = false;
            open(line.group("finder").equals("dungeon") ? CATACOMBS : KUUDRA);
        }));
        context.own(chat.on(owner, PartyPatterns.FINDER_JOINED, this::joined));
        context.own(chat.on(owner, PartyPatterns.FINDER_DELISTED, line -> close()));
        context.own(chat.on(owner, ChatChannelPatterns.GONE, line -> close()));
        // The roster says who is left, and with that whether the group fills a second time.
        context.own(chat.on(owner, PartyPatterns.MEMBER_LEFT, line -> ask()));
        context.own(chat.on(owner, PartyPatterns.MEMBER_OFFLINE, line -> ask()));
        // Arriving in a run ends the wait. A group opened there, after the boss, is for the next run.
        Runnable arrived = () -> {
            if (InFight.dungeon(values) || InFight.kuudra(values)) close();
            else ask();
        };
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arrived.run()));
        arrived.run();
        context.on(PartyChanged.class, change -> {
            if (InFight.dungeon(values) || InFight.kuudra(values) || group.size == 0 || clock.millis() - group.heard > OPEN_MILLIS) return;
            int here = change.party().members().size();
            if (here < group.size) {
                group.told = false;
                return;
            }
            if (group.told) return;
            group.told = true;
            alerts.line("Party full · " + here + " of " + group.size, 6);
            alerts.sound(Alerts.Sound.BELL);
            if (settings.get(FLASH)) alerts.attention();
        });
    }

    /** Also the player's own line when joining a group of somebody else. */
    private void joined(TextMatch line) {
        open(line.group("detail").startsWith("Combat") ? KUUDRA : CATACOMBS);
    }

    private void open(int size) {
        group.size = size;
        group.heard = clock.millis();
        ask();
    }

    private void ask() {
        if (group.size > 0) party.refresh();
    }

    private void close() {
        group.size = 0;
        group.told = false;
    }
}
