package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "garden.mayor_badge")
public final class MayorBadge implements Feature {
    // Legendary visitors in SkyHanni-REPO constants/Garden.json, visitors (MIT).
    private static final List<String> MAYORS = List.of("Aatrox", "Cole", "Diana", "Diaz", "Finnegan", "Foxy", "Marina", "Paul");
    static final ValueKey<Long> SERVED = ValueKey.of("garden.mayors_served", Long.class);
    static final ValueKey<String> MISSING = ValueKey.of("garden.mayors_missing", String.class);
    static final Id NEW = Id.of("garden.mayor_served");

    private enum Status { MISSING, SERVED }
    private final Map<String, Status> known = new HashMap<>();
    private final Set<String> pending = new LinkedHashSet<>();
    private Tracker tracker;
    private MenuPanels panels;
    private boolean identified;
    private Triggers triggers;
    private ValuePublisher<Long> served;
    private ValuePublisher<String> missing;
    private Menu page;
    private String visitor;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        panels = context.service(MenuPanels.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        served = context.own(values.publish(SERVED));
        missing = context.own(values.publish(MISSING));
        ProfileSwitch.on(context, () -> {
            known.clear();
            pending.clear();
            page = null;
            panels.refresh();
            identified = false;
            publish();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.isPresent())));
        profile(values.get(SkyblockValues.PROFILE_ID).isPresent());

        context.own(context.service(ChatPatterns.class).on(context.featureId(), VisitorLogPatterns.ACCEPTED, match -> {
            if (!"LEGENDARY".equalsIgnoreCase(match.group("rarity")) || !Islands.own(values, "garden")) return;
            String name = mayor(GardenTab.name(match.group("name")));
            if (name == null || known.get(name) == Status.SERVED) return;
            record(name, Status.SERVED);
            publish();
            if (identified) fire(name, count());
            else pending.add(name);
        }));
        context.own(panels.add(context.featureId(), contents ->
                page != null && contents.menu().orElse(null) == page ? panel : Element.EMPTY));
        context.on(MenuChanged.class, event -> read(event.menu(), values));
        read(context.service(SkyblockState.class).menu(), values);

        var election = context.service(Election.class);
        var clock = context.service(InstantSource.class);
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, icon) -> {
            if (!menu.type().equals("calendar")) return List.of();
            var office = election.office(clock.instant()).orElse(null);
            if (office == null || known.get(mayor(office.name())) != Status.MISSING
                    || !icon.name().equalsIgnoreCase("Mayor " + office.name())) return List.of();
            int end = icon.lore().size() - 1;
            // The minister's lines may stand right above, so these name the mayor.
            return List.of(new MenuLine(end, new TooltipLine("", TooltipLine.GRAY)),
                    new MenuLine(end, new TooltipLine(office.name() + ": not served in the Garden yet", TooltipLine.GRAY)),
                    new MenuLine(end, new TooltipLine("Invite with a Bachelor's Rose", TooltipLine.GRAY)));
        }));
    }

    private static String mayor(String visitor) {
        String plain = visitor.regionMatches(true, 0, "Mayor ", 0, 6) ? visitor.substring(6) : visitor;
        for (String name : MAYORS) if (name.equalsIgnoreCase(plain)) return name;
        return null;
    }

    // The first menu or chat can precede the profile id. Check saved history before firing any news.
    private void profile(boolean ready) {
        identified = ready;
        if (ready) {
            for (String name : MAYORS) {
                String saved = tracker.label(name).orElse("");
                if (saved.equals("served")) {
                    known.put(name, Status.SERVED);
                    pending.remove(name);
                } else if (saved.equals("missing")) {
                    known.putIfAbsent(name, Status.MISSING);
                }
                if (known.containsKey(name)) save(name);
            }
        }
        publish();
        if (ready) {
            long before = count() - pending.size();
            for (String name : pending) fire(name, ++before);
            pending.clear();
        }
    }

    private void record(String name, Status status) {
        if (name == null || known.get(name) == Status.SERVED || known.get(name) == status) return;
        known.put(name, status);
        if (identified) save(name);
    }

    private void save(String name) {
        String value = known.get(name) == Status.SERVED ? "served" : "missing";
        if (!tracker.label(name).orElse("").equals(value)) tracker.setLabel(name, value);
    }

    private void fire(String name, long total) {
        triggers.fire(NEW, Map.of("name", name, "count", total));
    }

    private long count() {
        return known.values().stream().filter(s -> s == Status.SERVED).count();
    }

    private void read(Optional<Menu> open, Values values) {
        page = null;
        visitor = null;
        if (open.isEmpty() || !Islands.own(values, "garden")) return;
        Menu menu = open.get();
        var book = LogbookRead.read(menu);
        if (book.isPresent()) {
            for (var entry : book.get().entries()) {
                record(mayor(entry.name()), entry.accepted() > 0 ? Status.SERVED : Status.MISSING);
            }
        } else {
            visitor = VisitorOffer.visitor(menu).map(MayorBadge::mayor).orElse(null);
            if (visitor == null) return;
            var accepted = VisitorWorldPatterns.OFFERS_ACCEPTED.compiled().matcher("");
            for (var item : menu.items()) {
                for (String line : item.lore()) {
                    if (accepted.reset(line.strip()).matches()) {
                        String digits = accepted.group("count").replace(",", "");
                        record(visitor, digits.chars().allMatch(c -> c == '0') ? Status.MISSING : Status.SERVED);
                    }
                }
            }
        }
        page = menu;
        publish();
    }

    private void publish() {
        long total = count();
        served.set(total);
        var left = MAYORS.stream().filter(name -> known.get(name) == Status.MISSING).toList();
        missing.set(String.join(", ", left));
        if (page == null) return;
        panels.refresh();
        String progress = total + "/8" + next(total);
        if (visitor != null) {
            String status = switch (known.get(visitor)) {
                case SERVED -> "Already served";
                case MISSING -> "New for the badge";
                case null -> "Not seen";
            };
            panel = Ui.card(Ui.line(status + " · " + progress));
        } else {
            var rows = new ArrayList<Element>();
            rows.add(Ui.line("Mayors " + progress));
            list(rows, "Not served", left);
            list(rows, "Not seen", MAYORS.stream().filter(name -> !known.containsKey(name)).toList());
            panel = Ui.card(Ui.header("Voter's Badge"), rows);
        }
    }

    private static void list(List<Element> rows, String label, List<String> names) {
        if (names.isEmpty()) return;
        rows.add(Ui.hint(label));
        for (int i = 0; i < names.size(); i += 4) {
            rows.add(Ui.line(String.join(", ", names.subList(i, Math.min(i + 4, names.size())))));
        }
    }

    private static String next(long total) {
        for (int goal : List.of(1, 3, 5, 8)) if (total < goal) return " · Next at " + goal;
        return "";
    }
}
