package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.features.everyday.NowQueue.Note;
import io.github.maltenn.skyblockultimate.features.everyday.NowQueue.Rank;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;

/**
 * One line beside the scoreboard for what needs the player now, the same on every island and usually empty
 * (docs/quiet-screen.md). It reads what the features that know it publish, so a feature that is off is not heard here,
 * and stays silent about what a card the player switched on already shows.
 */
@RegisterFeature(id = "everyday.now", where = RegisterFeature.Where.HYPIXEL)
public final class Now implements Feature {
    private static final String ID = "everyday.now";
    public static final Setting<Boolean> LOSING = Setting.toggle(ID + ".losing", true);
    public static final Setting<Boolean> YOURS = Setting.toggle(ID + ".yours", true);
    public static final Setting<Boolean> PARTY = Setting.toggle(ID + ".party", true);
    public static final Setting<Boolean> EFFECTS = Setting.toggle(ID + ".expiring", true);
    public static final Setting<Boolean> EVENTS = Setting.toggle(ID + ".events", true);

    /** A clock counts from here on. */
    static final long SOON_SECONDS = 300;
    /** The line and up to three more with the details key. */
    private static final int MOST = 4;
    private static final int LONGEST_NAME = 32;

    // Stonks lives in another module. Its values are there only while it is on.
    private static final ValueKey<Long> STONKS_LEFT = ValueKey.of("items.stonks_seconds", Long.class);
    private static final ValueKey<Long> STONKS_BID = ValueKey.of("items.stonks_bid", Long.class);
    private static final Setting<Long> STONKS_REMIND = Setting.wholeNumber("items.stonks.remind_minutes", 5, 0, 30);
    private static final List<TimerSlot> TIMERS = List.of(Timers.A, Timers.B, Timers.C);

    record Row(String icon, String label, String value, Tone tone) {
        Element draw() {
            return Ui.itemRow(icon, label, value, tone);
        }
    }

    record View(List<Row> rows) {}
    static final ValueKey<View> VIEW = ValueKey.of(ID + ".view", View.class);

    private static final AcrossWarps<NowQueue> QUEUE = new AcrossWarps<>(NowQueue::new);

    private Values values;
    private Settings settings;
    private Hud hud;
    private OneVoice voice;
    private InstantSource clock;
    private NowQueue queue;
    private ValuePublisher<View> view;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        hud = context.service(Hud.class);
        clock = context.service(InstantSource.class);
        voice = OneVoice.of(context);
        queue = QUEUE.of(values);
        var enabled = Setting.toggle(ID + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) QUEUE.forget(values);
        });
        view = context.own(values.publish(VIEW));
        context.own(hud.add(HudWidget.builder(ID).name("Now line").settings(ID).rows(1).show(Show.WHEN_ACTIVE)
                .placement(new Placement(new Placement.Target.Widget(Id.of("hud.activity")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .happening(reader -> reader.get(VIEW).isPresent())
                .content(Now::content)
                .preview(VIEW, new View(List.of(
                        new Row("chest", "Inventory", "full", Tone.WARNING),
                        new Row("clock", "Check the Forge", "now", Tone.NEUTRAL),
                        new Row("potion", "God Potion", "3m left", Tone.WARNING),
                        new Row("clock", "Dark Auction", "in 4m", Tone.NEUTRAL)))).build()));
        context.scheduler().every(20, this::look);
    }

    static Element content(ValueReader reader) {
        View view = reader.get(VIEW).orElse(null);
        if (view == null) return Element.EMPTY;
        boolean open = reader.get(HudWidget.EXPANDED).orElse(false) || reader.get(HudWidget.HOVERED).orElse(false);
        return Ui.card(Element.EMPTY, view.rows.stream().limit(open ? MOST : 1).map(Row::draw).toList());
    }

    private void look() {
        boolean fight = InFight.now(values);
        List<Note> notes = new ArrayList<>();
        if (settings.get(LOSING)) losing(notes, fight);
        if (settings.get(YOURS)) yours(notes);
        // In a dungeon the team card says who is in trouble.
        if (settings.get(PARTY) && !InFight.dungeon(values)) party(notes);
        if (!fight && settings.get(EFFECTS)) effects(notes);
        if (!fight && settings.get(EVENTS)) events(notes);
        var shown = queue.look(notes, fight, clock.millis());
        if (shown.isEmpty()) view.clear();
        else view.set(new View(shown.stream().limit(MOST).map(Note::row).toList()));
    }

    /** A card of the player's own choice says it already. */
    private boolean carded(String card) {
        return hud.switchedOn(Id.of(card));
    }

    private void losing(List<Note> notes, boolean fight) {
        if (values.get(FullInventory.NO_ROOM).orElse(false) && !carded("everyday.full_inventory")) {
            // Nobody can sell or stash in a run: there it is only said once.
            notes.add(new Note("inventory", Rank.LOSING, new Row("chest", "Inventory", "full", Tone.WARNING),
                    fight ? NowQueue.READ : NowQueue.STANDS));
        }
        var beaten = values.get(Auctions.BEATEN);
        if (beaten.isEmpty() || carded("everyday.auctions")) return;
        long now = clock.instant().getEpochSecond();
        for (var bid : beaten.get().bids()) {
            long left = bid.end() - now;
            boolean ending = left > 0 && left <= SOON_SECONDS;
            if (!ending && bid.heard() == 0) continue;
            String value = ending ? time(left) + " left" : bid.top() > 0 ? Format.shortNumber(bid.top()) + " coins" : "now";
            notes.add(new Note("outbid/" + bid.item() + "/" + bid.heard(), Rank.LOSING,
                    new Row(Ui.COIN, "Outbid · " + cut(bid.item()), value, Tone.DANGER), ending ? left * 1000 : NowQueue.READ));
        }
    }

    private void yours(List<Note> notes) {
        var waiting = values.get(Reminders.WAITING);
        if (waiting.isPresent() && !carded("everyday.reminders")) {
            Instant now = clock.instant();
            for (var r : waiting.get().due()) {
                notes.add(new Note("reminder/" + r.id() + "/" + r.due().getEpochSecond(), Rank.YOURS,
                        new Row("clock", cut(r.text()), ReminderWords.ago(r.due(), now), Tone.NEUTRAL), NowQueue.READ));
            }
        }
        for (TimerSlot timer : TIMERS) {
            String state = values.get(timer.state).orElse("");
            boolean done = state.equals("done");
            if (!done && !state.equals("running") || !settings.get(timer.mode).equals("countdown")) continue;
            long left = values.get(timer.time).orElse(0L);
            // The last minute, or the last quarter of a short one: a countdown that repeats is not up all the time.
            if (!done && left > Math.min(60, settings.get(timer.seconds) / 4) || carded("everyday.timer_" + timer.letter)) continue;
            notes.add(new Note("timer/" + timer.letter + "/" + values.get(timer.runs).orElse(0L), Rank.YOURS,
                    new Row("clock", cut(values.get(timer.display).orElse(timer.fallback)),
                            done ? "done" : time(Math.max(1, left)) + " left", done ? Tone.SUCCESS : Tone.NEUTRAL),
                    done ? NowQueue.READ : Math.max(1, left) * 1000));
        }
    }

    private void party(List<Note> notes) {
        if (values.get(PartyCard.NEEDS).orElse(0L) == 0 || carded("everyday.party")) return;
        var party = values.get(PartyCard.VIEW);
        if (party.isEmpty()) return;
        for (var member : party.get().rows()) {
            if (member.need() == PartyNeeds.Need.NONE) continue;
            String value = switch (member.need()) {
                case OFFLINE -> "offline";
                case MISSING -> "not here";
                default -> "too far for loot";
            };
            notes.add(new Note("party/" + member.name() + "/" + member.need(), Rank.PARTY, new Row("player_head", member.name(), value,
                    member.need() == PartyNeeds.Need.OFFLINE ? Tone.DANGER : Tone.WARNING), NowQueue.READ));
        }
    }

    private void effects(List<Note> notes) {
        var ending = values.get(ActiveEffects.ENDING);
        if (ending.isEmpty() || carded("everyday.effects")) return;
        for (var effect : ending.get().effects()) {
            notes.add(new Note("effect/" + effect.name(), Rank.EFFECT,
                    new Row("potion", cut(effect.name()), time(effect.seconds()) + " left", Tone.WARNING), effect.seconds() * 1000));
        }
    }

    private void events(List<Note> notes) {
        long stonks = values.get(STONKS_LEFT).orElse(0L);
        if (stonks > 0 && stonks <= SOON_SECONDS && values.get(STONKS_BID).isEmpty() && settings.get(STONKS_REMIND) > 0
                && !carded("items.stonks")) {
            notes.add(new Note("stonks", Rank.EVENT,
                    new Row("paper", "Stonks · no bid yet", time(stonks) + " left", Tone.NEUTRAL), stonks * 1000));
        }
        if (!settings.get(EventTimers.REMIND) || carded("everyday.event_timers")) return;
        for (SkyblockEvent event : SkyblockEvent.values()) {
            long left = values.get(EventTimers.secondsKey(event)).orElse(0L);
            if (left <= 0 || left > SOON_SECONDS || !EventTimers.chosen(event, settings) || !AuctionEntry.open(event, values)) continue;
            // The Garden knows which crops the player does not farm.
            if (event == SkyblockEvent.JACOBS_CONTEST && voice.told(OneVoice.CONTEST_UNWANTED, Duration.ofMinutes(10))) continue;
            notes.add(new Note("event/" + event.id(), Rank.EVENT,
                    new Row("clock", EventTimers.called(event, left, values), "in " + time(left), Tone.NEUTRAL), left * 1000));
        }
    }

    /** {@code 4m}, in the last minute {@code 45s}: one part, so the line does not tick every second. */
    static String time(long seconds) {
        return seconds >= 60 ? seconds / 60 + "m" : seconds + "s";
    }

    private static String cut(String name) {
        return name.length() <= LONGEST_NAME ? name : name.substring(0, LONGEST_NAME - 1).stripTrailing() + "…";
    }
}
