module xpman.api {
    requires lombok;
    requires org.slf4j;
    requires one.util.streamex;
    requires org.jsoup;
    requires io.github.classgraph;
    requires com.sun.jna;
    requires com.sun.jna.platform;
    requires org.apache.commons.io;
    requires org.apache.commons.compress;
    requires org.tukaani.xz;

    // filename-based automodule
    requires petitparser.core;

    requires org.apache.commons.lang3;
    requires org.apache.commons.configuration2;
    requires org.apache.commons.text;

    requires com.google.gson;
    requires com.google.api.client;
    requires com.google.api.services.drive;
    requires google.api.client;
    requires com.google.api.client.json.gson;
    requires com.kichik.pecoff4j;
    requires net.fornwall.jelf;

    exports com.ogerardin.xplane;
    exports com.ogerardin.xplane.util.platform;
    exports com.ogerardin.xplane.inspection;
    exports com.ogerardin.xplane.util;
    exports com.ogerardin.xplane.install;
    exports com.ogerardin.xplane.util.events;
    exports com.ogerardin.xplane.aircraft;
    exports com.ogerardin.xplane.aircraft.custom;
    exports com.ogerardin.xplane.file;
    exports com.ogerardin.xplane.log;
    exports com.ogerardin.xplane.scenery;
    exports com.ogerardin.xplane.plugins;
    exports com.ogerardin.xplane.plugins.custom;
    exports com.ogerardin.xplane.scenery.custom;
    exports com.ogerardin.xplane.laminar;
    exports com.ogerardin.xplane.navdata;
    exports com.ogerardin.xplane.tools;
    exports com.ogerardin.xplane.install.inspections;
    exports com.ogerardin.xplane.install.types to xpman.api.test;
    exports com.ogerardin.xplane.file.data.acf;
    exports com.ogerardin.xplane.file.petitparser;
    exports com.ogerardin.xplane.file.data.scenery;
    exports com.ogerardin.xplane.file.data.obj;
    exports com.ogerardin.xplane.file.data.servers;
    exports com.ogerardin.xplane.inspection.impl;
    exports com.ogerardin.xplane.file.data.dat;
    exports com.ogerardin.xplane.file.data to xpman.api.test;
    exports com.ogerardin.xplane.file.data.atc to xpman.api.test;
    exports com.ogerardin.xplane.manager;
    exports com.ogerardin.xplane.skunkcrafts;
    exports com.ogerardin.xplane.update;

    opens com.ogerardin.xplane.tools to com.google.gson;
    opens com.ogerardin.xplane.skunkcrafts to com.google.gson;
    exports com.ogerardin.xplane.exception;
    exports com.ogerardin.xplane.util.zip;
    exports com.ogerardin.xplane.util.progress;
    exports com.ogerardin.xplane.plugins.custom.lua;
    exports com.ogerardin.xplane.plugins.custom.python;
}
