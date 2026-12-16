package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.Swatch;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The settings screen as components, without Minecraft (design-language.md 9.12): one centred
 * sheet with a sidebar of areas (one per module) under a search field, a content column with the
 * area's title, its rows and a description line, and at 640 gp wide or more a preview window with
 * the feature's HUD card at its real size. Below 420 gp wide the sidebar becomes an area picker
 * at the top.
 *
 * <p>Every row is clickable anywhere (6.1): a click on the row outside its control does what the
 * control would (flip a switch, go to the next option, open a dropdown) or focuses it; a feature
 * row with settings opens them in place, one level deeper. Every change is stored at once and can
 * be undone for the session; switching a feature calls {@code featuresChanged} so the kernel can
 * start or stop it.
 */
public final class SettingsPage {
    public static final float ROW_HEIGHT = 16;
    /** A row and the gap under it. */
    public static final float ROW_STEP = 18;
    /** 12 above a section label, its 12 gp line box and 4 under it. */
    static final float SECTION_STEP = 28;
    static final float TOP_GAP = 8;
    static final float SHEET_W = 448;
    static final float SHEET_H = 238;
    static final float WIDE_W = 544;
    static final float WIDE_H = 276;
    static final float SIDEBAR = 88;
    static final float PAD = 8;
    static final float PREVIEW_W = 150;
    static final float MIN_CONTENT = 280;
    static final float NARROW = 420;
    static final float WIDE = 640;
    static final float TITLE_H = 16;
    /** Room right of the rows for the list's scrollbar (inside the 12 gp padding). */
    static final float GUTTER = 8;
    static final float DESC_H = 12;
    static final float AREA_H = 18;
    static final int MASTER_TOGGLE_MIN = 5;

    /** Where the player was, so reopening the screen restores it (9.12, memory). */
    public record Memory(String area, String feature, float scroll) {
    }

    private final SettingsCatalog catalog;
    private final Settings settings;
    private final Runnable featuresChanged;
    private final List<SettingsCatalog.Area> areas;
    private final Sheet sheet;
    private final TextField search;
    private final List<AreaItem> areaItems = new ArrayList<>();
    private final Dropdown areaPicker;
    private final IconButton close;
    private final PathLine path;
    private final ScrollList list;
    private final QuietButton undoButton;
    private final Deque<Undo<?>> undo = new ArrayDeque<>();
    private List<Item> items = List.of();
    private List<SettingsCatalog.Row> rows = List.of();
    private String area;
    private SettingsCatalog.Row feature;
    private String query = "";
    private WidgetCatalog previews;
    private Runnable onClose = () -> { };
    /** Opens the first-launch tour; shown as a quiet button on the Appearance area when set. */
    private Runnable tour;
    private final QuietButton tourButton = new QuietButton("Tour", () -> {
        if (tour != null) {
            tour.run();
        }
    });
    private boolean focusSearchFirst;

    public SettingsPage(SettingsCatalog catalog, Settings settings, Runnable featuresChanged, String query) {
        this(catalog, settings, featuresChanged, query, null);
    }

    /**
     * @param query pre-filled search; the exact name of an area opens that area instead
     * @param memory where the screen was last time, used when there is no query
     */
    public SettingsPage(SettingsCatalog catalog, Settings settings, Runnable featuresChanged, String query,
            Memory memory) {
        this.catalog = Objects.requireNonNull(catalog);
        this.settings = Objects.requireNonNull(settings);
        this.featuresChanged = Objects.requireNonNull(featuresChanged);
        this.areas = catalog.areas();
        TextEditState state = new TextEditState(64, c -> c >= ' ');
        this.search = new TextField("Search", state, this::search).hint("/").searchGlass();
        for (SettingsCatalog.Area a : areas) {
            areaItems.add(new AreaItem(a));
        }
        List<String> ids = areas.stream().map(SettingsCatalog.Area::module).toList();
        this.areaPicker = ids.isEmpty() ? null : new Dropdown("Area", ids, this::areaLabel, ids.get(0),
                this::selectArea, true);
        this.close = new IconButton(() -> onClose.run());
        this.path = new PathLine();
        this.list = new ScrollList(0, ROW_STEP, i -> height(items.get(i)), i -> component(items.get(i))).gutter(GUTTER);
        this.undoButton = new QuietButton("Undo", this::undo);
        this.sheet = new Sheet();

        String q = query == null ? "" : query.strip();
        var named = q.isEmpty() ? java.util.Optional.<SettingsCatalog.Area>empty() : catalog.areaNamed(q);
        SettingsCatalog.Row linked = q.isEmpty() ? null : findFeature(q);
        if (named.isPresent()) {
            area = named.get().module();
            rebuild();
        } else if (linked != null) {
            // A feature id (the HUD editor's right click on a card) opens that feature.
            area = linked.module();
            feature = optionsOf(linked).isEmpty() ? null : linked;
            rebuild();
        } else if (!q.isEmpty()) {
            area = areas.isEmpty() ? null : areas.get(0).module();
            state.setText(q);
            this.query = q;
            focusSearchFirst = true;
            rebuild();
        } else if (memory != null && areas.stream().anyMatch(a -> a.module().equals(memory.area()))) {
            area = memory.area();
            feature = findFeature(memory.feature());
            rebuild();
            list.scrollTo(memory.scroll());
        } else {
            area = areas.isEmpty() ? null : areas.get(0).module();
            rebuild();
        }
    }

    // ---- public API -----------------------------------------------------------------------------

    public Component root() {
        return sheet;
    }

    public TextField searchField() {
        return search;
    }

    /** The scrolling list of rows. */
    public ScrollList list() {
        return list;
    }

    /** The close button (top right). */
    public Component closeButton() {
        return close;
    }

    /** The sidebar's area items, in order. */
    public List<? extends Component> areaItems() {
        return areaItems;
    }

    /** The narrow-screen area picker. */
    public Dropdown areaPicker() {
        return areaPicker;
    }

    /** The quiet Undo button at the right of the description line (shown after the first change). */
    public Component undoButton() {
        return undoButton;
    }

    /** The path line at the top of the content column (its area part goes back). */
    public Component pathLine() {
        return path;
    }

    /** What closes the screen (the close button). */
    public void onClose(Runnable value) {
        onClose = Objects.requireNonNull(value);
    }

    /** What the Appearance area's Tour button opens (the first-launch tour); without it there is no button. */
    public void setTour(Runnable value) {
        tour = value;
        sheet.relayout();
    }

    /** The Tour button (on the Appearance area). */
    public Component tourButton() {
        return tourButton;
    }

    /** Where HUD card previews come from (the HUD runtime); without a card there is no preview window. */
    public void setPreviews(WidgetCatalog value) {
        previews = value;
        sheet.relayout();
    }

    /** The component to focus when the screen opens: the search field only when a search was given. */
    public Component initialFocus() {
        return focusSearchFirst ? search : null;
    }

    /** The rows of the current view: the area's or open feature's, or the search results with their sections. */
    public List<SettingsCatalog.Row> rows() {
        return rows;
    }

    public String area() {
        return area;
    }

    /** The open feature's id, or {@code null} at the area level. */
    public String openFeature() {
        return feature == null ? null : feature.feature().id().value();
    }

    public String query() {
        return query;
    }

    /** The description line's text right now. */
    public String description() {
        return sheet.description();
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public Memory memory() {
        return new Memory(area, openFeature(), list.scroll());
    }

    /** The sheet's bounds after layout. */
    public Rect sheetBounds() {
        return sheet.sheetRect;
    }

    /** The preview window's bounds, or {@link Rect#EMPTY} when there is none. */
    public Rect previewBounds() {
        return sheet.previewRect == null ? Rect.EMPTY : sheet.previewRect;
    }

    /** Whether the sidebar has become the area picker (below 420 gp wide). */
    public boolean narrow() {
        return sheet.narrow;
    }

    public void search(String text) {
        String q = text == null ? "" : text.strip();
        if (q.equals(query)) {
            return;
        }
        query = q;
        list.scrollTo(0);
        rebuild();
    }

    /** Shows an area's rows; clears the search and closes an open feature. */
    public void selectArea(String module) {
        if (areas.stream().noneMatch(a -> a.module().equals(module))) {
            return;
        }
        boolean same = module.equals(area) && feature == null && query.isEmpty();
        area = module;
        feature = null;
        if (!query.isEmpty()) {
            query = "";
            search.setText("");
        }
        if (!same) {
            list.scrollTo(0);
        }
        rebuild();
    }

    /** Opens a feature's settings in place, one level deeper. */
    public void openFeature(String featureId) {
        SettingsCatalog.Row row = findFeature(featureId);
        if (row == null) {
            return;
        }
        feature = row;
        area = row.module();
        if (!query.isEmpty()) {
            query = "";
            search.setText("");
        }
        list.scrollTo(0);
        rebuild();
    }

    /** Back from an open feature to its area. */
    public void closeFeature() {
        if (feature != null) {
            feature = null;
            list.scrollTo(0);
            rebuild();
        }
    }

    /** Undoes the last change of this session. */
    public void undo() {
        Undo<?> last = undo.poll();
        if (last != null) {
            last.restore();
            afterValueChange(last.setting);
            rebuild();
        }
    }

    // ---- model ----------------------------------------------------------------------------------

    private String areaLabel(String module) {
        return areas.stream().filter(a -> a.module().equals(module)).map(SettingsCatalog.Area::label).findFirst()
                .orElse(module);
    }

    private SettingsCatalog.Row findFeature(String featureId) {
        if (featureId == null) {
            return null;
        }
        for (SettingsCatalog.Area a : areas) {
            for (List<SettingsCatalog.Row> f : catalog.features(a.module())) {
                if (f.get(0).feature().id().value().equals(featureId)) {
                    return f.get(0);
                }
            }
        }
        return null;
    }

    private List<SettingsCatalog.Row> optionsOf(SettingsCatalog.Row featureRow) {
        for (List<SettingsCatalog.Row> f : catalog.features(featureRow.module())) {
            if (f.get(0).feature().id().equals(featureRow.feature().id())) {
                return f.subList(1, f.size());
            }
        }
        return List.of();
    }

    /** One entry of the list. */
    private sealed interface Item {
    }

    private record Spacer(float height) implements Item {
    }

    /** A section label; {@code master} is the feature whose switch sits at its right, or null. */
    private record Section(String label, SettingsCatalog.Row master) implements Item {
    }

    /** A feature's switch; {@code chevron} reserves the open mark, {@code openable} shows it. */
    private record FeatureItem(SettingsCatalog.Row row, boolean openable, boolean chevron) implements Item {
    }

    private record OptionItem(SettingsCatalog.Row row, boolean indent) implements Item {
    }

    private record Empty() implements Item {
    }

    private static float height(Item item) {
        return switch (item) {
            case Spacer s -> s.height();
            case Section s -> SECTION_STEP;
            case FeatureItem f -> ROW_STEP;
            case OptionItem o -> ROW_STEP;
            case Empty e -> 44;
        };
    }

    private void rebuild() {
        int focusIndex = focusedIndex();
        List<Item> out = new ArrayList<>();
        List<SettingsCatalog.Row> shown = new ArrayList<>();
        if (!query.isEmpty()) {
            List<SettingsCatalog.Row> found = catalog.rows(query);
            shown.addAll(found);
            for (SettingsCatalog.Row row : found) {
                switch (row.kind()) {
                    case SECTION -> out.add(new Section(row.label(), null));
                    case FEATURE -> out.add(new FeatureItem(row, !optionsOf(row).isEmpty(), true));
                    case OPTION -> out.add(new OptionItem(row, true));
                }
            }
            if (found.isEmpty()) {
                out.add(new Empty());
            }
        } else if (feature != null) {
            List<SettingsCatalog.Row> options = optionsOf(feature);
            shown.addAll(options);
            out.add(new Spacer(TOP_GAP));
            options.forEach(o -> out.add(new OptionItem(o, false)));
        } else if (area != null) {
            List<List<SettingsCatalog.Row>> features = catalog.features(area);
            if (features.size() == 1) {
                List<SettingsCatalog.Row> only = features.get(0);
                List<SettingsCatalog.Row> options = only.subList(1, only.size());
                if (options.size() >= MASTER_TOGGLE_MIN) {
                    out.add(new Section(only.get(0).label(), only.get(0)));
                } else {
                    out.add(new Spacer(TOP_GAP));
                    out.add(new FeatureItem(only.get(0), false, false));
                }
                shown.addAll(only);
                options.forEach(o -> out.add(new OptionItem(o, false)));
            } else {
                out.add(new Spacer(TOP_GAP));
                boolean anyOpenable = features.stream().anyMatch(f -> f.size() > 1);
                for (List<SettingsCatalog.Row> f : features) {
                    out.add(new FeatureItem(f.get(0), f.size() > 1, anyOpenable));
                    shown.add(f.get(0));
                }
            }
        }
        items = List.copyOf(out);
        rows = List.copyOf(shown);
        list.setCount(items.size());
        for (AreaItem item : areaItems) {
            item.repaint();
        }
        if (areaPicker != null && area != null) {
            int at = areaPicker.options().indexOf(area);
            if (at >= 0 && !areaPicker.value().equals(area)) {
                areaPicker.choose(at);
            }
        }
        path.relayout();
        sheet.repaint();
        if (focusIndex >= 0) {
            focusRow(Math.min(focusIndex, items.size() - 1), 1);
        }
    }

    /** The list index of the row holding the focus, or -1. */
    private int focusedIndex() {
        UiRoot root = sheet.uiRoot();
        if (root == null || root.focused() == null) {
            return -1;
        }
        for (Component c = root.focused(); c != null; c = c.parent()) {
            if (c.parent() == list) {
                return list.indexOf(c);
            }
        }
        return -1;
    }

    /** Focuses the first focusable control at or after {@code index} going {@code direction}. */
    private boolean focusRow(int index, int direction) {
        for (int i = index; i >= 0 && i < items.size(); i += direction) {
            Component row = list.row(i);
            Component target = focusTarget(row);
            if (target != null) {
                list.reveal(i);
                target.requestFocus();
                return true;
            }
        }
        return false;
    }

    private static Component focusTarget(Component row) {
        if (row == null) {
            return null;
        }
        if (row.focusable()) {
            return row;
        }
        for (Component child : row.children()) {
            Component found = focusTarget(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private Component component(Item item) {
        return switch (item) {
            case Spacer s -> new Blank();
            case Section s -> new SectionRow(s);
            case FeatureItem f -> new SettingRow(f.row(), true, f.openable(), f.chevron(), false);
            case OptionItem o -> new SettingRow(o.row(), false, false, false, o.indent());
            case Empty e -> new EmptyRow();
        };
    }

    // ---- changes and undo -----------------------------------------------------------------------

    private record Undo<T>(Settings settings, Setting<T> setting, T old) {
        void restore() {
            settings.set(setting, old);
        }
    }

    private <T> void change(Setting<T> setting, T value) {
        T old = settings.get(setting);
        if (Objects.equals(old, value)) {
            return;
        }
        Undo<?> top = undo.peek();
        if (top == null || !top.setting().equals(setting)) {
            undo.push(new Undo<>(settings, setting, old));
        }
        settings.set(setting, value);
        afterValueChange(setting);
        sheet.repaint();
    }

    private <T> void reset(Setting<T> setting) {
        T old = settings.get(setting);
        if (Objects.equals(old, setting.defaultValue())) {
            return;
        }
        undo.push(new Undo<>(settings, setting, old));
        settings.reset(setting);
        afterValueChange(setting);
        rebuild();
    }

    private void afterValueChange(Setting<?> setting) {
        if (setting.id().value().endsWith(".enabled")) {
            featuresChanged.run();
        }
    }

    @SuppressWarnings("unchecked")
    private static Setting<Boolean> toggleOf(SettingsCatalog.Row row) {
        return (Setting<Boolean>) row.setting();
    }

    private boolean featureOn(SettingsCatalog.Row row) {
        if (row.feature() == null) {
            return true;
        }
        return settings.get(Setting.toggle(row.feature().id().value() + ".enabled", row.feature().enabledByDefault()));
    }

    /** The control for one setting, sized for a row (design-language.md 4.2: row-tall). */
    @SuppressWarnings("unchecked")
    private Component makeControl(Setting<?> setting, String label) {
        return switch (setting.kind()) {
            case TOGGLE -> {
                Setting<Boolean> s = (Setting<Boolean>) setting;
                yield new Toggle(label, settings.get(s), v -> change(s, v), true);
            }
            case WHOLE_NUMBER -> {
                Setting<Long> s = (Setting<Long>) setting;
                if (s.max() - s.min() <= 1000) {
                    yield new Slider(label, s.min(), s.max(), 1, settings.get(s), v -> change(s, Math.round(v)))
                            .showValue();
                }
                yield field(label, String.valueOf(settings.get(s)), 20, c -> c == '-' || Character.isDigit(c), text -> {
                    try {
                        long v = Long.parseLong(text.strip());
                        if (s.validate(v).isPresent()) {
                            change(s, v);
                        }
                    } catch (NumberFormatException e) {
                        // keep the old value until the text is a number again
                    }
                });
            }
            case NUMBER -> {
                Setting<Double> s = (Setting<Double>) setting;
                yield new Slider(label, s.min(), s.max(), (s.max() - s.min()) / 100, settings.get(s), v -> change(s, v))
                        .showValue();
            }
            case CHOICE -> {
                Setting<String> s = (Setting<String>) setting;
                if (s.choices().size() <= 4) {
                    yield new Segmented(label, s.choices(), v -> catalog.choiceName(s, v), settings.get(s),
                            v -> change(s, v));
                }
                yield new Dropdown(label, s.choices(), v -> catalog.choiceName(s, v), settings.get(s), v -> change(s, v));
            }
            case TEXT -> {
                Setting<String> s = (Setting<String>) setting;
                if (Swatch.parse(settings.get(s)).isPresent()) {
                    yield field(label, settings.get(s), 9, c -> c == '#' || Character.digit(c, 16) >= 0, v -> {
                        if (Swatch.parse(v).isPresent()) {
                            change(s, v);
                        }
                    });
                }
                yield field(label, settings.get(s), 256, c -> c >= ' ', v -> change(s, v));
            }
        };
    }

    private static TextField field(String label, String value, int max, java.util.function.IntPredicate allowed,
            Consumer<String> onChange) {
        TextEditState state = new TextEditState(max, allowed::test);
        state.setText(value);
        return new LabelledField(label, state, onChange);
    }

    /** A text field that narrates its row's label. */
    private static final class LabelledField extends TextField {
        private final String name;

        LabelledField(String name, TextEditState state, Consumer<String> onChange) {
            super("", state, onChange);
            this.name = name;
        }

        @Override
        public String label() {
            return name;
        }
    }

    // ---- painting helpers -----------------------------------------------------------------------

    /** Text cut with an ellipsis to fit {@code width}. */
    static String fit(UiContext ctx, String text, TextStyle style, float width) {
        var m = ctx.measurer();
        if (m.width(text, style) <= width) {
            return text;
        }
        String dots = "…";
        int end = text.length();
        while (end > 0 && m.width(text.substring(0, end) + dots, style) > width) {
            end--;
        }
        return text.substring(0, end).stripTrailing() + dots;
    }

    /**
     * Draws a label with the parts that match the search in {@code accent_text}, without changing
     * any width (9.12: highlight matches without resizing the text).
     */
    private void drawLabel(DrawList out, UiContext ctx, String text, float x, float y, TextStyle style, int color) {
        if (query.isEmpty()) {
            out.text(text, x, y, style, color, TextShadow.NONE);
            return;
        }
        boolean[] hit = new boolean[text.length()];
        String folded = text.toLowerCase(Locale.ROOT);
        for (String word : query.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            int at = folded.indexOf(word);
            while (at >= 0) {
                for (int i = at; i < at + word.length() && i < hit.length; i++) {
                    hit[i] = true;
                }
                at = folded.indexOf(word, at + word.length());
            }
        }
        int accent = ctx.theme().color(ThemeTokens.ACCENT_TEXT);
        var m = ctx.measurer();
        int start = 0;
        while (start < text.length()) {
            int end = start;
            while (end < text.length() && hit[end] == hit[start]) {
                end++;
            }
            String part = text.substring(start, end);
            float px = x + m.width(text.substring(0, start), style);
            out.text(part, px, y, style, hit[start] ? accent : color, TextShadow.NONE);
            start = end;
        }
    }

    private static float textY(UiContext ctx, float top, float height, TextStyle style) {
        return Math.round(top + (height - ctx.measurer().lineHeight(style)) / 2);
    }

    // ---- the sheet ------------------------------------------------------------------------------

    /** The whole screen: the sheet with its sidebar, content column, description line and preview. */
    private final class Sheet extends Component {
        Rect sheetRect = Rect.EMPTY;
        Rect sidebarRect = Rect.EMPTY;
        Rect contentRect = Rect.EMPTY;
        Rect descRect = Rect.EMPTY;
        Rect previewRect;
        boolean narrow;
        boolean wide;
        private final List<Component> kids = new ArrayList<>();

        Sheet() {
            kids.add(adoptChild(search));
            areaItems.forEach(a -> kids.add(adoptChild(a)));
            if (areaPicker != null) {
                kids.add(adoptChild(areaPicker));
            }
            kids.add(adoptChild(path));
            kids.add(adoptChild(list));
            kids.add(adoptChild(undoButton));
            kids.add(adoptChild(close));
            kids.add(adoptChild(tourButton));
        }

        private Component adoptChild(Component c) {
            return adopt(c);
        }

        @Override
        public List<Component> children() {
            List<Component> out = new ArrayList<>(kids.size());
            for (Component c : kids) {
                if (visible(c)) {
                    out.add(c);
                }
            }
            return out;
        }

        private boolean visible(Component c) {
            if (c == areaPicker) {
                return narrow;
            }
            if (c instanceof AreaItem) {
                return !narrow;
            }
            if (c == undoButton) {
                return canUndo();
            }
            if (c == tourButton) {
                return showsTour();
            }
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect v = bounds();
            narrow = v.width() < NARROW;
            wide = v.width() >= WIDE && v.height() >= 300;
            float margin = narrow ? 8 : 16;
            float w = Math.max(0, Math.min(wide ? WIDE_W : SHEET_W, v.width() - 2 * margin));
            float h = Math.max(0, Math.min(wide ? WIDE_H : SHEET_H, v.height() - 2 * margin));
            float x = Math.round(v.x() + (v.width() - w) / 2);
            float y = Math.round(v.y() + (v.height() - h) / 2);
            sheetRect = new Rect(x, y, w, h);
            float top = y + PAD;
            float contentX;
            if (narrow) {
                sidebarRect = Rect.EMPTY;
                contentX = x + PAD;
                float barW = w - 2 * PAD - 24;
                float searchW = Math.round(barW * 0.45f);
                search.setBounds(new Rect(contentX, top, searchW, 20), ctx);
                if (areaPicker != null) {
                    areaPicker.setBounds(new Rect(contentX + searchW + 4, top, barW - searchW - 4, 20), ctx);
                }
                top += 24;
            } else {
                sidebarRect = new Rect(x, y, SIDEBAR, h);
                contentX = x + SIDEBAR + PAD;
                search.setBounds(new Rect(x + 4, y + 6, SIDEBAR - 8, 20), ctx);
                float ay = y + 6 + 20 + 8;
                // On short screens the areas close up (down to 13 gp each) so all of them fit.
                float room = y + h - 4 - ay;
                float itemH = areaItems.isEmpty() ? AREA_H
                        : Math.max(13, Math.min(AREA_H, (float) Math.floor(room / areaItems.size())));
                for (AreaItem item : areaItems) {
                    item.setBounds(new Rect(x + 4, ay, SIDEBAR - 8, itemH), ctx);
                    ay += itemH;
                }
            }
            float contentRight = x + w - PAD;
            previewRect = null;
            // No card to show, no window: an empty window would be the largest shape on screen
            // (density first), so the content keeps the width instead.
            if (wide && !narrow && contentRight - contentX - PREVIEW_W - PAD >= MIN_CONTENT
                    && previewWidget() != null) {
                float px = contentRight - PREVIEW_W;
                contentRight = px - PAD;
                previewRect = new Rect(px, 0, PREVIEW_W, 0); // vertical extent below
            }
            float contentW = Math.max(0, contentRight - contentX);
            close.setBounds(new Rect(x + w - 6 - 20, y + 4, 20, 20), ctx);
            float tourW = 0;
            if (showsTour()) {
                tourW = tourButton.measure(ctx, Constraints.UNBOUNDED).width();
                tourButton.setBounds(new Rect(x + w - 6 - 20 - 4 - tourW, y + 6, tourW, 16), ctx);
                tourW += 4;
            }
            // Narrow, on an area: the picker already names it, so there is no title line.
            float titleH = narrow && feature == null && query.isEmpty() ? 0 : TITLE_H;
            path.setBounds(new Rect(contentX, top,
                    Math.max(0, (previewRect == null ? contentW - 24 - tourW : contentW)), titleH), ctx);
            float listTop = top + titleH;
            descRect = new Rect(contentX, y + h - PAD - DESC_H, contentW, DESC_H);
            float listBottom = descRect.y() - 4;
            // The list reaches GUTTER past the content edge; the scrollbar lives there, clear of the
            // controls at the rows' right edge.
            list.setBounds(new Rect(contentX, listTop, contentW + GUTTER, Math.max(0, listBottom - listTop)), ctx);
            if (previewRect != null) {
                float py = listTop + 12;
                previewRect = new Rect(previewRect.x(), py, PREVIEW_W, Math.max(0, listBottom - 4 - py));
            }
            contentRect = new Rect(contentX, top, contentW, h - (top - y) - PAD);
            Size u = undoButton.measure(ctx, Constraints.UNBOUNDED);
            undoButton.setBounds(new Rect(descRect.right() - u.width(), descRect.y() - 2, u.width(), 16), ctx);
        }

        private boolean showsTour() {
            return tour != null && "appearance".equals(area) && feature == null && query.isEmpty();
        }

        /** The hovered row's description, else the focused one's, else nothing. */
        String description() {
            UiRoot root = uiRoot();
            if (root == null) {
                return "";
            }
            String hovered = describe(root.hovered());
            if (hovered != null) {
                return hovered;
            }
            String focused = describe(root.focused());
            return focused == null ? "" : focused;
        }

        private String describe(Component c) {
            for (Component at = c; at != null; at = at.parent()) {
                if (at instanceof SettingRow row) {
                    return row.description();
                }
                if (at instanceof SectionRow section && section.master != null) {
                    return section.master.description();
                }
            }
            return null;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            UiRoot root = uiRoot();
            Component focusedNow = root == null ? null : root.focused();
            if (event.key() == Key.ESCAPE) {
                if (!query.isEmpty()) {
                    search.setText("");
                    return true;
                }
                if (feature != null) {
                    closeFeature();
                    return true;
                }
                return false;
            }
            if (event.key() == Key.F && event.ctrl()) {
                search.requestFocus();
                return true;
            }
            if (focusedNow == search && (event.key() == Key.ENTER || event.key() == Key.DOWN)) {
                return focusRow(0, 1);
            }
            if (focusedNow instanceof AreaItem item && (event.key() == Key.UP || event.key() == Key.DOWN)) {
                int at = areaItems.indexOf(item) + (event.key() == Key.DOWN ? 1 : -1);
                if (at >= 0 && at < areaItems.size()) {
                    areaItems.get(at).requestFocus();
                }
                return true;
            }
            if (event.key() == Key.UP || event.key() == Key.DOWN) {
                int at = focusedIndex();
                if (at >= 0) {
                    int dir = event.key() == Key.DOWN ? 1 : -1;
                    focusRow(at + dir, dir);
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean onChar(int codePoint) {
            if (codePoint == '/') {
                search.requestFocus();
                return true;
            }
            return false;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            // A click on the sheet's empty space is used, so it never reaches the world behind.
            return sheetRect.contains(event.x(), event.y());
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Theme theme = ctx.theme();
            Rect s = sheetRect;
            if (s.width() <= 0 || s.height() <= 0) {
                return;
            }
            Rect v = bounds();
            if (previewRect == null) {
                surface(out, theme, s);
            } else {
                // The preview window is a hole in the sheet: the blurred world shows through it.
                Rect p = previewRect;
                Rect[] bands = {
                    new Rect(v.x(), v.y(), v.width(), p.y() - v.y()),
                    new Rect(v.x(), p.bottom(), v.width(), v.bottom() - p.bottom()),
                    new Rect(v.x(), p.y(), p.x() - v.x(), p.height()),
                    new Rect(p.right(), p.y(), v.right() - p.right(), p.height()),
                };
                for (Rect band : bands) {
                    if (band.width() > 0 && band.height() > 0) {
                        out.pushClip(band.x(), band.y(), band.width(), band.height());
                        surface(out, theme, s);
                        out.popClip();
                    }
                }
                preview(out, ctx, p);
            }
            for (Component c : children()) {
                c.paint(out, ctx);
            }
            String text = description();
            if (!text.isEmpty()) {
                float room = descRect.width() - (canUndo() ? undoButton.bounds().width() + 8 : 0) - 6;
                out.text(fit(ctx, text, TextStyle.BODY, room), descRect.x() + 6,
                        textY(ctx, descRect.y(), descRect.height(), TextStyle.BODY), TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            }
        }

        /** Shadow, lit fill, sidebar, key light, signature highlight, bottom shade and glass edge. */
        private void surface(DrawList out, Theme theme, Rect s) {
            float radius = theme.number(ThemeTokens.RADIUS_LARGE, 5);
            Surfaces.sheetShadow(out, theme, s.x(), s.y(), s.width(), s.height(), radius);
            Surfaces.fill(out, theme, Surfaces.Kind.SURFACE, s.x(), s.y(), s.width(), s.height(), radius,
                    theme.color(ThemeTokens.SURFACE));
            keyLight(out, theme, s);
            if (!narrow && sidebarRect.width() > 0) {
                Rect b = sidebarRect;
                out.pushClip(b.x(), b.y(), b.width(), b.height());
                Surfaces.fill(out, theme, Surfaces.Kind.RAISED, b.x(), b.y(), b.width() + 2 * radius, b.height(), radius,
                        theme.color(ThemeTokens.SURFACE_RAISED));
                out.popClip();
                out.fillRect(b.right() - 1, b.y() + 1, 1, b.height() - 2, 0, theme.color(ThemeTokens.SHADE_SIDEBAR));
            }
            Surfaces.signatureHighlight(out, theme, s.x(), s.y(), s.width(), radius);
            Surfaces.bottomShade(out, theme, s.x(), s.y(), s.width(), s.height(), radius);
            Surfaces.glassEdge(out, theme, s.x(), s.y(), s.width(), s.height(), radius);
        }

        /**
         * The key light (4.5.6): one soft static light falling from the sheet's top edge, about 30 %
         * across, over the fill and under the content.
         */
        private void keyLight(DrawList out, Theme theme, Rect s) {
            int light = theme.color(ThemeTokens.KEY_LIGHT);
            if (light >>> 24 == 0) {
                return;
            }
            float cx = s.x() + s.width() * 0.3f;
            float half = s.width() * 0.18f;
            float spread = s.height() * 0.62f;
            out.pushClip(s.x() + 1, s.y() + 1, s.width() - 2, s.height() - 2);
            out.shadow(cx - half, s.y() - 2, 2 * half, 2, 1, spread, 0, light);
            out.popClip();
        }

        /**
         * The preview window (9.12): the blurred world through the sheet, tinted toward the
         * surface (38 % at the top to 80 % at the bottom) with a soft inner vignette, and the
         * feature's HUD card at its real size 8 gp from the top-left corner.
         */
        private void preview(DrawList out, UiContext ctx, Rect p) {
            Theme theme = ctx.theme();
            int surface = theme.color(ThemeTokens.SURFACE);
            int bottom = theme.color(ThemeTokens.SURFACE_BOTTOM);
            int top = surface & 0x00FFFFFF | 0x61000000;
            int end = bottom & 0x00FFFFFF | 0xCC000000;
            out.fillGradient(p.x(), p.y(), p.width(), p.height(), 0, top,
                    io.github.maltenn.skyblockultimate.core.ui.Colors.mix(top, end, 0.5f), 0.5f, end);
            // Vignette: a soft darkening along every inner edge, deeper at the top.
            int shade = 0x40000000;
            out.fillGradient(p.x(), p.y(), p.width(), 6, 0, shade, 0x18000000, 0.5f, 0);
            out.fillHorizontalGradient(p.x(), p.y(), 6, p.height(), 0, 0x30000000, 0x12000000, 0.5f, 0);
            out.fillHorizontalGradient(p.right() - 6, p.y(), 6, p.height(), 0, 0, 0x12000000, 0.5f, 0x30000000);
            out.strokeRect(p.x(), p.y(), p.width(), p.height(), 1, 0, 0x26000000);
            out.fillRect(p.x() + 1, p.bottom() - 1, p.width() - 2, 1, 0, theme.color(ThemeTokens.LIP_SUNKEN));
            Id widget = previewWidget();
            if (widget == null) {
                return;
            }
            Size size = previews.previewSize(widget);
            if (size.width() <= 0 || size.height() <= 0) {
                return;
            }
            float room = p.width() - 16;
            float scale = Math.min(1, room / size.width());
            out.pushClip(p.x(), p.y(), p.width(), p.height());
            out.pushTransform(p.x() + 8, p.y() + 8, scale);
            previews.paintPreview(widget, out);
            out.popTransform();
            out.popClip();
        }
    }

    /**
     * The HUD card shown in the preview: the open feature's (its widget links to the feature), else
     * the first card of the area, else for Appearance the first card of any area.
     */
    private Id previewWidget() {
        if (previews == null) {
            return null;
        }
        List<Id> widgets;
        try {
            widgets = previews.widgets();
        } catch (RuntimeException e) {
            return null;
        }
        List<String> features = new ArrayList<>();
        if (feature != null) {
            features.add(feature.feature().id().value());
        } else if (area != null) {
            catalog.features(area).forEach(f -> features.add(f.get(0).feature().id().value()));
        }
        for (String f : features) {
            for (Id w : widgets) {
                String link = previews.settingsLink(w).value();
                if (link.equals(f) || link.startsWith(f + ".")) {
                    return w;
                }
            }
        }
        String module = area == null ? "" : area + ".";
        for (Id w : widgets) {
            String link = previews.settingsLink(w).value();
            if (!module.isEmpty() && (link.startsWith(module) || w.value().startsWith(module))) {
                return w;
            }
        }
        if ("appearance".equals(area)) {
            for (Id w : widgets) {
                String id = w.value();
                if (!id.startsWith("sbu.") && !id.startsWith("selftest")) {
                    return w;
                }
            }
        }
        return null;
    }

    // ---- sidebar --------------------------------------------------------------------------------

    /** One area in the sidebar: its name only, the selected one with the drifting signature bar. */
    private final class AreaItem extends Component {
        private final SettingsCatalog.Area model;

        AreaItem(SettingsCatalog.Area model) {
            this.model = model;
        }

        boolean selected() {
            return query.isEmpty() && model.module().equals(area);
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return model.label();
        }

        @Override
        public String valueText() {
            return selected() ? "selected" : "";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(SIDEBAR - 8), c.clampHeight(AREA_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            selectArea(model.module());
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                selectArea(model.module());
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            boolean sel = selected();
            if (sel) {
                Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, b.x(), b.y(), b.width(), b.height(), radius,
                        theme.color(ThemeTokens.SURFACE_SELECTED));
                out.driftGradient(b.x(), b.y() + 4, 2, b.height() - 8, 1, theme.color(ThemeTokens.ACCENT_START),
                        theme.color(ThemeTokens.ACCENT_END), theme.number(ThemeTokens.DRIFT_AMPLITUDE, 0) / 100f);
            } else if (isHovered()) {
                Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, b.x(), b.y(), b.width(), b.height(), radius,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            }
            TextStyle style = sel ? TextStyle.MEDIUM : TextStyle.BODY;
            int color = theme.color(sel || isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            out.text(fit(ctx, model.label(), style, b.width() - 14), b.x() + 7, textY(ctx, b.y(), b.height(), style), style,
                    color, TextShadow.NONE);
            if (focusVisible()) {
                Marks.focusRingInside(out, theme, b.x(), b.y(), b.width(), b.height(), radius);
            }
        }
    }

    /** A 20 x 20 icon button with the drawn close cross (9.12: Esc does the same). */
    private static final class IconButton extends Component {
        private final Runnable action;

        IconButton(Runnable action) {
            this.action = action;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return "Close";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(20), c.clampHeight(20));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            action.run();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                action.run();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            if (isHovered()) {
                Surfaces.fill(out, theme, Surfaces.Kind.HOVER, b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4, radius,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            }
            Marks.cross(out, Math.round(b.centerX() - 3.5f), Math.round(b.centerY() - 3.5f), 7,
                    theme.color(isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
            if (focusVisible()) {
                Marks.focusRing(out, theme, b.x() + 2, b.y() + 2, b.width() - 4, b.height() - 4, radius);
            }
        }
    }

    /** A text-only button (Undo, Clear): {@code text_muted}, {@code text} under the pointer. */
    private static final class QuietButton extends Component {
        private final String text;
        private final Runnable action;

        QuietButton(String text, Runnable action) {
            this.text = text;
            this.action = action;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return text;
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(ctx.measurer().width(text, TextStyle.BODY) + 12), c.clampHeight(16));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            action.run();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                action.run();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            if (isHovered()) {
                Surfaces.fill(out, theme, Surfaces.Kind.HOVER, b.x(), b.y(), b.width(), b.height(), radius,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            }
            float tw = ctx.measurer().width(text, TextStyle.BODY);
            out.text(text, Math.round(b.right() - 6 - tw), textY(ctx, b.y(), b.height(), TextStyle.BODY), TextStyle.BODY,
                    theme.color(isHovered() || isFocused() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            if (focusVisible()) {
                Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), radius);
            }
        }
    }

    // ---- content --------------------------------------------------------------------------------

    /**
     * The title line: the area's name in {@code accent_text}; inside a feature, the path
     * ({@code Garden › Pest tracker}) whose area part goes back.
     */
    private final class PathLine extends Component {
        private float areaRight;

        @Override
        public Role role() {
            return feature != null ? Role.BUTTON : Role.LABEL;
        }

        @Override
        public String label() {
            if (!query.isEmpty()) {
                return "Search";
            }
            return feature != null ? areaLabel(area) + " › " + feature.label() : area == null ? "" : areaLabel(area);
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(TITLE_H));
        }

        private TextStyle style() {
            return sheet.wide ? TextStyle.TITLE_LARGE : TextStyle.TITLE;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (feature != null && event.button() == PointerEvent.LEFT && event.x() < areaRight) {
                closeFeature();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            TextStyle style = style();
            float y = textY(ctx, b.y(), b.height(), style);
            float x = b.x() + 6;
            var m = ctx.measurer();
            if (!query.isEmpty()) {
                out.text("Search", x, y, style, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
                areaRight = b.x();
                return;
            }
            if (area == null) {
                return;
            }
            String areaName = areaLabel(area);
            if (feature == null) {
                if (b.height() <= 0) {
                    areaRight = b.x();
                    return;
                }
                out.text(fit(ctx, areaName, style, b.width() - 6), x, y, style, theme.color(ThemeTokens.ACCENT_TEXT),
                        TextShadow.NONE);
                areaRight = b.x();
                return;
            }
            boolean hot = isHovered();
            out.text(areaName, x, y, style, theme.color(hot ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            x += m.width(areaName, style);
            areaRight = x + 2;
            // The chevron sits on the text's middle, sized to the title (not the 3 x 5 row mark).
            float size = Math.max(5, Math.round(m.lineHeight(style) * 0.5f));
            float cy = y + m.lineHeight(style) * 0.25f;
            Marks.chevron(out, Math.round(x + 5), Math.round(cy - size / 2f), size,
                    theme.color(ThemeTokens.TEXT_MUTED));
            x += 10 + size;
            out.text(fit(ctx, feature.label(), style, b.right() - x), x, y, style, theme.color(ThemeTokens.ACCENT_TEXT),
                    TextShadow.NONE);
        }
    }

    /** Empty space at the top of a list that starts with a row (12 gp under the title in all). */
    private static final class Blank extends Component {
        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(0, 0);
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
        }
    }

    /** "No matches" and a quiet Clear button. */
    private final class EmptyRow extends Component {
        private final QuietButton clear = adopt(new QuietButton("Clear", () -> search.setText("")));

        @Override
        public List<Component> children() {
            return List.of(clear);
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(44));
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            Size s = clear.measure(ctx, Constraints.UNBOUNDED);
            clear.setBounds(new Rect(b.x(), b.y() + 24, s.width(), 16), ctx);
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            out.text("No matches", b.x() + 6, b.y() + 12, TextStyle.BODY, ctx.theme().color(ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            clear.paint(out, ctx);
        }
    }

    /** A section label (Medium 9, {@code text_muted}); a group of five or more rows has its master switch at the right. */
    private final class SectionRow extends Component {
        private final Section model;
        private final SettingsCatalog.Row master;
        private final Toggle toggle;

        SectionRow(Section model) {
            this.model = model;
            this.master = model.master();
            this.toggle = master == null ? null
                    : adopt(new Toggle(master.label(), settings.get(toggleOf(master)), v -> change(toggleOf(master), v), true));
        }

        @Override
        public List<Component> children() {
            return toggle == null ? List.of() : List.of(toggle);
        }

        @Override
        public Role role() {
            return Role.LABEL;
        }

        @Override
        public String label() {
            return model.label();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(SECTION_STEP));
        }

        @Override
        protected void arrange(UiContext ctx) {
            if (toggle != null) {
                Rect b = bounds();
                toggle.setBounds(new Rect(b.right() - 4 - 18, b.y() + 12 - 2, 18, 16), ctx);
            }
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            // The label line is part of the master switch's row; the space above it is not a target.
            if (toggle != null && event.button() == PointerEvent.LEFT && event.y() >= bounds().y() + 8) {
                toggle.flip();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float y = textY(ctx, b.y() + 12, 12, TextStyle.MEDIUM);
            drawLabel(out, ctx, model.label(), b.x() + 6, y, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_MUTED));
            if (toggle != null) {
                toggle.paint(out, ctx);
            }
        }
    }

    /**
     * One row (6.2, list row): the label at the left, the control at the right, the reset mark
     * before the control when the value differs from its default. The whole row is a target.
     */
    private final class SettingRow extends Component {
        private final SettingsCatalog.Row model;
        private final boolean featureRow;
        private final boolean openable;
        private final boolean chevron;
        private final boolean indent;
        private final Component control;
        private Rect resetRect = Rect.EMPTY;

        SettingRow(SettingsCatalog.Row model, boolean featureRow, boolean openable, boolean chevron, boolean indent) {
            this.model = model;
            this.featureRow = featureRow;
            this.openable = openable;
            this.chevron = chevron;
            this.indent = indent;
            this.control = adopt(featureRow
                    ? new Toggle(model.label(), settings.get(toggleOf(model)), v -> change(toggleOf(model), v), true)
                    : makeControl(model.setting(), model.label()));
        }

        String description() {
            if (!featureRow && !featureOn(model)) {
                String name = model.feature() == null ? "" : findFeature(model.feature().id().value()).label();
                return "Off while " + name + " is off";
            }
            return model.description();
        }

        Component control() {
            return control;
        }

        @Override
        public boolean enabled() {
            return super.enabled() && (featureRow || featureOn(model));
        }

        @Override
        public List<Component> children() {
            return List.of(control);
        }

        @Override
        public Role role() {
            return openable ? Role.BUTTON : Role.GROUP;
        }

        @Override
        public String label() {
            return model.label();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(ROW_STEP));
        }

        private float rightInset() {
            return chevron ? 4 + 10 : 4;
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            Size s = control.measure(ctx, Constraints.loose(b.width() * 0.6f, ROW_HEIGHT));
            float w = s.width();
            float x = b.right() - rightInset() - w;
            control.setBounds(new Rect(x, b.y(), w, ROW_HEIGHT), ctx);
            resetRect = featureRow ? Rect.EMPTY : new Rect(x - 4 - 12, b.y(), 12, ROW_HEIGHT);
        }

        private boolean changed() {
            if (featureRow || model.setting() == null) {
                return false;
            }
            return !Objects.equals(settings.get(model.setting()), model.setting().defaultValue());
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            if (event.y() >= bounds().y() + ROW_HEIGHT) {
                return false; // the 2 gp gap under the row is nobody's
            }
            if (changed() && enabled() && resetRect.contains(event.x(), event.y())) {
                reset(model.setting());
                return true;
            }
            if (openable) {
                openFeature(model.feature().id().value());
                return true;
            }
            if (!enabled()) {
                return true;
            }
            switch (control) {
                case Toggle t -> t.flip();
                case Segmented s -> s.next();
                case Dropdown d -> {
                    d.requestFocus();
                    d.open();
                }
                default -> control.requestFocus();
            }
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean on = enabled();
            boolean hot = on && hoverWithin() || openable && hoverWithin();
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            if (hot) {
                Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, b.x(), b.y(), b.width(), ROW_HEIGHT, radius,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            }
            float labelX = b.x() + 6 + (indent && !featureRow ? 10 : 0);
            float room = control.bounds().x() - 8 - (changed() ? 16 : 0) - labelX;
            int color = theme.color(!on && !openable ? ThemeTokens.TEXT_DISABLED
                    : hot || focusWithin() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            drawLabel(out, ctx, fit(ctx, model.label(), TextStyle.BODY, room), labelX,
                    textY(ctx, b.y(), ROW_HEIGHT, TextStyle.BODY), TextStyle.BODY, color);
            if (changed() && on) {
                boolean resetHot = isHovered() && resetRect.contains(lastX, lastY);
                String glyph = "↺";
                float gw = ctx.measurer().width(glyph, TextStyle.BODY);
                out.text(glyph, Math.round(resetRect.centerX() - gw / 2), textY(ctx, b.y(), ROW_HEIGHT, TextStyle.BODY),
                        TextStyle.BODY, theme.color(resetHot ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            }
            if (!featureRow && control instanceof TextField field && Swatch.parse(field.state().text()).isPresent()) {
                int argb = Swatch.parse(field.state().text()).getAsInt();
                Rect f = field.bounds();
                out.fillRect(f.x() - 14, f.y() + 3, 10, 10, 2, argb | 0xFF000000);
                out.strokeRect(f.x() - 14, f.y() + 3, 10, 10, 1, 2, theme.color(ThemeTokens.EDGE_TOP));
            }
            control.paint(out, ctx);
            if (chevron && openable) {
                Marks.chevron(out, b.right() - 4 - 6, Math.round(b.y() + ROW_HEIGHT / 2 - 2.5f), false,
                        theme.color(hot ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
            }
        }

        private float lastX = -1;
        private float lastY = -1;

        @Override
        public void onHover(PointerEvent event) {
            boolean before = resetRect.contains(lastX, lastY);
            lastX = event.x();
            lastY = event.y();
            if (before != resetRect.contains(lastX, lastY)) {
                repaint();
            }
        }
    }
}
