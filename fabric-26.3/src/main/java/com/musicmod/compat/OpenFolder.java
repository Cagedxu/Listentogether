package com.musicmod.compat;

import java.awt.Desktop;
import java.io.File;

public final class OpenFolder {
    private OpenFolder() {}
    public static void open(File file) {
        if (file == null) return;
        try {
            Desktop.getDesktop().open(file);
        } catch (Throwable first) {
            try {
                if (file.isDirectory()) {
                    new ProcessBuilder("explorer.exe", file.getAbsolutePath()).start();
                }
            } catch (Throwable ignored) {}
        }
    }
}
