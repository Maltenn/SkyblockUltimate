package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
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

    private final ClientThread thread;
    private final Scheduler scheduler;
    private final ValuePublisher<String> title;
    private ClientOutput output = ClientOutput.NONE;
    private Subscription pendingClear;

    public AlertCenter(ClientThread thread, Values values, Scheduler scheduler) {
        this.thread = Objects.requireNonNull(thread);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.title = values.publish(TITLE);
    }

    /** Adds the title widget to the HUD; the returned handle removes it. */
    public Subscription register(Hud hud) {
        return hud.add(HudWidget.builder(WIDGET.value())
                .show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS) // alerts have their own lifetime
                .name("hud.sbu.alert")
                .placement(Placement.screen(Anchor.CENTER, 0, -40))
                .content(values -> values.get(TITLE)
                        .<Element>map(AlertCenter::banner)
                        .orElse(Element.EMPTY))
                .preview(TITLE, "RARE DROP!")
                .build());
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
