package com.github.bw397.ui;

import com.github.bw397.SdkManGui;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;

/** Modal dialog that runs an sdk command and shows its output while it runs. */
final class CommandOutputDialog {

    private CommandOutputDialog() {
    }

    /**
     * @param command    receives an output-line consumer (may be called from any thread), returns the exit code
     * @param onFinished called on the FX thread with the exit code (or -1 on error)
     */
    static void run(Window owner, String title, Function<Consumer<String>, Callable<Integer>> command,
                    Consumer<Integer> onFinished) {
        Stage stage = new Stage();
        TextArea log = new TextArea();
        log.setEditable(false);
        log.getStyleClass().add("log");
        ProgressIndicator busy = new ProgressIndicator();
        busy.setPrefSize(18, 18);
        Label status = new Label("Running…");
        Button close = new Button("Close");
        close.setDisable(true);
        close.setDefaultButton(true);
        close.setOnAction(e -> stage.close());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(8, busy, status, spacer, close);
        bottom.setAlignment(Pos.CENTER_LEFT);
        bottom.setPadding(new Insets(8));

        Scene scene = new Scene(new BorderPane(log, null, null, bottom, null), 640, 360);
        scene.getStylesheets().add(SdkManGui.STYLESHEET);
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(title);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (close.isDisabled()) {
                e.consume(); // still running
            }
        });

        Consumer<String> output = line -> Platform.runLater(() -> log.appendText(line + "\n"));
        Tasks.run(command.apply(output), code -> {
            busy.setVisible(false);
            close.setDisable(false);
            status.setText(code == 0 ? "Done" : "Failed (exit code " + code + ")");
            onFinished.accept(code);
        }, err -> {
            busy.setVisible(false);
            close.setDisable(false);
            status.setText("Failed");
            log.appendText("ERROR: " + err.getMessage() + "\n");
            onFinished.accept(-1);
        });
        stage.show();
    }
}
