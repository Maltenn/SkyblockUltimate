package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NoticeBoardTest {
    private static Notice notice(String id, Notice.Severity severity) {
        return new Notice(Id.of(id), severity, "Title", "Text", VersionRange.ALL, Optional.empty());
    }

    private static List<String> ids(List<Notice> notices) {
        return notices.stream().map(n -> n.id().value()).toList();
    }

    @Test
    void announcesOncePerSessionAndPinsOnlyWarnings() {
        NoticeBoard board = new NoticeBoard(List.of());
        Notice info = notice("info", Notice.Severity.INFO);
        Notice update = notice("update", Notice.Severity.CRITICAL);

        assertEquals(List.of("info", "update"), ids(board.update(List.of(info, update))));
        assertEquals(List.of(), board.update(List.of(info, update)), "a refresh does not repeat them");
        assertEquals(List.of("update"), ids(board.pinned()));
    }

    @Test
    void dismissedNoticesStayQuietInLaterSessions() {
        NoticeBoard board = new NoticeBoard(List.of());
        Notice update = notice("update", Notice.Severity.WARNING);
        board.update(List.of(update));
        assertEquals(1, board.dismissAll());
        assertEquals(0, board.dismissAll());
        assertTrue(board.pinned().isEmpty());

        NoticeBoard next = new NoticeBoard(board.dismissed());
        assertEquals(List.of(), next.update(List.of(update, notice("other", Notice.Severity.WARNING))).stream()
                .filter(n -> n.id().value().equals("update")).toList());
        assertEquals(List.of("other"), ids(next.pinned()));
        assertEquals(2, next.current().size(), "/sbu notices still lists dismissed ones");
    }

    @Test
    void wrapsAtSpacesAndSplitsLongWords() {
        assertEquals(List.of("Please update", "to 0.3.1 now"), NoticeBoard.wrap("Please update to 0.3.1 now", 13));
        assertEquals(List.of("abcde", "fgh x"), NoticeBoard.wrap("abcdefgh x", 5));
    }
}
