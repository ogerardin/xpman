package com.ogerardin.xpman.util.jfx.menu.annotation;

import javafx.scene.control.MenuItem;

import java.util.Comparator;

/**
 * Comparator that treats all items as equal. As the default of {@link ForEach#comparator()} it means the generated
 * items are left in iteration order.
 */
public final class IdentityComparator implements Comparator<MenuItem> {

    @Override
    public int compare(MenuItem o1, MenuItem o2) {
        return 0;
    }
}
