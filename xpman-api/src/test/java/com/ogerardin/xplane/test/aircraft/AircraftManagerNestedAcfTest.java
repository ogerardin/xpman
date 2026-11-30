package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.AircraftManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;

class AircraftManagerNestedAcfTest {

    @TempDir
    Path tempDir;

    @Test
    void hidesNestedAcfsUnderAircraftButFindsAircraftUnderVendorFolders() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft"));
        Path planeFolder = Files.createDirectories(aircraftFolder.resolve("JD330"));
        Path standard = Files.writeString(planeFolder.resolve("a330.acf"), "standard");
        Path anotherRootVariant = Files.writeString(planeFolder.resolve("a330_cargo.acf"), "cargo");
        Path alternate = Files.writeString(
                Files.createDirectories(planeFolder.resolve("ACF for VR")).resolve("a330.acf"), "vr");
        Path vendorAircraft = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("Vendor/Cessna")).resolve("c172.acf"), "cessna");

        var aircrafts = new XPlane(tempDir).getAircraftManager().getAircrafts();
        var acfPaths = aircrafts.stream().map(aircraft -> aircraft.getAcfFile().getFile()).toList();

        assertThat(acfPaths, containsInAnyOrder(standard, anotherRootVariant, vendorAircraft));
    }
}
