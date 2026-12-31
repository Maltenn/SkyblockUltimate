package io.github.maltenn.skyblockultimate.core.alert;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Client ticks. Waiting cards start their lifetime only when a slot opens. */
final class ToastStack {
    /**
     * What a card shows. {@code left} counts down in twentieths of its time, for the line under it, and
     * {@code closing} says that the next look at the clock takes it away. {@code best} marks a new best.
     */
    record Card(String item, String title, String text, long count, int left, boolean closing, boolean best) {
        Card(String item, String title, String text, long count, int left, boolean closing) {
            this(item, title, text, count, left, closing, false);
        }

        Card(String item, String title, String text, long count, int left) {
            this(item, title, text, count, left, false);
        }

        Card(String title, String text, long count) {
            this("", title, text, count, STEPS);
        }

        private Card at(int steps, boolean last) {
            return steps == left && last == closing ? this : new Card(item, title, text, count, steps, last, best);
        }
    }

    /** How often the clock is looked at while a card shows. */
    static final int EVERY = 5;

    static final int STEPS = 20;

    private record Entry(Card card, long expires, int duration) {}
    private record Request(String item, String title, String text, int duration, boolean best) {}

    private final List<Entry> visible = new ArrayList<>(3);
    private final ArrayDeque<Request> waiting = new ArrayDeque<>();
    private final ArrayDeque<Long> starts = new ArrayDeque<>();

    void offer(long now, String title, String text, int duration) {
        offer(now, "", title, text, duration);
    }

    void offer(long now, String item, String title, String text, int duration) {
        offer(now, item, title, text, duration, false);
    }

    void offer(long now, String item, String title, String text, int duration, boolean best) {
        advance(now);
        Request request = new Request(item, title, text, duration, best);
        if (merge(now, request)) {
            return;
        }
        if (starts.size() < 4 && waiting.isEmpty()) {
            show(now, request);
        } else {
            if (waiting.size() == 10) {
                waiting.removeFirst();
            }
            waiting.addLast(request);
        }
    }

    void advance(long now) {
        visible.removeIf(entry -> entry.expires <= now);
        visible.replaceAll(entry -> entry.card.item.isEmpty() ? entry : new Entry(
                entry.card.at((int) Math.ceilDiv((entry.expires - now) * STEPS, (long) entry.duration),
                        entry.expires - now <= EVERY),
                entry.expires, entry.duration));
        while (!starts.isEmpty() && starts.getFirst() <= now - 20) {
            starts.removeFirst();
        }
        while (!waiting.isEmpty() && starts.size() < 4 && visible.size() < 3) {
            Request request = waiting.removeFirst();
            if (!merge(now, request)) {
                show(now, request);
            }
        }
    }

    private boolean merge(long now, Request request) {
        for (int i = 0; i < visible.size(); i++) {
            Card card = visible.get(i).card;
            if (card.title.equals(request.title) && card.text.equals(request.text)) {
                visible.remove(i);
                visible.addFirst(new Entry(new Card(card.item, card.title, card.text, card.count + 1, STEPS, false, card.best), now + request.duration, request.duration));
                return true;
            }
        }
        return false;
    }

    private void show(long now, Request request) {
        if (visible.size() == 3) {
            visible.removeLast();
        }
        visible.addFirst(new Entry(new Card(request.item, request.title, request.text, 1, STEPS, false, request.best), now + request.duration, request.duration));
        starts.addLast(now);
    }

    int size() {
        return visible.size();
    }

    Card card(int index) {
        return visible.get(index).card;
    }

    List<Card> cards() {
        return visible.stream().map(Entry::card).toList();
    }
}
