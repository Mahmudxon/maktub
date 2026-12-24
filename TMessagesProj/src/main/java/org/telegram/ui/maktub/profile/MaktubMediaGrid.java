package org.telegram.ui.maktub.profile;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * Where the pictures of a media grid are inside their cells. The cells share the whole width of the list equally
 * (the change of the number of columns counts on it), the margins at the sides and the gaps are inside them.
 */
public final class MaktubMediaGrid {

    private MaktubMediaGrid() {
    }

    public static float margin() {
        return dpf2(MaktubTokens.pageMargin());
    }

    public static float gap(int columns) {
        return dpf2(columns >= 9 ? 1 : columns >= 5 ? 2 : 4);
    }

    public static float imageWidth(float listWidth, int columns) {
        return (listWidth - margin() * 2 - gap(columns) * (columns - 1)) / columns;
    }

    /** From the left of the cell to its picture; below zero where the picture begins in the cell before. */
    public static float imageLeft(float listWidth, int columns, int column) {
        return margin() + column * (imageWidth(listWidth, columns) + gap(columns)) - column * listWidth / columns;
    }

    /** The height of a cell: the picture and the gap under it. */
    public static float cellHeight(float listWidth, int columns, boolean story) {
        return imageWidth(listWidth, columns) * (story ? 1.25f : 1f) + gap(columns);
    }

    /** {@link #cellHeight} between two numbers of columns, of pictures with this width. */
    public static float cellHeight(float imageWidth, int fromColumns, int toColumns, float progress, boolean story) {
        return imageWidth * (story ? 1.25f : 1f) + AndroidUtilities.lerp(gap(fromColumns), gap(toColumns), progress);
    }

    public static float innerRadius(int columns) {
        return dpf2(columns >= 9 ? 2 : columns >= 5 ? 4 : 6);
    }

    /** The corners of the whole grid. */
    public static float outerRadius(int columns) {
        return columns >= 5 ? dpf2(MaktubTokens.radiusImage()) : dpf2(MaktubSkin.isOneUi() ? 28 : MaktubSkin.isHyperOs() ? 20 : 18);
    }
}
