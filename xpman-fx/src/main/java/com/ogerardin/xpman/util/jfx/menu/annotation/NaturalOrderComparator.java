package com.ogerardin.xpman.util.jfx.menu.annotation;

import javafx.scene.control.MenuItem;

import java.util.Comparator;

/**
 * Sorts menu items by label in natural {@link String} order, null labels last.
 */
public final class NaturalOrderComparator implements Comparator<MenuItem> {

    private static final Comparator<MenuItem> BY_LABEL =
            Comparator.comparing(MenuItem::getText, Comparator.nullsLast(Comparator.naturalOrder()));

    @Override
    public int compare(MenuItem o1, MenuItem o2) {
        return BY_LABEL.compare(o1, o2);
    }
}
