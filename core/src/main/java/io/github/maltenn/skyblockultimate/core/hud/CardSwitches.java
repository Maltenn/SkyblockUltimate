package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * "Show card" on the settings screen: one switch for whether a feature's card is on the HUD, the same one the HUD
 * editor changes. A feature with its own switch keeps that row, one without gets a row. So a card that starts hidden
 * can be found by searching for it, and a switch never says "on" for a card that is not there.
 *
 * <p>Give the screen {@link #options} for its rows and this object as its {@link Settings}. A feature is only covered
 * once its card has been on this session; {@code FeatureManager.introduce} sees to that for islands not visited yet. A
 * feature that is switched off has no card: its own switch acts alone.
 */
public final class CardSwitches implements Settings {
    /** The last part of the id of the row a feature without a switch of its own gets. */
    static final String ADDED = "show_card";

    private record Card(Id widget, Setting<Boolean> own) {
    }

    private final Settings settings;
    private final HudRuntime hud;
    private final Runnable changed;
    private final Map<Id, Card> cards = new HashMap<>();

    /** @param changed runs after the layout changed, to save it */
    public CardSwitches(Settings settings, HudRuntime hud, Runnable changed) {
        this.settings = Objects.requireNonNull(settings);
        this.hud = Objects.requireNonNull(hud);
        this.changed = Objects.requireNonNull(changed);
    }

    /** The feature's settings, with the switch for its card. */
    @SuppressWarnings("unchecked")
    public List<Setting<?>> options(FeatureDescriptor feature) {
        List<Setting<?>> out = new ArrayList<>(feature.settings().get());
        Optional<HudRuntime.Known> card = hud.cardOf(feature.id());
        if (card.isEmpty()) {
            return out;
        }
        int at = -1;
        for (int i = 0; i < out.size() && at < 0; i++) {
            Setting<?> setting = out.get(i);
            String id = setting.id().value();
            String leaf = id.substring(id.lastIndexOf('.') + 1);
            if (setting.kind() == Setting.Kind.TOGGLE && (leaf.equals("hud") || leaf.equals("card"))) {
                at = i;
            }
        }
        Setting<Boolean> own = at < 0 ? null : (Setting<Boolean>) out.get(at);
        boolean shown = card.get().shownByDefault() && (own == null || own.defaultValue());
        Setting<Boolean> row = Setting.toggle(own == null ? feature.id().value() + "." + ADDED : own.id().value(), shown)
                .main();
        cards.put(row.id(), new Card(card.get().id(), own));
        if (own == null) {
            out.add(0, row);
        } else {
            out.set(at, row);
        }
        return out;
    }

    @Override
    public <T> T get(Setting<T> setting) {
        Card card = cards.get(setting.id());
        if (card == null) {
            return settings.get(setting);
        }
        return setting.valueType().cast((card.own() == null || settings.get(card.own())) && shown(card.widget()));
    }

    @Override
    public <T> void set(Setting<T> setting, T value) {
        Card card = cards.get(setting.id());
        if (card == null) {
            settings.set(setting, value);
            return;
        }
        boolean show = Boolean.TRUE.equals(value);
        // Off only takes the card away, so the HUD editor can bring it back on its own.
        if (show && card.own() != null) {
            settings.set(card.own(), true);
        }
        show(card.widget(), show);
    }

    @Override
    public void reset(Setting<?> setting) {
        Card card = cards.get(setting.id());
        if (card == null) {
            settings.reset(setting);
            return;
        }
        if (card.own() != null) {
            settings.reset(card.own());
        }
        show(card.widget(), !hud.known(card.widget()).layout().hidden());
    }

    @Override
    public <T> T presetValue(Setting<T> setting) {
        Card card = cards.get(setting.id());
        if (card == null) {
            return settings.presetValue(setting);
        }
        return setting.valueType().cast((card.own() == null || settings.presetValue(card.own()))
                && !hud.known(card.widget()).layout().hidden());
    }

    @Override
    public boolean isChanged(Setting<?> setting) {
        return cards.containsKey(setting.id()) ? Settings.super.isChanged(setting) : settings.isChanged(setting);
    }

    @Override
    public <T> Subscription onChange(Setting<T> setting, Consumer<? super T> listener) {
        return settings.onChange(setting, listener);
    }

    /** Puts back what the player has now: for a card its switch, for another setting what is stored. */
    public Runnable remember(Setting<?> setting) {
        if (cards.containsKey(setting.id())) {
            return put(setting);
        }
        return settings instanceof SettingsStore store ? store.remember(setting) : put(setting);
    }

    private <T> Runnable put(Setting<T> setting) {
        T now = get(setting);
        return () -> set(setting, now);
    }

    private boolean shown(Id widget) {
        HudLayout layout = hud.layout();
        boolean base = !layout.at(null, widget).orElseGet(() -> hud.known(widget).layout()).hidden();
        return base || layout.overrides().entrySet().stream()
                .anyMatch(e -> !HeldLayer.is(e.getKey()) && e.getValue().containsKey(widget)
                        && !e.getValue().get(widget).hidden());
    }

    /** Everywhere: an island where the player placed the card apart follows too. */
    private void show(Id widget, boolean show) {
        if (shown(widget) == show) {
            return;
        }
        HudLayout layout = hud.layout();
        WidgetLayout start = hud.known(widget).layout();
        WidgetLayout next = layout.at(null, widget).orElse(start).withHidden(!show);
        // As it starts anyway is no choice of the player's: the next preset may change it again.
        layout.put(null, widget, next.equals(start) && layout.preset(widget).isPresent() ? null : next);
        layout.overrides().forEach((scope, entries) -> {
            if (!HeldLayer.is(scope) && entries.containsKey(widget)) {
                layout.put(scope, widget, entries.get(widget).withHidden(!show));
            }
        });
        changed.run();
    }
}
