package org.telegram.ui.maktub.feed;

/**
 * The darkness behind a caption: even and strong where the words are, so that a picture's own letters do not mix with
 * them, and above them a long soft slope that ends in nothing. Plain Java, no Android.
 */
final class FeedShade {

    private static final int STEPS = 8;
    /** With white behind it, this leaves white words a contrast of about 11 to 1. */
    static final float WORDS = 0.8f, FLOOR = 0.88f;

    final float[] at = new float[STEPS + 3];
    final float[] alpha = new float[STEPS + 3];

    /** Heights from the bottom of the page: the caption's top and, over it, the length of the slope. */
    FeedShade(float height, float caption, float slope) {
        final float words = Math.min(1f, caption / height), end = Math.min(1f, (caption + slope) / height);
        alpha[0] = FLOOR;
        for (int i = 0; i <= STEPS; i++) {
            final float t = i / (float) STEPS;
            at[i + 1] = words + (end - words) * t;
            alpha[i + 1] = WORDS * (1f - t * t * (3f - 2f * t));
        }
        at[STEPS + 2] = 1f;
    }
}
