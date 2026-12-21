package com.jnapster.ui;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.layout.StackPane;

public final class ProgressCell<S> extends TableCell<S, Double> {

    private final ProgressBar bar = new ProgressBar(0);
    private final Label text = new Label();
    private final StackPane box = new StackPane(bar, text);

    public ProgressCell(String variant) {
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add(variant);
        text.getStyleClass().add("progress-text");
        box.getStyleClass().add("progress-box");
    }

    @Override
    protected void updateItem(Double value, boolean empty) {
        super.updateItem(value, empty);
        if (empty || value == null || value <= 0) {
            setGraphic(null);
            return;
        }
        bar.setProgress(value);
        text.setText(Math.round(value * 100) + " %");
        setGraphic(value >= 1 ? null : box);
    }
}
