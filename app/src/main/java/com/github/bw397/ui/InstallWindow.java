package com.github.bw397.ui;

import com.github.bw397.SdkManGui;
import com.github.bw397.sdk.Candidate;
import com.github.bw397.sdk.SdkService;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Window listing the versions of the software selected in the main window that can be installed.
 * Opening it for other software replaces the content; each software's pane is kept while the
 * window is open, so a running install's progress is still there when you switch back to it.
 */
public class InstallWindow {

    private final Stage stage = new Stage();
    private final SdkService sdk;
    private final Runnable onInstalled;
    private final BiConsumer<String, String> useInProject;
    private final BorderPane root = new BorderPane();
    private final Label header = new Label();
    private final Map<String, VersionsPane> paneById = new HashMap<>();
    /** Only one install runs at a time. */
    private final BooleanProperty installing = new SimpleBooleanProperty(false);

    public InstallWindow(Window owner, SdkService sdk, Runnable onInstalled,
                         BiConsumer<String, String> useInProject) {
        this.sdk = sdk;
        this.onInstalled = onInstalled;
        this.useInProject = useInProject;
        header.getStyleClass().add("window-header");
        header.setMaxWidth(Double.MAX_VALUE);
        root.setTop(header);
        Scene scene = new Scene(root, 900, 640);
        scene.getStylesheets().add(SdkManGui.STYLESHEET);
        stage.initOwner(owner);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (installing.get()) {
                e.consume(); // keep the window while an install is running
            }
        });
        stage.setOnHidden(e -> {
            root.setCenter(null);
            paneById.clear();
        });
    }

    /** Shows the window with the versions of the given candidate. */
    public void open(Candidate candidate) {
        VersionsPane pane = paneById.computeIfAbsent(candidate.id(),
                id -> new VersionsPane(sdk, candidate, installing, onInstalled, useInProject));
        pane.loadIfNeeded();
        root.setCenter(pane);
        header.setText(candidate.name() + "  (" + candidate.id() + ")");
        stage.setTitle("Install new versions of " + candidate.name());
        stage.show();
        stage.toFront();
    }

    public void close() {
        stage.close();
    }
}
