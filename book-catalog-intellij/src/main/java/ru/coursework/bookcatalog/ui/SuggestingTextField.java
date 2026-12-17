package ru.coursework.bookcatalog.ui;

import javafx.geometry.Bounds;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.stage.Popup;

import java.util.List;

final class SuggestingTextField extends TextField {
    private static final int ROW_HEIGHT = 26;
    private final Popup popup = new Popup();
    private final ListView<String> matches = new ListView<>();
    private final Suggestions suggestions;

    SuggestingTextField(String value, Suggestions suggestions) {
        super(value);
        this.suggestions = suggestions;

        matches.setFixedCellSize(ROW_HEIGHT);
        matches.setFocusTraversable(false);
        matches.setAccessibleText("Варианты для автодополнения");
        matches.setCellFactory(list -> new ListCell<>() {
            {
                setOnMousePressed(event -> {
                    if (event.getButton() == MouseButton.PRIMARY && !isEmpty()) {
                        accept(getItem());
                        event.consume();
                    }
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
            }
        });
        popup.getContent().add(matches);
        popup.setAutoHide(true);
        popup.setConsumeAutoHidingEvents(false);
        popup.setHideOnEscape(false);

        textProperty().addListener((observable, oldValue, newValue) -> refreshMatches());
        focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused) {
                popup.hide();
            }
        });
        addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
    }

    private void refreshMatches() {
        List<String> options = suggestions.matching(getText());
        Bounds location = localToScreen(getBoundsInLocal());
        if (!isFocused() || options.isEmpty() || location == null) {
            popup.hide();
            return;
        }
        matches.getItems().setAll(options);
        matches.getSelectionModel().clearSelection();
        matches.setPrefSize(getWidth(), ROW_HEIGHT * Math.min(6, options.size()) + 2);
        if (!popup.isShowing()) {
            popup.show(this, location.getMinX(), location.getMaxY());
        }
    }

    private void handleKey(KeyEvent event) {
        if (!popup.isShowing()) {
            return;
        }
        KeyCode key = event.getCode();
        if (key == KeyCode.DOWN || key == KeyCode.UP) {
            int index = matches.getSelectionModel().getSelectedIndex();
            int last = matches.getItems().size() - 1;
            int next = key == KeyCode.DOWN ? Math.min(index + 1, last) : index <= 0 ? last : index - 1;
            matches.getSelectionModel().select(next);
            matches.scrollTo(next);
            event.consume();
        } else if (key == KeyCode.ENTER && matches.getSelectionModel().getSelectedItem() != null) {
            accept(matches.getSelectionModel().getSelectedItem());
            event.consume();
        } else if (key == KeyCode.ESCAPE) {
            popup.hide();
            event.consume();
        } else if (key == KeyCode.TAB) {
            popup.hide();
        }
    }

    private void accept(String value) {
        setText(value);
        positionCaret(value.length());
        popup.hide();
    }
}
