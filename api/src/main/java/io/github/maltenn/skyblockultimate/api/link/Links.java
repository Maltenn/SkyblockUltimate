package io.github.maltenn.skyblockultimate.api.link;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.net.URI;
import java.util.List;

/** Local links only. Opening a browser always requires a player click. */
@Experimental
public interface Links {
    @Experimental
    record Link(String label, URI uri) {
        public Link {
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("Expected an HTTPS URL without credentials");
            }
        }
    }

    /** Adds a chat line with clickable labels and URL previews. */
    void offer(String text, List<Link> links);

    /** Asks before opening, returning to the previous screen on either choice. */
    void confirm(Link link);
}
