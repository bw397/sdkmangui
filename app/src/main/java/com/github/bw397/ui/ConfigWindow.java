package com.github.bw397.ui;

import com.github.bw397.SdkManGui;
import com.github.bw397.sdk.SdkConfig;
import com.github.bw397.sdk.SdkConfig.Setting;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Graphical editor for SDKMAN's config file (the GUI version of {@code sdk config}). */
final class ConfigWindow {

    private ConfigWindow() {
    }

    static void show(Window owner, java.nio.file.Path configFile) {
        SdkConfig config;
        try {
            config = SdkConfig.load(configFile);
        } catch (IOException e) {
            Tasks.showError("Could not read " + configFile, e);
            return;
        }

        Map<Setting, Supplier<String>> editors = new LinkedHashMap<>();
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        ColumnConstraints textCol = new ColumnConstraints();
        textCol.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(textCol, new ColumnConstraints());

        int row = 0;
        for (Setting s : config.settings()) {
            Label name = new Label(s.label());
            name.getStyleClass().add("setting-name");
            Label desc = new Label(s.description());
            desc.getStyleClass().add("setting-description");
            desc.setWrapText(true);
            Label key = new Label(s.key() + (config.isSetInFile(s.key()) ? "" : "  (default)"));
            key.getStyleClass().add("setting-key");
            VBox text = new VBox(2, name, desc, key);
            Tooltip.install(text, new Tooltip(s.key()));

            String value = config.get(s);
            Node editor;
            switch (s.type()) {
                case BOOLEAN -> {
                    ToggleSwitch sw = new ToggleSwitch(Boolean.parseBoolean(value));
                    editors.put(s, () -> Boolean.toString(sw.isSelected()));
                    editor = sw;
                }
                case INTEGER -> {
                    int initial;
                    try {
                        initial = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        initial = Integer.parseInt(s.defaultValue());
                    }
                    Spinner<Integer> spinner = new Spinner<>(0, 3600, initial);
                    spinner.setEditable(true);
                    spinner.setPrefWidth(110);
                    // keep the typed value even if the user didn't press Enter
                    spinner.focusedProperty().addListener((o, was, is) -> {
                        if (!is) commitSpinner(spinner);
                    });
                    editors.put(s, () -> {
                        commitSpinner(spinner);
                        return Integer.toString(spinner.getValue());
                    });
                    editor = spinner;
                }
                default -> {
                    TextField field = new TextField(value);
                    field.setPrefWidth(160);
                    editors.put(s, field::getText);
                    editor = field;
                }
            }
            GridPane.setValignment(editor, javafx.geometry.VPos.CENTER);
            grid.add(text, 0, row);
            grid.add(editor, 1, row);
            row++;
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);

        Stage stage = new Stage();
        Label path = new Label(configFile.toString());
        path.getStyleClass().add("setting-key");
        Button save = new Button("Save");
        save.setDefaultButton(true);
        Button cancel = new Button("Cancel");
        cancel.setCancelButton(true);
        cancel.setOnAction(e -> stage.close());
        save.setOnAction(e -> {
            try {
                editors.forEach((s, v) -> config.set(s, v.get().strip()));
                config.save();
                stage.close();
            } catch (IOException | RuntimeException ex) {
                Tasks.showError("Could not save " + configFile, ex);
            }
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(8, path, spacer, cancel, save);
        buttons.setAlignment(Pos.CENTER_LEFT);
        buttons.setPadding(new Insets(8));
        buttons.getStyleClass().add("status-bar");

        Scene scene = new Scene(new BorderPane(scroll, null, null, buttons, null), 620, 640);
        scene.getStylesheets().add(SdkManGui.STYLESHEET);
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("SDKMAN configuration");
        stage.setScene(scene);
        stage.show();
    }

    private static void commitSpinner(Spinner<Integer> spinner) {
        String text = spinner.getEditor().getText();
        try {
            int v = Integer.parseInt(text.strip());
            spinner.getValueFactory().setValue(Math.max(0, Math.min(3600, v)));
        } catch (NumberFormatException e) {
            spinner.getEditor().setText(String.valueOf(spinner.getValue()));
        }
    }
}
