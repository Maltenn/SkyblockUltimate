package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.CardSwitches;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextLines;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.ColorField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The settings screen as components, without Minecraft (design-language.md 9.12, round 7): one
 * centred sheet with the search field at the top and one list that discloses itself in three
 * levels (Marc: "a list of all the titles of the things you can edit and then expands into what
 * those things are and then those can expand into even more detail and customization"):
 * <ol>
 *   <li>the <b>areas</b> (Everyday, Combat, Garden, ... Appearance), each a heading row with how
 *       many of its features are on;</li>
 *   <li>an open area shows its <b>features</b>: name, a one-line description and the switch;</li>
 *   <li>an open feature shows <b>all its settings</b> under it.</li>
 * </ol>
 * One area and one feature are open at a time. Rows grow open on a soft spring and the chevrons
 * turn (round 8: in every look, in whole pixels in the pixel ones). All three levels share one
 * shape: blocky heading bars, then rows of a name, its line and a control at the right. Search lists matches across areas under each area's name. At 640 gp wide or
 * more a preview window shows the open feature's HUD card at its real size.
 *
 * <p>A feature's settings hang on a branch from it (round 15); with many of them, short switches
 * stand in two columns and the fine tuning waits behind one row, "12 more".
 *
 * <p>Every row is clickable anywhere (6.1): a click on an option row outside its control does
 * what the control would (flip a switch, go to the next option, open a dropdown) or focuses it.
 * Every change is stored at once and can be undone for the session; switching a feature calls
 * {@code featuresChanged} so the kernel can start or stop it.
 */
public final class SettingsPage {
    public static final float ROW_HEIGHT = 16;
    /** A row and the gap under it. */
    public static final float ROW_STEP = 18;
    /** An area heading (level 1). */
    static final float AREA_STEP = 24;
    /** A feature with its description line (level 2); one without is a plain row. */
    static final float FEATURE_STEP = 30;
    /** What a second description line adds to a row. */
    static final float LINE_STEP = 9;
    /** An area name over search results; the first one has only the title above it. */
    static final float SECTION_STEP = 24;
    static final float FIRST_SECTION_STEP = 20;
    static final float RESULTS_STEP = 18;
    /** Lists of names can start near 300 characters and must leave room for more. */
    private static final int MAX_TEXT = 4096;
    static final float SHEET_W = 448;
    static final float SHEET_H = 258;
    static final float WIDE_W = 544;
    static final float WIDE_H = 300;
    static final float PAD = 8;
    /** A lower sheet keeps the room of the tabs for its rows; the areas are its first rows anyway. */
    static final float TABS_FROM = 240;
    /** The search field is never squeezed below this. */
    static final float LEAST_SEARCH = 110;
    static final float PREVIEW_W = 150;
    static final float MIN_CONTENT = 280;
    static final float NARROW = 420;
    static final float WIDE = 640;
    /** Room right of the rows for the list's scrollbar (inside the sheet's padding). */
    static final float GUTTER = 8;
    /** Where a feature's name starts (under the area's name) and where a setting's starts. */
    static final float INDENT_FEATURE = 22;
    static final float INDENT_OPTION = 36;
    /** The tree's guide lines: under the area's chevron, and under the feature's start. */
    static final float GUIDE_AREA = 11;
    static final float GUIDE_FEATURE = 27;
    /** The branch from a feature's line to each of its settings. */
    static final float BRANCH = 6;
    /** The branch under a feature in the search results. */
    static final float GUIDE_RESULT = 8;
    /**
     * How a feature and its open settings hang together (round 17): on the lines of a tree, or as one block whose
     * settings lie in a darker well under the feature's own face.
     */
    public static final Setting<String> ROWS = Setting.choice("appearance.style.setting_rows", "branch", "branch", "block");
    /** Where a setting's name starts in such a block, and where the block starts, inside an area. */
    private static final float BLOCK_OPTION = 26;
    private static final float BLOCK_AT = INDENT_FEATURE - 6;
    /** More settings than this and short switches stand in two columns. */
    static final int MANY_OPTIONS = 5;
    /** How much of its control shows on a setting that counts for nothing now. It still works. */
    private static final float IDLE = 0.5f;
    /** A control is never narrower than this, however long its setting's name. */
    private static final float MIN_CONTROL = 72;
    /** The longest name and line that fit half a row. */
    private static final int HALF_LABEL = 17;
    private static final int HALF_LINE = 28;
    private static final float HALF_GAP = 10;

    /** Where the player was, so reopening the screen restores it (9.12, memory). */
    public record Memory(String area, String feature, float scroll) {
    }

    private final SettingsCatalog catalog;
    private final Settings settings;
    private final SettingNeeds needs;
    private final Runnable featuresChanged;
    private final List<SettingsCatalog.Area> areas;
    /** How many features there are to switch, for the bar. */
    private final int features;
    private final Sheet sheet;
    private final TextField search;
    private final CloseButton close = new CloseButton();
    private final SheetFrame frame = new SheetFrame(close);
    /** The areas under the bar; a click opens one in the list. */
    private final TabRow tabs;
    private final ScrollList list;
    private final QuietButton undoButton;
    private final Deque<Undo> undo = new ArrayDeque<>();
    private List<Item> items = List.of();
    private List<SettingsCatalog.Row> rows = List.of();
    private String area;
    private SettingsCatalog.Row feature;
    /** Whether the open feature shows its fine tuning too. */
    private boolean more;
    private String query = "";
    private WidgetCatalog previews;
    private Runnable onClose = () -> { };
    /** Opens the first-launch tour; a quiet button in the foot, when set. */
    private Runnable tour;
    private final QuietButton tourButton = new QuietButton("Tour", () -> {
        if (tour != null) {
            tour.run();
        }
    });
    private boolean focusSearchFirst;
    /** The running open or close animation, or null. */
    private Anim anim;
    private final Map<String, Feel> feels = new HashMap<>();
    /** Which rows need a second line for their description, at {@link #linesWidth} in {@link #linesTheme}. */
    private final Map<String, Boolean> secondLines = new HashMap<>();
    private float linesWidth = -1;
    private Theme linesTheme;
    /** When the screen first drew, for its parts arriving one after the other. */
    private double openedAt = Double.NaN;
    private final Entrance entrance = new Entrance();
    private final Entrance rowEntrance = new Entrance();
    /** When the list last changed between the areas and search results: its rows arrive again. */
    private double listAt = Double.NaN;
    /** An area or feature opened before the first layout, scrolled into view at the first layout. */
    private String pendingReveal;

    public SettingsPage(SettingsCatalog catalog, Settings settings, Runnable featuresChanged, String query) {
        this(catalog, settings, featuresChanged, query, null);
    }

    /**
     * @param query pre-filled search; the exact name of an area opens that area instead, and a
     *     feature id opens that feature
     * @param memory where the screen was last time, used when there is no query
     */
    public SettingsPage(SettingsCatalog catalog, Settings settings, Runnable featuresChanged, String query,
            Memory memory) {
        this.catalog = Objects.requireNonNull(catalog);
        this.settings = Objects.requireNonNull(settings);
        this.featuresChanged = Objects.requireNonNull(featuresChanged);
        this.areas = catalog.areas();
        this.features = areas.stream().mapToInt(a -> catalog.features(a.module()).size()).sum();
        this.needs = new SettingNeeds(catalog);
        TextEditState state = new TextEditState(64, c -> c >= ' ');
        this.search = new TextField("Search", state, this::search).hint("/").searchGlass();
        close.onClose(() -> onClose.run());
        this.list = new ScrollList(0, ROW_STEP, i -> shownHeight(i), i -> component(items.get(i))).gutter(GUTTER)
                .fadeBottom(ThemeTokens.SURFACE);
        this.undoButton = new QuietButton("Undo", this::undo);
        this.tabs = new TabRow("Area", areas.stream().map(SettingsCatalog.Area::label).toList(), -1,
                i -> selectArea(areas.get(i).module())).noStop();
        this.sheet = new Sheet();

        String q = query == null ? "" : query.strip();
        var named = q.isEmpty() ? java.util.Optional.<SettingsCatalog.Area>empty() : catalog.areaNamed(q);
        SettingsCatalog.Row linked = q.isEmpty() ? null : findFeature(q);
        if (named.isPresent()) {
            open(named.get().module());
            rebuild(false);
            pendingReveal = area;
        } else if (linked != null) {
            // A feature id (the HUD editor's right click on a card) opens that feature.
            area = linked.module();
            feature = optionsOf(linked).isEmpty() ? null : linked;
            rebuild(false);
            pendingReveal = feature == null ? area : feature.feature().id().value();
        } else if (!q.isEmpty()) {
            state.setText(q);
            this.query = q;
            focusSearchFirst = true;
            rebuild(false);
        } else if (memory != null && areas.stream().anyMatch(a -> a.module().equals(memory.area()))) {
            area = memory.area();
            feature = findFeature(memory.feature());
            rebuild(false);
            list.scrollTo(memory.scroll());
        } else {
            // Level 1 (round 7): the screen opens on the plain list of areas.
            rebuild(false);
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

    /**
     * An area's heading row, scrolled into view, or null for an unknown area or while searching.
     */
    public Component areaRow(String module) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof AreaHead h && h.area().module().equals(module)) {
                list.reveal(i);
                return list.row(i);
            }
        }
        return null;
    }

    /** A feature's row (level 2), scrolled into view, or null when it is not shown. */
    public Component featureRow(String featureId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof FeatureItem f && f.row().feature().id().value().equals(featureId)) {
                list.reveal(i);
                return list.row(i);
            }
        }
        return null;
    }

    /** The Undo button at the right of the foot (shown after the first change). */
    public Component undoButton() {
        return undoButton;
    }

    /** What closes the screen (the close button). */
    public void onClose(Runnable value) {
        onClose = Objects.requireNonNull(value);
    }

    /** Opens the sound picker. */
    private Runnable sounds;
    private final QuietButton soundsButton = new QuietButton("Sounds", () -> {
        if (sounds != null) {
            sounds.run();
        }
    });

    public void setSounds(Runnable value) {
        sounds = value;
        sheet.relayout();
    }

    /** Opens the command key editor. */
    private Runnable keys;
    private final QuietButton keysButton = new QuietButton("Keys", () -> {
        if (keys != null) {
            keys.run();
        }
    });

    public void setKeys(Runnable value) {
        keys = value;
        sheet.relayout();
    }

    /** Words of someone who wants to move a card. */
    private static final Set<String> MOVES_CARDS = Set.of("hud", "move", "position", "location", "locations", "card", "cards");
    /** Words of someone who looks for what the mod just said. */
    private static final Set<String> PAST_ALERTS = Set.of("recent", "missed", "history", "alert", "alerts", "notification",
            "notifications", "message", "messages", "popup", "popups");
    private Runnable hudEditor;
    private final QuietButton hudButton = new QuietButton("HUD editor", () -> {
        if (hudEditor != null) {
            hudEditor.run();
        }
    });

    /** What moves the cards. Its button stands beside the plain list of areas and a search for the HUD. */
    public void setHudEditor(Runnable value) {
        hudEditor = value;
        sheet.relayout();
    }

    /** That button, for tests. */
    public Component hudButton() {
        return hudButton;
    }

    /** Lists what is not at its default; beside the plain list of areas once there is something. */
    private final QuietButton changedButton = new QuietButton("Changed", this::showChanges);

    private void showChanges() {
        search.setText("changed");
    }

    /** That button, for tests. */
    public Component changedButton() {
        return changedButton;
    }

    /** Opens what the mod said lately, with the switches of whoever said it. */
    private Runnable recent;
    private final QuietButton recentButton = new QuietButton("Recent", () -> {
        if (recent != null) {
            recent.run();
        }
    });

    /** What the Recent button beside Changed opens; without it there is no button. */
    public void setRecent(Runnable value) {
        recent = value;
        sheet.relayout();
    }

    /** That button, for tests. */
    public Component recentButton() {
        return recentButton;
    }

    /** Opens how things in the world are marked, with a picture of each choice. */
    private Runnable marks;
    private final QuietButton marksButton = new QuietButton("Marks", () -> {
        if (marks != null) {
            marks.run();
        }
    });
    /** Whoever searches for one of these gets that button. */
    private static final Set<String> MARK_WORDS = Set.of("mark", "marks", "marked", "marker", "markers", "outline", "outlines",
            "label", "labels", "names", "walls", "esp", "glow");

    /** What the Marks button opens; without it there is no button. */
    public void setMarks(Runnable value) {
        marks = value;
        sheet.relayout();
    }

    /** That button, for tests. */
    public Component marksButton() {
        return marksButton;
    }

    private Runnable studio;
    private final QuietButton studioButton = new QuietButton("Widgets & rules", () -> {
        if (studio != null) {
            studio.run();
        }
    });

    /** What the button for the player's own widgets and rules opens; without it there is no button. */
    public void setStudio(Runnable value) {
        studio = value;
        sheet.relayout();
    }

    /** That button, for tests. */
    public Component studioButton() {
        return studioButton;
    }

    private java.util.function.Predicate<String> isList = id -> false;
    private Consumer<String> openList = id -> { };

    /**
     * Settings that hold a list of the player's show Edit in place of their raw text.
     *
     * @param open what Edit does, given the setting's id
     */
    public void setLists(java.util.function.Predicate<String> is, Consumer<String> open) {
        isList = Objects.requireNonNull(is);
        openList = Objects.requireNonNull(open);
        rebuild(false);
    }

    /** How much the mod shows; without them there is no row for it. */
    private Presets presets;
    /** Counts what changes on this screen, so that a row need not look at every setting again each frame. */
    private int edits;

    /** Puts the choice of a preset over the areas and in each open one that has some. */
    public void setPresets(Presets value) {
        presets = value;
        rebuild(false);
    }

    /** The choice for everything ({@code null}) or for an open area, scrolled into view; for tests. */
    PresetPicker presetPicker(String module) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof PresetItem p && Objects.equals(p.area() == null ? null : p.area().module(), module)) {
                list.reveal(i);
                return ((PresetRow) list.row(i)).picker;
            }
        }
        return null;
    }

    /** The button that opens the command key editor, for tests. */
    public Component keysButton() {
        return keysButton;
    }

    /** The button that opens the sound picker, for tests. */
    public Component soundsButton() {
        return soundsButton;
    }

    /** What the Tour button opens (the first-launch tour); without it there is no button. */
    public void setTour(Runnable value) {
        tour = value;
        sheet.relayout();
    }

    /** The Tour button. */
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

    /**
     * The settings rows shown now: the open area's feature switches and the open feature's
     * settings, or the search results with their area names.
     */
    public List<SettingsCatalog.Row> rows() {
        return rows;
    }

    /** The open area's module, or {@code null} on the plain list of areas. */
    public String area() {
        return area;
    }

    /** The open feature's id, or {@code null}. */
    public String openFeature() {
        return feature == null ? null : feature.feature().id().value();
    }

    public String query() {
        return query;
    }

    /** The line under the hovered (or focused) setting's name, or nothing. */
    public String description() {
        return sheet.description();
    }

    /** The line under the focused row, for the narrator; empty when there is none. */
    public String focusedLine() {
        UiRoot root = sheet.uiRoot();
        for (Component at = root == null ? null : root.focused(); at != null; at = at.parent()) {
            if (at instanceof SettingRow row) {
                return row.line();
            }
        }
        return "";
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

    /** Whether the sheet uses the narrow layout (below 420 gp wide: 8 gp margins). */
    public boolean narrow() {
        return sheet.narrow;
    }

    /** Whether rows are still growing or shrinking open. */
    public boolean animating() {
        return anim != null;
    }

    public void search(String text) {
        String q = text == null ? "" : text.strip();
        if (q.equals(query)) {
            return;
        }
        if (q.isEmpty() != query.isEmpty() && sheet.context != null) {
            listAt = sheet.context.clock().now();
        }
        query = q;
        list.scrollTo(0);
        rebuild(false);
    }

    /** Opens an area (closing any other); clears the search. Opening the open area keeps it open. */
    public void selectArea(String module) {
        if (areas.stream().noneMatch(a -> a.module().equals(module))) {
            return;
        }
        boolean searching = !query.isEmpty();
        if (searching) {
            query = "";
            search.setText("");
        }
        if (module.equals(area) && !searching) {
            return;
        }
        open(module);
        rebuild(!searching);
        revealOpen(module);
    }

    /** A click on an area's heading: opens it, or closes it when it is open. */
    public void toggleArea(String module) {
        if (module.equals(area) && query.isEmpty()) {
            area = null;
            feature = null;
            rebuild(true);
        } else {
            selectArea(module);
        }
    }

    /** Opens a feature's settings under it (and its area). */
    public void openFeature(String featureId) {
        SettingsCatalog.Row row = findFeature(featureId);
        if (row == null || optionsOf(row).isEmpty()) {
            return;
        }
        boolean searching = !query.isEmpty();
        if (searching) {
            query = "";
            search.setText("");
        }
        feature = row;
        more = false;
        area = row.module();
        rebuild(!searching);
        revealOpen(featureId);
    }

    /** Shows or hides the open feature's fine tuning. */
    public void toggleMore() {
        more = !more;
        rebuild(true);
    }

    /** Whether the open feature's fine tuning is in the list. */
    public boolean showsMore() {
        return more;
    }

    /** Closes the open feature; its area stays open. */
    public void closeFeature() {
        if (feature != null) {
            feature = null;
            rebuild(true);
        }
    }

    /** Undoes the last change of this session. */
    public void undo() {
        Undo last = undo.poll();
        if (last != null) {
            last.restore().run();
            if (last.switches()) {
                featuresChanged.run();
            }
            rebuild(false);
        }
    }

    // ---- model ----------------------------------------------------------------------------------

    /** Opens an area; an area with one feature opens that feature too (nothing else to choose). */
    private void open(String module) {
        area = module;
        feature = null;
        more = false;
        List<List<SettingsCatalog.Row>> features = catalog.features(module);
        if (features.size() == 1 && features.get(0).size() > 1) {
            feature = features.get(0).get(0);
        }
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

    private boolean isOpen(SettingsCatalog.Row featureRow) {
        return feature != null && query.isEmpty() && feature.feature().id().equals(featureRow.feature().id());
    }

    /** One entry of the list; {@code key} names it across rebuilds, for the open animation. */
    private sealed interface Item {
        String key();
    }

    /** Air; {@code guides} says which tree lines run through it (0 none, 1 the area's). */
    private record Spacer(String key, float height, int guides) implements Item {
    }

    /** Level 1: an area's heading. */
    private record AreaHead(SettingsCatalog.Area area) implements Item {
        public String key() {
            return "a:" + area.module();
        }
    }

    /** How much the mod shows in an area, or everywhere without one. */
    private record PresetItem(SettingsCatalog.Area area) implements Item {
        public String key() {
            return area == null ? "p" : "p:" + area.module();
        }
    }

    /** An area's name over its search results. */
    private record Section(String label, boolean first) implements Item {
        public String key() {
            return "s:" + label;
        }
    }

    /** The title over the search results (round 7); without a match the line under the bar says it all. */
    private record Results(int count) implements Item {
        public String key() {
            return "r";
        }
    }

    /**
     * Level 2: a feature's name, description and switch; {@code nested} inside an open area (with
     * the tree's indent) rather than in search results.
     */
    private record FeatureItem(SettingsCatalog.Row row, boolean openable, boolean chevron, boolean nested)
            implements Item {
        public String key() {
            return "f:" + row.feature().id().value();
        }
    }

    /** Level 3: one setting; the {@code last} one ends the branch. */
    private record OptionItem(SettingsCatalog.Row row, boolean nested, boolean last) implements Item {
        public String key() {
            return "o:" + row.setting().id().value();
        }
    }

    /** Two short switches side by side, in a feature with many settings (Marc, round 15). */
    private record OptionPair(SettingsCatalog.Row left, SettingsCatalog.Row right, boolean last) implements Item {
        public String key() {
            return "o:" + left.setting().id().value();
        }
    }

    /** The row that opens and closes a feature's fine tuning. */
    private record MoreItem(SettingsCatalog.Row owner, int count) implements Item {
        public String key() {
            return "m:" + owner.feature().id().value();
        }
    }

    private record Empty() implements Item {
        public String key() {
            return "e";
        }
    }

    private float fullHeight(Item item) {
        return switch (item) {
            case Spacer s -> s.height();
            case AreaHead a -> AREA_STEP;
            case PresetItem p -> sheet.narrow ? PresetPicker.NARROW_HEIGHT : PresetPicker.HEIGHT;
            case Section s -> s.first() ? FIRST_SECTION_STEP : SECTION_STEP;
            case Results r -> RESULTS_STEP;
            case FeatureItem f -> rowHeight(f.row(), true, f.nested() ? INDENT_FEATURE : 6,
                    f.chevron() || f.nested() ? 16 : 4, linesWidth);
            case OptionItem o -> optionHeight(o.row(), optionAt(o.nested()), linesWidth);
            case OptionPair p -> sheet.narrow
                    ? optionHeight(p.left(), optionAt(true), linesWidth) + optionHeight(p.right(), optionAt(true), linesWidth)
                    : Math.max(optionHeight(p.left(), HALF_GAP, halfWidth(linesWidth) + HALF_GAP + 12),
                            optionHeight(p.right(), HALF_GAP, halfWidth(linesWidth) + HALF_GAP + 12));
            case MoreItem m -> ROW_STEP + 2;
            case Empty e -> 44;
        };
    }

    private float optionHeight(SettingsCatalog.Row row, float labelAt, float width) {
        return rowHeight(row, false, labelAt, 16, width);
    }

    /** The room each of two settings side by side has, from its name to its switch's end. */
    private float halfWidth(float width) {
        return (width - 12 - optionAt(true) - HALF_GAP) / 2;
    }

    private boolean blocks() {
        return settings.get(ROWS).equals("block");
    }

    /** Where a setting's name starts: inside an open area, or under a feature in the search results. */
    private float optionAt(boolean nested) {
        if (blocks()) {
            return nested ? BLOCK_OPTION : BLOCK_OPTION - BLOCK_AT;
        }
        return nested ? INDENT_OPTION : GUIDE_RESULT + BRANCH + 6;
    }

    /** Whether settings follow this feature's row, also while they are closing. */
    private boolean leads(String key) {
        for (int i = 0; i + 1 < items.size(); i++) {
            if (items.get(i).key().equals(key)) {
                Item next = items.get(i + 1);
                return next instanceof OptionItem || next instanceof OptionPair || next instanceof MoreItem;
            }
        }
        return false;
    }

    /** The well of a block behind one row of settings; the {@code last} one closes the block. */
    private static void well(DrawList out, Theme theme, float x, float y, float right, float h, boolean last) {
        int line = theme.color(Surfaces.blocky(theme) ? ThemeTokens.PIXEL_OUTLINE : ThemeTokens.BORDER);
        float foot = last ? 1 : 0;
        out.fillRect(x + 1, y, right - x - 2, h - foot, 0, Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), 150));
        out.fillRect(x, y, 1, h, 0, line);
        out.fillRect(right - 1, y, 1, h, 0, line);
        if (last) {
            out.fillRect(x + 1, y + h - 1, right - x - 2, 1, 0, line);
        } else {
            out.fillRect(x + 4, y + h - 1, right - x - 8, 1, 0, Colors.withAlpha(theme.color(ThemeTokens.TEXT), 16));
        }
    }

    /**
     * A row's height: its name, and its description on one line or on two when one has no room for it.
     *
     * @param labelAt where the name starts in the row, and {@code inset} how far its control ends before the row does
     */
    private float rowHeight(SettingsCatalog.Row row, boolean featureRow, float labelAt, float inset, float width) {
        if (row.description().isEmpty()) {
            return twoLine(row) ? FEATURE_STEP : ROW_STEP + 2;
        }
        UiContext ctx = sheet.context;
        if (ctx == null || width <= 0) {
            return FEATURE_STEP;
        }
        String key = row.setting().id().value() + " " + labelAt + " " + width;
        boolean second = secondLines.computeIfAbsent(key, k -> {
            float control = featureRow ? new Toggle("", false, v -> { }, true).measure(ctx, Constraints.UNBOUNDED).width()
                    : fitted(ctx, row, makeControl(row.setting(), row.label()), labelAt, inset, width).size().width();
            return ctx.measurer().width(row.description(), TextStyle.CAPTION) > lineRoom(width - inset - control, labelAt);
        });
        return second ? FEATURE_STEP + LINE_STEP : FEATURE_STEP;
    }

    /** How wide a description may be beside a control that starts at {@code controlAt}. */
    private static float lineRoom(float controlAt, float labelAt) {
        return controlAt - 20 - labelAt;
    }

    private record Fitted(Component control, Size size) {
    }

    /**
     * A setting's control at the size its row has for it: the name keeps its room first. A choice whose
     * names would run into each other in that room becomes a list that opens.
     */
    private Fitted fitted(UiContext ctx, SettingsCatalog.Row row, Component control, float labelAt, float inset,
            float width) {
        float name = ctx.measurer().width(row.label(), TextStyle.BODY);
        // 28: the reset mark and the air on both of its sides.
        float free = width - inset - labelAt - name - 28;
        float room = Math.max(Math.min(MIN_CONTROL, width * 0.55f), Math.min(width * 0.55f, free));
        Component fits = control instanceof Segmented strip && strip.least(ctx) > room ? dropdown(row.setting(), row.label())
                : control;
        // Without a line under a short name, a long choice may use the space beside it.
        if (fits instanceof Dropdown && row.description().isEmpty()) {
            room = Math.max(room, free);
        }
        return new Fitted(fits, fits.measure(ctx, Constraints.loose(room, ROW_HEIGHT)));
    }

    /** Whether a line stands under the name: what it does, or why it counts for nothing now. */
    private boolean twoLine(SettingsCatalog.Row row) {
        return !row.description().isEmpty() || row.kind() == SettingsCatalog.Kind.OPTION && why(row).isPresent();
    }

    /** "Needs Play a sound": why a setting counts for nothing now, if it does. */
    private java.util.Optional<String> why(SettingsCatalog.Row row) {
        return needs.why(row, settings);
    }

    /**
     * An open feature's settings: one under the other while there are few. With more than
     * {@link #MANY_OPTIONS}, neighbouring short switches share a row, so a long list stays in view;
     * sliders, choices and texts keep the whole width.
     */
    private static void addOptions(List<Item> out, List<SettingsCatalog.Row> options, boolean many, boolean ends) {
        for (int i = 0; i < options.size(); i++) {
            SettingsCatalog.Row option = options.get(i);
            if (many && i + 1 < options.size() && halfWide(option) && halfWide(options.get(i + 1))) {
                out.add(new OptionPair(option, options.get(++i), ends && i + 1 == options.size()));
            } else {
                out.add(new OptionItem(option, true, ends && i + 1 == options.size()));
            }
        }
    }

    private static boolean halfWide(SettingsCatalog.Row option) {
        return option.setting() != null && option.setting().defaultValue() instanceof Boolean
                && option.label().length() <= HALF_LABEL && option.description().length() <= HALF_LINE;
    }

    private float shownHeight(int index) {
        Item item = items.get(index);
        float full = fullHeight(item);
        if (anim == null) {
            return full;
        }
        float shown = Math.max(0, full * anim.factor(item.key()));
        return pixel() ? Math.round(shown) : shown;
    }

    /** Whether the look moves in whole pixels. */
    private boolean pixel() {
        return sheet.context != null && Surfaces.pixel(sheet.context.theme());
    }

    /** How a row answers the pointer, kept by its key: opening a row makes the row components again. */
    private Feel feel(String key, UiContext ctx) {
        return feels.computeIfAbsent(key, k -> new Feel(ctx.clock()));
    }

    private List<Item> build(List<SettingsCatalog.Row> shown) {
        List<Item> out = new ArrayList<>();
        if (!query.isEmpty()) {
            List<SettingsCatalog.Row> found = SettingsSearch.asksForChanges(query) ? catalog.changed(this::listed)
                    : catalog.rows(query);
            int count = (int) found.stream().filter(r -> r.kind() != SettingsCatalog.Kind.SECTION).count();
            shown.addAll(found);
            boolean aboutPresets = presets != null && SettingsSearch.asksForPresets(query);
            if (aboutPresets) {
                out.add(new PresetItem(null));
            }
            if (!found.isEmpty()) {
                out.add(new Results(count));
            }
            for (int i = 0; i < found.size(); i++) {
                SettingsCatalog.Row row = found.get(i);
                boolean last = i + 1 == found.size() || found.get(i + 1).kind() != SettingsCatalog.Kind.OPTION;
                switch (row.kind()) {
                    case SECTION -> out.add(new Section(row.label(), i == 0));
                    case FEATURE -> out.add(new FeatureItem(row, !optionsOf(row).isEmpty(), true, false));
                    case OPTION -> out.add(new OptionItem(row, false, last));
                }
            }
            if (found.isEmpty() && !aboutPresets) {
                out.add(new Empty());
            }
            return out;
        }
        out.add(new Spacer("top", 2, 0));
        if (presets != null) {
            out.add(new PresetItem(null));
        }
        for (SettingsCatalog.Area a : areas) {
            out.add(new AreaHead(a));
            if (!a.module().equals(area)) {
                continue;
            }
            if (presets != null && presets.has(a.module())) {
                out.add(new PresetItem(a));
            }
            List<List<SettingsCatalog.Row>> features = catalog.features(a.module());
            boolean anyOpenable = features.stream().anyMatch(f -> f.size() > 1);
            for (List<SettingsCatalog.Row> f : features) {
                SettingsCatalog.Row head = f.get(0);
                out.add(new FeatureItem(head, f.size() > 1, anyOpenable, true));
                shown.add(head);
                if (isOpen(head)) {
                    boolean many = f.size() - 1 > MANY_OPTIONS;
                    SettingsCatalog.Split split = SettingsCatalog.split(f.subList(1, f.size()));
                    boolean tucked = !split.more().isEmpty();
                    shown.addAll(split.main());
                    addOptions(out, split.main(), many, !tucked);
                    if (tucked) {
                        out.add(new MoreItem(head, split.more().size()));
                    }
                    if (tucked && more) {
                        shown.addAll(split.more());
                        addOptions(out, split.more(), many, true);
                    }
                    out.add(new Spacer("of:" + head.feature().id().value(), 6, 1));
                }
            }
            out.add(new Spacer("af:" + a.module(), 8, 0));
        }
        return out;
    }

    /**
     * Builds the list again. {@code animate}: rows that appear grow open and rows that go away
     * shrink on a soft spring, over the theme's {@code duration_expand}.
     */
    private void rebuild(boolean animate) {
        edits++;
        String focusKey = focusedKey();
        List<SettingsCatalog.Row> shown = new ArrayList<>();
        List<Item> next = build(shown);
        // From where every row is now, so opening another area mid-way turns around without a jump.
        List<Item> before = items;
        Anim running = anim;
        anim = null;
        UiContext ctx = sheet.context;
        float duration = ctx == null ? 0 : ctx.theme().number(ThemeTokens.DURATION_EXPAND, 0);
        List<Item> merged = animate && duration > 0 && !ctx.clock().reducedMotion() ? merge(before, next) : null;
        items = List.copyOf(next);
        if (merged != null) {
            Set<String> beforeKeys = keys(before);
            Set<String> nextKeys = keys(next);
            Set<String> openBefore = openKeys(before);
            Set<String> openAfter = openKeys(next);
            Map<String, float[]> sizes = new HashMap<>();
            Map<String, float[]> turns = new HashMap<>();
            for (Item item : merged) {
                String key = item.key();
                float from = !beforeKeys.contains(key) ? 0 : running == null ? 1 : running.factor(key);
                float to = nextKeys.contains(key) ? 1 : 0;
                if (from != to) {
                    sizes.put(key, new float[] {from, to});
                }
                float turned = running != null ? running.openness(key) : openBefore.contains(key) ? 1 : 0;
                turns.put(key, new float[] {turned, openAfter.contains(key) ? 1 : 0});
            }
            if (!sizes.isEmpty()) {
                anim = new Anim(ctx.clock().now(), duration, sizes, turns);
                items = List.copyOf(merged);
            }
        }
        rows = List.copyOf(shown);
        list.setCount(items.size());
        sheet.relayout();
        sheet.repaint();
        if (focusKey != null) {
            focusKey(focusKey);
        }
    }

    /** Keys of the open area and feature in a list, for the turning chevrons. */
    private Set<String> openKeys(List<Item> list) {
        Set<String> out = new HashSet<>();
        for (Item item : list) {
            if (item instanceof OptionItem o && o.nested()) {
                out.add("f:" + o.row().feature().id().value());
                out.add("a:" + o.row().module());
            } else if (item instanceof OptionPair p) {
                out.add("f:" + p.left().feature().id().value());
                out.add("a:" + p.left().module());
            } else if (item instanceof FeatureItem f && f.nested()) {
                out.add("a:" + f.row().module());
            }
        }
        return out;
    }

    private static Set<String> keys(List<Item> list) {
        Set<String> out = new HashSet<>();
        list.forEach(i -> out.add(i.key()));
        return out;
    }

    /**
     * Both lists in one order: rows that stay, rows that go (where they were) and rows that come
     * (where they will be). Null when the two orders disagree (a reorder, never an open or close).
     */
    private static List<Item> merge(List<Item> before, List<Item> next) {
        Set<String> nextKeys = keys(next);
        Set<String> beforeKeys = keys(before);
        List<Item> out = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < before.size() || j < next.size()) {
            if (i < before.size() && !nextKeys.contains(before.get(i).key())) {
                out.add(before.get(i++));
            } else if (j < next.size() && !beforeKeys.contains(next.get(j).key())) {
                out.add(next.get(j++));
            } else if (i < before.size() && j < next.size()) {
                if (!before.get(i).key().equals(next.get(j).key())) {
                    return null;
                }
                out.add(next.get(j));
                i++;
                j++;
            } else {
                return null;
            }
        }
        return out;
    }

    /** The open or close in progress. */
    private final class Anim {
        final double start;
        final float duration;
        /** Rows that come or go, by key: the share of their height they had and will have. */
        final Map<String, float[]> sizes;
        /** How far each heading's chevron was turned and will be. */
        final Map<String, float[]> turns;
        /** Progress on a soft spring, a little past 1 on the way; updated once per frame. */
        float eased;
        float scrollFrom = Float.NaN;
        float scrollTo = Float.NaN;

        Anim(double start, float duration, Map<String, float[]> sizes, Map<String, float[]> turns) {
            this.start = start;
            this.duration = duration;
            this.sizes = sizes;
            this.turns = turns;
        }

        private float at(float[] way, float rest) {
            return way == null ? rest : way[0] + (way[1] - way[0]) * eased;
        }

        float factor(String key) {
            return at(sizes.get(key), 1);
        }

        boolean leaving(String key) {
            float[] way = sizes.get(key);
            return way != null && way[1] == 0;
        }

        /** 0 closed to 1 open, for a heading's chevron. */
        float openness(String key) {
            return Math.max(0, Math.min(1, at(turns.get(key), 0)));
        }

        /** The list as it will be when this animation ends. */
        List<Item> settled(List<Item> current) {
            List<Item> out = new ArrayList<>();
            for (Item item : current) {
                if (!leaving(item.key())) {
                    out.add(item);
                }
            }
            return out;
        }
    }

    /** Moves the animation on; true while it runs. */
    private boolean tick(UiContext ctx) {
        if (anim == null) {
            return false;
        }
        double t = (ctx.clock().now() - anim.start) / Math.max(1, anim.duration);
        if (t >= 1 || ctx.clock().reducedMotion()) {
            Anim done = anim;
            String focusKey = focusedKey();
            anim = null;
            if (items.stream().anyMatch(item -> done.leaving(item.key()))) {
                items = List.copyOf(done.settled(items));
                list.setCount(items.size());
                if (focusKey != null) {
                    focusKey(focusKey);
                }
            } else {
                list.refreshHeights();
            }
            if (!Float.isNaN(done.scrollTo)) {
                list.scrollTo(done.scrollTo);
            }
            return false;
        }
        anim.eased = sheet.context.clock().style().unroll((float) t);
        list.refreshHeights();
        if (!Float.isNaN(anim.scrollTo)) {
            float at = anim.scrollFrom + (anim.scrollTo - anim.scrollFrom) * Easing.EASE_OUT.apply((float) t);
            list.scrollTo(pixel() ? Math.round(at) : at);
        }
        return true;
    }

    /**
     * After opening an area or a feature: when its rows will not fit under its heading, scroll so
     * the heading is at the top (smoothly while the rows grow).
     */
    private void revealOpen(String id) {
        String key = (id.equals(area) ? "a:" : "f:") + id;
        List<Item> settled = anim == null ? items : anim.settled(items);
        float top = 0;
        int at = -1;
        for (int i = 0; i < settled.size(); i++) {
            if (settled.get(i).key().equals(key)) {
                at = i;
                break;
            }
            top += fullHeight(settled.get(i));
        }
        if (at < 0) {
            return;
        }
        float bottom = top;
        for (int i = at; i < settled.size(); i++) {
            Item item = settled.get(i);
            if (i > at && (item instanceof AreaHead || key.startsWith("f:") && !(item instanceof OptionItem)
                    && !(item instanceof OptionPair) && !(item instanceof MoreItem) && !(item instanceof Spacer))) {
                break;
            }
            bottom += fullHeight(item);
        }
        float view = list.bounds().height();
        float scroll = list.scroll();
        float target;
        float under = top - (key.startsWith("a:") ? 2 : AREA_STEP); // with its area's name still in sight
        if (top < scroll) {
            target = under;
        } else if (bottom > scroll + view) {
            target = Math.min(under, bottom - view);
        } else {
            return;
        }
        target = Math.max(0, target);
        if (anim != null) {
            anim.scrollFrom = scroll;
            anim.scrollTo = target;
        } else {
            list.scrollTo(target);
        }
    }

    /** The key of the row holding the focus, or null. */
    private String focusedKey() {
        int at = focusedIndex();
        return at >= 0 && at < items.size() ? items.get(at).key() : null;
    }

    private void focusKey(String key) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key().equals(key)) {
                focusRow(i, 1);
                return;
            }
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
        if (row.focusable() && row.enabled()) {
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
            case Spacer s -> new Blank(s);
            case AreaHead a -> new AreaRow(a.area());
            case PresetItem p -> new PresetRow(p);
            case Section s -> new SectionRow(s);
            case Results r -> new ResultsRow(r.count());
            case FeatureItem f -> new SettingRow(f.row(), true, f.openable(), f.chevron(), f.nested(), false, () -> fullHeight(f));
            case OptionItem o -> new SettingRow(o.row(), false, false, false, o.nested(), o.last(), () -> fullHeight(o));
            case OptionPair p -> new PairRow(p);
            case MoreItem m -> new MoreRow(m);
            case Empty e -> new EmptyRow();
        };
    }

    // ---- changes and undo -----------------------------------------------------------------------

    /** One press of Undo: one setting, or a feature that was put back to default as a whole. */
    private record Undo(List<Setting<?>> settings, Runnable restore) {
        boolean switches() {
            return settings.stream().anyMatch(SettingsPage::isSwitch);
        }

        boolean only(Setting<?> setting) {
            return settings.equals(List.of(setting));
        }
    }

    /** What a setting was at some moment, and the way back to it. */
    private record Was(Setting<?> setting, Object old, Runnable restore) {
        boolean differs(Settings settings) {
            return !Objects.equals(settings.get(setting), old);
        }
    }

    /** Every setting on this screen as it is now. */
    private List<Was> everything() {
        List<Was> out = new ArrayList<>();
        for (SettingsCatalog.Area a : areas) {
            for (List<SettingsCatalog.Row> f : catalog.features(a.module())) {
                f.forEach(row -> out.add(new Was(row.setting(), settings.get(row.setting()), undoOf(row.setting()).restore())));
            }
        }
        return out;
    }

    private static boolean isSwitch(Setting<?> setting) {
        String id = setting.id().value();
        return id.endsWith(".enabled") || id.startsWith("preset.");
    }

    /** Undo puts back what was stored, not what a remote switch-off showed in its place. */
    private <T> Undo undoOf(Setting<T> setting) {
        T old = settings.get(setting);
        return new Undo(List.of(setting), switch (settings) {
            case SettingsStore store -> store.remember(setting);
            case CardSwitches cards -> cards.remember(setting);
            default -> () -> settings.set(setting, old);
        });
    }

    private boolean isChanged(Setting<?> setting) {
        return !Objects.equals(settings.get(setting), settings.presetValue(setting));
    }

    /** What the reset mark on a feature puts back: its switch and settings, but no text of the player's. */
    private List<Setting<?>> changedIn(SettingsCatalog.Row featureRow, List<SettingsCatalog.Row> options) {
        List<Setting<?>> out = new ArrayList<>();
        if (isChanged(featureRow.setting())) {
            out.add(featureRow.setting());
        }
        for (SettingsCatalog.Row option : options) {
            if (!SettingText.ownWords(option.setting()) && !isList.test(option.setting().id().value())
                    && isChanged(option.setting())) {
                out.add(option.setting());
            }
        }
        return out;
    }

    private int changedIn(String module) {
        return catalog.features(module).stream().mapToInt(f -> changedIn(f.getFirst(), f.subList(1, f.size())).size()).sum();
    }

    /** The areas a preset is for: this one, or all that have some. */
    private List<String> presetAreas(SettingsCatalog.Area one) {
        return one != null ? List.of(one.module())
                : areas.stream().map(SettingsCatalog.Area::module).filter(presets::has).toList();
    }

    /** Takes another preset. What the player changed stays on top of it. */
    private void pick(SettingsCatalog.Area one, String level) {
        Setting<String> choice = one == null ? Presets.GLOBAL : presets.areaSetting(one.module());
        if (undo.isEmpty() || !undo.peek().only(choice)) {
            undo.push(undoOf(choice));
        }
        if (one == null) {
            presets.pick(level);
        } else {
            presets.pick(one.module(), level);
        }
        featuresChanged.run();
        rebuild(false);
    }

    /** One setting can write others (a look sets the whole style): those end as they were too. */
    private void putBack(List<Was> parts) {
        List<Was> now = everything();
        parts.forEach(w -> w.restore().run());
        Set<Setting<?>> back = new HashSet<>();
        parts.forEach(w -> back.add(w.setting()));
        now.stream().filter(w -> !back.contains(w.setting()) && w.differs(settings)).forEach(w -> w.restore().run());
        parts.stream().filter(w -> w.differs(settings)).forEach(w -> w.restore().run());
    }

    private void resetAll(List<Setting<?>> changed) {
        List<Was> before = everything();
        changed.forEach(settings::reset);
        // A switch held off from outside shows the same before and after, so what was reset always counts.
        List<Was> parts = before.stream().filter(w -> changed.contains(w.setting()) || w.differs(settings)).toList();
        Undo step = new Undo(parts.stream().<Setting<?>>map(Was::setting).toList(), () -> putBack(parts));
        undo.push(step);
        if (step.switches()) {
            featuresChanged.run();
        }
        rebuild(false);
    }

    private boolean anyChanged() {
        return areas.stream().anyMatch(a -> catalog.features(a.module()).stream().flatMap(List::stream).anyMatch(this::listed));
    }

    /** Whether the row belongs in the list of changes. */
    private boolean listed(SettingsCatalog.Row row) {
        return !SettingText.kept(row.setting()) && isChanged(row.setting());
    }

    private <T> void change(Setting<T> setting, T value) {
        T old = settings.get(setting);
        if (Objects.equals(old, value)) {
            return;
        }
        if (undo.isEmpty() || !undo.peek().only(setting)) {
            undo.push(undoOf(setting));
        }
        Map<String, Float> before = optionHeights();
        settings.set(setting, value);
        edits++;
        afterValueChange(setting);
        resize(before);
        sheet.relayout(); // Undo appears with the first change
        sheet.repaint();
    }

    /** How tall the settings in the list are now, by key. */
    private Map<String, Float> optionHeights() {
        Map<String, Float> out = new HashMap<>();
        for (Item item : items) {
            if (item instanceof OptionItem || item instanceof OptionPair) {
                out.put(item.key(), fullHeight(item));
            }
        }
        return out;
    }

    /** Settings that began or ceased to need another one gain or lose a line: their rows grow or shrink to it. */
    private void resize(Map<String, Float> before) {
        Map<String, float[]> sizes = new HashMap<>();
        for (Item item : items) {
            Float old = before.get(item.key());
            if (old != null && old != fullHeight(item)) {
                sizes.put(item.key(), new float[] {old / fullHeight(item), 1});
            }
        }
        if (sizes.isEmpty()) {
            return;
        }
        UiContext ctx = sheet.context;
        float duration = ctx == null ? 0 : ctx.theme().number(ThemeTokens.DURATION_EXPAND, 0);
        if (anim == null && duration > 0 && !ctx.clock().reducedMotion()) {
            Map<String, float[]> turns = new HashMap<>();
            openKeys(items).forEach(key -> turns.put(key, new float[] {1, 1}));
            anim = new Anim(ctx.clock().now(), duration, sizes, turns);
        }
        list.refreshHeights();
    }

    private <T> void reset(Setting<T> setting) {
        if (!isChanged(setting)) {
            return;
        }
        undo.push(undoOf(setting));
        settings.reset(setting);
        afterValueChange(setting);
        rebuild(false);
    }

    private void afterValueChange(Setting<?> setting) {
        if (isSwitch(setting)) {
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
        String id = setting.id().value();
        if (isList.test(id)) {
            return new Button("Edit", () -> openList.accept(id));
        }
        return switch (setting.kind()) {
            case TOGGLE -> {
                Setting<Boolean> s = (Setting<Boolean>) setting;
                yield new Toggle(label, settings.get(s), v -> change(s, v), true);
            }
            case WHOLE_NUMBER -> {
                Setting<Long> s = (Setting<Long>) setting;
                if (!SettingText.typed(s)) {
                    yield new Slider(label, s.min(), s.max(), 1, settings.get(s), v -> change(s, Math.round(v)))
                            .showValue();
                }
                yield new NumberField(label, s).number();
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
                yield dropdown(s, label);
            }
            case TEXT -> {
                Setting<String> s = (Setting<String>) setting;
                yield field(label, settings.get(s), MAX_TEXT, c -> c >= ' ', v -> change(s, v));
            }
            case COLOR -> {
                Setting<String> s = (Setting<String>) setting;
                yield new ColorField(label, settings.get(s), settings.presetValue(s), v -> change(s, v));
            }
        };
    }

    @SuppressWarnings("unchecked")
    private Dropdown dropdown(Setting<?> setting, String label) {
        Setting<String> s = (Setting<String>) setting;
        return new Dropdown(label, s.choices(), v -> catalog.choiceName(s, v), settings.get(s), v -> change(s, v));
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

    /** A number that is typed. While it does not fit, the old value stays and the row says what fits. */
    private final class NumberField extends TextField {
        private final String name;
        private final Setting<Long> setting;

        NumberField(String name, Setting<Long> setting) {
            super("", new TextEditState(20, c -> c == '-' || c >= '0' && c <= '9'), text -> parsed(setting, text)
                    .ifPresent(v -> change(setting, v)));
            this.name = name;
            this.setting = setting;
            state().setText(String.valueOf(settings.get(setting)));
        }

        boolean fits() {
            return parsed(setting, state().text()).isPresent();
        }

        @Override
        public String label() {
            return name;
        }

        /** Left with a number that does not fit: show the one that counts. */
        @Override
        protected void onBlur() {
            if (!fits()) {
                state().setText(String.valueOf(settings.get(setting)));
                repaint();
            }
        }
    }

    private static java.util.Optional<Long> parsed(Setting<Long> setting, String text) {
        try {
            return setting.validate(Long.parseLong(text));
        } catch (NumberFormatException e) {
            return java.util.Optional.empty();
        }
    }

    /** How much of its time part {@code index} of the opening screen has had, 0 to 1. */
    private float arrived(UiContext ctx, int index) {
        double now = ctx.clock().now();
        if (Double.isNaN(openedAt)) {
            openedAt = now;
        }
        return ctx.clock().reducedMotion() ? 1 : ctx.clock().style().part(now - openedAt, index);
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

    /** Text on one line, or on two broken at a space; what still does not fit is cut. */
    static List<String> wrap(UiContext ctx, String text, TextStyle style, float width) {
        var m = ctx.measurer();
        if (m.width(text, style) <= width) {
            return List.of(text);
        }
        int at = -1;
        for (int i = text.indexOf(' '); i > 0; i = text.indexOf(' ', i + 1)) {
            if (m.width(text.substring(0, i), style) > width) {
                break;
            }
            at = i;
        }
        return at < 0 ? List.of(fit(ctx, text, style, width))
                : List.of(text.substring(0, at), fit(ctx, text.substring(at + 1), style, width));
    }

    /**
     * Draws a label with the parts that match the search on a soft accent mark, without changing any
     * width (9.12: highlight matches without resizing the text).
     */
    private void drawLabel(DrawList out, UiContext ctx, String text, float x, float y, TextStyle style, int color) {
        if (query.isEmpty()) {
            out.text(text, x, y, style, color, TextShadow.NONE);
            return;
        }
        boolean[] hit = new boolean[text.length()];
        String folded = text.toLowerCase(Locale.ROOT);
        for (String word : SettingsSearch.telling(query)) {
            int at = folded.indexOf(word);
            while (at >= 0) {
                // One or two letters only count at the start of a word.
                boolean start = at == 0 || !Character.isLetterOrDigit(folded.charAt(at - 1));
                for (int i = at; (start || word.length() > 2) && i < at + word.length() && i < hit.length; i++) {
                    hit[i] = true;
                }
                at = folded.indexOf(word, at + word.length());
            }
        }
        int lit = ctx.theme().color(ThemeTokens.TEXT);
        int mark = Colors.withAlpha(ctx.theme().color(ThemeTokens.ACCENT), 0x70);
        var m = ctx.measurer();
        int start = 0;
        while (start < text.length()) {
            int end = start;
            while (end < text.length() && hit[end] == hit[start]) {
                end++;
            }
            String part = text.substring(start, end);
            float px = x + m.width(text.substring(0, start), style);
            if (hit[start]) {
                // A letter's width holds the air after it, so the mark ends where the next letter starts.
                out.fillRect(px - 1, y - 1, m.width(part, style) + 1, style.size() + 2, 0, mark);
            }
            out.text(part, px, y, style, hit[start] ? lit : color, TextShadow.NONE);
            start = end;
        }
    }

    static float textY(UiContext ctx, float top, float height, TextStyle style) {
        return Math.round(top + (height - ctx.measurer().lineHeight(style)) / 2);
    }

    /**
     * A disclosure chevron at {@code (cx, cy)}: "›" closed, "⌄" open, turning in between in the
     * smooth look; the pixel look snaps to the game-like 1 px mark.
     */
    private static void chevron(DrawList out, Theme theme, float cx, float cy, float openness, int argb) {
        if (Surfaces.pixel(theme) || openness <= 0 || openness >= 1) {
            boolean down = openness >= 0.5f;
            Marks.chevron(out, Math.round(cx - (down ? 2.5f : 1.5f)), Math.round(cy - (down ? 1.5f : 2.5f)), down, argb);
            return;
        }
        double angle = openness * Math.PI / 2;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        // The "›" arms from the tip (1.5, 0) to (-1.5, -3) and (-1.5, 3), turned about the centre.
        for (int arm = -1; arm <= 1; arm += 2) {
            for (float s = 0; s <= 1.001f; s += 0.25f) {
                float x = 1.5f - 3 * s;
                float y = 3 * s * arm;
                float rx = x * cos - y * sin;
                float ry = x * sin + y * cos;
                out.fillRect(cx + rx - 0.5f, cy + ry - 0.5f, 1, 1, 0, argb);
            }
        }
    }

    /**
     * A feature with three of its settings under it, as {@link #ROWS} joins them: for the setup tour, {@code w} wide at
     * 0, 0. Returns its height.
     */
    public static float rowsSample(DrawList out, UiContext ctx, boolean block, float w) {
        Theme theme = ctx.theme();
        float top = 0;
        Surfaces.control(out, theme, Surfaces.Kind.RAISED, 1, 1, w - 2, FEATURE_STEP - 3, 1, 0,
                theme.color(ThemeTokens.SURFACE_RAISED));
        out.text("Event timers", 8, 5, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        out.text("Counts down to what comes next", 8, 16, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        sampleSwitch(out, ctx, w - 6, 6, true);
        top += FEATURE_STEP;
        String[] names = {"Warn me before", "Play a sound", "Hide in a dungeon"};
        float label = block ? BLOCK_OPTION - BLOCK_AT : GUIDE_RESULT + BRANCH + 6;
        for (int i = 0; i < names.length; i++) {
            boolean last = i == names.length - 1;
            if (block) {
                float from = i == 0 ? top - 2 : top;
                well(out, theme, 0, from, w, top + ROW_STEP - from, last);
            } else {
                float across = Math.round(top + ROW_STEP / 2);
                guide(out, theme, GUIDE_RESULT, top, last ? across + 1 - top : ROW_STEP);
                out.fillRect(GUIDE_RESULT + 1, across, BRANCH, 1, 0,
                        Colors.withAlpha(theme.color(ThemeTokens.ACCENT), Surfaces.pixel(theme) ? 110 : 70));
            }
            out.text(names[i], label, top + 5, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            sampleSwitch(out, ctx, w - 6, top + 1, i < 2);
            top += ROW_STEP;
        }
        return top;
    }

    private static void sampleSwitch(DrawList out, UiContext ctx, float right, float y, boolean on) {
        Toggle toggle = new Toggle("", on, ignored -> { }, true);
        Size size = toggle.measure(ctx, Constraints.UNBOUNDED);
        toggle.setBounds(new Rect(right - size.width(), y, size.width(), size.height()), ctx);
        toggle.paint(out, ctx);
    }

    /** The tree's vertical guide line through a row (1 px, the accent faintly). */
    private static void guide(DrawList out, Theme theme, float x, float y, float h) {
        int accent = theme.color(ThemeTokens.ACCENT);
        out.fillRect(x, y, 1, h, 0, Colors.withAlpha(accent, Surfaces.pixel(theme) ? 110 : 70));
    }

    // ---- the sheet ------------------------------------------------------------------------------

    /** The whole screen: the sheet with the search bar, the list and the preview. */
    private final class Sheet extends Component {
        Rect sheetRect = Rect.EMPTY;
        Rect previewRect;
        boolean narrow;
        boolean wide;
        boolean tabbed;
        UiContext context;
        private final List<Component> kids = new ArrayList<>();

        Sheet() {
            kids.add(adopt(search));
            kids.add(adopt(tabs));
            kids.add(adopt(list));
            kids.add(adopt(studioButton));
            kids.add(adopt(keysButton));
            kids.add(adopt(soundsButton));
            kids.add(adopt(hudButton));
            kids.add(adopt(tourButton));
            kids.add(adopt(marksButton));
            kids.add(adopt(recentButton));
            kids.add(adopt(changedButton));
            kids.add(adopt(undoButton));
            kids.add(adopt(close));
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
            if (c == tabs) {
                return tabbed;
            }
            if (c == undoButton) {
                return canUndo();
            }
            if (c == tourButton) {
                return showsTour();
            }
            if (c == soundsButton) {
                return showsSounds();
            }
            if (c == keysButton) {
                return showsKeys();
            }
            if (c == studioButton) {
                return showsStudio();
            }
            if (c == hudButton) {
                return showsHud();
            }
            if (c == changedButton) {
                return showsChanged();
            }
            if (c == marksButton) {
                return showsMarks();
            }
            if (c == recentButton) {
                return showsRecent();
            }
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
        }

        @Override
        protected void arrange(UiContext ctx) {
            context = ctx;
            Rect v = bounds();
            narrow = v.width() < NARROW;
            wide = v.width() >= WIDE && v.height() >= 300;
            float margin = narrow ? 8 : 16;
            float w = Math.max(0, Math.min(wide ? WIDE_W : SHEET_W, v.width() - 2 * margin));
            float h = Math.max(0, Math.min(wide ? WIDE_H : SHEET_H, v.height() - 12));
            float x = Math.round(v.x() + (v.width() - w) / 2);
            float y = Math.round(v.y() + (v.height() - h) / 2);
            sheetRect = new Rect(x, y, w, h);
            tabbed = h >= TABS_FROM && areas.size() > 1;
            frame.place(sheetRect, tabbed ? tabs : null, true, ctx);
            frame.bar("Settings", features == 0 ? "" : Integer.toString(features), search, List.of(), ctx);
            int open = -1;
            for (int i = 0; i < areas.size() && query.isEmpty(); i++) {
                if (areas.get(i).module().equals(area)) {
                    open = i;
                }
            }
            tabs.show(open);
            List<QuietButton> usual = new ArrayList<>();
            for (QuietButton button : List.of(studioButton, keysButton, soundsButton, hudButton, tourButton, marksButton, recentButton,
                    changedButton)) {
                if (visible(button)) {
                    usual.add(button);
                }
            }
            frame.foot(usual, canUndo() ? undoButton : null, null, ctx);
            float contentX = x + PAD;
            float contentRight = x + w - PAD;
            float listTop = y + SheetFrame.BAR + (tabbed ? SheetFrame.TABS : 0) + 1;
            previewRect = null;
            // No card to show, no window: an empty window would be the largest shape on screen
            // (density first), so the content keeps the width instead.
            if (wide && contentRight - contentX - PREVIEW_W - PAD >= MIN_CONTENT && previewWidget() != null) {
                float px = contentRight - PREVIEW_W;
                contentRight = px - PAD;
                previewRect = new Rect(px, listTop + 2, PREVIEW_W, 0); // height below
            }
            float contentW = Math.max(0, contentRight - contentX);
            float listBottom = frame.foot().y();
            if (contentW != linesWidth || ctx.theme() != linesTheme) {
                linesWidth = contentW;
                linesTheme = ctx.theme();
                secondLines.clear();
                list.refreshHeights();
            }
            // The list reaches GUTTER past the content edge; the scrollbar lives there, clear of the
            // controls at the rows' right edge.
            list.setBounds(new Rect(contentX, listTop, contentW + GUTTER, Math.max(0, listBottom - listTop)), ctx);
            if (previewRect != null) {
                previewRect = new Rect(previewRect.x(), previewRect.y(), PREVIEW_W,
                        Math.max(0, listBottom - 6 - previewRect.y()));
            }
            if (pendingReveal != null && list.bounds().height() > 0) {
                String id = pendingReveal;
                pendingReveal = null;
                revealOpen(id);
            }
        }

        /**
         * The foot keeps the same four buttons whatever is open or searched. Only a window too small for all of
         * them shows each where it belongs: the tour with Appearance, the others with
         * Everyday or a search for them.
         */
        private boolean showsAll() {
            if (context == null) {
                return true;
            }
            return footRoom() - width(soundsButton, keysButton, studioButton, tourButton) >= 0;
        }

        /** What the buttons share, the gap after the last one included. */
        private float footRoom() {
            float margin = bounds().width() < NARROW ? 8 : 16;
            return Math.min(SHEET_W, bounds().width() - 2 * margin) - 2 * PAD + 5;
        }

        private float width(QuietButton... buttons) {
            float sum = 0;
            for (QuietButton button : buttons) {
                sum += SheetFrame.footWidth(button, context);
            }
            return sum;
        }

        /**
         * "HUD editor" and "Changed" join the foot only for the plain list of areas and a search for the HUD. Where
         * all of them do not fit, the tour makes way, then the studio; every area still has both.
         */
        private boolean makesWay(QuietButton button) {
            boolean hud = showsHud();
            boolean changed = showsChanged();
            // Beside the list of areas it only takes the room that is left. Who searches for it gets it.
            boolean said = !query.isEmpty() && showsRecent();
            if (context == null || !hud && !changed && !said) {
                return false;
            }
            float left = footRoom() - width(soundsButton, keysButton, studioButton)
                    - (hud ? width(hudButton) : 0) - (changed ? width(changedButton) : 0)
                    - (said ? width(recentButton) : 0) - undoRoom();
            return left < (button == tourButton ? width(tourButton) : 0);
        }

        private float undoRoom() {
            return canUndo() ? Math.max(53, width(undoButton)) : 0;
        }

        private boolean belongs(String... words) {
            String asked = query.toLowerCase(java.util.Locale.ROOT);
            return query.isEmpty() ? "everyday".equals(area) : java.util.Arrays.stream(words).anyMatch(asked::contains);
        }

        private boolean showsTour() {
            return tour != null && (showsAll() && !makesWay(tourButton) || "appearance".equals(area) && query.isEmpty());
        }

        private boolean showsSounds() {
            return sounds != null && (showsAll() || belongs("sound"));
        }

        private boolean showsKeys() {
            return keys != null && (showsAll() || belongs("key"));
        }

        private boolean showsStudio() {
            return studio != null && (showsAll() && !makesWay(studioButton) || belongs("widget", "rule"));
        }

        private boolean showsHud() {
            return hudEditor != null && (query.isEmpty() ? area == null
                    : SettingsSearch.split(query).stream().anyMatch(MOVES_CARDS::contains));
        }

        /** Beside World it takes the room that is left. Who searches for it gets it. */
        private boolean showsMarks() {
            if (marks == null || context == null) {
                return false;
            }
            if (!query.isEmpty()) {
                return SettingsSearch.split(query).stream().anyMatch(MARK_WORDS::contains);
            }
            float left = footRoom() - width(marksButton) - undoRoom();
            for (QuietButton button : List.of(soundsButton, keysButton, studioButton, tourButton)) {
                if (visible(button)) {
                    left -= width(button);
                }
            }
            return "world".equals(area) && left >= 0;
        }

        /** Beside "Changed" where all the others leave room for it, and in any window for a search for alerts. */
        private boolean showsRecent() {
            if (recent == null) {
                return false;
            }
            if (!query.isEmpty()) {
                return SettingsSearch.split(query).stream().anyMatch(PAST_ALERTS::contains);
            }
            if (area != null || context == null) {
                return false;
            }
            float left = footRoom() - width(recentButton) - undoRoom();
            for (QuietButton button : List.of(soundsButton, keysButton, studioButton, hudButton, tourButton, changedButton)) {
                if (visible(button)) {
                    left -= width(button);
                }
            }
            return left >= 0;
        }

        private boolean showsChanged() {
            return query.isEmpty() && area == null && anyChanged();
        }

        /** What the hovered setting (else the focused one) says about itself; nothing for a feature. */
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
            SettingRow row = rowOf(c);
            return row == null ? null : row.description();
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
                // Into the open area's first feature when one is open, else the first area.
                int start = 0;
                for (int i = 0; i < items.size() && query.isEmpty() && area != null; i++) {
                    if (items.get(i) instanceof AreaHead h && h.area().module().equals(area)) {
                        start = i + 1;
                        break;
                    }
                }
                return focusRow(start, 1);
            }
            int at = focusedIndex();
            if (at >= 0 && (event.key() == Key.LEFT || event.key() == Key.RIGHT)) {
                return disclose(items.get(at), event.key() == Key.RIGHT);
            }
            if (event.key() == Key.UP || event.key() == Key.DOWN) {
                if (at >= 0) {
                    int dir = event.key() == Key.DOWN ? 1 : -1;
                    focusRow(at + dir, dir);
                    return true;
                }
            }
            return false;
        }

        /** Right opens the focused area or feature, Left closes it (or goes up to its area). */
        private boolean disclose(Item item, boolean openIt) {
            switch (item) {
                case AreaHead h -> {
                    String m = h.area().module();
                    if (openIt != m.equals(area)) {
                        toggleArea(m);
                    }
                    return true;
                }
                case FeatureItem f when f.nested() -> {
                    if (openIt && f.openable() && !isOpen(f.row())) {
                        openFeature(f.row().feature().id().value());
                    } else if (!openIt) {
                        if (isOpen(f.row())) {
                            closeFeature();
                        } else {
                            String m = f.row().module();
                            toggleArea(m);
                            focusKey("a:" + m);
                        }
                    }
                    return true;
                }
                case MoreItem m -> {
                    if (openIt != more) {
                        toggleMore();
                    } else if (!openIt) {
                        closeFeature();
                        focusKey("f:" + m.owner().feature().id().value());
                    }
                    return true;
                }
                case OptionPair p when !openIt -> {
                    String id = p.left().feature().id().value();
                    closeFeature();
                    focusKey("f:" + id);
                    return true;
                }
                case OptionItem o when o.nested() && !openIt -> {
                    String id = o.row().feature().id().value();
                    closeFeature();
                    focusKey("f:" + id);
                    return true;
                }
                default -> {
                    return false;
                }
            }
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
            context = ctx;
            if (tick(ctx)) {
                repaint();
            }
            Theme theme = ctx.theme();
            Rect s = sheetRect;
            if (s.width() <= 0 || s.height() <= 0) {
                return;
            }
            // The sheet comes into place as it opens, the way the player picked; its rows follow one after the other.
            float arrived = arrived(ctx, 0);
            boolean moved = arrived < 1;
            MotionStyle style = ctx.clock().style();
            if (moved) {
                entrance.open(out, style, arrived, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, s, Surfaces.pixel(theme));
                out.fade(entrance.solid());
            }
            double now = ctx.clock().now();
            double whole = style.ms(Motion.OPEN_MS);
            if (now - openedAt < whole || now - listAt < whole) {
                repaint();
            }
            Rect v = bounds();
            if (previewRect == null) {
                Surfaces.spotlit(out, theme, s, theme.color(ThemeTokens.SURFACE));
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
                        Surfaces.spotlit(out, theme, s, theme.color(ThemeTokens.SURFACE));
                        out.popClip();
                    }
                }
                preview(out, ctx, p);
            }
            frame.paintBands(out, ctx);
            for (Component c : children()) {
                c.paint(out, ctx);
            }
            SettingRow read = read();
            if (read != null) {
                read.paintWhole(out, ctx, s.bottom());
            }
            if (moved) {
                entrance.end(out, theme);
                out.fade(1);
            }
        }

        /** The row under the pointer, else the one the keyboard is on. */
        private SettingRow read() {
            UiRoot root = uiRoot();
            if (root == null || root.popup() != null) {
                return null;
            }
            SettingRow hovered = rowOf(root.hovered());
            return hovered != null || !root.focusVisible() ? hovered : rowOf(root.focused());
        }

        private static SettingRow rowOf(Component c) {
            for (Component at = c; at != null; at = at.parent()) {
                if (at instanceof SettingRow row) {
                    return row;
                }
            }
            return null;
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
            out.fillGradient(p.x(), p.y(), p.width(), p.height(), 0, top, Colors.mix(top, end, 0.5f), 0.5f, end);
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
     * the first card of the open area, else for Appearance the first card of any area.
     */
    private Id previewWidget() {
        if (previews == null || area == null || !query.isEmpty()) {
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
        } else {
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
        String module = area + ".";
        for (Id w : widgets) {
            String link = previews.settingsLink(w).value();
            if (link.startsWith(module) || w.value().startsWith(module)) {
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

    // ---- buttons --------------------------------------------------------------------------------

    /** A small blocky button (Undo, Clear, Tour). */
    private static final class QuietButton extends Component {
        private final String text;
        private final Runnable action;
        private Feel feel;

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
            return new Size(c.clampWidth((float) Math.ceil(ctx.measurer().width(text, TextStyle.BODY)) + 14),
                    c.clampHeight(18));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            if (feel != null) {
                feel.press();
            }
            action.run();
            return true;
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            if (feel != null) {
                feel.release();
            }
            repaint();
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                if (feel != null) {
                    feel.tap();
                }
                action.run();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            if (feel == null) {
                feel = new Feel(ctx.clock());
            }
            if (feel.update(isHovered())) {
                repaint();
            }
            int flat = Colors.mix(theme.color(ThemeTokens.SURFACE_SELECTED), theme.color(ThemeTokens.SURFACE_HOVER),
                    feel.light());
            float top = Surfaces.control(out, theme, Surfaces.Kind.HOVER, b.x(), b.y(), b.width(), b.height(),
                    Surfaces.BUTTON_DEPTH, feel.offset(Surfaces.pixel(theme)), flat);
            float tw = ctx.measurer().width(text, TextStyle.BODY);
            out.text(text, Math.round(b.x() + (b.width() - tw) / 2),
                    textY(ctx, top, b.height() - Surfaces.BUTTON_DEPTH, TextStyle.BODY), TextStyle.BODY,
                    theme.color(isHovered() || isFocused() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                    TextShadow.NONE);
            if (focusVisible()) {
                Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), 0);
            }
        }
    }

    // ---- rows -----------------------------------------------------------------------------------

    /**
     * Paints a row's content clipped to the row, so a growing row unrolls from under the one above,
     * and lets the rows arrive one after the other when the list is new.
     */
    private abstract class ClippedRow extends Component {
        /** The row's full height; while it grows, its bounds are shorter. */
        abstract float full();

        /** The top the row's content is laid out from: a growing row shows its name first. */
        float top() {
            return bounds().y();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(full()));
        }

        /** How much of its time this row has had after the screen opened or the list changed, 0 to 1. */
        private float arrivedRow(UiContext ctx) {
            if (ctx.clock().reducedMotion()) {
                return 1;
            }
            // Its place on the sheet, whatever the list's scroll.
            int place = Math.max(0, (int) ((bounds().y() - list.bounds().y()) / AREA_STEP));
            float share = arrived(ctx, 1 + place);
            return Double.isNaN(listAt) ? share : Math.min(share, ctx.clock().style().part(ctx.clock().now() - listAt, place));
        }

        @Override
        public final void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            if (b.height() <= 0) {
                return;
            }
            float shown = Math.min(1, b.height() / full());
            boolean clip = shown < 0.999f;
            float share = arrivedRow(ctx);
            float before = out.fade(1);
            rowEntrance.part(out, ctx.clock().style(), share, Motion.SLIDE_PART, -1, b, Surfaces.pixel(ctx.theme()));
            out.fade(before * rowEntrance.solid() * shown);
            if (clip) {
                out.pushClip(b.x() - 2, b.y(), b.width() + 4, b.height());
            }
            paintRow(out, ctx);
            if (clip) {
                out.popClip();
            }
            rowEntrance.end(out, ctx.theme());
            out.fade(before);
        }

        abstract void paintRow(DrawList out, UiContext ctx);
    }

    /** Air between groups; inside an open area the area's guide line runs through it. */
    private final class Blank extends ClippedRow {
        private final Spacer model;

        Blank(Spacer model) {
            this.model = model;
        }

        @Override
        float full() {
            return model.height();
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            if (model.guides() > 0) {
                Rect b = bounds();
                guide(out, ctx.theme(), b.x() + GUIDE_AREA, b.y(), b.height());
            }
        }
    }

    /**
     * Level 1: an area's heading (round 7). The chevron, the area's name in Medium and how many of
     * its features are on, on a blocky bar (round 8); the open area's name in {@code text} with
     * the turned chevron in the accent.
     */
    private final class AreaRow extends ClippedRow {
        private final SettingsCatalog.Area model;

        AreaRow(SettingsCatalog.Area model) {
            this.model = model;
        }

        private boolean open() {
            return model.module().equals(area) && query.isEmpty();
        }

        @Override
        float full() {
            return AREA_STEP;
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
            return open() ? "expanded" : "collapsed";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            feel("a:" + model.module(), sheet.context).press();
            toggleArea(model.module());
            return true;
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            feel("a:" + model.module(), sheet.context).release();
            sheet.repaint();
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                toggleArea(model.module());
                return true;
            }
            return false;
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            // 1 px clear of the rows around it, so its outline and its rise have their room.
            float barTop = top() + 1;
            float h = AREA_STEP - 4;
            boolean open = open();
            boolean hot = isHovered();
            float openness = anim == null ? (open ? 1 : 0) : anim.openness("a:" + model.module());
            Feel feel = feel("a:" + model.module(), ctx);
            if (feel.update(hot)) {
                repaint();
            }
            // Round 8: every area is a blocky bar, like the open one Marc picked; closed ones are a
            // step quieter. It rises under the pointer and sinks when pressed.
            int rest = Colors.mix(theme.color(ThemeTokens.SURFACE_RAISED), theme.color(ThemeTokens.SURFACE_SELECTED),
                    openness * 0.6f);
            int flat = Colors.mix(rest, theme.color(ThemeTokens.SURFACE_HOVER), feel.light());
            float top = Surfaces.control(out, theme, Surfaces.Kind.RAISED, b.x(), barTop, b.width(), h + 1, 1,
                    feel.offset(Surfaces.pixel(theme)), flat);
            int chevronColor = theme.color(open ? ThemeTokens.ACCENT_TEXT
                    : hot ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED);
            chevron(out, theme, b.x() + GUIDE_AREA + 0.5f, top + h / 2, openness, chevronColor);
            float nameX = b.x() + INDENT_FEATURE;
            out.text(fit(ctx, model.label(), TextStyle.MEDIUM, b.right() - 6 - nameX), nameX,
                    textY(ctx, top, h, TextStyle.MEDIUM), TextStyle.MEDIUM,
                    theme.color(open || hot ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            if (focusVisible()) {
                Marks.focusRingInside(out, theme, b.x(), top, b.width(), h, theme.number(ThemeTokens.RADIUS, 3));
            }
        }
    }

    /** The choice of a preset, over the areas or first in an open one. */
    private final class PresetRow extends ClippedRow {
        private final PresetItem model;
        private final PresetPicker picker;
        private int counted = -1;
        private int count;

        PresetRow(PresetItem model) {
            this.model = model;
            SettingsCatalog.Area one = model.area();
            String line = one == null ? "How much the mod shows"
                    : presets.apart(one.module()) ? "Only this area"
                    : "Same as everywhere";
            picker = adopt(new PresetPicker(one == null ? "" : one.label(), one == null ? Presets.LEVELS : Presets.AREA_LEVELS,
                    one == null ? presets.global() : presets.level(one.module()), line, one == null ? 6 : INDENT_FEATURE,
                    sheet.narrow, level -> pick(one, level), this::changes, this::putBack, one == null));
        }

        /** How many settings the player has at something else than the preset. */
        private int changes() {
            if (counted != edits) {
                counted = edits;
                count = presetAreas(model.area()).stream().mapToInt(SettingsPage.this::changedIn).sum();
            }
            return count;
        }

        private void putBack() {
            List<Setting<?>> all = new ArrayList<>();
            for (String module : presetAreas(model.area())) {
                catalog.features(module).forEach(f -> all.addAll(changedIn(f.getFirst(), f.subList(1, f.size()))));
            }
            if (!all.isEmpty()) {
                resetAll(all);
            }
        }

        @Override
        float full() {
            return fullHeight(model);
        }

        @Override
        public List<Component> children() {
            return List.of(picker);
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            picker.setBounds(new Rect(b.x(), b.y(), b.width(), full()), ctx);
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            if (model.area() != null) {
                Rect b = bounds();
                guide(out, ctx.theme(), b.x() + GUIDE_AREA, b.y(), b.height());
            }
            picker.paint(out, ctx);
        }
    }

    /** "Results" over the search results. */
    private final class ResultsRow extends ClippedRow {
        /** Only read out: on screen the rows speak for themselves. */
        private final int count;

        ResultsRow(int count) {
            this.count = count;
        }

        @Override
        float full() {
            return RESULTS_STEP;
        }

        @Override
        public Role role() {
            return Role.LABEL;
        }

        @Override
        public String label() {
            return count + (count == 1 ? " result for " : " results for ") + query;
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            String title = SettingsSearch.asksForChanges(query) ? "Changed by you" : "Results";
            out.text(title, bounds().x() + 6, textY(ctx, top() + 2, 14, TextStyle.MEDIUM), TextStyle.MEDIUM,
                    ctx.theme().color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        }
    }

    /** What to try when nothing was found, and a quiet Clear button. */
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
            clear.setBounds(new Rect(b.x() + 6, b.y() + 24, s.width(), 18), ctx);
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            String none = SettingsSearch.asksForChanges(query) ? presets == null ? "Nothing changed: every setting is at its default"
                    : "Nothing changed: every setting is as your preset has it"
                    : "Nothing found. Try one word, like pet or chat";
            out.text(fit(ctx, none, TextStyle.BODY, b.width() - 12), b.x() + 6, b.y() + 8, TextStyle.BODY, ctx.theme().color(ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            clear.paint(out, ctx);
        }
    }

    /** Two settings side by side; one under the other on a narrow screen. */
    private final class PairRow extends Component {
        private final SettingRow left;
        private final SettingRow right;
        private final OptionPair model;

        PairRow(OptionPair model) {
            this.model = model;
            left = adopt(new SettingRow(model.left(), false, false, false, true, model.last(), () -> height(model.left())));
            right = adopt(new SettingRow(model.right(), false, false, false, true, model.last(), () -> height(model.right())));
            left.paired = true;
            right.paired = true;
        }

        /** Side by side both are as tall as the taller one, so their switches stand level. */
        private float height(SettingsCatalog.Row row) {
            return sheet.narrow ? optionHeight(row, optionAt(true), linesWidth) : fullHeight(model);
        }

        @Override
        public List<Component> children() {
            return List.of(left, right);
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(fullHeight(model)));
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            if (sheet.narrow) {
                float first = Math.min(b.height(), height(model.left()));
                right.half = false;
                left.stacked = true;
                left.setBounds(new Rect(b.x(), b.y(), b.width(), first), ctx);
                right.setBounds(new Rect(b.x(), b.y() + first, b.width(), b.height() - first), ctx);
                return;
            }
            // Both switches end where the full rows' switches would, seen from their own half.
            float start = b.x() + optionAt(true);
            float half = (b.right() - 12 - start - HALF_GAP) / 2;
            right.half = true;
            left.stacked = false;
            left.setBounds(new Rect(b.x(), b.y(), optionAt(true) + half + 12, b.height()), ctx);
            right.setBounds(new Rect(start + half + HALF_GAP, b.y(), b.right() - start - half - HALF_GAP, b.height()), ctx);
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (blocks() && bounds().height() > 1) {
                Rect b = bounds();
                guide(out, ctx.theme(), b.x() + GUIDE_AREA, b.y(), b.height());
                well(out, ctx.theme(), b.x() + BLOCK_AT, b.y(), b.right(), b.height(), model.last());
            }
            left.paint(out, ctx);
            right.paint(out, ctx);
        }
    }

    /** "12 more" under a feature's main settings: opens the fine tuning in place. */
    private final class MoreRow extends ClippedRow {
        private final MoreItem model;

        MoreRow(MoreItem model) {
            this.model = model;
        }

        @Override
        float full() {
            return ROW_STEP + 2;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return model.count() + " more";
        }

        @Override
        public String valueText() {
            return more ? "expanded" : "collapsed";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            feel(model.key(), sheet.context).press();
            toggleMore();
            return true;
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            feel(model.key(), sheet.context).release();
            sheet.repaint();
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.ENTER || event.key() == Key.SPACE) {
                toggleMore();
                return true;
            }
            return false;
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float line = top() + 2;
            Feel feel = feel(model.key(), ctx);
            if (feel.update(isHovered())) {
                repaint();
            }
            guide(out, theme, b.x() + GUIDE_AREA, b.y(), b.height());
            if (blocks()) {
                well(out, theme, b.x() + BLOCK_AT, b.y(), b.right(), b.height(), !more);
            } else {
                float x = b.x() + GUIDE_FEATURE;
                float across = Math.round(line + ROW_HEIGHT / 2);
                guide(out, theme, x, b.y(), more ? b.height() : Math.max(0, across + 1 - b.y()));
                out.fillRect(x + 1, across, BRANCH, 1, 0,
                        Colors.withAlpha(theme.color(ThemeTokens.ACCENT), Surfaces.pixel(theme) ? 110 : 70));
            }
            float labelX = b.x() + optionAt(true);
            float edge = blocks() ? b.right() - 3 : b.right();
            if (feel.light() > 0.02f) {
                float before = out.fade(1);
                out.fade(before * feel.light());
                Surfaces.control(out, theme, Surfaces.Kind.ROW_HOVER, labelX - 5, top() + 1, edge - labelX + 5,
                        full() - 3, 1, Math.max(0, feel.offset(Surfaces.pixel(theme))),
                        theme.color(ThemeTokens.SURFACE_HOVER));
                out.fade(before);
            }
            out.text(label(), labelX, textY(ctx, line, ROW_HEIGHT, TextStyle.BODY), TextStyle.BODY,
                    theme.color(isHovered() || isFocused() ? ThemeTokens.TEXT : ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
            chevron(out, theme, b.right() - 9, line + ROW_HEIGHT / 2, more ? 1 : 0, theme.color(ThemeTokens.ACCENT_TEXT));
            if (focusVisible()) {
                Marks.focusRingInside(out, theme, labelX - 5, top() + 1, edge - labelX + 5, full() - 3,
                        theme.number(ThemeTokens.RADIUS, 3));
            }
        }
    }

    /** An area's name over its search results (Medium, {@code text_secondary}). */
    private final class SectionRow extends ClippedRow {
        private final String text;
        private final boolean first;

        SectionRow(Section model) {
            this.text = model.label();
            this.first = model.first();
        }

        @Override
        float full() {
            return first ? FIRST_SECTION_STEP : SECTION_STEP;
        }

        @Override
        public Role role() {
            return Role.LABEL;
        }

        @Override
        public String label() {
            return text;
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float line = top() + (first ? 4 : 8);
            float y = textY(ctx, line, 14, TextStyle.MEDIUM);
            drawLabel(out, ctx, text, b.x() + 6, y, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY));
            float tw = ctx.measurer().width(text, TextStyle.MEDIUM);
            out.fillRect(b.x() + 6 + tw + 8, line + 7, Math.max(0, b.width() - tw - 26), 1, 0,
                    theme.color(ThemeTokens.STRIP_DIVIDER));
        }
    }

    /**
     * Level 2 (a feature: name, description line, switch, chevron when it has settings) and level
     * 3 (one setting: label, reset mark, control). The whole row is a target (6.2).
     */
    private final class SettingRow extends ClippedRow {
        private final SettingsCatalog.Row model;
        private final boolean featureRow;
        private final boolean openable;
        private final boolean chevron;
        private final boolean nested;
        /** The last setting under its feature: the branch ends here. */
        private final boolean last;
        private final java.util.function.Supplier<Float> height;
        private Component control;
        /** A feature's settings, for its reset mark. */
        private final List<SettingsCatalog.Row> options;
        private Rect resetRect = Rect.EMPTY;
        /** The right one of two settings in a row: its own small indent and no tree lines. */
        private boolean half;
        /** The first of two settings under each other on a narrow screen: the branch goes on. */
        private boolean stacked;
        /** One of two settings that share a row, which draws the block's well for both. */
        private boolean paired;

        SettingRow(SettingsCatalog.Row model, boolean featureRow, boolean openable, boolean chevron, boolean nested,
                boolean last, java.util.function.Supplier<Float> height) {
            this.model = model;
            this.height = height;
            this.featureRow = featureRow;
            this.openable = openable;
            this.chevron = chevron;
            this.nested = nested;
            this.last = last;
            this.options = featureRow ? optionsOf(model) : List.of();
            this.control = adopt(featureRow
                    ? new Toggle(model.label(), settings.get(toggleOf(model)), v -> {
                        change(toggleOf(model), v);
                        repaintAreas();
                    }, true)
                    : makeControl(model.setting(), model.label()));
        }

        private boolean twoLine() {
            return SettingsPage.this.twoLine(model);
        }

        @Override
        float full() {
            return height.get();
        }

        /** The control's top: in the middle of the row, on the name's line when that is the only one. */
        private float controlTop() {
            return top() + (twoLine() ? (float) Math.floor(1 + (full() - 3 - ROW_HEIGHT) / 2) : 2);
        }

        /** The name line's top: the name and the line under it stand together in the middle of the row. */
        private float lineTop() {
            return top() + 2;
        }

        String description() {
            if (!featureRow && !featureOn(model)) {
                SettingsCatalog.Row owner = model.feature() == null ? null : findFeature(model.feature().id().value());
                return "Off while " + (owner == null ? "" : owner.label()) + " is off";
            }
            String why = featureRow ? "" : why(model).orElse("");
            if (!why.isEmpty()) {
                return why;
            }
            // A feature's description is on its own row already (round 7, level 2).
            return featureRow && nested ? "" : model.description();
        }

        /** The line under the name: what it does, or why it cannot be changed now. */
        private String line() {
            if (featureRow) {
                return nested && openable && isOpen(model) && !featureOn(model) ? "Off. Turn it on to change these settings"
                        : model.description();
            }
            if (control instanceof NumberField field && !field.fits()) {
                return "Not set: type a number, " + SettingText.range(model.setting());
            }
            if (control instanceof ColorField field && !field.fits()) {
                return "No such color. Try red or FF5555";
            }
            return description();
        }

        /** Whether what is typed does not fit. */
        private boolean wrong() {
            return control instanceof NumberField field && !field.fits()
                    || control instanceof ColorField color && !color.fits();
        }

        /** Whether this setting counts for nothing now, because another one is off. */
        private boolean blocked() {
            return !featureRow && enabled() && why(model).isPresent();
        }

        private String key() {
            return (featureRow ? "f:" : "o:") + model.setting().id().value();
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            feel(key(), sheet.context).release();
            sheet.repaint();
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
        public String valueText() {
            return openable ? (isOpen(model) ? "expanded" : "collapsed") : "";
        }

        private float rightInset() {
            // A setting's control ends where the feature switches end (round 7): one control column
            // down the whole tree, the chevrons' column left clear.
            return chevron || nested || !featureRow ? 4 + 12 : 4;
        }

        private float labelX() {
            Rect b = bounds();
            if (!nested) {
                return b.x() + (featureRow ? 6 : optionAt(false));
            }
            return b.x() + (half ? HALF_GAP : featureRow ? INDENT_FEATURE : optionAt(true));
        }

        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            float w;
            if (featureRow) {
                w = control.measure(ctx, Constraints.loose(b.width() * 0.55f, ROW_HEIGHT)).width();
            } else {
                Fitted fits = fitted(ctx, model, control, labelX() - b.x(), rightInset(), b.width());
                if (fits.control() != control) {
                    control = adopt(fits.control());
                }
                w = fits.size().width();
            }
            float x = b.right() - rightInset() - w;
            float y = controlTop();
            control.setBounds(new Rect(x, y, w, ROW_HEIGHT), ctx);
            resetRect = new Rect(x - 4 - 12, y, 12, ROW_HEIGHT);
        }

        private boolean changed() {
            if (featureRow) {
                return !changedIn(model, options).isEmpty();
            }
            // No reset mark on a list: one click would throw the whole of it away.
            return !isList.test(model.setting().id().value()) && isChanged(model.setting());
        }

        /** A feature that is off can be put back too: that may be what turns it on. */
        private boolean resettable() {
            return changed() && enabled();
        }

        private void putBack() {
            if (featureRow) {
                resetAll(changedIn(model, options));
            } else {
                reset(model.setting());
            }
        }

        /** What a click on the reset mark does, in place of the name while the pointer is on the mark. */
        private String resetHint() {
            if (featureRow) {
                int n = changedIn(model, options).size();
                return n == 1 ? "Put 1 change back" : "Put " + n + " changes back";
            }
            String standard = SettingText.standard(model.setting(), settings, catalog);
            return standard.isEmpty() ? "Back to empty" : "Back to " + standard;
        }

        /** Delete puts the focused setting back, unless it is text that is being edited. */
        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.DELETE || !resettable()) {
                return false;
            }
            putBack();
            return true;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            float bottom = top() + full() - 2;
            if (event.y() >= bottom) {
                return false; // the gap under the row is nobody's
            }
            feel(key(), sheet.context).press();
            if (resettable() && resetRect.contains(event.x(), event.y())) {
                putBack();
                return true;
            }
            if (openable) {
                if (nested && isOpen(model)) {
                    closeFeature();
                } else {
                    openFeature(model.feature().id().value());
                }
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
                case ColorField c -> c.open();
                default -> control.requestFocus();
            }
            return true;
        }

        @Override
        void paintRow(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean on = enabled();
            boolean hot = on && hoverWithin() || openable && hoverWithin();
            boolean open = featureRow && isOpen(model);
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            float top = top();
            float rowH = full() - 2;
            Feel feel = feel(key(), ctx);
            if (feel.update(hot)) {
                repaint();
            }
            float fillX = half ? b.x() + 4 : !featureRow ? labelX() - 5 : nested ? b.x() + INDENT_FEATURE - 6 : b.x();
            if (nested && !half) {
                guide(out, theme, b.x() + GUIDE_AREA, b.y(), b.height());
            }
            boolean block = blocks();
            float blockX = b.x() + (nested ? BLOCK_AT : 0);
            boolean joined = block && featureRow && leads(key());
            if (block && !featureRow && !paired) {
                well(out, theme, blockX, b.y(), b.right(), b.height(), last);
            }
            if (!block && !featureRow && !half) {
                // The branch: down from the feature, across to this setting, and no further after the last one.
                float x = b.x() + (nested ? GUIDE_FEATURE : GUIDE_RESULT);
                float across = Math.round(lineTop() + ROW_HEIGHT / 2);
                guide(out, theme, x, b.y(), last && !stacked ? Math.max(0, across + 1 - b.y()) : b.height());
                out.fillRect(x + 1, across, BRANCH, 1, 0,
                        Colors.withAlpha(theme.color(ThemeTokens.ACCENT), Surfaces.pixel(theme) ? 110 : 70));
            }
            if (open) {
                Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, fillX, top, b.right() - fillX, rowH, radius,
                        theme.color(ThemeTokens.SURFACE_SELECTED) & 0x00FFFFFF | 0x66000000);
            }
            // A feature is a block that can be clicked (round 10); it lights up under the pointer and a
            // press pushes it in. Its settings stay flat until the pointer is on them.
            float sink = Math.max(0, feel.offset(Surfaces.pixel(theme)));
            if (featureRow && Surfaces.blocky(theme)) {
                int rest = theme.color(ThemeTokens.SURFACE_RAISED);
                int face = open ? theme.color(ThemeTokens.SURFACE_SELECTED) : rest;
                Surfaces.control(out, theme, Surfaces.Kind.RAISED, fillX + 1, top + 1, b.right() - fillX - 2, rowH - 1, 1,
                        sink, Colors.mix(face, theme.color(ThemeTokens.SURFACE_HOVER), feel.light()));
            } else if (feel.light() > 0.02f) {
                float before = out.fade(1);
                out.fade(before * feel.light());
                Surfaces.control(out, theme, Surfaces.Kind.ROW_HOVER, fillX, top + 1,
                        b.right() - fillX - (block && !featureRow ? 3 : 0), rowH - 1, 1,
                        sink, theme.color(ThemeTokens.SURFACE_HOVER));
                out.fade(before);
            }
            if (joined) {
                float foot = top + rowH;
                if (!Surfaces.blocky(theme)) {
                    out.strokeRect(blockX, top, b.right() - blockX, rowH + 1, 1, 0, theme.color(ThemeTokens.BORDER));
                }
                if (b.bottom() > foot) {
                    well(out, theme, blockX, foot, b.right(), b.bottom() - foot, false);
                }
            }
            float labelX = labelX();
            float room = control.bounds().x() - 8 - (changed() ? 16 : 0) - labelX;
            boolean idle = blocked();
            boolean wrong = wrong();
            int color = theme.color((!on || idle) && !openable ? ThemeTokens.TEXT_DISABLED
                    : open ? ThemeTokens.ACCENT_TEXT
                    : hot || focusWithin() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            TextStyle style = featureRow ? TextStyle.MEDIUM : TextStyle.BODY;
            float lineY = lineTop();
            boolean resetHot = isHovered() && resetRect.contains(lastX, lastY) && resettable();
            drawLabel(out, ctx, fit(ctx, resetHot ? resetHint() : wrong && !twoLine() ? line() : model.label(), style, room), labelX, textY(ctx, lineY, ROW_HEIGHT, style), style,
                    color);
            if (twoLine()) {
                float descRoom = lineRoom(control.bounds().x(), labelX);
                List<String> lines = full() > FEATURE_STEP ? wrap(ctx, line(), TextStyle.CAPTION, descRoom)
                        : List.of(fit(ctx, line(), TextStyle.CAPTION, descRoom));
                for (int i = 0; i < lines.size(); i++) {
                    out.text(lines.get(i), labelX, Math.round(lineY + ROW_HEIGHT - 3 + i * LINE_STEP), TextStyle.CAPTION,
                            theme.color(!on ? ThemeTokens.TEXT_DISABLED : wrong ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
                }
            }
            if (changed() && on) {
                Marks.back(out, Math.round(resetRect.centerX() - 4), Math.round(resetRect.y() + (ROW_HEIGHT - 8) / 2f),
                        theme.color(resetHot ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
            }
            float solid = out.fade(1);
            out.fade(blocked() ? solid * IDLE : solid);
            control.paint(out, ctx);
            out.fade(solid);
            if (chevron && openable) {
                float openness = anim == null ? (open ? 1 : 0) : anim.openness("f:" + model.feature().id().value());
                chevron(out, theme, b.right() - 4 - 5, controlTop() + ROW_HEIGHT / 2, nested ? openness : 0,
                        theme.color(open ? ThemeTokens.ACCENT_TEXT : hot ? ThemeTokens.TEXT_SECONDARY
                                : ThemeTokens.TEXT_MUTED));
            }
        }

        /** A line that is cut even on two lines unfolds over the rows below, while the row is pointed at or has the keyboard. */
        private void paintWhole(DrawList out, UiContext ctx, float foot) {
            float room = lineRoom(control.bounds().x(), labelX());
            if (!twoLine() || bounds().height() < full() || !list.bounds().contains(bounds().x() + 1, bounds().centerY())
                    || ctx.measurer().width(line(), TextStyle.CAPTION) <= room) {
                return;
            }
            List<String> lines = TextLines.wrap(ctx.measurer(), line(), TextStyle.CAPTION, room);
            if (lines.size() <= (full() > FEATURE_STEP ? 2 : 1)) {
                return;
            }
            Theme theme = ctx.theme();
            float step = (float) Math.ceil(ctx.measurer().lineHeight(TextStyle.CAPTION)) + 1;
            float height = lines.size() * step + 4;
            float x = labelX() - 4;
            float y = Math.min(Math.round(lineTop() + ROW_HEIGHT - 3), foot - 2 - height);
            Surfaces.floating(out, theme, Surfaces.Kind.TOOLTIP, x, y, room + 8, height, Surfaces.round(theme, 3),
                    theme.color(ThemeTokens.TOOLTIP_BACKGROUND) | 0xFF000000);
            for (int i = 0; i < lines.size(); i++) {
                out.text(lines.get(i).strip(), x + 4, y + 1 + i * step, TextStyle.CAPTION,
                        theme.color(wrong() ? ThemeTokens.WARNING : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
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

    /** The area headings' "n of m on" counts change with a feature's switch. */
    private void repaintAreas() {
        sheet.repaint();
    }
}
