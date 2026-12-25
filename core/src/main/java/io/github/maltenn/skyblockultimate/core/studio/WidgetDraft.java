package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** A widget while it is edited. A part nobody touched is saved exactly as it was. */
final class WidgetDraft {
    /** What it was made from, or null for a new one. */
    CustomWidget saved;
    String name;
    final List<String> lines;
    /** Null while it always shows. */
    String showIf;
    /** The comparisons being picked, or null while nobody changed the condition here. */
    Conditions picked;
    /** The condition before it was set to always, for when that was a slip. */
    String before;
    Conditions beforePicked;

    WidgetDraft(CustomWidget widget) {
        saved = widget;
        name = widget.title();
        lines = new ArrayList<>(widget.lines().stream().map(Template::source).toList());
        showIf = widget.showIf().map(Expression::source).orElse(null);
    }

    WidgetDraft(String name, List<String> lines, String showIf) {
        this.name = name;
        this.lines = new ArrayList<>(lines);
        this.showIf = showIf;
    }

    /** Why it cannot be saved as it is, in one short line, or empty. */
    String problem(List<CustomWidget> others) {
        // A name that was written by hand and nobody touched here does not hold up another change.
        boolean named = saved == null || !name.equals(saved.title());
        if (name.isBlank()) return "Give it a name";
        if (name.strip().length() > CustomWidget.MAX_NAME) return "The name is too long";
        if (named && others.stream().anyMatch(w -> (saved == null || !w.id().equals(saved.id())) && w.title().equalsIgnoreCase(name.strip()))) {
            return "Another widget has that name";
        }
        if (lines.stream().allMatch(String::isBlank)) return "Write a line or insert a value";
        if (lines.stream().anyMatch(l -> l.length() > Template.MAX_LENGTH)) return "A line is too long";
        if (showIf != null) {
            if (picked != null && !picked.problem().isEmpty()) return picked.problem();
            try {
                Expression.parse(showIf);
            } catch (IllegalArgumentException wrong) {
                return "Only when: " + wrong.getMessage();
            }
        }
        return "";
    }

    boolean changed() {
        return saved == null || !name.equals(saved.title()) && !name.strip().equals(saved.title()) || !showIfSame()
                || !lines.equals(saved.lines().stream().map(Template::source).toList());
    }

    /** Somebody else changed the widget meanwhile: takes over what was not edited here. */
    void rebase(CustomWidget now) {
        if (name.equals(saved.title())) name = now.title();
        if (showIfSame()) showIf = now.showIf().map(Expression::source).orElse(null);
        if (lines.equals(saved.lines().stream().map(Template::source).toList())) {
            lines.clear();
            now.lines().forEach(l -> lines.add(l.source()));
        }
        saved = now;
    }

    private boolean showIfSame() {
        return Optional.ofNullable(showIf).equals(saved.showIf().map(Expression::source));
    }

    CustomWidget build(List<CustomWidget> others) {
        String id = saved != null ? saved.id() : id(name, others);
        String called = name.strip();
        // An untouched name stays absent when it was.
        Optional<String> kept = saved != null && (name.equals(saved.title()) || called.equals(saved.title())) ? saved.name()
                : called.equals(id) ? Optional.empty() : Optional.of(called);
        return new CustomWidget(id, lines.stream().map(Template::parse).toList(),
                Optional.ofNullable(showIf).map(Expression::parse), kept);
    }

    /** The name as the id the commands use, such as {@code coins_per_hour}. */
    static String id(String name, List<CustomWidget> others) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        base = base.isEmpty() ? "widget" : base.substring(0, Math.min(28, base.length()));
        String id = base;
        for (int i = 2; taken(id, others); i++) id = base + "_" + i;
        return id;
    }

    private static boolean taken(String id, List<CustomWidget> others) {
        return others.stream().anyMatch(w -> w.id().equals(id));
    }
}
