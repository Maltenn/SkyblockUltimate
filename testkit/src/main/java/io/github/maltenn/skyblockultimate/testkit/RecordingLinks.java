package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.link.Links;
import java.util.ArrayList;
import java.util.List;

public final class RecordingLinks implements Links {
    public record Offer(String text, List<Link> links) {}

    private final List<Offer> offers = new ArrayList<>();
    private final List<Link> confirmations = new ArrayList<>();

    @Override
    public void offer(String text, List<Link> links) {
        offers.add(new Offer(text, List.copyOf(links)));
    }

    @Override
    public void confirm(Link link) {
        confirmations.add(link);
    }

    public List<Offer> offers() {
        return List.copyOf(offers);
    }

    public List<Link> confirmations() {
        return List.copyOf(confirmations);
    }
}
