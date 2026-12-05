package com.ogerardin.xpman.util.jfx.menu.annotation;

import javafx.scene.control.MenuItem;

import java.util.Comparator;

/**
 * Sorts menu items by label in reverse of {@link NaturalOrderComparator} order.
 */
public final class ReverseOrderComparator implements Comparator<MenuItem> {

    private static final Comparator<MenuItem> BY_LABEL_DESCENDING = new NaturalOrderComparator().reversed();

    @Override
    public int compare(MenuItem o1, MenuItem o2) {
        return BY_LABEL_DESCENDING.compare(o1, o2);
    }
}
