package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.AlternateFileManager;
import com.ogerardin.xplane.aircraft.AlternateFileType;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.update.UpdateAction;
import com.ogerardin.xplane.update.UpdateChannel;
import com.ogerardin.xplane.update.UpdateOffer;
import com.ogerardin.xplane.update.UpdateProvider;
import com.ogerardin.xplane.update.UpdateStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;

class AircraftAlternateFilesTest {

    @TempDir
    Path tempDir;

    @Test
    void offersAManagerForEachAircraftFileThatCanHaveAlternates() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/CONCORDE_FXP"));
        Path acf = Files.writeString(folder.resolve("CONCORDE_FXP.acf"), "standard");
        Path vrconfig = Files.writeString(folder.resolve("CONCORDE_FXP_vrconfig.txt"), "standard");

        List<AlternateFileManager> managers = newAircraft(acf).getAlternateFileManagers();

        assertThat(managers, contains(
                new AlternateFileManager(AlternateFileType.ACF, acf),
                new AlternateFileManager(AlternateFileType.VR_CONFIG, vrconfig)));
    }

    @Test
    void offersNoVrconfigManagerWhenTheAircraftHasNoVrconfigFile() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path acf = Files.writeString(folder.resolve("plane.acf"), "standard");

        assertThat(newAircraft(acf).getAlternateFileManagers(),
                contains(new AlternateFileManager(AlternateFileType.ACF, acf)));
    }

    @Test
    void keepsOfferingUpdatesWhileAnAlternateAcfIsActive() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(folder.resolve("VR")).resolve("plane.acf"), "vr");

        newAircraft(standard).getAlternateFileManagers().getFirst().switchTo(alternate);
        Aircraft switched = aircraftWithUpdateOffer(standard);

        assertThat(switched.isUpdateAvailable(), is(true));
        assertThat(switched.getUpdateStatus().message(), is(nullValue()));
    }

    @Test
    void reportsTheUpdaterVersionOfASkunkcraftsAircraftWhateverTheActiveAcfSays() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path acf = Files.writeString(folder.resolve("plane.acf"), "alternate");
        Files.writeString(folder.resolve("skunkcrafts_updater.cfg"),
                "module|http://localhost:1/plane\nname|Plane\nversion|3.53\n");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(acf)) {
            @Override
            public String getVersion() {
                return "version of the alternate ACF";
            }
        };

        assertThat(aircraft.getInstalledVersion(), is("3.53"));
    }

    private static Aircraft newAircraft(Path acf) throws Exception {
        return new Aircraft(new XPlane(acf.getParent().getParent().getParent()), new AcfFile(acf));
    }

    /** An aircraft whose update provider always offers a release update. */
    private Aircraft aircraftWithUpdateOffer(Path acf) throws Exception {
        return new Aircraft(new XPlane(tempDir), new AcfFile(acf)) {
            @Override
            protected Optional<UpdateProvider> loadUpdateProvider() {
                return Optional.of(new UpdateProvider() {
                    @Override public String getName() { return "Test"; }
                    @Override public void checkForUpdates() { }
                    @Override public UpdateStatus getStatus() {
                        return new UpdateStatus(UpdateStatus.State.AVAILABLE, "1.0", "2.0",
                                List.of(new UpdateOffer(UpdateChannel.RELEASE, "2.0", (UpdateAction.Direct) _ -> { })), null);
                    }
                });
            }
        };
    }
}
