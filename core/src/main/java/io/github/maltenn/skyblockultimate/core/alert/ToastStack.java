package io.github.maltenn.skyblockultimate.core.alert;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Client ticks. Waiting cards start their lifetime only when a slot opens. */
final class ToastStack {
    record Card(String title, String text, long count) {}
    private record Entry(Card card, long expires) {}
    private record Request(String title, String text, int duration) {}

    private final List<Entry> visible = new ArrayList<>(3);
    private final ArrayDeque<Request> waiting = new ArrayDeque<>();
    private final ArrayDeque<Long> starts = new ArrayDeque<>();

    void offer(long now, String title, String text, int duration) {
        advance(now);
        Request request = new Request(title, text, duration);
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
                visible.addFirst(new Entry(new Card(card.title, card.text, card.count + 1), now + request.duration));
                return true;
            }
        }
        return false;
    }

    private void show(long now, Request request) {
        if (visible.size() == 3) {
            visible.removeLast();
        }
        visible.addFirst(new Entry(new Card(request.title, request.text, 1), now + request.duration));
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
