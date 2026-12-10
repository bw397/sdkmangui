package com.github.bw397;

/** Plain main class so the app also starts from a classpath that isn't a JavaFX module path. */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        javafx.application.Application.launch(SdkManGui.class, args);
    }
}
