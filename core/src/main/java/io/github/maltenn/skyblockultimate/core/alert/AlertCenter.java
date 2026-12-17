package io.github.maltenn.skyblockultimate.core.alert;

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
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The {@link Alerts} service. Titles are a HUD widget ({@code sbu.alert}) over the value
 * {@code sbu.alert.title}, so the player can move, scale and restyle them in the HUD editor like
 * anything else; chat lines and sounds go through the platform's {@link ClientOutput}.
 */
public final class AlertCenter implements Alerts {
    public static final ValueKey<String> TITLE = ValueKey.of("sbu.alert.title", String.class);
    public static final Id WIDGET = Id.of("sbu.alert");
    /** Chat lines from the mod start with this, so players can tell them from the server's. */
    public static final String CHAT_PREFIX = "[SBU] ";
    private static final int MAX_TEXT = 120;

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
    private int shownSlots;
    private String current;
    private long repeats;
    private long expires;
    private long tick;
    private long idleSince;
    private Subscription expiry;

    public AlertCenter(ClientThread thread, Values values, Scheduler scheduler) {
        this.thread = Objects.requireNonNull(thread);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.title = values.publish(TITLE);
        line = values.publish(LINE);
        count = values.publish(COUNT);
        slots = SLOTS.stream().map(values::publish).toList();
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
                .placement(Placement.screen(Anchor.TOP_RIGHT, -4, 4))
                .content(AlertCenter::cards)
                .preview(SLOTS.getFirst(), new ToastStack.Card("Rule", "Rare drop!", 1))
                .build());
        return () -> {
            cards.close();
            bar.close();
            banner.close();
        };
    }

    private static Element cards(ValueReader values) {
        List<Element> cards = new ArrayList<>();
        for (var slot : SLOTS) {
            values.get(slot).ifPresent(card -> {
                Element badge = card.count() > 1 ? Ui.chip("×" + card.count(), Tone.ACCENT) : Element.EMPTY;
                cards.add(Ui.card(Ui.header(card.title(), badge), List.of(Ui.line(card.text()))));
            });
        }
        return cards.isEmpty() ? Element.EMPTY : new Element.Flow(false, cards, Ui.ROW_GAP, Align.END);
    }

    @Override
    public void line(String text, double seconds) {
        thread.check("Alerts.line");
        startExpiry();
        String shown = limit(text);
        repeats = shown.equals(current) ? repeats + 1 : 1;
        current = shown;
        expires = tick + duration(seconds);
        line.set(shown);
        count.set(repeats);
    }

    @Override
    public void toast(String heading, String text, double seconds) {
        thread.check("Alerts.toast");
        startExpiry();
        stack.offer(tick, limit(heading), limit(text), duration(seconds));
        publishCards();
    }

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
            expiry = scheduler.every(5, this::expire);
        }
    }

    private void expire() {
        tick += 5;
        if (current != null && tick >= expires) {
            current = null;
            line.clear();
            count.clear();
        }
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
     * The alert banner: big flat text in the warning tone on a rounded card. Twice the font size,
     * a whole number so the pixel font stays crisp.
     */
    static Element banner(String text) {
        return new Element.Box(Ui.flat(Span.of(text, ThemeTokens.WARNING)).withScale(2f),
                BoxStyle.HUD_PANEL.withRadius(BoxStyle.RADIUS_THEME_LARGE).withPadding(Insets.symmetric(10, 6)));
    }

    /** Where chat lines and sounds go; set by the platform once the game is up. */
    public void setOutput(ClientOutput value) {
        output = Objects.requireNonNull(value);
    }

    @Override
    public void title(String text, double seconds) {
        thread.check("Alerts.title");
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
        thread.check("Alerts.chat");
        output.chat(CHAT_PREFIX + text);
    }

    @Override
    public void chat(String text, String hover) {
        thread.check("Alerts.chat");
        output.chat(CHAT_PREFIX + text, hover);
    }

    @Override
    public void sound(Sound sound) {
        thread.check("Alerts.sound");
        output.sound(Objects.requireNonNull(sound));
    }
}
