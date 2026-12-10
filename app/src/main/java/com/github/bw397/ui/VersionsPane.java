package com.github.bw397.ui;

import com.github.bw397.sdk.Candidate;
import com.github.bw397.sdk.CandidateVersion;
import com.github.bw397.sdk.SdkService;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.geometry.Orientation;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Content of one tab: the versions of a single candidate plus the install controls. */
class VersionsPane extends BorderPane {

    private static final PseudoClass INSTALLED = PseudoClass.getPseudoClass("installed");
    private static final PseudoClass CURRENT = PseudoClass.getPseudoClass("current");
    private static final Pattern PROGRESS = Pattern.compile("^[#=\\-\\sO]*?(\\d{1,3}(?:[.,]\\d)?)%\\s*$");

    private final SdkService sdk;
    private final Candidate candidate;
    private final BooleanProperty installing;
    private final Runnable onInstalled;
    private final BiConsumer<String, String> useInProject;

    private final ObservableList<CandidateVersion> versions = FXCollections.observableArrayList();
    private final FilteredList<CandidateVersion> filtered = new FilteredList<>(versions);
    private final TableView<CandidateVersion> table = new TableView<>(filtered);
    private final TableColumn<CandidateVersion, String> vendorCol = column("Vendor", 150, CandidateVersion::vendor);
    private final TextField search = new TextField();
    private final CheckBox hideInstalled = new CheckBox("Hide installed");
    private final CheckBox makeDefault = new CheckBox("Set as default after install");
    private final Button install = new Button("Install");
    private final Button useButton = new Button("Use in project");
    private final Button refresh = new Button("Refresh");
    private final ProgressIndicator loading = new ProgressIndicator();
    private final ProgressBar progress = new ProgressBar(0);
    private final Label status = new Label();
    private final TextArea log = new TextArea();
    private boolean loaded;
    private boolean myInstallRunning;

    VersionsPane(SdkService sdk, Candidate candidate, BooleanProperty installing, Runnable onInstalled,
                 BiConsumer<String, String> useInProject) {
        this.sdk = sdk;
        this.candidate = candidate;
        this.installing = installing;
        this.onInstalled = onInstalled;
        this.useInProject = useInProject;

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Loading…"));
        table.getColumns().add(column("Status", 110, VersionsPane::statusText));
        table.getColumns().add(vendorCol);
        table.getColumns().add(column("Version", 180, CandidateVersion::version));
        table.getColumns().add(column("Identifier", 220, CandidateVersion::identifier));
        table.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(CandidateVersion item, boolean empty) {
                super.updateItem(item, empty);
                pseudoClassStateChanged(INSTALLED, !empty && item != null && item.installed());
                pseudoClassStateChanged(CURRENT, !empty && item != null && item.current());
            }
        });

        search.setPromptText("Filter versions…");
        search.textProperty().addListener((o, a, b) -> applyFilter());
        hideInstalled.selectedProperty().addListener((o, a, b) -> applyFilter());
        refresh.setOnAction(e -> load());
        loading.setPrefSize(18, 18);
        loading.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label legend = new Label("Installed versions are highlighted; ★ = current default");
        HBox top = new HBox(8, search, hideInstalled, spacer, legend, loading, refresh);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(8));

        install.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            CandidateVersion v = table.getSelectionModel().getSelectedItem();
            return installing.get() || v == null || v.installed();
        }, installing, table.getSelectionModel().selectedItemProperty()));
        install.setOnAction(e -> install());
        useButton.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            CandidateVersion v = table.getSelectionModel().getSelectedItem();
            return v == null || !v.installed();
        }, table.getSelectionModel().selectedItemProperty()));
        useButton.setOnAction(e -> {
            CandidateVersion v = table.getSelectionModel().getSelectedItem();
            if (v != null && v.installed()) {
                useInProject.accept(candidate.id(), v.identifier());
                status.setText(v.identifier() + " pinned in the project's .sdkmanrc");
            }
        });
        progress.setVisible(false);
        progress.setPrefWidth(200);
        HBox actions = new HBox(8, install, makeDefault, useButton, progress, status);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(8));

        log.setEditable(false);
        log.getStyleClass().add("log");
        log.setPromptText("Install output will appear here");
        VBox bottom = new VBox(actions, log);
        VBox.setVgrow(log, Priority.ALWAYS);

        SplitPane split = new SplitPane(table, bottom);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.7);

        setTop(top);
        setCenter(split);
    }

    boolean isInstallRunning() {
        return myInstallRunning;
    }

    void loadIfNeeded() {
        if (!loaded) {
            load();
        }
    }

    private void load() {
        loaded = true;
        loading.setVisible(true);
        refresh.setDisable(true);
        table.setPlaceholder(new Label("Loading versions of " + candidate.name() + "…"));
        Tasks.run(() -> sdk.listVersions(candidate.id()), list -> {
            CandidateVersion selected = table.getSelectionModel().getSelectedItem();
            versions.setAll(list);
            vendorCol.setVisible(list.stream().anyMatch(v -> !v.vendor().isEmpty()));
            table.setPlaceholder(new Label("No versions available"));
            if (selected != null) {
                list.stream().filter(v -> v.identifier().equals(selected.identifier())).findFirst()
                        .ifPresent(v -> table.getSelectionModel().select(v));
            }
            long installedCount = list.stream().filter(CandidateVersion::installed).count();
            if (!myInstallRunning) {
                status.setText(list.size() + " versions, " + installedCount + " installed");
            }
            loading.setVisible(false);
            refresh.setDisable(false);
        }, err -> {
            loaded = false;
            loading.setVisible(false);
            refresh.setDisable(false);
            table.setPlaceholder(new Label("Failed to load versions: " + err.getMessage()));
        });
    }

    private void install() {
        CandidateVersion v = table.getSelectionModel().getSelectedItem();
        if (v == null || v.installed() || installing.get()) {
            return;
        }
        boolean setDefault = makeDefault.isSelected();
        installing.set(true);
        myInstallRunning = true;
        log.clear();
        appendLog("$ sdk install " + candidate.id() + " " + v.identifier());
        progress.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        progress.setVisible(true);
        status.setText("Installing " + v.identifier() + "…");

        Tasks.run(() -> sdk.install(candidate.id(), v.identifier(), setDefault, this::onOutput), code -> {
            finishInstall();
            if (code == 0) {
                status.setText("Installed " + v.identifier());
                onInstalled.run();
                load();
            } else {
                status.setText("Install failed (exit code " + code + ")");
            }
        }, err -> {
            finishInstall();
            status.setText("Install failed");
            appendLog("ERROR: " + err.getMessage());
        });
    }

    private void finishInstall() {
        myInstallRunning = false;
        installing.set(false);
        progress.setVisible(false);
    }

    /** Called from the worker thread for every output line. */
    private void onOutput(String line) {
        Matcher m = PROGRESS.matcher(line);
        if (m.matches()) {
            double pct = Double.parseDouble(m.group(1).replace(',', '.')) / 100.0;
            Platform.runLater(() -> progress.setProgress(Math.min(1.0, pct)));
        } else {
            Platform.runLater(() -> appendLog(line));
        }
    }

    private void appendLog(String line) {
        log.appendText(line + "\n");
    }

    private void applyFilter() {
        String q = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        boolean hide = hideInstalled.isSelected();
        filtered.setPredicate(v -> (!hide || !v.installed())
                && (q.isEmpty()
                || v.identifier().toLowerCase(Locale.ROOT).contains(q)
                || v.vendor().toLowerCase(Locale.ROOT).contains(q)));
    }

    private static String statusText(CandidateVersion v) {
        if (v.current()) {
            return "★ Current";
        }
        if (v.localOnly()) {
            return "✔ Local";
        }
        return v.installed() ? "✔ Installed" : "";
    }

    private static TableColumn<CandidateVersion, String> column(String title, double width,
                                                                Function<CandidateVersion, String> value) {
        TableColumn<CandidateVersion, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(cd -> new ReadOnlyStringWrapper(value.apply(cd.getValue())));
        return col;
    }

}
