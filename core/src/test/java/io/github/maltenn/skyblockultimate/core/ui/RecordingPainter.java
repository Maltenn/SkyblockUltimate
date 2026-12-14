package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Records painter calls as short strings, for assertions. */
public final class RecordingPainter implements Painter {
    public final List<String> calls = new ArrayList<>();

    private static String n(float v) {
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.2f", v);
    }

    private static String c(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    @Override
    public void fillRect(float x, float y, float w, float h, float radius, int argb) {
        calls.add("fill " + n(x) + "," + n(y) + " " + n(w) + "x" + n(h) + " " + c(argb));
    }

    @Override
    public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
        calls.add("stroke " + n(x) + "," + n(y) + " " + n(w) + "x" + n(h) + " " + c(argb));
    }

    @Override
    public void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow) {
        calls.add("text " + text + " " + n(x) + "," + n(y) + " " + c(argb));
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        calls.add("item " + itemId + " " + n(x) + "," + n(y));
    }

    @Override
    public void pushClip(float x, float y, float w, float h) {
        calls.add("clip " + n(x) + "," + n(y) + " " + n(w) + "x" + n(h));
    }

    @Override
    public void popClip() {
        calls.add("unclip");
    }

    @Override
    public void pushTransform(float tx, float ty, float scale) {
        calls.add("transform " + n(tx) + "," + n(ty) + " x" + n(scale));
    }

    @Override
    public void popTransform() {
        calls.add("untransform");
    }
}
