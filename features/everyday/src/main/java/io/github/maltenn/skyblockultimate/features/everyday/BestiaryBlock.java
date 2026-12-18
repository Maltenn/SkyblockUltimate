package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class BestiaryBlock {
    record Summary(String line, int from, int to, String closedBy) {}

    private final InstantSource clock;
    private final Alerts alerts;
    private final CompactLines lines;
    private final Consumer<Summary> completed;
    private final List<String> body = new ArrayList<>();
    private Instant opened;
    private String title;
    private boolean hover;

    BestiaryBlock(InstantSource clock, Alerts alerts, CompactLines lines, Consumer<Summary> completed) {
        this.clock = clock;
        this.alerts = alerts;
        this.lines = lines;
        this.completed = completed;
    }

    boolean open() {
        return opened != null;
    }

    void start(String text, boolean showHover) {
        title = text;
        opened = clock.instant();
        hover = showHover;
    }

    void expire() {
        if (!open()) return;
        Instant now = clock.instant();
        if (now.isBefore(opened) || !now.isBefore(opened.plusSeconds(2))) close("timeout");
    }

    Decision collect(String line) {
        if (body.size() == 15 || lines.player(line)) {
            close("limit");
            return Decision.KEEP;
        }
        body.add(line.trim());
        return Decision.HIDE;
    }

    Decision close(String reason) {
        if (!open()) return Decision.KEEP;
        opened = null;
        String first = body.stream().filter(s -> !s.isBlank()).findFirst().orElse("");
        if (first.isEmpty()) {
            body.clear();
            alerts.chat(title);
            return Decision.KEEP;
        }
        // A family can also end in an arrow. Prefer the last transition in the block.
        var milestone = new CompactLines.Milestone(-1, -1);
        for (String line : body) milestone = lines.milestone(line).orElse(milestone);
        var spans = new ArrayList<Span>();
        spans.add(new Span("Bestiary ", 0xFFAA00, true));
        spans.add(new Span(first, 0xFFFFFF, false));
        if (milestone.from() >= 0) {
            spans.add(new Span(" · Milestone " + milestone.from() + "➡" + milestone.to(), 0x55FFFF, false));
        }
        String detail = hover ? title + "\n" + String.join("\n", body) + "\nOpen /bestiary for details" : "";
        body.clear();
        var decision = Decision.styled(List.copyOf(spans), detail);
        boolean replace = reason.equals("border");
        if (!replace) alerts.chat(decision.replacement().orElseThrow(), detail);
        completed.accept(new Summary(first, milestone.from(), milestone.to(), reason));
        return replace ? decision : Decision.KEEP;
    }
}
