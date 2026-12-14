package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which data-repository notices a player sees and when (docs/data-repo.md, "Notices").
 *
 * <ul>
 *   <li>Every notice is announced once per session in chat, unless the player dismissed it.
 *   <li>Warning and critical notices also stay on screen as a HUD panel until dismissed.
 *   <li>Dismissing is remembered across sessions by notice id; a new message needs a new id.
 * </ul>
 *
 * Pure logic, client thread only; the platform draws it and stores the dismissed ids.
 */
public final class NoticeBoard {
    /** Dismissed ids kept at most; older ones are forgotten first. */
    static final int MAX_REMEMBERED = 500;

    private final LinkedHashSet<Id> dismissed;
    private final Set<Id> announced = new LinkedHashSet<>();
    private List<Notice> current = List.of();

    public NoticeBoard(List<Id> dismissed) {
        this.dismissed = new LinkedHashSet<>(dismissed);
    }

    /**
     * Takes the notices that apply now.
     *
     * @return those to announce in chat now: new this session and not dismissed
     */
    public List<Notice> update(List<Notice> notices) {
        current = List.copyOf(notices);
        List<Notice> fresh = new ArrayList<>();
        for (Notice notice : current) {
            if (!dismissed.contains(notice.id()) && announced.add(notice.id())) {
                fresh.add(notice);
            }
        }
        return fresh;
    }

    /** Warning and critical notices not dismissed: what the HUD panel shows. */
    public List<Notice> pinned() {
        return current.stream()
                .filter(n -> n.severity() != Notice.Severity.INFO)
                .filter(n -> !dismissed.contains(n.id()))
                .toList();
    }

    /** Every notice that applies now, dismissed or not, for {@code /sbu notices}. */
    public List<Notice> current() {
        return current;
    }

    public boolean isDismissed(Notice notice) {
        return dismissed.contains(notice.id());
    }

    /**
     * Dismisses every current notice.
     *
     * @return how many were newly dismissed; 0 means nothing changed and nothing needs saving
     */
    public int dismissAll() {
        int count = 0;
        for (Notice notice : current) {
            if (dismissed.add(notice.id())) {
                count++;
            }
        }
        while (dismissed.size() > MAX_REMEMBERED) {
            dismissed.remove(dismissed.iterator().next());
        }
        return count;
    }

    /** The ids to store, oldest first. */
    public List<Id> dismissed() {
        return List.copyOf(dismissed);
    }

    /** Splits plain text into lines of at most {@code width} characters, at spaces where possible. */
    public static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            while (word.length() > width) {
                if (!line.isEmpty()) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                lines.add(word.substring(0, width));
                word = word.substring(width);
            }
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(word);
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }
}
