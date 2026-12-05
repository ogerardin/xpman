module xpman.fx.test {
    requires lombok;
    requires xpman.api;
    requires com.google.gson;
    requires ch.qos.logback.classic;
    requires xpman.fx;
    requires xpman.api.test;
    requires org.junit.jupiter.api;
    requires org.hamcrest;
    requires javafx.controls;

    opens com.ogerardin.xpman.test to org.junit.platform.commons;
    opens com.ogerardin.xpman.test.scenery_organizer to org.junit.platform.commons;
    opens com.ogerardin.xpman.util.test to org.junit.platform.commons, xpman.fx, com.google.gson;
}
