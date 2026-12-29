package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** The words in an element, lines separated by {@code " | "}, for notes and reports. */
public final class ElementText {
    private ElementText() {
    }

    public static String of(Element element) {
        List<String> lines = new ArrayList<>();
        collect(element, lines);
        return String.join(" | ", lines);
    }

    private static void collect(Element element, List<String> lines) {
        switch (element) {
            case Element.Text text -> {
                String line = text.spans().stream().map(Span::text).collect(Collectors.joining()).strip();
                if (!line.isEmpty()) {
                    lines.add(line);
                }
            }
            case Element.Reveal reveal -> {
                lines.add(reveal.title());
                if (!reveal.line().isEmpty()) {
                    lines.add(reveal.line());
                }
            }
            case Element.Box box -> collect(box.child(), lines);
            case Element.Flex flex -> collect(flex.child(), lines);
            case Element.Columns row -> {
                List<String> parts = new ArrayList<>();
                collect(row.label(), parts);
                row.cells().forEach(cell -> collect(cell, parts));
                if (!parts.isEmpty()) {
                    lines.add(String.join("  ", parts));
                }
            }
            case Element.Stack stack -> stack.children().forEach(child -> collect(child, lines));
            case Element.Flow flow -> {
                if (!flow.horizontal()) {
                    flow.children().forEach(child -> collect(child, lines));
                    return;
                }
                List<String> parts = new ArrayList<>();
                flow.children().forEach(child -> collect(child, parts));
                if (!parts.isEmpty()) {
                    lines.add(String.join("  ", parts));
                }
            }
            default -> { }
        }
    }
}
