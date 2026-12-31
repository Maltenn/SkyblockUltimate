package io.github.maltenn.skyblockultimate.core.custom;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * What players build themselves without code (docs/architecture.md section 8.1): custom HUD
 * widgets (lines of {@link Template} text, optionally shown only while an {@link Expression} holds)
 * and rules ("when this chat line or trigger arrives, if this condition holds, show a title, write
 * a chat line, play a sound"). Stored in {@code custom.json}, saved a moment after each change.
 *
 * <p>Everything runs on the client thread. Rules only ever use the {@link Alerts} actions, which
 * are local to the player: nothing here can send anything to the server.
 */
public final class CustomContent {
    public static final int MAX_WIDGETS = 100;
    public static final int MAX_RULES = 200;
    public static final int MAX_LINES = 20;
    public static final int MAX_CHAT_LINE = 1_000;
    public static final int SAVE_DELAY_TICKS = 20;
    static final int RETRY_TICKS = 600;
    private static final Id OWNER = Id.of("core.custom");
    private static final Pattern WIDGET_ID = Pattern.compile("[a-z0-9_]{1,32}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();

    /**
     * A custom HUD widget. Its HUD id is {@code custom.<id>}, so it keeps its place when the player gives it
     * another {@code name}.
     */
    public record CustomWidget(String id, List<Template> lines, Optional<Expression> showIf, Optional<String> name) {
        public static final int MAX_NAME = 32;

        public CustomWidget(String id, List<Template> lines, Optional<Expression> showIf) {
            this(id, lines, showIf, Optional.empty());
        }

        public CustomWidget {
            if (!WIDGET_ID.matcher(id).matches()) {
                throw new IllegalArgumentException("widget names use a-z, 0-9 and _ only (up to 32): " + id);
            }
            lines = List.copyOf(lines);
            if (lines.isEmpty() || lines.size() > MAX_LINES) {
                throw new IllegalArgumentException("a widget has 1 to " + MAX_LINES + " lines");
            }
            Objects.requireNonNull(showIf);
            if (name.isPresent() && (name.get().isBlank() || name.get().length() > MAX_NAME)) {
                throw new IllegalArgumentException("a widget name has 1 to " + MAX_NAME + " characters");
            }
        }

        /** What the player calls it. */
        public String title() {
            return name.orElse(id);
        }

        public CustomWidget withLines(List<Template> value) {
            return new CustomWidget(id, value, showIf, name);
        }

        public CustomWidget withShowIf(Optional<Expression> value) {
            return new CustomWidget(id, lines, value, name);
        }

        public Id hudId() {
            return Id.of("custom." + id);
        }
    }

    /** What starts a rule. Exactly one of the three is set. */
    public record When(Optional<String> chatContains, Optional<Pattern> chatMatches, Optional<Id> trigger) {
        public When {
            int set = (chatContains.isPresent() ? 1 : 0) + (chatMatches.isPresent() ? 1 : 0) + (trigger.isPresent() ? 1 : 0);
            if (set != 1) {
                throw new IllegalArgumentException("a rule starts on exactly one of: chat text, chat pattern, trigger");
            }
        }

        public static When chatContains(String text) {
            if (text.isBlank()) {
                throw new IllegalArgumentException("the chat text to look for is empty");
            }
            return new When(Optional.of(text), Optional.empty(), Optional.empty());
        }

        public static When chatMatches(String regex) {
            if (regex.length() > 300) {
                throw new IllegalArgumentException("chat pattern is longer than 300 characters");
            }
            try {
                return new When(Optional.empty(), Optional.of(Pattern.compile(regex)), Optional.empty());
            } catch (PatternSyntaxException e) {
                throw new IllegalArgumentException("chat pattern is not valid: " + e.getDescription());
            }
        }

        public static When trigger(String id) {
            return new When(Optional.empty(), Optional.empty(), Optional.of(Id.of(id)));
        }

        String describe() {
            return chatContains.map(t -> "chat contains \"" + t + "\"")
                    .or(() -> chatMatches.map(p -> "chat matches /" + p.pattern() + "/"))
                    .orElseGet(() -> "trigger " + trigger.orElseThrow());
        }
    }

    /**
     * A rule: when, if, do. {@code hide} and {@code replace} change how the chat line itself is
     * shown, so they only fit chat rules; features and other rules still see the original line.
     */
    public record Rule(String name, boolean enabled, When when, Optional<Expression> condition,
                       Optional<Template> title, Optional<Template> chat, Optional<Alerts.Sound> sound,
                       int cooldownSeconds, boolean hide, Optional<Template> replace,
                       Optional<Template> line, Optional<Template> toast, Optional<SoundChoice> soundChoice, Look look) {
        /** How its texts show. {@code seconds} 0 is the usual time, an empty {@code icon} no picture. */
        public record Look(int seconds, Optional<Template> heading, String icon) {
            private static final Pattern ITEM = Pattern.compile("[A-Za-z0-9_:;.-]{0,64}");
            public static final Look USUAL = new Look(0, Optional.empty(), "");
            public static final int LONGEST = 30;

            public Look {
                Objects.requireNonNull(heading);
                if (seconds < 0 || seconds > LONGEST) {
                    throw new IllegalArgumentException("a text stays 1 to " + LONGEST + " seconds");
                }
                if (!ITEM.matcher(icon).matches()) {
                    throw new IllegalArgumentException("icon is one item id, such as minecraft:hopper or ASPECT_OF_THE_END");
                }
            }
        }

        public Rule(String name, boolean enabled, When when, Optional<Expression> condition,
                    Optional<Template> title, Optional<Template> chat, Optional<Alerts.Sound> sound,
                    int cooldownSeconds, boolean hide, Optional<Template> replace,
                    Optional<Template> line, Optional<Template> toast, Optional<SoundChoice> soundChoice) {
            this(name, enabled, when, condition, title, chat, sound, cooldownSeconds, hide, replace, line, toast,
                    soundChoice, Look.USUAL);
        }

        public Rule(String name, boolean enabled, When when, Optional<Expression> condition,
                    Optional<Template> title, Optional<Template> chat, Optional<Alerts.Sound> sound,
                    int cooldownSeconds, boolean hide, Optional<Template> replace,
                    Optional<Template> line, Optional<Template> toast) {
            this(name, enabled, when, condition, title, chat, sound, cooldownSeconds, hide, replace, line, toast,
                    sound.map(SoundChoice::of));
        }

        public Rule(String name, boolean enabled, When when, Optional<Expression> condition, Optional<Template> title,
                    Optional<Template> chat, Optional<Alerts.Sound> sound, int cooldownSeconds, boolean hide,
                    Optional<Template> replace) {
            this(name, enabled, when, condition, title, chat, sound, cooldownSeconds, hide, replace,
                    Optional.empty(), Optional.empty());
        }

        public Rule(String name, boolean enabled, When when, Optional<Expression> condition, Optional<Template> title,
                    Optional<Template> chat, Optional<Alerts.Sound> sound, int cooldownSeconds) {
            this(name, enabled, when, condition, title, chat, sound, cooldownSeconds, false, Optional.empty());
        }

        public Rule {
            Objects.requireNonNull(name);
            if (name.isBlank() || name.length() > 64) {
                throw new IllegalArgumentException("a rule needs a name of up to 64 characters");
            }
            Objects.requireNonNull(when);
            Objects.requireNonNull(condition);
            Objects.requireNonNull(title);
            Objects.requireNonNull(chat);
            Objects.requireNonNull(sound);
            if (soundChoice.isEmpty()) soundChoice = sound.map(SoundChoice::of);
            sound = soundChoice.flatMap(SoundChoice::cue);
            Objects.requireNonNull(replace);
            Objects.requireNonNull(line);
            Objects.requireNonNull(toast);
            Objects.requireNonNull(look);
            if (title.isEmpty() && chat.isEmpty() && soundChoice.isEmpty() && !hide && replace.isEmpty()
                    && line.isEmpty() && toast.isEmpty()) {
                throw new IllegalArgumentException("a rule needs at least one action: title, chat, sound, bar, toast, hide or replace");
            }
            if ((hide || replace.isPresent()) && when.trigger().isPresent()) {
                throw new IllegalArgumentException("hide and replace work on chat lines: start with chat or matches");
            }
            if (hide && replace.isPresent()) {
                throw new IllegalArgumentException("use hide or replace, not both");
            }
            if (cooldownSeconds < 0 || cooldownSeconds > 86_400) {
                throw new IllegalArgumentException("cooldown must be 0 to 86400 seconds");
            }
        }

        public Rule withEnabled(boolean value) {
            return new Rule(name, value, when, condition, title, chat, sound, cooldownSeconds, hide, replace, line, toast, soundChoice, look);
        }

        /** One line for lists. */
        public String describe() {
            StringBuilder out = new StringBuilder(name).append(enabled ? "" : " (off)").append(": when ")
                    .append(when.describe());
            condition.ifPresent(c -> out.append(" if ").append(c.source()));
            title.ifPresent(t -> out.append(", title \"").append(t.source()).append('"'));
            chat.ifPresent(t -> out.append(", chat \"").append(t.source()).append('"'));
            soundChoice.ifPresent(s -> out.append(", sound ").append(s.spec()));
            if (hide) {
                out.append(", hide");
            }
            replace.ifPresent(t -> out.append(", replace \"").append(t.source()).append('"'));
            line.ifPresent(t -> out.append(", bar \"").append(t.source()).append('"'));
            toast.ifPresent(t -> out.append(", toast \"").append(t.source()).append('"'));
            look.heading().ifPresent(t -> out.append(", heading \"").append(t.source()).append('"'));
            if (!look.icon().isEmpty()) out.append(", icon ").append(look.icon());
            if (look.seconds() > 0) out.append(", for ").append(look.seconds()).append(" s");
            return out.toString();
        }
    }

    private final ClientThread thread;
    private final ValueReader values;
    private final Alerts alerts;
    private final InstantSource clock;
    private final ErrorSink errors;
    private final Path file;
    private final Consumer<String> problems;
    private final Map<String, CustomWidget> widgets = new LinkedHashMap<>();
    private final Map<String, Rule> rules = new LinkedHashMap<>();
    private final Map<String, Instant> lastFired = new HashMap<>();
    /** Patterns that took too long on a chat line, and the rules the player has not been told about yet. */
    private final Set<Pattern> tooSlow = new HashSet<>();
    private final List<String> slowRules = new ArrayList<>();
    /** The fields each trigger had last, as example data for a rule on it. */
    private final Map<Id, Map<String, Object>> lastFields = new HashMap<>();
    /** The file as it was read, so what we do not know or could not read is still there after a save. */
    private JsonObject root = new JsonObject();
    private final List<Stored> widgetEntries = new ArrayList<>();
    private final List<Stored> ruleEntries = new ArrayList<>();
    private final Map<String, Subscription> shown = new HashMap<>();
    private final List<Subscription> listeners = new ArrayList<>();
    private Hud hud;
    private boolean paused;
    private Runnable subscribe;
    private final SaveSlot saves;
    private boolean dirty;
    private int quietTicks;
    private int retryTicks;
    private int revision;
    /** What the file holds as far as we know. Anything else in it is kept beside it before we write. */
    private volatile byte[] known;
    private volatile String saveFailure = "";
    private volatile String notice = "";

    /** One entry of the file: {@code key} is null when it could not be read. */
    private static final class Stored {
        String key;
        /** As it stands in the file, or null for a new entry. */
        final JsonElement raw;
        /** What we understood of it. */
        final JsonObject known;

        Stored(String key, JsonElement raw, JsonObject known) {
            this.key = key;
            this.raw = raw;
            this.known = known;
        }

        /** Of these fields the first one found counts, so a changed one must not leave another behind. */
        private static final List<Set<String>> ONE_OF = List.of(Set.of("chatContains", "chatMatches", "trigger"),
                Set.of("sound", "sound_choice"));

        /** The entry with only the fields changed that differ from what was read. */
        JsonElement write(JsonObject now) {
            if (raw == null) return now;
            if (now.equals(known)) return raw;
            JsonObject out = raw.getAsJsonObject().deepCopy();
            Set<String> names = new LinkedHashSet<>(known.keySet());
            names.addAll(now.keySet());
            for (String name : names) {
                if (Objects.equals(known.get(name), now.get(name))) continue;
                if (now.has(name)) out.add(name, now.get(name));
                else out.remove(name);
                for (Set<String> group : ONE_OF) {
                    if (group.contains(name)) group.stream().filter(other -> !now.has(other)).forEach(out::remove);
                }
            }
            return out;
        }
    }

    public CustomContent(ClientThread thread, ValueReader values, Alerts alerts, InstantSource clock, ErrorSink errors,
                         Path file, Executor io, Consumer<String> problems) {
        this.thread = Objects.requireNonNull(thread);
        this.values = Objects.requireNonNull(values);
        this.alerts = Objects.requireNonNull(alerts);
        this.clock = Objects.requireNonNull(clock);
        this.errors = Objects.requireNonNull(errors);
        this.file = Objects.requireNonNull(file);
        Objects.requireNonNull(io);
        this.problems = Objects.requireNonNull(problems);
        saves = new SaveSlot(io, this::saveFailed, this::write);
    }

    /** Starts listening for chat and triggers and shows the widgets. Call once at startup. */
    public void start(SimpleEventBus events, Triggers triggers, Hud hudService, ChatFilter chatFilter) {
        thread.check("CustomContent.start");
        stop();
        subscribe = () -> attach(events, triggers, hudService, chatFilter);
        if (!paused) subscribe.run();
    }

    /** Keep edits and the startup services while releasing all live registrations. */
    public void setPaused(boolean value) {
        thread.check("CustomContent.setPaused");
        if (paused == value) return;
        paused = value;
        if (paused) detach();
        else if (subscribe != null) subscribe.run();
    }

    /** The rule that hid a line last. */
    private String hiddenBy = "";

    private void attach(SimpleEventBus events, Triggers triggers, Hud hudService, ChatFilter chatFilter) {
        this.hud = Objects.requireNonNull(hudService);
        listeners.add(events.subscribe(OWNER, ChatReceived.class,
                EventPriority.NORMAL, e -> onChat(e.text())));
        listeners.add(triggers.listenAll(this::onTrigger));
        listeners.add(chatFilter.add(OWNER, new ChatFilter.Filter() {
            @Override
            public ChatFilter.Decision decide(String line) {
                return CustomContent.this.decide(line);
            }

            @Override
            public Optional<ChatFilter.Kind> kind(String line) {
                String name = hiddenBy;
                return Optional.of(new ChatFilter.Kind(name, () -> setRuleEnabled(name, false)));
            }
        }));
        widgets.values().forEach(this::show);
    }

    // Widgets ----------------------------------------------------------------------------------

    public List<CustomWidget> widgets() {
        return List.copyOf(widgets.values());
    }

    /** Adds or replaces a widget and shows it. */
    public void putWidget(CustomWidget widget) {
        thread.check("CustomContent.putWidget");
        if (!widgets.containsKey(widget.id()) && widgets.size() >= MAX_WIDGETS) {
            throw new IllegalArgumentException("at most " + MAX_WIDGETS + " custom widgets");
        }
        hide(widget.id());
        if (widgets.put(widget.id(), widget) == null) widgetEntries.add(new Stored(widget.id(), null, null));
        show(widget);
        changed();
    }

    /** The widget with this id, else with this name in any case. */
    public Optional<CustomWidget> widget(String idOrName) {
        CustomWidget exact = widgets.get(idOrName);
        return exact != null ? Optional.of(exact)
                : widgets.values().stream().filter(w -> w.title().equalsIgnoreCase(idOrName.strip())).findFirst();
    }

    /** A free widget name: {@code widget1}, {@code widget2} ... */
    public String freeWidgetId() {
        for (int i = 1; ; i++) {
            if (!widgets.containsKey("widget" + i)) {
                return "widget" + i;
            }
        }
    }

    public boolean removeWidget(String id) {
        thread.check("CustomContent.removeWidget");
        if (widgets.remove(id) == null) {
            return false;
        }
        widgetEntries.removeIf(e -> id.equals(e.key));
        hide(id);
        changed();
        return true;
    }

    private void show(CustomWidget widget) {
        if (hud == null) {
            return;
        }
        try {
            shown.put(widget.id(), hud.add(HudWidget.builder(widget.hudId().value())
                    .show(Show.ALWAYS) // the player made it, so it shows
                    .name(widget.title())
                    .placement(Placement.screen(Anchor.TOP_LEFT, 4, 40))
                    .content(reader -> content(widget, reader))
                    .build()));
        } catch (RuntimeException e) {
            errors.report(OWNER, "showing custom widget " + widget.id(), e);
        }
    }

    private void hide(String id) {
        Subscription handle = shown.remove(id);
        if (handle != null) {
            handle.close();
        }
    }

    /** What a custom widget shows for the given values. */
    public static Element content(CustomWidget widget, ValueReader reader) {
        Function<String, Object> lookup = name -> byName(reader, name);
        if (widget.showIf().isPresent() && !widget.showIf().get().test(lookup)) {
            return Element.EMPTY;
        }
        List<Element> lines = new ArrayList<>();
        for (Template line : widget.lines()) {
            lines.add(Ui.line(line.render(lookup)));
        }
        // The HUD folds a card to two lines. Here the player wrote each one, so they count as one block.
        return lines.size() <= Ui.DEFAULT_ROWS ? Ui.card(lines.toArray(Element[]::new))
                : Ui.card(new Element.Flow(false, lines, Ui.ROW_GAP, Align.START));
    }

    private static Object byName(ValueReader reader, String name) {
        try {
            return reader.get(Id.of(name)).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // Rules ------------------------------------------------------------------------------------

    public List<Rule> rules() {
        return List.copyOf(rules.values());
    }

    public void putRule(Rule rule) {
        thread.check("CustomContent.putRule");
        if (!rules.containsKey(rule.name()) && rules.size() >= MAX_RULES) {
            throw new IllegalArgumentException("at most " + MAX_RULES + " rules");
        }
        if (rules.put(rule.name(), rule) == null) ruleEntries.add(new Stored(rule.name(), null, null));
        changed();
    }

    /** Replaces the rule called {@code before}, which may get another name. It keeps its place and its cooldown. */
    public void putRule(String before, Rule rule) {
        thread.check("CustomContent.putRule");
        if (before.equals(rule.name()) || !rules.containsKey(before)) {
            putRule(rule);
            return;
        }
        if (rules.containsKey(rule.name())) {
            throw new IllegalArgumentException("another rule has that name");
        }
        Map<String, Rule> next = new LinkedHashMap<>();
        rules.forEach((name, old) -> next.put(name.equals(before) ? rule.name() : name, name.equals(before) ? rule : old));
        rules.clear();
        rules.putAll(next);
        ruleEntries.stream().filter(e -> before.equals(e.key)).forEach(e -> e.key = rule.name());
        // The last entry with a name counts when the file is read, so an unused one goes to the front.
        List<Stored> unused = ruleEntries.stream().filter(e -> e.key == null && rule.name().equals(nameOf(e.raw))).toList();
        ruleEntries.removeAll(unused);
        ruleEntries.addAll(0, unused);
        Instant last = lastFired.remove(before);
        if (last != null) lastFired.put(rule.name(), last);
        changed();
    }

    /** Whether the rule's condition holds for these fields and the current values. */
    public boolean holds(Rule rule, Map<String, Object> fields) {
        return rule.condition().isEmpty() || rule.condition().get().test(lookup(fields));
    }

    /**
     * Shows once what the rule does, whether it is on, waiting or its condition holds. Changes nothing: no
     * cooldown starts, no other rule hears of it.
     *
     * @param sound plays the rule's sound
     */
    public void attempt(Rule rule, Map<String, Object> fields, Consumer<SoundChoice> sound) {
        thread.check("CustomContent.attempt");
        act(rule, lookup(fields), sound);
        rule.replace().ifPresent(t -> say(rule.name(), t.render(lookup(fields))));
    }

    /** The fields this trigger had when it last fired, or empty when it has not yet. */
    public Map<String, Object> lastFields(Id trigger) {
        return lastFields.getOrDefault(trigger, Map.of());
    }

    /** How many entries of the file could not be read. They stay in it as they are. */
    public int unreadable() {
        return (int) (java.util.stream.Stream.concat(widgetEntries.stream(), ruleEntries.stream())
                .filter(e -> e.key == null).count()
                + java.util.stream.Stream.of("widgets", "rules").filter(name -> odd(root, name)).count());
    }

    /** Goes up with every change, so a screen knows when somebody else made one. */
    public int revision() {
        return revision;
    }

    /** What the player should know about the file in one short line, or empty. */
    public String notice() {
        return saveFailure.isEmpty() ? notice : "Could not save yet, trying again";
    }

    private Function<String, Object> lookup(Map<String, Object> fields) {
        return name -> fields.containsKey(name) ? fields.get(name) : byName(values, name);
    }

    public boolean removeRule(String name) {
        thread.check("CustomContent.removeRule");
        boolean removed = rules.remove(name) != null;
        if (removed) {
            lastFired.remove(name);
            ruleEntries.removeIf(e -> name.equals(e.key));
            changed();
        }
        return removed;
    }

    public boolean setRuleEnabled(String name, boolean enabled) {
        thread.check("CustomContent.setRuleEnabled");
        Rule rule = rules.get(name);
        if (rule == null) {
            return false;
        }
        rules.put(name, rule.withEnabled(enabled));
        changed();
        return true;
    }

    void onChat(String line) {
        if (line.length() > MAX_CHAT_LINE) {
            return;
        }
        for (Rule rule : List.copyOf(rules.values())) {
            if (rule.enabled()) {
                match(rule, line).ifPresent(fields -> run(rule, fields));
            }
        }
    }

    /** The rule's fields for this line ({@code message}, groups), or empty when it does not match. */
    private Optional<Map<String, Object>> match(Rule rule, String line) {
        Pattern pattern = rule.when().chatMatches().orElse(null);
        if (pattern == null) return fields(rule, line);
        if (tooSlow.contains(pattern)) return Optional.empty();
        try {
            return fields(rule, line);
        } catch (SlowPattern.TooSlow | StackOverflowError slow) {
            // It rests until it is changed or the game restarts; the saved rule stays as it is.
            tooSlow.add(pattern);
            slowRules.add(rule.name());
            return Optional.empty();
        }
    }

    private static Optional<Map<String, Object>> fields(Rule rule, String line) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("message", line);
        if (rule.when().chatContains().isPresent()) {
            if (!line.toLowerCase(Locale.ROOT).contains(rule.when().chatContains().get().toLowerCase(Locale.ROOT))) {
                return Optional.empty();
            }
        } else if (rule.when().chatMatches().isPresent()) {
            Matcher m = rule.when().chatMatches().get().matcher(SlowPattern.limited(line));
            if (!m.find()) {
                return Optional.empty();
            }
            for (int g = 1; g <= m.groupCount(); g++) {
                if (m.group(g) != null) {
                    fields.put(Integer.toString(g), m.group(g));
                }
            }
            m.pattern().namedGroups().forEach((name, index) -> {
                if (m.group(index) != null) {
                    fields.put(name, m.group(index));
                }
            });
        } else {
            return Optional.empty();
        }
        return Optional.of(fields);
    }

    /**
     * The chat filter part of the rules: the first enabled rule with {@code hide} or {@code replace}
     * that matches the line (and whose condition holds) decides how it is shown. No cooldown here:
     * a hidden kind of line stays hidden.
     */
    public ChatFilter.Decision decide(String line) {
        if (line.length() > MAX_CHAT_LINE) {
            return ChatFilter.Decision.KEEP;
        }
        for (Rule rule : List.copyOf(rules.values())) {
            if (!rule.enabled() || (!rule.hide() && rule.replace().isEmpty())) {
                continue;
            }
            Optional<Map<String, Object>> fields = match(rule, line);
            if (fields.isEmpty()) {
                continue;
            }
            Function<String, Object> lookup = name -> fields.get().containsKey(name) ? fields.get().get(name)
                    : byName(values, name);
            if (rule.condition().isPresent() && !rule.condition().get().test(lookup)) {
                continue;
            }
            if (rule.hide()) hiddenBy = rule.name();
            return rule.hide() ? ChatFilter.Decision.HIDE : ChatFilter.Decision.replace(rule.replace().get().render(lookup));
        }
        return ChatFilter.Decision.KEEP;
    }

    void onTrigger(Id trigger, Map<String, Object> fields) {
        lastFields.put(trigger, fields);
        for (Rule rule : List.copyOf(rules.values())) {
            if (rule.enabled() && rule.when().trigger().filter(trigger::equals).isPresent()) {
                run(rule, fields);
            }
        }
    }

    private void run(Rule rule, Map<String, Object> fields) {
        try {
            Function<String, Object> lookup = lookup(fields);
            if (rule.condition().isPresent() && !rule.condition().get().test(lookup)) {
                return;
            }
            Instant now = clock.instant();
            Instant last = lastFired.get(rule.name());
            if (last != null && rule.cooldownSeconds() > 0 && now.isBefore(last.plusSeconds(rule.cooldownSeconds()))) {
                return;
            }
            lastFired.put(rule.name(), now);
            act(rule, lookup, choice -> {
                if (alerts instanceof AlertCenter center) center.play("rule:" + rule.name(), choice);
                else alerts.play(choice);
            });
        } catch (RuntimeException e) {
            errors.report(OWNER, "rule " + rule.name(), e);
        }
    }

    /** A chat line that names the rule it comes from. */
    private void say(String rule, String text) {
        if (alerts instanceof AlertCenter center) center.ruleChat(rule, text);
        else alerts.chat(text);
    }

    /** The small notice of a rule shows also while those of the features are off: the player made it. */
    private void picture(String icon, String text, int seconds) {
        if (alerts instanceof AlertCenter center) center.card(icon, text, seconds);
        else alerts.notice(icon, text, seconds);
    }

    private void act(Rule rule, Function<String, Object> lookup, Consumer<SoundChoice> sound) {
        var look = rule.look();
        int seconds = look.seconds() > 0 ? look.seconds() : 3;
        rule.title().ifPresent(t -> alerts.title(t.render(lookup), seconds));
        rule.chat().ifPresent(t -> say(rule.name(), t.render(lookup)));
        rule.soundChoice().ifPresent(sound);
        rule.line().ifPresent(t -> alerts.asked(t.render(lookup), seconds));
        rule.toast().ifPresent(t -> {
            String heading = look.heading().map(h -> h.render(lookup)).filter(h -> !h.isBlank()).orElse(rule.name());
            String text = t.render(lookup);
            int stays = look.seconds() > 0 ? look.seconds() : 5;
            if (look.icon().isEmpty()) alerts.toast(heading, text, stays);
            // A picture card splits its text at the first dot.
            else picture(look.icon(), heading.replace(" · ", " ") + (text.isBlank() ? "" : " · " + text), stays);
        });
    }

    // Storage ----------------------------------------------------------------------------------

    private void changed() {
        dirty = true;
        quietTicks = 0;
        revision++;
    }

    /** Call once per client tick. Starts a save when changes have settled. */
    public void tick() {
        if (!slowRules.isEmpty()) {
            List<String> names = List.copyOf(slowRules);
            slowRules.clear();
            names.forEach(name -> say(name, "Rule \"" + name + "\" rests: its pattern takes too long. Change it with /sbu rule edit"));
        }
        if (dirty && ++quietTicks >= SAVE_DELAY_TICKS) {
            String json = toJson();
            dirty = false;
            saves.later(file, json.getBytes(UTF_8));
        }
        if (!saveFailure.isEmpty() && ++retryTicks >= RETRY_TICKS) {
            retryTicks = 0;
            saves.retry();
        }
    }

    private void saveFailed(Exception e) {
        // Tried again and again: once is enough in the log.
        if (!e.toString().equals(saveFailure)) problems.accept("Custom widgets and rules could not be saved: " + e);
        saveFailure = e.toString();
    }

    /** On the writing thread. A file that is not the one we read or wrote last is kept beside ours. */
    private void write(Path to, byte[] content) throws IOException {
        byte[] there;
        try {
            there = Files.readAllBytes(to);
        } catch (NoSuchFileException none) {
            there = null;
        }
        if (there != null && !Arrays.equals(there, known) && !Arrays.equals(there, content)) {
            setAside("changed", "custom.json was changed outside the game");
        }
        AtomicFiles.write(to, content);
        known = content;
        saveFailure = "";
    }

    /** Renames the file, so neither the next save nor its backup copy can replace what it holds. */
    private void setAside(String why, String what) throws IOException {
        Path to = file.resolveSibling("custom." + why + ".json");
        for (int i = 2; Files.exists(to); i++) to = file.resolveSibling("custom." + why + "-" + i + ".json");
        Files.move(file, to);
        notice = "Kept a copy: " + to.getFileName();
        problems.accept(what + ". That version is kept as " + to.getFileName());
    }

    /** Saves pending changes now. For shutdown. */
    public void flush() {
        if (dirty) {
            dirty = false;
            saves.now(file, toJson().getBytes(UTF_8));
        } else {
            saves.flush();
        }
    }

    /** Loads the file, if there is one. Entries that are not valid are skipped and reported. */
    public void load() {
        thread.check("CustomContent.load");
        byte[] main = null;
        try {
            main = Files.readAllBytes(file);
        } catch (NoSuchFileException none) {
            // A first start, or a crash while a damaged file was replaced. Then there is a backup.
        } catch (IOException e) {
            // Perhaps another program holds it. It is still there, and kept before we ever write.
            problems.accept("custom.json could not be read: " + e);
        }
        if (main != null && isReadable(main)) {
            String text = new String(main, UTF_8);
            loadJson(text);
            // With comments, a field twice or broken letters a save would lose something: a copy is kept then.
            known = plain(GSON.toJson(root)).equals(plain(text)) ? main : null;
            return;
        }
        try {
            if (main != null) setAside("damaged", "custom.json could not be read");
        } catch (IOException e) {
            problems.accept("custom.json could not be read or renamed: " + e);
        }
        try {
            Optional<byte[]> backup = AtomicFiles.read(AtomicFiles.backupOf(file), CustomContent::isReadable);
            if (backup.isPresent()) loadJson(new String(backup.get(), UTF_8));
        } catch (IOException e) {
            problems.accept("custom.json.bak could not be read: " + e);
        }
    }

    private static String plain(String json) {
        return json.replaceAll("\\s+", "");
    }

    static boolean isReadable(byte[] bytes) {
        try {
            return JsonParser.parseString(new String(bytes, UTF_8)).isJsonObject();
        } catch (JsonParseException e) {
            return false;
        }
    }

    void loadJson(String json) {
        root = JsonParser.parseString(json).getAsJsonObject();
        List.of(widgetEntries, ruleEntries).forEach(List::clear);
        widgets.clear();
        rules.clear();
        for (JsonElement element : array(root, "widgets")) {
            try {
                CustomWidget widget = widgetFrom(element.getAsJsonObject());
                twice(widgetEntries, widget.id());
                widgets.put(widget.id(), widget);
                widgetEntries.add(new Stored(widget.id(), element, json(widget)));
            } catch (RuntimeException e) {
                widgetEntries.add(new Stored(null, element, null));
                problems.accept("A custom widget in custom.json was skipped: " + e.getMessage());
            }
        }
        for (JsonElement element : array(root, "rules")) {
            try {
                Rule rule = ruleFrom(element.getAsJsonObject());
                twice(ruleEntries, rule.name());
                rules.put(rule.name(), rule);
                ruleEntries.add(new Stored(rule.name(), element, json(rule)));
            } catch (RuntimeException e) {
                ruleEntries.add(new Stored(null, element, null));
                problems.accept("A rule in custom.json was skipped: " + e.getMessage());
            }
        }
    }

    /** The last of two entries with one name counts. The other stays in the file, unused. */
    private static void twice(List<Stored> entries, String key) {
        entries.stream().filter(e -> key.equals(e.key)).forEach(e -> e.key = null);
    }

    private static String nameOf(JsonElement raw) {
        try {
            return raw.getAsJsonObject().get("name").getAsString();
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    /** A widget as {@code custom.json} holds it. */
    public static CustomWidget widgetFrom(JsonObject o) {
        List<Template> lines = new ArrayList<>();
        for (JsonElement line : array(o, "lines")) {
            lines.add(Template.parse(line.getAsString()));
        }
        return new CustomWidget(o.get("id").getAsString(), lines, text(o, "showIf").map(Expression::parse), text(o, "name"));
    }

    /** A rule as {@code custom.json} holds it. */
    public static Rule ruleFrom(JsonObject o) {
        When when;
        if (text(o, "chatContains").isPresent()) {
            when = When.chatContains(text(o, "chatContains").get());
        } else if (text(o, "chatMatches").isPresent()) {
            when = When.chatMatches(text(o, "chatMatches").get());
        } else {
            when = When.trigger(text(o, "trigger").orElseThrow(() ->
                    new IllegalArgumentException("rule has no chatContains, chatMatches or trigger")));
        }
        return new Rule(o.get("name").getAsString(), !o.has("enabled") || o.get("enabled").getAsBoolean(), when,
                text(o, "if").map(Expression::parse), text(o, "title").map(Template::parse),
                text(o, "chat").map(Template::parse),
                text(o, "sound").map(s -> Alerts.Sound.valueOf(s.toUpperCase(Locale.ROOT))),
                o.has("cooldown") ? o.get("cooldown").getAsInt() : 0,
                o.has("hide") && o.get("hide").getAsBoolean(), text(o, "replace").map(Template::parse),
                text(o, "bar").map(Template::parse), text(o, "toast").map(Template::parse),
                text(o, "sound_choice").flatMap(SoundChoice::parse),
                new Rule.Look(o.has("seconds") ? o.get("seconds").getAsInt() : 0, text(o, "heading").map(Template::parse),
                        text(o, "icon").orElse("")));
    }

    /** The whole content as JSON, as saved in {@code custom.json}. */
    public String toJson() {
        JsonObject out = root.deepCopy();
        if (!out.has("version")) out.addProperty("version", 1);
        put(out, "widgets", widgetEntries, key -> json(widgets.get(key)));
        put(out, "rules", ruleEntries, key -> json(rules.get(key)));
        return GSON.toJson(out);
    }

    private static void put(JsonObject out, String name, List<Stored> entries, Function<String, JsonObject> now) {
        boolean odd = odd(out, name);
        if (entries.isEmpty() && odd) return;
        JsonArray all = new JsonArray();
        // Something other than a list stays, as an entry that cannot be read.
        if (odd) all.add(out.get(name));
        for (Stored entry : entries) {
            all.add(entry.key == null ? entry.raw : entry.write(now.apply(entry.key)));
        }
        out.add(name, all);
    }

    public static JsonObject json(CustomWidget widget) {
        JsonObject o = new JsonObject();
        o.addProperty("id", widget.id());
        widget.name().ifPresent(n -> o.addProperty("name", n));
        JsonArray lines = new JsonArray();
        widget.lines().forEach(l -> lines.add(l.source()));
        o.add("lines", lines);
        widget.showIf().ifPresent(e -> o.addProperty("showIf", e.source()));
        return o;
    }

    public static JsonObject json(Rule rule) {
        JsonObject o = new JsonObject();
        o.addProperty("name", rule.name());
        o.addProperty("enabled", rule.enabled());
        rule.when().chatContains().ifPresent(t -> o.addProperty("chatContains", t));
        rule.when().chatMatches().ifPresent(p -> o.addProperty("chatMatches", p.pattern()));
        rule.when().trigger().ifPresent(t -> o.addProperty("trigger", t.value()));
        rule.condition().ifPresent(e -> o.addProperty("if", e.source()));
        rule.title().ifPresent(t -> o.addProperty("title", t.source()));
        rule.chat().ifPresent(t -> o.addProperty("chat", t.source()));
        rule.soundChoice().ifPresent(choice -> {
            if (choice.cue().isPresent()) o.addProperty("sound", choice.name());
            if (choice.cue().isEmpty() || choice.volume() != 1 || choice.pitch() != 1) {
                o.addProperty("sound_choice", choice.spec());
            }
        });
        if (rule.hide()) {
            o.addProperty("hide", true);
        }
        rule.replace().ifPresent(t -> o.addProperty("replace", t.source()));
        rule.look().heading().ifPresent(t -> o.addProperty("heading", t.source()));
        if (!rule.look().icon().isEmpty()) o.addProperty("icon", rule.look().icon());
        if (rule.look().seconds() > 0) o.addProperty("seconds", rule.look().seconds());
        rule.line().ifPresent(t -> o.addProperty("bar", t.source()));
        rule.toast().ifPresent(t -> o.addProperty("toast", t.source()));
        if (rule.cooldownSeconds() > 0) {
            o.addProperty("cooldown", rule.cooldownSeconds());
        }
        return o;
    }

    private static boolean odd(JsonObject o, String name) {
        return o.has(name) && !o.get(name).isJsonArray() && !o.get(name).isJsonNull();
    }

    private static JsonArray array(JsonObject o, String name) {
        return o.has(name) && o.get(name).isJsonArray() ? o.getAsJsonArray(name) : new JsonArray();
    }

    private static Optional<String> text(JsonObject o, String name) {
        return o.has(name) && !o.get(name).isJsonNull() ? Optional.of(o.get(name).getAsString()) : Optional.empty();
    }

    /** Stops listening and removes the widgets from the HUD. */
    public void stop() {
        subscribe = null;
        detach();
    }

    private void detach() {
        hud = null;
        listeners.forEach(Subscription::close);
        listeners.clear();
        List.copyOf(shown.keySet()).forEach(this::hide);
    }
}
