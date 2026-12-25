package io.github.maltenn.skyblockultimate.core.data;

import java.net.http.HttpHeaders;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** How long a server asks us to stay away: the {@code Retry-After} header, in seconds or as a date. */
public final class RetryAfter {
    private RetryAfter() {
    }

    /**
     * @param now this PC's time, used for a date only when the server does not send its own
     * @param most the longest wait to believe; a larger number means this
     * @return zero without the header, or when it is in the past or unreadable
     */
    public static Duration read(HttpHeaders headers, Instant now, Duration most) {
        String text = headers.firstValue("Retry-After").orElse("").strip();
        Duration asked = Duration.ZERO;
        if (text.matches("[0-9]+")) {
            asked = text.length() > 9 ? most : Duration.ofSeconds(Long.parseLong(text));
        } else {
            Optional<Instant> until = date(text);
            if (until.isPresent()) {
                // Both dates by the server's clock: ours may be hours off.
                asked = Duration.between(served(headers).orElse(now), until.get());
            }
        }
        return asked.isNegative() ? Duration.ZERO : asked.compareTo(most) > 0 ? most : asked;
    }

    /** The server's own time when it answered: its {@code Date} header. */
    static Optional<Instant> served(HttpHeaders headers) {
        return headers.firstValue("Date").flatMap(RetryAfter::date);
    }

    private static Optional<Instant> date(String text) {
        try {
            return Optional.of(Instant.from(DateTimeFormatter.RFC_1123_DATE_TIME.parse(text)));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
