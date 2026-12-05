package com.ogerardin.xpman.util.test;

import com.ogerardin.xpman.util.jfx.menu.annotation.ForEach;
import com.ogerardin.xpman.util.jfx.menu.annotation.NaturalOrderComparator;
import com.ogerardin.xpman.util.jfx.menu.annotation.ReverseOrderComparator;
import javafx.scene.control.MenuItem;
import org.junit.jupiter.api.Test;

import java.util.Comparator;

import static com.ogerardin.xpman.util.jfx.menu.ForEachMenuItem.comparatorFor;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.nullValue;

class ForEachMenuItemTest {

    @ForEach(iterable = "items", group = "group")
    void unsorted() {
    }

    @ForEach(iterable = "items", group = "group", sort = true)
    void sorted() {
    }

    @ForEach(iterable = "items", group = "group", comparator = ReverseOrderComparator.class)
    void reverseSorted() {
    }

    @ForEach(iterable = "items", group = "group", sort = true, comparator = ReverseOrderComparator.class)
    void explicitComparatorWinsOverSortShortcut() {
    }

    @ForEach(iterable = "items", group = "group", comparator = UninstantiableComparator.class)
    void uninstantiableComparator() {
    }

    @Test
    void resolvesItemComparator() throws NoSuchMethodException {
        assertThat(comparatorFor(forEach("unsorted")), nullValue());
        assertThat(comparatorFor(forEach("sorted")), instanceOf(NaturalOrderComparator.class));
        assertThat(comparatorFor(forEach("reverseSorted")), instanceOf(ReverseOrderComparator.class));
        assertThat(comparatorFor(forEach("explicitComparatorWinsOverSortShortcut")),
                instanceOf(ReverseOrderComparator.class));
        assertThat(comparatorFor(forEach("uninstantiableComparator")), nullValue());
    }

    private static ForEach forEach(String methodName) throws NoSuchMethodException {
        return ForEachMenuItemTest.class.getDeclaredMethod(methodName).getAnnotation(ForEach.class);
    }

    // no public no-arg constructor, so it cannot be instantiated reflectively
    private static final class UninstantiableComparator implements Comparator<MenuItem> {
        private UninstantiableComparator() {
        }

        @Override
        public int compare(MenuItem o1, MenuItem o2) {
            return 0;
        }
    }
}
