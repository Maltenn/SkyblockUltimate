package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Anchor;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.mayor")
public final class MayorPanel implements Feature {
    private static final long STEP = 6 * 3600;
    private static final int SOON = 300;
    private static final ValueKey<Card> CARD = ValueKey.of("election.card", Card.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("election.happening", Boolean.class);
    /**
     * Minutes the card shows around an election moment (booth opening or closing, a new mayor,
     * a Jerry rotation) while the player is idle; 0 shows it only when pinned or held open.
     * Like the clock's {@link EventTimers#SOON_MINUTES}, so the card is on the HUD only while
     * something is happening (round 4), and a test can make the run independent of the hour.
     */
    public static final Setting<Long> SOON_MINUTES = Setting.wholeNumber("everyday.mayor.soon_minutes", 0, 0, 30);

    /** The minister under the mayor in Calendar and Events. */
    public static final Setting<Boolean> CALENDAR = Setting.toggle("everyday.mayor.calendar", true);

    /** Who took office, on the login card or as one line. */
    public static final Setting<Boolean> NEWS = Setting.toggle("everyday.mayor.news", true);

    @Override
    public void activate(FeatureContext context) {
        MayorPerks.READING.join(context);
        var session = new Session(context);
        var settings = context.service(Settings.class);
        CalendarNotes.add(context, (menu, item) -> settings.get(CALENDAR)
                ? MinisterNote.lines(menu, item, session.current()) : List.of());
        var state = context.service(SkyblockState.class);
        session.tab = state.tabList().widget("Election");
        session.update();
        state.menu().flatMap(ElectionReadings::borrowed).ifPresent(session::learn);
        context.on(ElectionUpdated.class, event -> session.update());
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equalsIgnoreCase("Election")) {
                session.tab = event.widget();
                session.dirty = true;
                session.update();
            }
        });
        context.on(MenuChanged.class, event ->
                event.menu().flatMap(ElectionReadings::borrowed).ifPresent(session::learn));
        var news = new TermNews(context, NEWS);
        context.scheduler().every(20, () -> {
            session.update();
            news.update(session.current());
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.mayor").hiddenByDefault()
                .name("Mayor and election")
                // At the scoreboard's foot: the events and reminders that take turns here come by themselves.
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(SHOW).orElse(false))
                .content(r -> r.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .preview(CARD, new Card("Cole", "Mining Fiesta, Molten Forge", "Aatrox", "Pathfinder",
                        "Marina 52.3% · Paul 31.0%", "EZPZ", "Vote ends in 4m 10s", "", "Derpy · Year 537"))
                .build()));
    }

    /**
     * The special candidate of an election year, or nothing. Scorpius had every third turn until he was
     * found guilty (patch of 2026-12-07) and can never run again. Hypixel has not said who takes his turn.
     */
    static String special(int year) {
        return year % 8 == 0 ? List.of("", "Derpy", "Jerry").get(year / 8 % 3) : "";
    }

    /** The card's line for the next special candidate, named as the game names the ballot. */
    static String nextSpecial(int year) {
        int predicted = (year + 7) / 8 * 8;
        return special(predicted).isEmpty() ? "" : special(predicted) + " · Year " + (predicted + 1);
    }

    static long rotationSeconds(Term term, Instant now) {
        long elapsed = now.getEpochSecond() - term.start().getEpochSecond();
        return Math.min(STEP - elapsed % STEP, term.end().getEpochSecond() - now.getEpochSecond());
    }

    private record Card(String name, String perks, String minister, String perk, String leaders, String second,
                        String booth, String rotation, String prediction) {
        Element draw() {
            return Ui.card(Ui.row("Mayor " + name, booth),
                    rotation.isEmpty() ? Element.EMPTY : Ui.row("Rotation", rotation),
                    leaders.isEmpty() ? Element.EMPTY : Ui.row("Votes", leaders),
                    second.isEmpty() ? Element.EMPTY : Ui.row("2nd brings", second),
                    perks.isEmpty() ? Element.EMPTY : Ui.line(perks),
                    !rotation.isEmpty() || minister.isEmpty() ? Element.EMPTY : Ui.row("Minister", minister + " · " + perk),
                    prediction.isEmpty() ? Element.EMPTY : Ui.row("Next special", prediction));
        }
    }

    /** What the calendar said about Jerry's rotation. True on every server until the next step. */
    static final class Borrowed {
        Instant learnedAt;
        String mayor = "";

        void learn(String name, Instant now) {
            learnedAt = now;
            mayor = name;
        }

        /** Whether Jerry has moved on to the next mayor since. */
        boolean over(Term term, Instant now) {
            long elapsed = now.getEpochSecond() - term.start().getEpochSecond();
            return learnedAt != null && learnedAt.isBefore(term.start().plusSeconds(elapsed / STEP * STEP));
        }
    }

    static final AcrossWarps<Borrowed> BORROWED = new AcrossWarps<>(Borrowed::new);

    /** One activation. The HUD observes formatted data so long countdowns do not rebuild every second. */
    private static final class Session {
        private final FeatureContext context;
        private final Election election;
        private final InstantSource clock;
        private final Triggers triggers;
        private final Settings settings;
        private final ValuePublisher<Card> card;
        private final ValuePublisher<Boolean> happening, known, open;
        private final ValuePublisher<String> name, perks, minister, perk, borrowed, leader, special;
        private final ValuePublisher<Long> seconds, remaining, year;
        private final ValuePublisher<Double> percent;
        private Optional<TabWidget> tab = Optional.empty();
        private Snapshot confirmed;
        private Snapshot displayed;
        private Term term;
        private boolean wasOpen, closing;
        private long step = -1;
        private final Borrowed borrowing;
        private String perkNames = "";
        private String ministerName = "";
        private String ministerPerk = "";
        private String leaders = "";
        private String second = "";
        private boolean dirty = true;

        Session(FeatureContext context) {
            this.context = context;
            Values values = context.service(Values.class);
            borrowing = BORROWED.of(values);
            election = context.service(Election.class);
            clock = context.service(InstantSource.class);
            triggers = context.service(Triggers.class);
            settings = context.service(Settings.class);
            card = context.own(values.publish(CARD));
            happening = context.own(values.publish(SHOW));
            name = publish("mayor.name", String.class);
            perks = publish("mayor.perks", String.class);
            known = publish("mayor.known", Boolean.class);
            minister = publish("minister.name", String.class);
            perk = publish("minister.perk", String.class);
            borrowed = publish("mayor.jerry_mayor", String.class);
            remaining = publish("mayor.jerry_seconds", Long.class);
            open = publish("election.open", Boolean.class);
            seconds = publish("election.seconds", Long.class);
            leader = publish("election.leader", String.class);
            percent = publish("election.leader_percent", Double.class);
            year = publish("election.year", Long.class);
            special = publish("election.special_candidate", String.class);
        }

        private <T> ValuePublisher<T> publish(String id, Class<T> type) {
            return context.own(context.service(Values.class).publish(ValueKey.of(id, type)));
        }

        /** The election of the term that runs now, null while unknown or from an older term. */
        Snapshot current() {
            int year = Term.at(clock.instant()).year();
            return election.snapshot().filter(s -> s.year() == year).orElse(null);
        }

        void learn(String mayor) {
            // The menu can arrive before the initial HTTP response. Keep only this step's evidence.
            borrowing.learn(mayor, clock.instant());
            dirty = true;
            update();
        }

        void update() {
            Instant now = clock.instant();
            boolean primed = term != null;
            boolean handover = primed && !now.isBefore(term.end());
            if (!primed || handover) {
                term = Term.at(now);
                if (handover) {
                    tab = Optional.empty();
                }
            }
            boolean voting = term.open(now);
            long left = (voting ? term.end() : term.opens()).getEpochSecond() - now.getEpochSecond();
            boolean soon = voting && left <= SOON;
            Snapshot data = election.snapshot().filter(s -> s.year() == term.year()).orElse(null);
            boolean jerry = data != null && data.name().equalsIgnoreCase("Jerry");
            long elapsed = now.getEpochSecond() - term.start().getEpochSecond();
            long nextStep = jerry ? elapsed / STEP : -1;
            boolean rotated = !handover && step >= 0 && nextStep >= 0 && nextStep != step;
            if (borrowing.over(term, now)) {
                borrowing.mayor = "";
                borrowing.learnedAt = null;
                dirty = true;
            }
            if (handover || step != nextStep) {
                step = nextStep;
                dirty = true;
            }
            long until = jerry ? rotationSeconds(term, now) : 0;
            long sinceOpen = now.getEpochSecond() - term.opens().getEpochSecond();
            long window = settings.get(SOON_MINUTES) * 60;
            happening.set(window > 0 && ((voting && left <= window) || elapsed < window
                    || (voting && sinceOpen < window) || (jerry && (until <= window || elapsed % STEP < window))));
            open.set(voting);
            year.set((long) term.year());
            seconds.set(left);
            special.set(special(term.year()));
            if (jerry) {
                remaining.set(until);
            } else {
                remaining.clear();
            }
            if (dirty || displayed != data || voting != wasOpen) {
                publishData(data, voting);
                dirty = false;
                displayed = data;
            }
            // The game names a ballot after the year it closes in. VERIFIED (live recording 2026-12-17, in Year 532):
            // menu "Election, Year 533", and "Upcoming Special Mayor..." says "Derpy", "Year 537 Candidate".
            String rotation = jerry ? (borrowing.mayor.isEmpty() ? "Perks" : borrowing.mayor)
                    + " · " + SkyblockCalendar.countdown(Duration.ofSeconds(until)) + " left" : "";
            card.set(new Card(data == null ? "unknown" : data.name(), perkNames, ministerName, ministerPerk,
                    leaders, second, (voting ? "Vote ends in " : "Vote in ") + SkyblockCalendar.countdown(Duration.ofSeconds(left)),
                    rotation, nextSpecial(term.year())));

            if (primed && wasOpen != voting) {
                triggers.fire(Id.of(voting ? "election.opened" : "election.closed"),
                        Map.of("year", voting ? term.year() : term.year() - 1));
            }
            if (primed && soon && !closing) {
                triggers.fire(Id.of("election.closing_soon"), Map.of("seconds", left));
            }
            if (rotated) {
                triggers.fire(Id.of("mayor.jerry_rotated"), Map.of("step", step));
            }
            if (data != null && data != confirmed) {
                if (confirmed != null) {
                    change("mayor.changed", confirmed.name(), data.name());
                    change("minister.changed", confirmed.minister().map(Election.Minister::name).orElse(""), ministerName);
                }
                confirmed = data;
            }
            wasOpen = voting;
            closing = soon;
        }

        private void change(String id, String old, String current) {
            if (!old.equals(current)) {
                triggers.fire(Id.of(id), Map.of("previous", old, "name", current));
            }
        }

        private void publishData(Snapshot data, boolean voting) {
            known.set(data != null);
            name.set(data == null ? "" : data.name());
            perkNames = data == null ? "" : data.perks().stream().map(Perk::name).collect(Collectors.joining(", "));
            var deputy = data == null ? Optional.<Election.Minister>empty() : data.minister();
            ministerName = deputy.map(Election.Minister::name).orElse("");
            ministerPerk = deputy.map(m -> m.perk().name()).orElse("");
            perks.set(perkNames);
            minister.set(ministerName);
            perk.set(ministerPerk);
            String extra = step >= 0 ? borrowing.mayor : "";
            borrowed.set(extra);
            var ranking = voting ? ElectionReadings.ranking(data == null ? List.of() : data.candidates(), tab)
                    : List.<ElectionReadings.Share>of();
            var shares = ranking.stream().limit(2).toList();
            leaders = shares.stream().map(ElectionReadings.Share::display).collect(Collectors.joining(" · "));
            second = ElectionReadings.second(ranking, data == null ? List.of() : data.candidates());
            if (shares.isEmpty()) {
                leader.clear();
                percent.clear();
            } else {
                leader.set(shares.getFirst().name());
                percent.set(shares.getFirst().percent());
            }
        }
    }
}
