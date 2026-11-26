package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xplane.install.InstallableType;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;

class GenericInstallerTargetTest {

    @Test
    void installWithTargetCalls4ArgMethod() throws InstallationException {
        Aircraft target = Mockito.mock(Aircraft.class);
        AtomicReference<Aircraft> receivedTarget = new AtomicReference<>();

        InstallableType type = new InstallableType() {
            @Override
            public String description() { return "test"; }

            @Override
            public boolean recognizes(Archive archive) { return true; }

            @Override
            public com.ogerardin.xplane.inspection.InspectionResult preconditions(XPlane xPlane, Archive archive) {
                return com.ogerardin.xplane.inspection.InspectionResult.empty();
            }

            @Override
            public void install(XPlane xPlane, Archive archive, ProgressListener progress) {
                throw new UnsupportedOperationException("should call 4-arg");
            }

            @Override
            public void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) {
                receivedTarget.set(target);
            }
        };

        ArchiveInstallSource source = Mockito.mock(ArchiveInstallSource.class);
        Mockito.when(source.getInstallableType()).thenReturn(java.util.Optional.of(type));

        GenericInstaller installer = new GenericInstaller(Mockito.mock(XPlane.class), source);
        installer.setTarget(target);
        installer.install((ratio, message) -> {});

        assertThat(receivedTarget.get(), is(sameInstance(target)));
    }
}
