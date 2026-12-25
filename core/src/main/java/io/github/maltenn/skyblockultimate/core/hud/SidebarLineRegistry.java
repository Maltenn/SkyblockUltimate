package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.BitSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Internal
public final class SidebarLineRegistry implements SidebarLines {
    private static final int MAX_TEXT = 48;
    private static final Pattern COLOR = Pattern.compile("&(?=[0-9a-fr])");

    private final ClientThread thread;
    private final ErrorSink errors;
    private final Values values;
    private final LinkedHashMap<Object, Entry> owners = new LinkedHashMap<>();
    private final Map<String, Template> templates = new LinkedHashMap<>();
    private final Set<Id> reported = new HashSet<>();
    private boolean available = true;

    private record Entry(Id owner, Arranger arranger) {}

    public SidebarLineRegistry(ClientThread thread, ErrorSink errors, Values values) {
        this.thread = thread;
        this.errors = errors;
        this.values = values;
    }

    @Override
    public Subscription arrange(Id owner, Arranger arranger) {
        thread.check("SidebarLines.arrange");
        Object key = new Object();
        owners.put(key, new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(arranger)));
        return () -> owners.remove(key);
    }

    public boolean isEmpty() {
        return owners.isEmpty();
    }

    @Override
    public boolean available() {
        return available;
    }

    /** Set by the platform once it knows whether its hooks are in. */
    public void setAvailable(boolean available) {
        this.available = available;
    }

    /** The lines to show, or empty to leave the server's as they are. */
    public Optional<List<Row>> rows(Sidebar board) {
        if (owners.isEmpty()) {
            return Optional.empty();
        }
        Entry entry = owners.lastEntry().getValue();
        try {
            List<Row> rows = List.copyOf(entry.arranger().arrange(board));
            check(rows, board.lines().size());
            return Optional.of(rows);
        } catch (RuntimeException | LinkageError e) {
            if (reported.add(entry.owner())) {
                errors.report(entry.owner(), "scoreboard lines", e);
            }
            return Optional.empty();
        }
    }

    private static void check(List<Row> rows, int lines) {
        if (rows.size() > MAX) {
            throw new IllegalArgumentException("More than " + MAX + " scoreboard lines");
        }
        BitSet used = new BitSet();
        for (Row row : rows) {
            if (row instanceof Kept(int index)) {
                if (index < 0 || index >= lines || used.get(index)) {
                    throw new IllegalArgumentException("Scoreboard line " + index + " is missing or used twice");
                }
                used.set(index);
            }
        }
    }

    @Override
    public Optional<String> fill(String text) {
        thread.check("SidebarLines.fill");
        Template template = templates.get(text);
        if (template == null) {
            template = Template.parse(COLOR.matcher(text).replaceAll("§"));
            template.names().forEach(SidebarLineRegistry::id);
            if (templates.size() >= 64) {
                templates.clear();
            }
            templates.put(text, template);
        }
        if (!template.names().isEmpty() && template.names().stream().map(this::value).noneMatch(SidebarLineRegistry::says)) {
            return Optional.empty();
        }
        String filled = template.render(this::value).strip();
        if (filled.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(filled.length() <= MAX_TEXT ? filled : filled.substring(0, MAX_TEXT - 1) + "…");
    }

    private Object value(String name) {
        return values.get(id(name)).orElse(null);
    }

    private static boolean says(Object value) {
        return value != null && !value.toString().isBlank() && !(value instanceof Number number && number.doubleValue() == 0);
    }

    private static Id id(String name) {
        try {
            return Id.of(name);
        } catch (IllegalArgumentException wrong) {
            throw new IllegalArgumentException("There is no value " + name + ", names look like skyblock.bank");
        }
    }
}
