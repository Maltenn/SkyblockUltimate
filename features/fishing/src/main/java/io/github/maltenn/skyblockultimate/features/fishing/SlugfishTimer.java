package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

/** Tells which bite can be a Slugfish, only while you want one. */
@RegisterFeature(id = "fishing.slugfish")
public final class SlugfishTimer implements Feature {
    private static final String PREFIX = "fishing.slugfish.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "wanted", "wanted", "always");
    public static final Setting<Boolean> EARLY = Setting.toggle(PREFIX + "early", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.slugfish_seconds", Long.class);

    /** Source: SkyHanni CrimsonIsleReputationHelper.kt tab line (its " ✖ Slugfish x1"); OBSERVED */
    static final TextPattern QUEST = TextPattern.anchored("tab.fishing.slugfish_quest", "Slugfish",
            "\\s*(?<status>[✖✔]) Slugfish(?: x(?<amount>\\d{1,3}))?", " ✖ Slugfish x1", " ✔ Slugfish x1");
    /** The last few kinds of a rank are worth waiting for. Before that any fish helps. */
    private static final int LAST_KINDS = 3;

    private record View(SlugClock.State state, long seconds, int step) {}
    private static final ValueKey<View> CARD = ValueKey.of("fishing.slugfish_card", View.class);

    /** The tab keeps its cross until the reward is claimed, so catches for the quest are counted here. */
    private static final class Quest {
        private int asked, caught;
    }
    private static final AcrossWarps<Quest> QUEST_STATE = new AcrossWarps<>(Quest::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private PetHistory pets;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<View> card;
    private Quest quest;
    private SkyblockState state;
    private int slug = -1;
    private boolean biting, ready;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        pets = context.service(PetHistory.class);
        seconds = context.own(values.publish(SECONDS));
        card = context.own(values.publish(CARD));
        settings.get(EARLY);
        settings.get(SOUND);
        state = context.service(SkyblockState.class);
        profile();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.on(PetReading.class, reading -> {
            slug = level(reading);
            update();
        });
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Faction Quests")) event.widget().ifPresent(widget -> quest(widget.lines()));
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FishingTracker.TROPHY, match -> {
            if (quest.asked > 0 && match.group("fish").equalsIgnoreCase("Slugfish")) {
                quest.caught += FishingTracker.trophyCount(match);
                update();
            }
        }));
        // The collection's own reading of a profile comes after this one.
        for (var key : List.of(TrophyCollectionFeature.NEXT_RANK, TrophyCollectionFeature.TIER_MASKS)) {
            context.own(values.observe(key, ignored -> update()));
        }
        for (var key : List.of(TrophyCollectionFeature.NEXT_GOAL, TrophyCollectionFeature.NEXT_PROGRESS)) {
            context.own(values.observe(key, ignored -> update()));
        }
        for (var key : List.of(SkyblockValues.BOBBER_TENTHS, SkyblockValues.BITE_COUNTDOWN_TENTHS)) {
            context.own(values.observe(key, ignored -> update()));
        }
        context.own(values.observe(SkyblockValues.BITE, ignored -> update()));
        context.own(settings.onChange(WHEN, ignored -> update()));
        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.slugfish").name("Slugfish")
                .placement(Placement.below(Id.of("fishing.volcano"), 4)).takesTurns("fishing.tracker", 20)
                .show(Show.WHEN_ACTIVE).activity(CARD)
                .happening(v -> v.get(CARD).isPresent()).content(SlugfishTimer::content)
                .preview(CARD, new View(SlugClock.State.WAIT, 8, 12)).build()));
    }

    private void profile() {
        var key = Profiles.key(values);
        quest = key.map(id -> QUEST_STATE.of(values, id)).orElseGet(Quest::new);
        slug = key.flatMap(pets::last).map(SlugfishTimer::level).orElse(-1);
        // The tab list comes seconds before the profile id and does not repeat itself.
        for (var widget : state.tabList().widgets()) {
            if (widget.name().equals("Faction Quests")) quest(widget.lines());
        }
        update();
    }

    private static int level(PetReading pet) {
        return !pet.dismissed() && pet.name().equalsIgnoreCase("Slug") ? pet.level() : -1;
    }

    private void quest(List<String> lines) {
        // Right after a warp the widget can be there without its lines.
        if (lines.stream().allMatch(String::isBlank)) return;
        int asked = 0;
        for (String line : lines) {
            var match = QUEST.compiled().matcher(line);
            if (!match.matches() || !match.group("status").equals("✖")) continue;
            asked = match.group("amount") == null ? 1 : Integer.parseInt(match.group("amount"));
        }
        if (asked == 0) quest.caught = 0;
        quest.asked = asked;
        update();
    }

    private boolean wanted() {
        if (settings.get(WHEN).equals("always") || slug >= 0 || quest.asked > quest.caught) return true;
        String rank = values.get(TrophyCollectionFeature.NEXT_RANK).orElse("");
        String masks = values.get(TrophyCollectionFeature.TIER_MASKS).orElse("");
        int index = TrophyCatalog.all().indexOf(TrophyCatalog.byKey("slugfish").orElseThrow());
        if (rank.isEmpty() || index >= masks.length()) return false;
        long missing = values.get(TrophyCollectionFeature.NEXT_GOAL).orElse(0L)
                - values.get(TrophyCollectionFeature.NEXT_PROGRESS).orElse(0L);
        int tiers = Character.digit(masks.charAt(index), 16);
        return missing > 0 && missing <= LAST_KINDS && lacks(rank, tiers);
    }

    /** Whether Slugfish is one of the kinds this rank still needs. Higher tiers count for a lower one. */
    static boolean lacks(String rank, int tiers) {
        return switch (rank) {
            case "novice" -> tiers == 0;
            case "adept" -> tiers < 2;
            case "expert" -> tiers < 4;
            case "master" -> tiers != 15;
            default -> false;
        };
    }

    private void update() {
        long elapsed = values.get(SkyblockValues.BOBBER_TENTHS).orElse(0L);
        // Zero while the bobber still flies. The clock starts in the lava, the later of the two possible starts.
        if (elapsed <= 0 || !values.get(SkyblockValues.BOBBER_LIQUID).orElse("").equals("lava")
                || !Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("crimson_isle") || !wanted()) {
            biting = ready = false;
            seconds.clear();
            card.clear();
            return;
        }
        long goal = SlugClock.goal(Math.max(0, slug));
        boolean bite = values.get(SkyblockValues.BITE).orElse(false);
        var state = SlugClock.state(elapsed, goal, bite, values.get(SkyblockValues.BITE_COUNTDOWN_TENTHS).orElse(-1L));
        long left = Math.max(0, (goal - elapsed + 9) / 10);
        seconds.set(left);
        card.set(new View(state, left, (int) Math.min(20, elapsed * 20 / goal)));
        if (bite && !biting && state == SlugClock.State.SKIP && settings.get(EARLY)) {
            alerts.urgent("Too early for a Slugfish · " + left + "s left", 1.5);
        }
        biting = bite;
        if (elapsed >= goal && !ready) {
            ready = true;
            triggers.fire(Id.of("fishing.slugfish_ready"), Map.of("seconds", goal / 10));
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
        }
    }

    static Element content(ValueReader reader) {
        View view = reader.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        Tone tone = switch (view.state()) {
            case WAIT -> Tone.NEUTRAL;
            case SKIP -> Tone.WARNING;
            case READY, REEL -> Tone.SUCCESS;
        };
        String text = switch (view.state()) {
            case WAIT -> "in " + view.seconds() + "s";
            case SKIP -> "in " + view.seconds() + "s · skip this bite";
            case READY -> "Next bite counts";
            case REEL -> "Reel in";
        };
        return Ui.card(Ui.header("Slugfish", Ui.value(text, tone)),
                List.of(Ui.meter(view.step() / 20f, tone)));
    }
}
