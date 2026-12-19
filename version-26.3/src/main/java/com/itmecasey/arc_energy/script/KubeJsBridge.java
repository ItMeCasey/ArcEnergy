package com.itmecasey.arc_energy.script;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;

/**
 * KubeJS support without compiling against any KubeJS version: when KubeJS is installed, a small startup script puts the API in
 * {@code global.ArcEnergy}. An existing file is never overwritten.
 */
public final class KubeJsBridge {
    /** The object KubeJS scripts load. */
    public static final ArcEnergyApi API = new ArcEnergyApi("KUBEJS");

    static final String SCRIPT = "// Written by Arc Energy. An existing file is never overwritten.\n"
            + "global.ArcEnergy = Java.loadClass('com.itmecasey.arc_energy.script.KubeJsBridge').API\n"
            + "global.ArcEnergy.clearListeners()\n";

    private static final Logger LOG = Logger.getLogger("arc_energy");

    private KubeJsBridge() {
    }

    public static boolean install(Path gameDir) {
        try {
            Class.forName("dev.latvian.mods.kubejs.KubeJS", false, KubeJsBridge.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
        return writeHelper(gameDir);
    }

    public static boolean writeHelper(Path gameDir) {
        Path file = gameDir.resolve("kubejs").resolve("startup_scripts").resolve("arc_energy.js");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, SCRIPT, StandardOpenOption.CREATE_NEW);
        } catch (FileAlreadyExistsException e) {
            return true;
        } catch (IOException e) {
            LOG.warning("Arc Energy: could not write the KubeJS helper script: " + e);
            return false;
        }
        return true;
    }
}
