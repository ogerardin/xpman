package com.ogerardin.xplane.inspection.impl;

import com.ogerardin.xplane.Versioned;
import com.ogerardin.xplane.inspection.*;
import com.ogerardin.xplane.update.*;
import lombok.NonNull;

/** Reports provider offers and failed discovery without interpreting version labels. */
public enum UpdateAvailableInspection implements Inspection<Updatable> {
    INSTANCE;

    @Override
    public @NonNull InspectionResult inspect(@NonNull Updatable target) {
        var status = target.getUpdateStatus();
        var result = InspectionResult.of(status.offers().stream()
                .map(offer -> message(target, describe(status, offer), Severity.INFO)).toList());
        return status.message() == null ? result : result.append(
                InspectionResult.of(message(target, "Could not check updates: " + status.message(), Severity.WARN)));
    }

    /** An offer keeping the installed version is a content update, not a version change. */
    private static String describe(UpdateStatus status, UpdateOffer offer) {
        String version = offer.version() == null ? "" : ": " + Versioned.display(offer.version());
        if (status.isSameVersion(offer)) return "Content update available (no version change)" + version;
        return (offer.channel() == UpdateChannel.BETA ? "Beta update available" : "Update available") + version;
    }

    private InspectionMessage message(Updatable item, String text, Severity severity) {
        return InspectionMessage.builder().severity(severity).object(item.getName()).message(text).build();
    }
}
