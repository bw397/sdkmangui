package com.github.bw397;

import com.github.bw397.sdk.SdkService;
import com.github.bw397.ui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class SdkManGui extends Application {

    public static final String STYLESHEET =
            SdkManGui.class.getResource("app.css").toExternalForm();

    @Override
    public void start(Stage stage) {
        new MainWindow(stage, new SdkService(), projectDir()).show();
    }

    /** The project directory: the first command-line argument, else the directory the app was started in. */
    private Path projectDir() {
        List<String> args = getParameters().getRaw();
        Path dir = Path.of(args.isEmpty() ? System.getProperty("user.dir") : args.getFirst());
        dir = dir.toAbsolutePath().normalize();
        if (!Files.isDirectory(dir)) {
            System.err.println("Not a directory: " + dir + "; using " + System.getProperty("user.dir"));
            dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        }
        return dir;
    }
}
