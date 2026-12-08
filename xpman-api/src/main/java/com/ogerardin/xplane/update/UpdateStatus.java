package com.ogerardin.xplane.update;

import com.ogerardin.xplane.Versioned;

import java.util.List;

public record UpdateStatus(State state, String installedVersion, String latestVersion,
                           List<UpdateOffer> offers, String message) {
    public UpdateStatus {
        offers = state == State.AVAILABLE ? List.copyOf(offers) : List.of();
    }

    /** Keeps the requested channel when offered, otherwise chooses the first available one. */
    public UpdateChannel resolveChannel(UpdateChannel requested) {
        return offers.stream().anyMatch(offer -> offer.channel() == requested) ? requested
                : offers.stream().map(UpdateOffer::channel).findFirst().orElse(requested);
    }

    /** Whether the offer re-publishes the installed version: same label, ignoring a "v" prefix and case. */
    public boolean isSameVersion(UpdateOffer offer) {
        String installed = Versioned.display(installedVersion);
        return installed != null && installed.equalsIgnoreCase(Versioned.display(offer.version()));
    }

    public enum State { UNSUPPORTED, UNKNOWN, FAILED, DISABLED, LOCKED, CURRENT, AVAILABLE }
}
