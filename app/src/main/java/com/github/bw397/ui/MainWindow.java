package com.github.bw397.ui;

import com.github.bw397.SdkManGui;
import com.github.bw397.sdk.Candidate;
import com.github.bw397.sdk.ProjectEnv;
import com.github.bw397.sdk.SdkService;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Main window: the current version of every SDKMAN candidate. */
public class MainWindow {

    private static final PseudoClass INSTALLED = PseudoClass.getPseudoClass("installed");
    private static final PseudoClass NOT_INSTALLED = PseudoClass.getPseudoClass("not-installed");

    private final Stage stage;
    private final SdkService sdk;
    private final ObservableList<CandidateRow> rows = FXCollections.observableArrayList();
    private final FilteredList<CandidateRow> filtered = new FilteredList<>(rows);
    private final Label status = new Label();
    private final ProgressIndicator busy = new ProgressIndicator();
    private final CheckBox installedOnly = new CheckBox("Installed only");
    private final TextField search = new TextField();
    private final TableView<CandidateRow> table = new TableView<>();
    private final Button refresh = new Button("Refresh");
    private final Button installNew = new Button("Install new versions…");
    private final MenuItem selfUpdate = new MenuItem("Self-update SDKMAN…");
    private final Button useInProject = new Button("Use in project…");
    private final Label projectLabel = new Label();
    private final Label overlayText = new Label();
    private final VBox overlay = new VBox(8);
    private final javafx.scene.control.TextArea details = new javafx.scene.control.TextArea();
    private final Path projectDir;
    private InstallWindow installWindow;

    public MainWindow(Stage stage, SdkService sdk, Path projectDir) {
        this.stage = stage;
        this.sdk = sdk;
        this.projectDir = projectDir;
    }

    public void show() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No software found"));
        table.getColumns().add(column("Software", 180, r -> r.candidate().name()));
        table.getColumns().add(column("Candidate", 120, r -> r.candidate().id()));
        table.getColumns().add(column("Current version", 160, CandidateRow::currentDisplay));
        table.getColumns().add(column("Project version", 150, CandidateRow::projectDisplay));
        table.getColumns().add(column("Installed versions", 200, r -> String.join(", ", r.installed())));
        table.getColumns().add(column("Latest available", 140, r -> r.candidate().latest()));
        table.setRowFactory(tv -> {
            TableRow<CandidateRow> row = new TableRow<>() {
                @Override
                protected void updateItem(CandidateRow item, boolean empty) {
                    super.updateItem(item, empty);
                    boolean installed = !empty && item != null && item.isInstalled();
                    pseudoClassStateChanged(INSTALLED, installed);
                    pseudoClassStateChanged(NOT_INSTALLED, !empty && item != null && !installed);
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    openInstallWindow();
                }
            });
            return row;
        });
        SortedList<CandidateRow> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);

        search.setPromptText("Filter…");
        search.textProperty().addListener((o, a, b) -> applyFilter());
        installedOnly.selectedProperty().addListener((o, a, b) -> applyFilter());
        refresh.setOnAction(e -> reload());
        installNew.setOnAction(e -> openInstallWindow());
        installNew.setDefaultButton(true);
        installNew.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        useInProject.setOnAction(e -> chooseProjectVersion());
        useInProject.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        useInProject.setTooltip(new javafx.scene.control.Tooltip(
                "Pin a version for this directory in its .sdkmanrc (applied by 'sdk env')"));

        busy.setPrefSize(18, 18);
        busy.setVisible(false);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(8, search, installedOnly, spacer, refresh, useInProject, installNew);
        toolbar.setPadding(new Insets(8));
        toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        projectLabel.getStyleClass().add("setting-key");
        HBox projectBar = new HBox(projectLabel);
        projectBar.setPadding(new Insets(0, 8, 6, 10));

        HBox statusBar = new HBox(8, busy, status);
        statusBar.getStyleClass().add("status-bar");
        statusBar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(40, 40);
        overlay.getChildren().setAll(spinner, overlayText);
        overlay.setAlignment(javafx.geometry.Pos.CENTER);
        overlay.getStyleClass().add("loading-overlay");
        overlay.setVisible(false);
        javafx.scene.layout.StackPane tableArea = new javafx.scene.layout.StackPane(table, overlay);

        details.setEditable(false);
        details.setWrapText(true);
        details.setPrefRowCount(5);
        details.setPromptText("Select software to see its description");
        details.getStyleClass().add("details");
        table.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> showDetails(row));
        javafx.scene.control.SplitPane center = new javafx.scene.control.SplitPane(tableArea, details);
        center.setOrientation(javafx.geometry.Orientation.VERTICAL);
        center.setDividerPositions(0.75);
        javafx.scene.control.SplitPane.setResizableWithParent(details, false);

        BorderPane root = new BorderPane(center, new VBox(createMenuBar(), toolbar, projectBar), null, statusBar, null);
        Scene scene = new Scene(root, 960, 640);
        scene.getStylesheets().add(SdkManGui.STYLESHEET);
        stage.setTitle("SDKMAN GUI");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (installWindow != null) {
                installWindow.close();
            }
        });
        stage.show();

        if (!sdk.isAvailable()) {
            status.setText("SDKMAN not found in " + sdk.sdkmanDir());
            refresh.setDisable(true);
            selfUpdate.setDisable(true);
            return;
        }
        reload();
    }

    /** Reloads candidates and their current versions. Safe to call from the FX thread. */
    public void reload() {
        setBusy(true, "Loading software list…");
        Tasks.run(() -> {
            List<Candidate> candidates = sdk.listCandidates();
            Map<String, String> current = sdk.currentVersions();
            ProjectEnv env = ProjectEnv.load(projectDir);
            List<CandidateRow> result = new ArrayList<>();
            for (Candidate c : candidates) {
                result.add(new CandidateRow(c, current.get(c.id()), sdk.installedVersions(c.id()), env.get(c.id())));
            }
            projectInfo = env.exists() ? env.versions().size() + " pinned in " + ProjectEnv.FILE_NAME
                    : "no " + ProjectEnv.FILE_NAME + " yet";
            return result;
        }, result -> {
            projectLabel.setText("Project: " + projectDir + "  —  " + projectInfo);
            CandidateRow selected = table.getSelectionModel().getSelectedItem();
            rows.setAll(result);
            if (selected != null) {
                result.stream().filter(r -> r.candidate().id().equals(selected.candidate().id()))
                        .findFirst().ifPresent(r -> table.getSelectionModel().select(r));
            }
            long installed = result.stream().filter(CandidateRow::isInstalled).count();
            setBusy(false, result.size() + " candidates, " + installed
                    + " installed. Select one and click 'Install new versions…' (or double-click it).");
        }, err -> {
            setBusy(false, "Failed to load software list");
            Tasks.showError("Could not run 'sdk'", err);
        });
    }

    private volatile String projectInfo = "";

    private MenuBar createMenuBar() {
        selfUpdate.setOnAction(e -> runSelfUpdate());
        MenuItem configItem = new MenuItem("Configuration…");
        configItem.setOnAction(e -> ConfigWindow.show(stage, sdk.sdkmanDir().resolve("etc/config")));
        configItem.setDisable(!sdk.isAvailable());
        MenuItem reloadItem = new MenuItem("Refresh");
        reloadItem.setOnAction(e -> reload());
        reloadItem.disableProperty().bind(refresh.disableProperty());
        MenuItem exit = new MenuItem("Exit");
        exit.setOnAction(e -> {
            if (installWindow != null) {
                installWindow.close();
            }
            stage.close();
        });
        Menu menu = new Menu("SDKMAN", null, selfUpdate, configItem, reloadItem, new SeparatorMenuItem(), exit);

        MenuItem useItem = new MenuItem("Use selected software in project…");
        useItem.setOnAction(e -> chooseProjectVersion());
        useItem.disableProperty().bind(useInProject.disableProperty());
        MenuItem envInstall = new MenuItem("Install missing project versions (sdk env install)");
        envInstall.setOnAction(e -> CommandOutputDialog.run(stage, "sdk env install",
                output -> () -> sdk.envInstall(projectDir, output), code -> reload()));
        MenuItem copyCmd = new MenuItem("Copy 'sdk env' command for a terminal");
        copyCmd.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString("cd " + shellQuote(projectDir.toString()) + " && sdk env");
            Clipboard.getSystemClipboard().setContent(content);
            status.setText("Copied. Paste it in a terminal to apply the project's versions to that shell.");
        });
        Menu project = new Menu("Project", null, useItem, envInstall, copyCmd);
        if (!sdk.isAvailable()) {
            project.setDisable(true);
        }
        return new MenuBar(menu, project);
    }

    /** Asks which installed version of the selected software the project should use. */
    private void chooseProjectVersion() {
        CandidateRow row = table.getSelectionModel().getSelectedItem();
        if (row == null) {
            return;
        }
        String remove = "(don't pin a version)";
        List<String> choices = new ArrayList<>(row.installed());
        if (choices.isEmpty()) {
            Tasks.showError(row.candidate().name() + " is not installed",
                    new IllegalStateException("Install a version first with 'Install new versions…'."));
            return;
        }
        if (row.projectVersion() != null) {
            if (!choices.contains(row.projectVersion())) {
                choices.add(row.projectVersion());
            }
            choices.add(remove);
        }
        String initial = row.projectVersion() != null ? row.projectVersion()
                : row.current() != null && choices.contains(row.current()) ? row.current() : choices.getFirst();
        ChoiceDialog<String> dialog = new ChoiceDialog<>(initial, choices);
        dialog.initOwner(stage);
        dialog.setTitle("Use in project");
        dialog.setHeaderText("Which " + row.candidate().name() + " version should " + projectDir + " use?");
        dialog.setContentText("Version:");
        dialog.showAndWait().ifPresent(v -> useInProject(row.candidate().id(), v.equals(remove) ? null : v));
    }

    /** Pins (or with a null version, unpins) a version in the project's .sdkmanrc. */
    public void useInProject(String candidate, String version) {
        try {
            ProjectEnv env = ProjectEnv.load(projectDir);
            env.set(candidate, version);
            env.save();
            reload();
            Platform.runLater(() -> status.setText(version == null
                    ? candidate + " removed from " + env.file()
                    : candidate + " " + version + " set in " + env.file()
                    + ". Run 'sdk env' in that directory (or turn on Auto env) to apply it."));
        } catch (IOException e) {
            Tasks.showError("Could not update " + projectDir.resolve(ProjectEnv.FILE_NAME), e);
        }
    }

    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private void runSelfUpdate() {
        selfUpdate.setDisable(true);
        status.setText("Running sdk selfupdate…");
        CommandOutputDialog.run(stage, "sdk selfupdate", output -> () -> sdk.selfUpdate(output), code -> {
            selfUpdate.setDisable(false);
            reload();
        });
    }

    /** Opens the install window for the software selected in the table. */
    private void openInstallWindow() {
        CandidateRow row = table.getSelectionModel().getSelectedItem();
        if (row == null) {
            return;
        }
        if (installWindow == null) {
            installWindow = new InstallWindow(stage, sdk, this::reload, this::useInProject);
        }
        installWindow.open(row.candidate());
    }

    private void showDetails(CandidateRow row) {
        if (row == null) {
            details.clear();
            return;
        }
        Candidate c = row.candidate();
        StringBuilder sb = new StringBuilder(c.name());
        if (!c.latest().isEmpty()) {
            sb.append("  (latest: ").append(c.latest()).append(')');
        }
        if (!c.homepage().isEmpty()) {
            sb.append('\n').append(c.homepage());
        }
        if (!c.description().isEmpty()) {
            sb.append("\n\n").append(c.description());
        }
        details.setText(sb.toString());
        details.positionCaret(0);
        details.setScrollTop(0);
    }

    private void applyFilter() {
        String q = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        boolean onlyInstalled = installedOnly.isSelected();
        filtered.setPredicate(r -> (!onlyInstalled || r.isInstalled() || r.projectVersion() != null)
                && (q.isEmpty()
                || r.candidate().id().toLowerCase(Locale.ROOT).contains(q)
                || r.candidate().name().toLowerCase(Locale.ROOT).contains(q)));
    }

    private void setBusy(boolean on, String message) {
        busy.setVisible(on);
        refresh.setDisable(on);
        status.setText(message);
        // Overlay on top of the table (the placeholder alone isn't visible when rows exist).
        overlayText.setText(rows.isEmpty() ? "Loading software list…" : "Refreshing…");
        overlay.setVisible(on);
        table.setPlaceholder(on ? new Label("") : new Label("No software found"));
    }

    private static TableColumn<CandidateRow, String> column(String title, double width,
                                                            Function<CandidateRow, String> value) {
        TableColumn<CandidateRow, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(cd -> new ReadOnlyStringWrapper(value.apply(cd.getValue())));
        return col;
    }
}
