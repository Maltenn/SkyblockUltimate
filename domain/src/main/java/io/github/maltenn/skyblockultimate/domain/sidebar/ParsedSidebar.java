package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import java.util.Objects;
import java.util.Optional;

/**
 * What one sidebar said. Each value is empty when its line was not shown this time.
 */
public record ParsedSidebar(
        Sidebar sidebar,
        Optional<Long> purse,
        Optional<Long> bits,
        Optional<String> area,
        Optional<String> server,
        Optional<String> shaftLayout,
        Optional<SkyblockDate> date,
        Optional<String> time,
        Optional<String> profileMode,
        Optional<String> objective,
        Optional<Long> copper,
        Optional<Long> sowdust,
        Optional<Double> motes,
        Optional<Long> northStars) {
    public ParsedSidebar {
        Objects.requireNonNull(sidebar, "sidebar");
    }

    static final class Builder {
        Long purse;
        Long bits;
        String area;
        String server;
        String shaftLayout;
        SkyblockDate date;
        String time;
        String profileMode;
        String objective;
        Long copper;
        Long sowdust;
        Double motes;
        Long northStars;

        ParsedSidebar build(Sidebar sidebar) {
            return new ParsedSidebar(sidebar, Optional.ofNullable(purse), Optional.ofNullable(bits),
                    Optional.ofNullable(area), Optional.ofNullable(server),
                    Optional.ofNullable(shaftLayout), Optional.ofNullable(date),
                    Optional.ofNullable(time), Optional.ofNullable(profileMode), Optional.ofNullable(objective),
                    Optional.ofNullable(copper), Optional.ofNullable(sowdust), Optional.ofNullable(motes),
                    Optional.ofNullable(northStars));
        }
    }
}
