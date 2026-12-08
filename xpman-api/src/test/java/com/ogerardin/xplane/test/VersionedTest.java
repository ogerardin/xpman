package com.ogerardin.xplane.test;

import com.ogerardin.xplane.Versioned;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VersionedTest {
    @Test
    void displayStripsALeadingVOnlyBeforeADigit() {
        assertEquals("2.0.5", Versioned.display("v2.0.5"));
        assertEquals("3.1", Versioned.display(" V3.1 "));
        assertEquals("2.0.5", Versioned.display("2.0.5"));
        assertEquals("VATSIM", Versioned.display("VATSIM"));
        assertEquals("beta", Versioned.display("beta"));
    }

    @Test
    void displayKeepsAnAbsentVersionAbsent() {
        assertThat(Versioned.display(null), nullValue());
        assertEquals("", Versioned.display(""));
    }
}
