package ru.coursework.bookcatalog.ui;

import javafx.geometry.Insets;
import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import ru.coursework.bookcatalog.model.Book;
import ru.coursework.bookcatalog.model.BookStatus;
import ru.coursework.bookcatalog.model.PublicationYear;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class BookDialog {
    private BookDialog() {
    }

    @FunctionalInterface
    public interface SaveBook {
        void save(Book book) throws SQLException;
    }

    public static Optional<Book> show(Window owner, Book source, List<String> authors, List<String> genres,
                                      SaveBook save) {
        Dialog<Book> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(source == null ? "Новая книга" : "Изменение книги");
        dialog.setHeaderText(source == null ? "Добавление книги в каталог" : "Изменение сведений о книге");

        ButtonType saveButton = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, cancelButton);

        TextField title = new TextField(source == null ? "" : source.getTitle());
        TextField author = new SuggestingTextField(source == null ? "" : source.getAuthor(),
                Suggestions.authors(authors));
        TextField year = new TextField(source == null || source.getPublicationYear() == null
                ? "" : source.getPublicationYear().toString());
        TextField genre = new SuggestingTextField(source == null ? "" : source.getGenre(),
                Suggestions.genres(genres));
        ComboBox<BookStatus> status = new ComboBox<>();
        status.getItems().setAll(BookStatus.values());
        status.setValue(source == null ? BookStatus.PLANNED : source.getStatus());
        status.setMaxWidth(Double.MAX_VALUE);
        TextArea notes = new TextArea(source == null ? "" : source.getNotes());
        notes.setPrefRowCount(3);
        notes.setWrapText(true);

        title.setPromptText("Например, Мастер и Маргарита");
        author.setPromptText("Например, Михаил Булгаков");
        genre.setPromptText("Например, роман");

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(8, 4, 4, 4));
        form.addRow(0, new Label("Название *"), title);
        form.addRow(1, new Label("Автор *"), author);
        form.addRow(2, new Label("Год"), year);
        form.addRow(3, new Label("Жанр"), genre);
        form.addRow(4, new Label("Статус"), status);
        form.addRow(5, new Label("Примечание"), notes);
        Label error = new Label();
        error.setWrapText(true);
        error.setMaxWidth(340);
        error.setStyle("-fx-text-fill: #b42318;");
        error.visibleProperty().bind(error.textProperty().isNotEmpty());
        error.managedProperty().bind(error.visibleProperty());
        form.add(error, 1, 6);
        title.setPrefColumnCount(32);
        dialog.getDialogPane().setContent(form);

        for (TextField field : List.of(title, author, year)) {
            field.textProperty().addListener((observable, oldValue, newValue) -> {
                if (error.getLabelFor() == field) {
                    error.setText("");
                    error.setLabelFor(null);
                    field.setStyle("");
                }
            });
        }
        dialog.setResultConverter(button -> null);
        dialog.getDialogPane().lookupButton(saveButton).addEventFilter(ActionEvent.ACTION, event -> {
            if (title.getText().isBlank()) {
                event.consume();
                showFieldError(error, title, "Введите название книги.");
                return;
            }
            if (author.getText().isBlank()) {
                event.consume();
                showFieldError(error, author, "Укажите автора книги.");
                return;
            }
            Integer parsedYear;
            try {
                parsedYear = PublicationYear.parse(year.getText());
            } catch (IllegalArgumentException exception) {
                event.consume();
                showFieldError(error, year, exception.getMessage());
                return;
            }

            long id = source == null ? 0 : source.getId();
            Book book = new Book(id, title.getText(), author.getText(), parsedYear,
                    genre.getText(), status.getValue(), notes.getText());
            try {
                save.save(book);
                dialog.setResultConverter(button -> button == saveButton ? book : null);
            } catch (SQLException | IllegalArgumentException exception) {
                event.consume();
                error.setText("Не удалось сохранить книгу. " + exception.getMessage());
            }
        });
        return dialog.showAndWait();
    }

    private static void showFieldError(Label error, TextField field, String message) {
        if (error.getLabelFor() instanceof TextField previous && previous != field) {
            previous.setStyle("");
        }
        error.setLabelFor(field);
        error.setText(message);
        field.setStyle("-fx-border-color: #b42318; -fx-border-radius: 3;");
        field.requestFocus();
    }
}
