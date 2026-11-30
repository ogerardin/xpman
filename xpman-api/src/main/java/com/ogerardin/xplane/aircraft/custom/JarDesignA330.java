package com.ogerardin.xplane.aircraft.custom;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.util.IntrospectionHelper;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.extern.slf4j.Slf4j;

/**
 * Specialized {@link Aircraft} for the JARDesign A330-300.
 *
 * <p>Recognition uses {@code acf/_author} and {@code acf/_studio} containing "JARDesign".
 * Accepts Carda engine mods (PW4000, GE CF6) designed for the JAR330 airframe.</p>
 *
 * <p>Note: the exact ACF field values are best-effort guesses based on convention.
 * If a real JARDesign ACF becomes available, the recognition logic may need adjustment.</p>
 */
@SuppressWarnings({"unused", "java:S2160"})
@Slf4j
public class JarDesignA330 extends Aircraft {

    public JarDesignA330(XPlane xPlane, AcfFile acfFile) throws InstantiationException {
        super(xPlane, acfFile, "JARDesign A330-300");
        IntrospectionHelper.require(getStudio() != null && getStudio().contains("JARDesign"));
    }

    @Override
    public boolean acceptsMod(Archive archive) {
        return CardaEngineModInstaller.recognizes(archive);
    }

    @Override
    public void installMod(Archive archive, ProgressListener progress) throws InstallationException {
        CardaEngineModInstaller.install(archive, getAcfFile().getFile().getParent(), progress);
    }
}
