package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.List;

/**
 * An element after layout: its size and where each child sits, relative to this node's top-left
 * corner. Built only when the element tree changes.
 */
public record LayoutNode(Element element, float width, float height, List<LayoutNode> children,
                         float[] childX, float[] childY) {
    static final float[] NONE = new float[0];

    static LayoutNode leaf(Element element, float width, float height) {
        return new LayoutNode(element, width, height, List.of(), NONE, NONE);
    }
}
