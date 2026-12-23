package com.jjkfruits.story.client;

import net.minecraft.util.FormattedCharSequence;

/** Wrapped lines that appear letter by letter. */
final class Text {
    private Text() {
    }

    static int length(FormattedCharSequence line) {
        int[] n = {0};
        line.accept((position, style, codepoint) -> {
            n[0]++;
            return true;
        });
        return n[0];
    }

    /** The first {@code letters} of the line, styles kept. */
    static FormattedCharSequence first(FormattedCharSequence line, int letters) {
        return sink -> {
            int[] left = {letters};
            return line.accept((position, style, codepoint) -> left[0]-- > 0 && sink.accept(position, style, codepoint));
        };
    }
}
