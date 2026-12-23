package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;

/**
 * One piece of a set for {@link Element.WornSet}.
 *
 * @param itemId its SkyBlock id, empty for no piece; drawn from the item list when {@code look} is empty
 * @param look the real item's dye, trim, skin and glint, from {@code api.item.WornLooks}
 */
@Experimental
public record WornPiece(String itemId, Optional<Look> look) {
    public static final WornPiece NONE = new WornPiece("", Optional.empty());

    /** An item as the game sent it. Opaque: only the platform that made it can draw it. Equal items are equal. */
    @Experimental
    public interface Look {
    }

    public WornPiece {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(look, "look");
    }

    public boolean empty() {
        return itemId.isEmpty();
    }
}
