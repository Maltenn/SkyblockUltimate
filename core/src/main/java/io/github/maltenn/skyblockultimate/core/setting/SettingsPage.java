package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.widget.Choice;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.FillColumn;
import io.github.maltenn.skyblockultimate.core.ui.widget.Label;
import io.github.maltenn.skyblockultimate.core.ui.widget.Panel;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.Swatch;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import java.util.List;
import java.util.Objects;

/**
 * The settings screen as components, without Minecraft: a search field over one scrolling list of
 * sections, feature switches and their settings. Every change is stored at once; switching a
 * feature calls {@code featuresChanged} so the kernel can start or stop it.
 */
public final class SettingsPage {
    public static final float ROW_HEIGHT = 16;
    private static final float INDENT = 14;
    private static final float MAX_WIDTH = 340;

    private final SettingsCatalog catalog;
    private final Settings settings;
    private final Runnable featuresChanged;
    private final ScrollList list;
    private final TextField search;
    private final Label count;
    private final FillColumn root;
    private List<SettingsCatalog.Row> rows;

    public SettingsPage(SettingsCatalog catalog, Settings settings, Runnable featuresChanged, String query) {
        this.catalog = Objects.requireNonNull(catalog);
        this.settings = Objects.requireNonNull(settings);
        this.featuresChanged = Objects.requireNonNull(featuresChanged);
        this.rows = catalog.rows(query);
        this.list = new ScrollList(rows.size(), ROW_HEIGHT, i -> row(rows.get(i)));
        TextEditState state = new TextEditState(64, c -> c >= ' ');
        state.setText(query);
        this.search = new TextField("Search", state, this::search);
        this.count = new Label("").color(ThemeTokens.TEXT_MUTED);
        updateCount();
        Panel header = Panel.row().gap(8)
                .add(new Label("Settings").color(ThemeTokens.ACCENT_TEXT))
                .add(search)
                .add(count);
        this.root = new FillColumn(header, list, MAX_WIDTH, 12);
    }

    public Component root() {
        return root;
    }

    public TextField searchField() {
        return search;
    }

    public List<SettingsCatalog.Row> rows() {
        return rows;
    }

    public void search(String query) {
        rows = catalog.rows(query);
        list.setCount(rows.size());
        list.scrollTo(0);
        updateCount();
    }

    private void updateCount() {
        count.setText(rows.isEmpty() ? "Nothing found" : "");
    }

    private Component row(SettingsCatalog.Row row) {
        return switch (row.kind()) {
            case SECTION -> Panel.row().padding(new Insets(0, 4, 0, 0)).add(new Label(row.label()).color(ThemeTokens.TEXT_MUTED));
            case FEATURE -> {
                @SuppressWarnings("unchecked")
                Setting<Boolean> toggle = (Setting<Boolean>) row.setting();
                yield Panel.row().padding(new Insets(4, 0, 0, 0)).add(new Toggle(row.label(), settings.get(toggle), on -> {
                    settings.set(toggle, on);
                    featuresChanged.run();
                }));
            }
            case OPTION -> Panel.row().padding(new Insets(INDENT, 0, 0, 0)).add(control(row.setting(), row.label()));
        };
    }

    @SuppressWarnings("unchecked")
    private Component control(Setting<?> setting, String label) {
        return switch (setting.kind()) {
            case TOGGLE -> {
                Setting<Boolean> s = (Setting<Boolean>) setting;
                yield new Toggle(label, settings.get(s), v -> settings.set(s, v));
            }
            case WHOLE_NUMBER -> {
                Setting<Long> s = (Setting<Long>) setting;
                if (s.max() - s.min() <= 1000) {
                    yield new Slider(label, s.min(), s.max(), 1, settings.get(s), v -> settings.set(s, Math.round(v)));
                }
                yield field(label, String.valueOf(settings.get(s)), text -> {
                    try {
                        long v = Long.parseLong(text.strip());
                        if (s.validate(v).isPresent()) {
                            settings.set(s, v);
                        }
                    } catch (NumberFormatException e) {
                        // keep the old value until the text is a number again
                    }
                });
            }
            case NUMBER -> {
                Setting<Double> s = (Setting<Double>) setting;
                yield new Slider(label, s.min(), s.max(), (s.max() - s.min()) / 100, settings.get(s), v -> settings.set(s, v));
            }
            case CHOICE -> {
                Setting<String> s = (Setting<String>) setting;
                yield new Choice(label, s.choices(), settings.get(s), v -> settings.set(s, v));
            }
            case TEXT -> {
                Setting<String> s = (Setting<String>) setting;
                if (Swatch.parse(settings.get(s)).isPresent()) {
                    yield colorField(label, settings.get(s), v -> settings.set(s, v));
                }
                yield field(label, settings.get(s), v -> settings.set(s, v));
            }
        };
    }

    /** A colour stored as hex text: a live swatch before the field. */
    private static Component colorField(String label, String value, java.util.function.Consumer<String> onChange) {
        TextEditState state = new TextEditState(9, c -> c == '#' || Character.digit(c, 16) >= 0);
        state.setText(value);
        Swatch swatch = new Swatch(Swatch.parse(value).orElse(0));
        return Panel.row().gap(6).add(new Label(label)).add(swatch).add(new TextField("", state, text -> {
            Swatch.parse(text).ifPresent(swatch::setColor);
            onChange.accept(text);
        }));
    }

    private static Component field(String label, String value, java.util.function.Consumer<String> onChange) {
        TextEditState state = new TextEditState(256, c -> c >= ' ');
        state.setText(value);
        return Panel.row().gap(6).add(new Label(label)).add(new TextField("", state, onChange));
    }
}
