package org.telegram.ui.Components;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HintEditTextTest {

    private static final String HINT = "00 000 00 00";
    private static final String NUMBER = "99 801 23 45";

    /** Digits of different widths, as in a font without tabular figures. */
    private static float width(String text, int start, int end) {
        float width = 0;
        for (int i = start; i < end; i++) {
            final char c = text.charAt(i);
            width += c == ' ' ? 5 : 20 + (c - '0');
        }
        return width;
    }

    private static float x(int index, int typed, float padding) {
        final String text = NUMBER.substring(0, typed);
        return HintEditText.characterX(index, typed, padding, offset -> width(text, 0, offset), (start, end) -> width(HINT, start, end));
    }

    @Test
    public void theHintOfAnEmptyFieldBeginsAtThePadding() {
        for (float padding : new float[]{0, 4, 14, 45}) {
            assertEquals(padding, x(0, 0, padding), 0);
        }
    }

    @Test
    public void theHintBeginsWhereTheTypedTextEnds() {
        for (float padding : new float[]{0, 4, 14, 45}) {
            // forth as when typing and back as when deleting
            for (int step = 0; step < HINT.length() * 2; step++) {
                final int typed = step < HINT.length() ? step : HINT.length() * 2 - 1 - step;
                assertEquals("typed " + typed, padding + width(NUMBER, 0, typed), x(typed, typed, padding), 0);
            }
        }
    }

    @Test
    public void theRestOfTheHintFollowsWithoutGaps() {
        for (int typed = 0; typed < HINT.length(); typed++) {
            for (int index = typed + 1; index < HINT.length(); index++) {
                assertEquals(x(index - 1, typed, 45) + width(HINT, index - 1, index), x(index, typed, 45), .001f);
            }
        }
    }

    @Test
    public void aHintBehindTheTextStandsUnderItsCharacter() {
        assertEquals(45 + width(NUMBER, 0, 3), x(3, 5, 45), 0);
    }
}
