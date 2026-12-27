package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.SlayerQuestPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One line when a pet for gathering is still out from before: at the start of a dungeon, Kuudra or Slayer quests, and
 * after a minute of another gathering skill. It learns from the player's own rounds, so it needs one to compare with.
 */
@RegisterFeature(id = "everyday.pet_check")
public final class PetCheck implements Feature {
    static final Set<String> GATHERING = Set.of("Farming", "Mining", "Foraging", "Fishing");
    private static final String SHARE = "Exp Share";
    /** Autopet and the player's own swap come first. */
    static final long WAIT_MILLIS = 8_000;
    /** This far into a round, the pet that is out is the one the player uses there. */
    static final long USED_MILLIS = 90_000;
    static final long STEADY_MILLIS = 60_000;
    /** A longer gap between two gains ends the steady minute. Bites are slow. */
    static final long GAP_MILLIS = 40_000;
    private static final int GAINS = 4;
    /** Slayer quests and gathering go on after a pause shorter than this. */
    static final long PAUSE_MILLIS = 10 * 60_000;

    /** One stretch of an activity. */
    private static final class Round {
        String server = "";
        long begun, last;
        boolean judged, learned;
    }

    /** One skill's gains without a long gap. */
    private static final class Steady {
        long since, last;
        int gains;
    }

    private static final class State {
        final Map<String, Round> rounds = new HashMap<>();
        final Map<String, Steady> skills = new HashMap<>();
        String now = "";
    }

    private static final Kept<State> STATE = new Kept<>(State::new);
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private Alerts alerts;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        PetReadings.READING.join(context);
        STATE.open(context);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SlayerQuestPatterns.STARTED,
                line -> begin("Slayer", "")));
        context.on(SkillXpGained.class, gain -> trained(gain.skill()));
        context.scheduler().every(20, this::look);
    }

    private void look() {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        String run = switch (island) {
            case "dungeon" -> "dungeon";
            case "kuudras_hollow" -> "Kuudra";
            default -> "";
        };
        var state = STATE.of(values);
        if (!run.isEmpty()) begin(run, values.get(SkyblockValues.SERVER).orElse(""));
        else if (state.now.equals("dungeon") || state.now.equals("Kuudra")) {
            // With its server known, the same run is told apart after a rejoin through the Hub.
            if (state.rounds.get(state.now).server.isEmpty()) state.rounds.remove(state.now);
            state.now = "";
        }
        var round = state.rounds.get(state.now);
        // Without the profile nothing is known about the player's habits, and nothing may be saved.
        if (round == null || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long now = clock.millis();
        if (!GATHERING.contains(state.now) && !round.judged && now - round.begun >= WAIT_MILLIS) {
            round.judged = true;
            judge(state.now);
        }
        if (round.judged && !round.learned && now - round.begun >= USED_MILLIS && now - round.last < STEADY_MILLIS) {
            round.learned = true;
            learn(state.now);
        }
    }

    /** @param server a run on another server is another run; empty for Slayer and skills, or while it is not known yet */
    private void begin(String activity, String server) {
        var state = STATE.of(values);
        long now = clock.millis();
        var round = state.rounds.get(activity);
        boolean same = round != null && (server.isEmpty() ? now - round.last < PAUSE_MILLIS
                : round.server.isEmpty() || round.server.equals(server));
        if (!same) {
            round = new Round();
            round.begun = now;
            state.rounds.put(activity, round);
        }
        if (!server.isEmpty()) round.server = server;
        round.last = now;
        state.now = activity;
    }

    private void trained(String skill) {
        var state = STATE.of(values);
        long now = clock.millis();
        // A quest is played with Combat XP, so this keeps its round going. A run looks after itself.
        if (skill.equals("Combat") && state.now.equals("Slayer")) state.rounds.get("Slayer").last = now;
        if (!GATHERING.contains(skill)) return;
        var steady = state.skills.computeIfAbsent(skill, ignored -> new Steady());
        if (steady.gains == 0 || now - steady.last > GAP_MILLIS || now < steady.last) {
            steady.since = now;
            steady.gains = 0;
        }
        steady.last = now;
        steady.gains++;
        if (steady.gains < GAINS || now - steady.since < STEADY_MILLIS) return;
        if (state.now.equals("dungeon") || state.now.equals("Kuudra")) return;
        begin(skill, "");
        var round = state.rounds.get(skill);
        if (round.judged || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        round.judged = true;
        // Two skills at once, such as fishing for worms between ores: the pet fits one of them.
        String own = values.get(PetPanel.NAME).flatMap(PetSkills::of).orElse("");
        var other = state.skills.get(own);
        if (other == null || own.equals(skill) || now - other.last > STEADY_MILLIS) judge(skill);
    }

    private PetHabits habits(String activity) {
        return PetHabits.read(tracker.label(activity.toLowerCase(Locale.ROOT)).orElse(""));
    }

    private void judge(String activity) {
        String pet = values.get(PetPanel.NAME).orElse("").strip();
        String skill = PetSkills.of(pet).orElse("");
        if (!GATHERING.contains(skill) || skill.equals(activity)
                || values.get(PetPanel.ITEM).filter(SHARE::equalsIgnoreCase).isPresent()) return;
        var habits = habits(activity);
        if (habits.used(pet)) return;
        // Whose usual pet there is for gathering too levels pets on purpose.
        habits.usual().filter(usual -> {
            String own = PetSkills.of(usual).orElse("");
            return own.equals(activity) || !GATHERING.contains(own);
        }).ifPresent(usual ->
                alerts.line(pet + " is still out · your usual " + activity + " pet: " + usual, 6));
    }

    private void learn(String activity) {
        String pet = values.get(PetPanel.NAME).orElse("").strip();
        if (pet.isEmpty()) return;
        var habits = habits(activity);
        habits.add(pet);
        tracker.setLabel(activity.toLowerCase(Locale.ROOT), habits.encode());
    }
}
