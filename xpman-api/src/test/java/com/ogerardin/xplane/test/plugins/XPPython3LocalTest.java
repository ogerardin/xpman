package com.ogerardin.xplane.test.plugins;

import com.ogerardin.test.util.EnableOnLocalXPlane12;
import com.ogerardin.test.util.XPlaneTestUtil;
import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.exception.InvalidConfig;
import com.ogerardin.xplane.plugins.custom.python.XPPython3;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Checks XPPython3 recognition against a real local X-Plane 12 installation, when one is present. */
@EnableOnLocalXPlane12
class XPPython3LocalTest {

    @Test
    void localInstallIsRecognizedWithItsVersion() throws InvalidConfig {
        Path root = XPlaneTestUtil.getDefaultXPRootFolder();
        // X-Plane 12 alone is not enough: skip unless XPPython3 itself is installed
        assumeTrue(Files.isRegularFile(root.resolve("Resources/plugins/XPPython3/version.txt")),
                "XPPython3 is not installed in the local X-Plane");
        XPlane xPlane = new XPlane(root);

        List<XPPython3> found = xPlane.getPluginManager().getPlugins().stream()
                .filter(XPPython3.class::isInstance)
                .map(XPPython3.class::cast)
                .toList();

        assertThat(found, is(notNullValue()));
        assertThat(found.isEmpty(), is(false));
        assertThat(found.get(0).getVersion(), is(notNullValue()));
    }
}
