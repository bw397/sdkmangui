package com.github.bw397.ui;

import javafx.animation.TranslateTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/** A simple animated on/off switch with an "On"/"Off" label. */
class ToggleSwitch extends HBox {

    private static final double WIDTH = 40, HEIGHT = 22, RADIUS = 9;

    private final BooleanProperty selected = new SimpleBooleanProperty(this, "selected");
    private final Rectangle track = new Rectangle(WIDTH, HEIGHT);
    private final Circle thumb = new Circle(RADIUS);
    private final TranslateTransition move = new TranslateTransition(Duration.millis(120), thumb);
    private final Label text = new Label();

    ToggleSwitch(boolean initial) {
        getStyleClass().add("toggle-switch");
        track.setArcWidth(HEIGHT);
        track.setArcHeight(HEIGHT);
        track.getStyleClass().add("toggle-track");
        thumb.getStyleClass().add("toggle-thumb");
        StackPane graphic = new StackPane(track, thumb);
        graphic.setAlignment(Pos.CENTER_LEFT);
        thumb.setTranslateX(HEIGHT / 2 - RADIUS);
        text.setMinWidth(28);

        setSpacing(8);
        setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(graphic, text);
        setFocusTraversable(true);
        setOnMouseClicked(e -> {
            requestFocus();
            setSelected(!isSelected());
        });
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.ENTER) {
                setSelected(!isSelected());
                e.consume();
            }
        });
        selected.addListener((o, a, b) -> update(true));
        selected.set(initial);
        update(false);
    }

    private void update(boolean animate) {
        boolean on = isSelected();
        double x = on ? WIDTH - HEIGHT / 2 - RADIUS : HEIGHT / 2 - RADIUS;
        if (animate) {
            move.stop();
            move.setToX(x);
            move.playFromStart();
        } else {
            thumb.setTranslateX(x);
        }
        track.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("on"), on);
        text.setText(on ? "On" : "Off");
    }

    BooleanProperty selectedProperty() {
        return selected;
    }

    boolean isSelected() {
        return selected.get();
    }

    void setSelected(boolean value) {
        selected.set(value);
    }
}
