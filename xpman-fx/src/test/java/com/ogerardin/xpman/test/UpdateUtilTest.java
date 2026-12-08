package com.ogerardin.xpman.test;

import com.ogerardin.xplane.update.UpdateAction;
import com.ogerardin.xplane.update.UpdateChannel;
import com.ogerardin.xplane.update.UpdateOffer;
import com.ogerardin.xplane.update.UpdateProvider;
import com.ogerardin.xplane.update.UpdateStatus;
import com.ogerardin.xplane.update.Updatable;
import com.ogerardin.xpman.util.jfx.UpdateUtil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/** Update offers keeping the installed version are presented as content updates, never as "update to the same version". */
class UpdateUtilTest {
    @Test
    void sameVersionOfferIsDescribedAsAContentUpdate() {
        var item = item(new UpdateStatus(UpdateStatus.State.AVAILABLE, "v2.0.5", "2.0.5", List.of(
                new UpdateOffer(UpdateChannel.RELEASE, "2.0.5", (UpdateAction.Direct) p -> {})), null));

        assertThat(UpdateUtil.updateTooltip(item), is("Stable content update (no version change): 2.0.5"));
        assertThat(UpdateUtil.availableVersions(item), is("Stable content update (no version change): 2.0.5"));
    }

    @Test
    void newerVersionOffersNameEachVersionWithoutItsVPrefix() {
        var item = item(new UpdateStatus(UpdateStatus.State.AVAILABLE, "v1.0", "v2.0", List.of(
                new UpdateOffer(UpdateChannel.RELEASE, "v2.0", (UpdateAction.Direct) p -> {}),
                new UpdateOffer(UpdateChannel.BETA, "3.0-beta", (UpdateAction.Direct) p -> {})), null));

        assertThat(UpdateUtil.updateTooltip(item), is("Stable update: 2.0\nBeta update: 3.0-beta"));
        assertThat(UpdateUtil.availableVersions(item), is("Stable 2.0 · Beta 3.0-beta"));
    }

    private Updatable item(UpdateStatus status) {
        return new Updatable() {
            @Override public String getName() { return "MyAddon"; }
            @Override public String getVersion() { return status.installedVersion(); }
            @Override public Optional<UpdateProvider> getUpdateProvider() {
                return Optional.of(new UpdateProvider() {
                    @Override public String getName() { return "Test"; }
                    /** No-op: this fixture serves a precomputed status. */
                    @Override public void checkForUpdates() { /* fixture serves a precomputed status */ }
                    @Override public UpdateStatus getStatus() { return status; }
                });
            }
        };
    }
}
