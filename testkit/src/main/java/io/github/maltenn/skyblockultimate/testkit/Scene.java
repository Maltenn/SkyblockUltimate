package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The lasting part of what the server last showed on this connection: place, profile, sidebar and tab list. */
final class Scene {
    private static final Pattern SERVER_ID = Pattern.compile("\\d\\d/\\d\\d/\\d\\d m(\\d+[A-Z]+)\\b");
    private Facts.HypixelHello hello = new Facts.HypixelHello("PRODUCTION");
    private Facts.Location location;
    private Facts.Chat profile;
    private Facts.Chat profileId;
    private String lastProfile;
    private String lastId;
    private Facts.Scoreboard sidebar;
    private Facts.TabList tab;
    private final Map<Class<?>, Event> items = new LinkedHashMap<>();

    /** What the player carries and wears, which the client reads again on every connection. */
    void items(Event reading) {
        items.put(reading.getClass(), reading);
    }

    List<Event> items() {
        return List.copyOf(items.values());
    }

    /** Returns whether the fact names another profile than before. */
    boolean see(Fact fact) {
        boolean other = false;
        switch (fact) {
            case Facts.Connection ignored -> {
                location = null;
                profile = null;
                profileId = null;
                sidebar = null;
                tab = null;
            }
            case Facts.HypixelHello next -> hello = next;
            case Facts.Location next -> {
                if (location != null && !location.serverName().equals(next.serverName())) {
                    sidebar = null;
                    tab = null;
                }
                location = next;
            }
            case Facts.Scoreboard next -> {
                String server = server(next);
                if (sidebar != null && server != null && !server.equals(server(sidebar))) {
                    tab = null;
                }
                sidebar = next;
            }
            case Facts.TabList next -> tab = next;
            case Facts.Chat chat when !chat.actionBar() -> {
                String text = chat.text().plain();
                if (text.startsWith("You are playing on profile:") || text.startsWith("Your profile was changed to:")) {
                    other = lastProfile != null && !lastProfile.equals(text);
                    lastProfile = text;
                    profile = chat;
                } else if (text.startsWith("Profile ID:")) {
                    other = lastId != null && !lastId.equals(text);
                    lastId = text;
                    profileId = chat;
                }
            }
            default -> {
            }
        }
        return other;
    }

    boolean onSkyblock() {
        return location != null && "SKYBLOCK".equals(location.serverType());
    }

    boolean profileKnown() {
        return profileId != null
                && ProfileState.PROFILE_ID.compiled().matcher(profileId.text().plain()).matches();
    }

    static boolean namesProfile(Fact fact) {
        return fact instanceof Facts.Chat chat && (chat.text().plain().startsWith("Profile ID:")
                || chat.text().plain().startsWith("You are playing on profile:")
                || chat.text().plain().startsWith("Your profile was changed to:"));
    }

    /**
     * The same place on a new connection, in the order the live recordings have. It is the same server too:
     * a boss that is up in another lobby would be news.
     */
    List<Fact> again() {
        List<Fact> facts = new ArrayList<>(landing());
        facts.addAll(known(profile, profileId));
        facts.addAll(screen());
        return facts;
    }

    /** The first facts of a new connection to the same place. */
    List<Fact> landing() {
        return List.of(new Facts.Connection(true), hello, sameServerAsTheSidebar());
    }

    /** The tab list and sidebar of the place. */
    List<Fact> screen() {
        return known(tab, sidebar);
    }

    /** The two profile lines in chat. A test that never sent them gets some, under the name on screen. */
    List<Fact> profileLines(String shown) {
        return List.of(profile != null ? profile : line("You are playing on profile: " + shown),
                profileId != null ? profileId : line("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"));
    }

    boolean identified() {
        return profileId != null;
    }

    private static Fact line(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    private static List<Fact> known(Fact... facts) {
        return Stream.of(facts).filter(Objects::nonNull).toList();
    }

    /** Some tests change only the sidebar's server id ({@code m13DV} for the location {@code mini13DV}). */
    private Facts.Location sameServerAsTheSidebar() {
        String server = sidebar == null ? null : server(sidebar);
        return server == null ? location : new Facts.Location("mini" + server, location.serverType(),
                location.lobbyName(), location.mode(), location.map());
    }

    private static String server(Facts.Scoreboard sidebar) {
        for (GameText line : sidebar.lines()) {
            Matcher id = SERVER_ID.matcher(line.plain());
            if (id.find()) {
                return id.group(1);
            }
        }
        return null;
    }
}
