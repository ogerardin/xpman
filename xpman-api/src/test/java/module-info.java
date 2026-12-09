module xpman.api.test {
    requires lombok;
    requires jdk.httpserver;
    requires xpman.api;
    requires org.junit.jupiter.api;
    requires org.junit.jupiter.params;
    requires org.hamcrest;
    requires org.slf4j;
    requires petitparser.core;
    requires org.mockito;
    requires com.google.api.services.drive;
    requires com.google.gson;
    requires org.apache.commons.io;
    requires org.apache.commons.compress;
    requires org.tukaani.xz;

    exports com.ogerardin.test.util;

    opens com.ogerardin.xplane.test to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.file to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.petitparser to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.impl to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.aircraft to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.aircraft.custom to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.laminar to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.tools to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.plugins to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.scenery to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.navdata to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.util to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.util.zip to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.install to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.skunkcrafts to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.inspection to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.log to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.lua to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.python to org.junit.platform.commons;
    opens com.ogerardin.xplane.test.update to org.junit.platform.commons;

}
