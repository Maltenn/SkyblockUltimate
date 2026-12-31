package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.PerFeature;
import io.github.maltenn.skyblockultimate.core.hud.CardIcons;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The {@link Alerts} service. Titles are a HUD widget ({@code sbu.alert}) over the value
 * {@code sbu.alert.title}, so the player can move, scale and restyle them in the HUD editor like
 * anything else; chat lines and sounds go through the platform's {@link ClientOutput}.
 */
public final class AlertCenter implements Alerts, SoundLibrary, PerFeature<Alerts> {
    public static final ValueKey<String> TITLE = ValueKey.of("sbu.alert.title", String.class);
    public static final Id WIDGET = Id.of("sbu.alert");
    /** Chat lines from the mod start with this, so players can tell them from the server's. */
    public static final String CHAT_PREFIX = "[SBU] ";
    /**
     * Small notices: the cards at the top right and the lines of news above the hotbar. Off, in every look (Marc, round 17): the same news is then one
     * quiet line in chat, unless chat has it already. What the player asked a card for by name, such as a rule of
     * their own, shows either way.
     */
    public static final Setting<Boolean> CARDS = Setting.toggle("appearance.notices.show", false);
    /** What a small notice looks like: a card with its picture, or a block that unrolls from the edge. */
    public static final Setting<String> DESIGN = Setting.choice("appearance.notices.design", "card", "card", "unroll").onlyIf(CARDS);
    private static final int MAX_TEXT = 120;
    /** A notice stays at least three seconds: it is at the edge of the screen, so it takes longer to notice. */
    private static final int NOTICE_TICKS = 60;

    static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    static final ValueKey<Long> COUNT = ValueKey.of("sbu.alert.line_count", Long.class);
    static final List<ValueKey<ToastStack.Card>> SLOTS = List.of(
            ValueKey.of("sbu.alert.toast_0", ToastStack.Card.class),
            ValueKey.of("sbu.alert.toast_1", ToastStack.Card.class),
            ValueKey.of("sbu.alert.toast_2", ToastStack.Card.class));

    private final ClientThread thread;
    private final Scheduler scheduler;
    private final ValuePublisher<String> title;
    private ClientOutput output = ClientOutput.NONE;
    private Subscription pendingClear;

    private final ValuePublisher<String> line;
    private final ValuePublisher<Long> count;
    private final List<ValuePublisher<ToastStack.Card>> slots;
    private final ToastStack stack = new ToastStack();
    private final AlertLog log = new AlertLog(System::currentTimeMillis);
    /** The feature whose alert is being shown right now, or empty for the mod itself. */
    private String speaker = "";
    private int shownSlots;
    private final HeldNews held;
    /** Lines that wait until the one on screen can be read, the next one first. */
    private final ArrayDeque<Line> waiting = new ArrayDeque<>();
    private Line current;
    private long shownAt;
    private long repeats;
    private long expires;
    private long tick;
    private long idleSince;
    private Subscription expiry;

    public AlertCenter(ClientThread thread, Values values, Scheduler scheduler) {
        this(thread, values, scheduler, null, Runnable::run, ignored -> {});
    }

    public AlertCenter(ClientThread thread, Values values, Scheduler scheduler, Path config, Executor io,
                       Consumer<String> problems) {
        folder = config == null ? null : new SoundFolder(config, io);
        this.problems = problems;
        this.thread = Objects.requireNonNull(thread);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.title = values.publish(TITLE);
        line = values.publish(LINE);
        count = values.publish(COUNT);
        slots = SLOTS.stream().map(values::publish).toList();
        held = new HeldNews(values, scheduler, this::tellHeld);
    }

    /** What was said lately and by which feature, for {@code /sbu note}. */
    public AlertLog log() {
        return log;
    }

    /** Runs one alert call of a feature, so the log knows whose it is. */
    private void as(Id feature, Runnable call) {
        String before = speaker;
        speaker = feature.value();
        try {
            call.run();
        } finally {
            speaker = before;
        }
    }

    /** Registers all three alert widgets under one lifetime. */
    public Subscription register(Hud hud) {
        Subscription banner = hud.add(HudWidget.builder(WIDGET.value())
                .show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS) // alerts have their own lifetime
                .name("hud.sbu.alert")
                .placement(Placement.screen(Anchor.CENTER, 0, -40))
                .content(values -> values.get(TITLE)
                        .<Element>map(AlertCenter::banner)
                        .orElse(Element.EMPTY))
                .preview(TITLE, "RARE DROP!")
                .build());
        Subscription bar = hud.add(HudWidget.builder("sbu.alert.line").show(Show.ALWAYS)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.ACTION_BAR),
                        Anchor.TOP_CENTER, Anchor.BOTTOM_CENTER, 0, -4, 1f))
                .content(values -> values.get(LINE).map(text -> {
                    long n = values.get(COUNT).orElse(1L);
                    return Ui.card(Ui.line(text + (n > 1 ? "  ×" + n : "")));
                }).orElse(Element.EMPTY))
                .preview(LINE, "Autopet: Golden Dragon")
                .build());
        Subscription cards = hud.add(HudWidget.builder("sbu.alert.toast").show(Show.ALWAYS)
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8))
                .content(this::cards)
                .preview(SLOTS.getFirst(), new ToastStack.Card("minecraft:chest", "Inventory full", "Your sacks still have room", 1, ToastStack.STEPS))
                .build());
        return () -> {
            cards.close();
            bar.close();
            banner.close();
        };
    }

    /** Between two pieces of news: they are separate cards. */
    private static final int NOTICE_GAP = 4;

    private Element cards(ValueReader values) {
        List<ToastStack.Card> cards = new ArrayList<>();
        for (var slot : SLOTS) {
            values.get(slot).ifPresent(cards::add);
        }
        if (cards.isEmpty()) {
            return Element.EMPTY;
        }
        return unroll.getAsBoolean() ? NewsRoll.blocks(cards)
                : new Element.Flow(false, cards.stream().map(AlertCenter::notice).toList(), NOTICE_GAP, Align.STRETCH);
    }

    /** News: the picture in its own tile, what happened, one quiet line about it, and the time it has left. */
    static Element notice(ToastStack.Card card) {
        Element tile = new Element.Box(new Element.ItemIcon(card.item(), 16),
                BoxStyle.NONE.withBackground(ThemeTokens.SURFACE_SUNKEN).withPadding(Insets.all(3)));
        List<Element> lines = new ArrayList<>(3);
        lines.add(title(card, card.title() + (card.count() > 1 ? "  ×" + card.count() : "")));
        if (!card.text().isEmpty()) card.text().lines().map(Ui::hint).forEach(lines::add);
        Element words = lines.size() == 1 ? lines.getFirst() : new Element.Flow(false, lines, 1, Align.START);
        return Ui.card(Element.row(6, tile, words), Ui.meter(card.left() / (float) ToastStack.STEPS, tone(card)));
    }

    static Element title(ToastStack.Card card, String text) {
        return card.best() ? Ui.value(text, Tone.SUCCESS) : Ui.value(text);
    }

    static Tone tone(ToastStack.Card card) {
        return card.best() ? Tone.SUCCESS : Tone.ACCENT;
    }

    /** A line stays this long before another takes its place, if that one is not urgent. */
    private static final int READABLE_TICKS = 30;
    /** News older than this is not shown any more. */
    private static final int STALE_TICKS = 100;
    private static final int MOST_WAITING = 3;
    /** At most this much of an urgent line makes news wait longer. */
    private static final int LONG_TICKS = 200;

    /**
     * @param until when it is too old to show
     * @param spoken whether the narrator read it already
     */
    private record Line(String feature, String text, int ticks, boolean urgent, long until, boolean spoken) {
        /** The same news with a new number, such as a countdown: it takes the place of the one before. */
        boolean updates(Line before) {
            return text.equals(before.text) || feature.equals(before.feature) && words(text).equals(words(before.text));
        }
    }

    private static String words(String text) {
        return DIGITS.matcher(text).replaceAll("");
    }

    @Override
    public void line(String text, double seconds) {
        thread.check("Alerts.line");
        if (shows.getAsBoolean()) {
            line(text, seconds, false);
            return;
        }
        log.add(speaker, "line", limit(text));
        inChat(limit(text));
    }

    @Override
    public void asked(String text, double seconds) {
        thread.check("Alerts.asked");
        line(text, seconds, false);
    }

    @Override
    public void urgent(String text, double seconds) {
        thread.check("Alerts.urgent");
        line(text, seconds, true);
    }

    private void line(String text, double seconds, boolean urgent) {
        // Also what is never shown is in /sbu missed.
        log.add(speaker, "line", limit(text));
        startExpiry();
        Line next = new Line(speaker, limit(text), duration(seconds), urgent,
                current != null && current.urgent() ? patience(expires) : tick + STALE_TICKS, false);
        boolean update = current != null && next.updates(current);
        boolean readable = current == null || read();
        if (urgent && !update && !readable && !current.urgent()) {
            Line cut = current;
            waiting.addFirst(new Line(cut.feature(), cut.text(), cut.ticks(), false,
                    Math.max(cut.until(), patience(tick + next.ticks())), true));
        }
        if (urgent || update || readable && waiting.isEmpty()) {
            waiting.removeIf(next::updates);
            show(next, update);
        } else if (waiting.stream().anyMatch(next::updates)) {
            waiting.addAll(takeWaiting().stream().map(line -> next.updates(line) ? next : line).toList());
        } else {
            waiting.addLast(next);
        }
        while (waiting.size() > MOST_WAITING) waiting.removeFirst();
    }

    /** News that has to wait for an urgent line gets its turn after it, unless that stays very long. */
    private long patience(long urgentUntil) {
        return Math.max(tick + STALE_TICKS, Math.min(urgentUntil, tick + LONG_TICKS) + MOST_WAITING * READABLE_TICKS);
    }

    private List<Line> takeWaiting() {
        List<Line> all = List.copyOf(waiting);
        waiting.clear();
        return all;
    }

    private void show(Line next, boolean update) {
        // An update does not hold up what waits, unless it is a countdown the player has to follow.
        if (!update || next.urgent()) shownAt = tick;
        repeats = current != null && next.text().equals(current.text()) ? repeats + 1 : 1;
        current = next;
        expires = tick + next.ticks();
        if (!next.spoken()) say(next.text());
        line.set(next.text());
        count.set(repeats);
    }

    /** News makes room as soon as it could be read. An urgent line keeps all of its time. */
    private boolean read() {
        return tick >= expires || !current.urgent() && tick - shownAt >= READABLE_TICKS;
    }

    private void nextLine() {
        if (current == null) return;
        waiting.removeIf(line -> tick >= line.until());
        if (!waiting.isEmpty() && read()) {
            show(waiting.removeFirst(), false);
        } else if (tick >= expires) {
            current = null;
            line.clear();
            count.clear();
        }
    }

    @Override
    public boolean hold(String key, String words, boolean sound) {
        thread.check("Alerts.hold");
        return held.hold(speaker, key, limit(words), sound);
    }

    @Override
    public void settled(String key) {
        thread.check("Alerts.settled");
        held.settled(speaker, key);
    }

    /** One card for all that waited. Each piece has its own entry in the log, also the ones the card only counts. */
    private void tellHeld(List<HeldNews.Piece> news) {
        news.forEach(piece -> log.add(piece.feature(), "notice", piece.words()));
        String words = HeldNews.words(news);
        output.notice(HeldNews.TITLE + " · " + words);
        if (shows.getAsBoolean()) {
            say(HeldNews.TITLE + ": " + words);
            startExpiry();
            stack.offer(tick, "minecraft:clock", HeldNews.TITLE, words, HeldNews.TICKS);
            publishCards();
        } else {
            inChat(HeldNews.TITLE + ": " + words);
        }
        news.stream().filter(HeldNews.Piece::sound).findFirst()
                .ifPresent(piece -> play(piece.feature(), SoundChoice.of(Sound.BELL)));
    }

    @Override
    public void toast(String heading, String text, double seconds) {
        toast("", heading, text, false, seconds);
    }

    @Override
    public void toast(String itemId, String heading, String text, boolean best, double seconds) {
        thread.check("Alerts.toast");
        String words = heading + ": " + text.replace("\n", ", ");
        log.add(speaker, "card", limit(words));
        say(words);
        startExpiry();
        stack.offer(tick, picture(itemId), limit(heading), limit(text), duration(seconds), best);
        publishCards();
    }

    @Override
    public void notice(String itemId, String text, double seconds) {
        thread.check("Alerts.notice");
        if (shows.getAsBoolean()) {
            asked(itemId, text, seconds);
            return;
        }
        log.add(speaker, "notice", limit(text));
        output.notice(limit(text));
        inChat(limit(text));
    }

    /** It shows whatever {@link #CARDS} says. */
    @Override
    public void asked(String itemId, String text, double seconds) {
        thread.check("Alerts.asked");
        log.add(speaker, "notice", limit(text));
        say(text);
        startExpiry();
        String shown = limit(text);
        output.notice(shown);
        int split = shown.indexOf(" · ");
        stack.offer(tick, picture(itemId), split < 0 ? shown : shown.substring(0, split),
                split < 0 ? "" : shown.substring(split + 3), Math.max(duration(seconds), NOTICE_TICKS));
        publishCards();
    }

    private BooleanSupplier shows = () -> true;
    private BooleanSupplier unroll = () -> false;

    /** Whether small notices show, and whether they unroll; until this is set they show as cards. */
    public void setNotices(BooleanSupplier shown, BooleanSupplier unrolling) {
        shows = Objects.requireNonNull(shown);
        unroll = Objects.requireNonNull(unrolling);
    }

    private final ToldInChat told = new ToldInChat();
    private final List<ChatLine> untold = new ArrayList<>();

    /** A line of the server that the player sees in chat now. */
    public void heard(String line) {
        told.server(line);
    }

    /**
     * News as a quiet chat line. It waits for the end of the tick: a feature often writes a line of its own right
     * after, and one of the two is enough.
     */
    private void inChat(String text) {
        if (untold.isEmpty()) {
            scheduler.after(1, this::tellInChat);
        }
        untold.add(new ChatLine(speaker, "", text, "", "", ""));
    }

    private void tellInChat() {
        List<ChatLine> lines = List.copyOf(untold);
        untold.clear();
        for (ChatLine line : lines) {
            if (told.news(line.feature(), line.text())) {
                output.news(line);
            }
        }
    }

    /** Every piece of news has a picture: its own, else the one of the card it comes from, else a bell. */
    private String picture(String itemId) {
        if (!itemId.isEmpty()) {
            return itemId;
        }
        CardIcons.Icon icon = speaker.isEmpty() ? null : CardIcons.of(Id.of(speaker));
        return icon == null ? "minecraft:bell" : icon.item();
    }

    /** Out loud, once: a countdown or a repeat says nothing new for a few seconds. */
    private void say(String text) {
        String words = words(text);
        long now = System.nanoTime();
        if (words.equals(said) && now - saidAt < QUIET_NANOS) return;
        said = words;
        saidAt = now;
        output.say(limit(text));
    }

    private static final java.util.regex.Pattern DIGITS = java.util.regex.Pattern.compile("\\d+");
    private static final long QUIET_NANOS = 5_000_000_000L;
    private String said;
    private long saidAt;

    private static String limit(String text) {
        return text.substring(0, Math.min(text.length(), MAX_TEXT));
    }

    private static int duration(double seconds) {
        return Math.clamp(Math.round(seconds * 20), 10, 600);
    }

    private void startExpiry() {
        if (expiry == null) {
            // Age the rolling rate limit even while the scheduler is asleep.
            if (idleSince != 0) {
                tick += (System.nanoTime() - idleSince) / 50_000_000;
            }
            expiry = scheduler.every(ToastStack.EVERY, this::expire);
        }
    }

    private void expire() {
        tick += ToastStack.EVERY;
        nextLine();
        stack.advance(tick);
        publishCards();
        if (shownSlots == 0 && current == null) {
            expiry.close();
            expiry = null;
            idleSince = System.nanoTime();
        }
    }

    private void publishCards() {
        int size = stack.size();
        for (int i = 0; i < size; i++) {
            slots.get(i).set(stack.card(i));
        }
        for (int i = size; i < shownSlots; i++) {
            slots.get(i).clear();
        }
        shownSlots = size;
    }

    /**
     * The alert banner, for what needs a reaction this second: plain outlined words over the world,
     * no box (Marc, round 14: the orange text in a box was "really ugly"). Twice the font size, a
     * whole number so the pixel font stays crisp.
     */
    static Element banner(String text) {
        return Ui.flat(Span.of(text)).withShadow(TextShadow.OUTLINE).withScale(2f);
    }

    /** Where chat lines and sounds go; set by the platform once the game is up. */
    public void setOutput(ClientOutput value) {
        output = Objects.requireNonNull(value);
    }

    @Override
    public void title(String text, double seconds) {
        thread.check("Alerts.title");
        log.add(speaker, "banner", limit(text));
        say(text);
        String shown = text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
        title.set(shown);
        if (pendingClear != null) {
            pendingClear.close();
        }
        int ticks = (int) Math.max(1, Math.min(600, Math.round(seconds * 20)));
        pendingClear = scheduler.after(ticks, () -> {
            pendingClear = null;
            title.clear();
        });
    }

    @Override
    public void chat(String text) {
        write("", text, "", "", "");
    }

    @Override
    public void chat(String text, String hover) {
        write("", text, hover, "", "");
    }

    /** What a rule of the player's own writes: the line names the rule. */
    public void ruleChat(String rule, String text) {
        write(rule, text, "", "", "");
    }

    /** A line in the player's own chat that ends in a button. Only {@code HelpRegistry} and {@code ModCommandRegistry} make these. */
    public void button(Id owner, String text, String button, String command) {
        as(owner, () -> write("", text, "", button, command));
    }

    /** The same from the mod itself, which has no switch to lead to. */
    public void ownButton(String text, String button, String command) {
        write("", text, "", button, command);
    }

    /** Every chat line goes through here, so none is without the one who wrote it. */
    private void write(String rule, String text, String hover, String button, String command) {
        thread.check("Alerts.chat");
        log.add(speaker, "chat", limit(text));
        told.own(speaker, text);
        output.write(new ChatLine(speaker, rule, text, hover, button, command));
    }

    @Override
    public void sound(Sound sound) {
        thread.check("Alerts.sound");
        play(SoundChoice.of(sound));
    }

    @Override
    public void attention() {
        thread.check("Alerts.attention");
        if (flash.getAsBoolean()) output.attention();
    }

    private BooleanSupplier flash = () -> false;

    /** Whether the player wants the taskbar icon to flash. */
    public void setFlash(BooleanSupplier wanted) {
        flash = Objects.requireNonNull(wanted);
    }

    private final SoundFolder folder;
    private final Consumer<String> problems;
    private final Set<String> reported = new HashSet<>();
    private final List<Listener> listeners = new ArrayList<>();
    private final List<Runnable> afterScan = new ArrayList<>();
    private SoundFolder.Scan scan = new SoundFolder.Scan(List.of(), List.of(), false);
    private SoundSetup setup = SoundSetup.DEFAULT;
    private long lastMiss;
    private boolean initialScan;
    private boolean requested;
    private boolean notifying;

    @Override public SoundSetup setup() { return setup; }
    @Override public List<String> files() { return scan.files(); }
    public List<String> skipped() { return scan.skipped(); }
    @Override public boolean filesAvailable() { return scan.readable() && output.filesAvailable(); }
    @Override public String folder() { return folder == null ? "" : folder.directory.toString(); }

    @Override
    public Subscription listen(Listener listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    @Override
    public void configure(SoundSetup next) {
        boolean changed = !setup.equals(next);
        setup = next;
        if (!requested && folder != null) {
            initialScan = true;
            rescan();
        } else if (changed) {
            rescan();
        }
    }

    @Override
    public void rescan() {
        if (folder != null) {
            requested = true;
            folder.request();
        }
    }

    public void rescan(Runnable done) {
        afterScan.add(done);
        rescan();
    }

    public void pollSounds() {
        if (folder == null) return;
        var completed = folder.poll();
        if (completed == null) return;
        scan = completed;
        if (initialScan) {
            initialScan = false;
            List.copyOf(listeners).forEach(listener -> listener.initialized(files().size()));
            return;
        }
        var callbacks = folder.pending() ? List.<Runnable>of() : List.copyOf(afterScan);
        if (!folder.pending()) afterScan.clear();
        List.copyOf(listeners).forEach(listener -> listener.rescanned(files().size()));
        callbacks.forEach(Runnable::run);
    }

    @Override public void play(SoundChoice choice) { play("", choice); }

    public void play(String key, SoundChoice original) {
        thread.check("Alerts.play");
        var decision = new SoundRouter(setup, filesAvailable() ? files() : List.of()).resolve(key, original);
        if (decision.choice().isEmpty()) return;
        SoundChoice choice = decision.choice().get();
        if (decision.missing().isPresent()) {
            long now = System.nanoTime();
            if (lastMiss == 0 || now - lastMiss >= 30_000_000_000L) {
                lastMiss = now;
                rescan();
            }
            report(decision.missing().get(), decision.route());
        }
        if (decision.volume() == 0) return;
        if (choice.kind() != SoundChoice.Kind.NONE) log.add(key.isEmpty() ? speaker : key, "sound", choice.name());
        Sound fallback = original.cue().orElse(Sound.PING);
        Path path = choice.kind() == SoundChoice.Kind.FILE ? folder.directory.resolve(choice.name()) : null;
        Runnable failed = () -> {
            report(choice.name(), decision.route());
            if (setup.mode() != Mode.OFF && setup.volume() > 0) {
                var builtIn = SoundChoice.of(fallback);
                if (!output.play(builtIn, setup.volume(), null)) output.sound(fallback);
                played(builtIn);
            }
        };
        if (output.play(choice, decision.volume(), path, () -> played(choice), failed)) return;
        if (choice.kind() == SoundChoice.Kind.CUE) {
            output.sound(choice.cue().orElseThrow());
            played(choice);
        } else {
            failed.run();
        }
    }

    /**
     * Plays exactly this sound at the volume alerts have, whatever the routes and the mode say, and
     * stops the one before. For the sound picker only: an alert goes through {@link #play}.
     *
     * @param failed told on the client thread when the sound cannot be played
     */
    public void preview(SoundChoice choice, Runnable failed) {
        thread.check("Alerts.preview");
        output.stopPreview();
        if (choice.kind() == SoundChoice.Kind.NONE) return;
        boolean file = choice.kind() == SoundChoice.Kind.FILE;
        if (file && (!filesAvailable() || !files().contains(choice.name()))
                || !output.preview(choice, choice.volume() * setup.volume(),
                        file ? folder.directory.resolve(choice.name()) : null, failed)) {
            failed.run();
        }
    }

    public void stopPreview() {
        output.stopPreview();
    }

    private void played(SoundChoice choice) {
        // Publishing sounds.last can itself cause a user rule to play a sound.
        if (notifying) return;
        notifying = true;
        try {
            List.copyOf(listeners).forEach(listener -> listener.played(choice));
        } finally {
            notifying = false;
        }
    }

    private void report(String name, String route) {
        if (reported.add(name)) {
            problems.accept("Sound unavailable: " + name);
            List.copyOf(listeners).forEach(listener -> listener.missing(name, route));
        }
    }

    @Override
    public Alerts forFeature(Id id) {
        return new Alerts() {
            public void title(String text, double seconds) { as(id, () -> AlertCenter.this.title(text, seconds)); }
            public void chat(String text) { as(id, () -> AlertCenter.this.chat(text)); }
            public void chat(String text, String hover) { as(id, () -> AlertCenter.this.chat(text, hover)); }
            public void line(String text, double seconds) { as(id, () -> AlertCenter.this.line(text, seconds)); }
            public void asked(String text, double seconds) { as(id, () -> AlertCenter.this.asked(text, seconds)); }
            public void asked(String itemId, String text, double seconds) { as(id, () -> AlertCenter.this.asked(itemId, text, seconds)); }
            public void urgent(String text, double seconds) { as(id, () -> AlertCenter.this.urgent(text, seconds)); }
            public boolean hold(String key, String words, boolean sound) {
                boolean[] kept = {false};
                as(id, () -> kept[0] = AlertCenter.this.hold(key, words, sound));
                return kept[0];
            }
            public void settled(String key) { as(id, () -> AlertCenter.this.settled(key)); }
            public void toast(String title, String text, double seconds) { as(id, () -> AlertCenter.this.toast(title, text, seconds)); }
            public void toast(String itemId, String title, String text, boolean best, double seconds) {
                as(id, () -> AlertCenter.this.toast(itemId, title, text, best, seconds));
            }
            public void notice(String itemId, String text, double seconds) { as(id, () -> AlertCenter.this.notice(itemId, text, seconds)); }
            public void attention() { as(id, AlertCenter.this::attention); }
            public void sound(Sound sound) { play(SoundChoice.of(sound)); }
            public void play(SoundChoice choice) { AlertCenter.this.play(id.value(), choice); }
        };
    }
}
