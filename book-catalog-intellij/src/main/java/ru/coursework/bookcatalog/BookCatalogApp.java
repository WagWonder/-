package ru.coursework.bookcatalog;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import ru.coursework.bookcatalog.model.Book;
import ru.coursework.bookcatalog.model.BookStatus;
import ru.coursework.bookcatalog.repository.BookRepository;
import ru.coursework.bookcatalog.service.CsvService;
import ru.coursework.bookcatalog.ui.BookDialog;
import ru.coursework.bookcatalog.ui.StatisticsDialog;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import javax.imageio.ImageIO;

public final class BookCatalogApp extends Application {
    private static final String ALL = "Все";

    private final ObservableList<Book> items = FXCollections.observableArrayList();
    private final SortedList<Book> sortedItems = new SortedList<>(items);
    private final CsvService csvService = new CsvService();
    private final TableView<Book> table = new TableView<>(sortedItems);
    private final TextField searchField = new TextField();
    private final ComboBox<String> genreFilter = new ComboBox<>();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final Label resultLabel = new Label();

    private BookRepository repository;
    private Stage stage;
    private boolean updatingFilters;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        try {
            repository = new BookRepository(Path.of("data", "books.db"));
            repository.initializeWithDemoData();
        } catch (SQLException | IllegalStateException exception) {
            showFatalError("Не удалось открыть базу данных", exception);
            return;
        }

        BorderPane root = new BorderPane();
        root.getStyleClass().add("page");
        root.setTop(createHeader());
        root.setCenter(createTableArea());
        root.setBottom(createStatusBar());

        Scene scene = new Scene(root, 1100, 690);
        scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
        primaryStage.setTitle("Каталог книг");
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(560);
        primaryStage.setScene(scene);
        refresh();
        primaryStage.show();
        saveScreenshotIfRequested(scene);
    }

    private VBox createHeader() {
        Label title = new Label("Каталог книг");
        title.getStyleClass().add("title");
        Label subtitle = new Label("Учёт коллекции, быстрый поиск и статистика");
        subtitle.getStyleClass().add("subtitle");

        searchField.setPromptText("Поиск по названию или автору");
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!updatingFilters) {
                refresh();
            }
        });

        genreFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(String genre) {
                return genre == null || genre.isEmpty() ? "Все жанры" : genre;
            }

            @Override
            public String fromString(String genre) {
                return genre;
            }
        });
        genreFilter.setPrefWidth(170);
        genreFilter.setOnAction(event -> {
            if (!updatingFilters) {
                refresh();
            }
        });
        statusFilter.getItems().add(ALL);
        for (BookStatus status : BookStatus.values()) {
            statusFilter.getItems().add(status.getDisplayName());
        }
        statusFilter.setValue(ALL);
        statusFilter.setPrefWidth(150);
        statusFilter.setOnAction(event -> {
            if (!updatingFilters) {
                refresh();
            }
        });

        Button clear = new Button("Сбросить");
        clear.getStyleClass().add("secondary-button");
        clear.setOnAction(event -> {
            updatingFilters = true;
            try {
                searchField.clear();
                genreFilter.setValue("");
                statusFilter.setValue(ALL);
            } finally {
                updatingFilters = false;
            }
            refresh();
        });

        HBox filters = new HBox(10,
                labelled("Поиск", searchField),
                labelled("Жанр", genreFilter),
                labelled("Статус", statusFilter),
                clear
        );
        filters.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(filters.getChildren().getFirst(), Priority.ALWAYS);

        VBox header = new VBox(4, title, subtitle, filters);
        header.setPadding(new Insets(22, 24, 14, 24));
        return header;
    }

    private VBox labelled(String text, javafx.scene.Node control) {
        Label label = new Label(text);
        label.getStyleClass().add("field-label");
        VBox box = new VBox(5, label, control);
        if (control == searchField) {
            box.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(box, Priority.ALWAYS);
        }
        return box;
    }

    private VBox createTableArea() {
        configureTable();

        Button add = primaryButton("Добавить");
        add.setOnAction(event -> addBook());
        Button edit = new Button("Изменить");
        edit.setOnAction(event -> editBook());
        Button delete = new Button("Удалить");
        delete.getStyleClass().add("danger-button");
        delete.setOnAction(event -> deleteBook());
        Button importButton = new Button("Импорт CSV");
        importButton.setOnAction(event -> importCsv());
        Button exportButton = new Button("Экспорт CSV");
        exportButton.setOnAction(event -> exportCsv());
        Button statistics = new Button("Статистика");
        statistics.setOnAction(event -> showStatistics());

        HBox leftActions = new HBox(8, add, edit, delete);
        HBox rightActions = new HBox(8, importButton, exportButton, statistics);
        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(10, leftActions, spacer, rightActions);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(10, toolbar, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        content.setPadding(new Insets(0, 24, 12, 24));
        return content;
    }

    private void configureTable() {
        sortedItems.comparatorProperty().bind(table.comparatorProperty());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setPlaceholder(new Label("Книги по выбранным условиям не найдены"));

        TableColumn<Book, Void> number = new TableColumn<>("№");
        number.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Integer.toString(getIndex() + 1));
            }
        });
        number.setSortable(false);
        number.setMinWidth(55);
        number.setMaxWidth(75);

        TableColumn<Book, String> title = new TableColumn<>("Название");
        title.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getTitle()));
        title.setMinWidth(230);

        TableColumn<Book, String> author = new TableColumn<>("Автор");
        author.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getAuthor()));
        author.setMinWidth(210);

        TableColumn<Book, Integer> year = new TableColumn<>("Год");
        year.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue().getPublicationYear()));
        year.setMinWidth(75);
        year.setMaxWidth(95);

        TableColumn<Book, String> genre = new TableColumn<>("Жанр");
        genre.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getGenre()));
        genre.setMinWidth(140);

        TableColumn<Book, String> status = new TableColumn<>("Статус");
        status.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getStatus().getDisplayName()));
        status.setMinWidth(130);

        table.getColumns().setAll(List.of(number, title, author, year, genre, status));
        table.setRowFactory(view -> {
            TableRow<Book> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    editBook();
                }
            });
            return row;
        });
    }

    private HBox createStatusBar() {
        resultLabel.getStyleClass().add("status-text");
        HBox statusBar = new HBox(resultLabel);
        statusBar.setPadding(new Insets(4, 24, 16, 24));
        return statusBar;
    }

    private Button primaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("primary-button");
        return button;
    }

    private void refresh() {
        if (repository == null) {
            return;
        }
        try {
            List<String> genres = repository.findGenres();
            String selectedGenre = genreFilter.getValue();
            if (selectedGenre == null || !genres.contains(selectedGenre)) {
                selectedGenre = "";
            }
            BookStatus selectedStatus = ALL.equals(statusFilter.getValue()) || statusFilter.getValue() == null
                    ? null : BookStatus.fromDisplayName(statusFilter.getValue());
            List<Book> books = repository.findAll(searchField.getText(), selectedGenre, selectedStatus);
            items.setAll(books);
            resultLabel.setText("Найдено книг: " + books.size());
            refreshGenres(genres, selectedGenre);
        } catch (SQLException exception) {
            showError("Не удалось загрузить каталог", exception);
        }
    }

    private void refreshGenres(List<String> genres, String selectedGenre) {
        updatingFilters = true;
        try {
            genreFilter.getItems().setAll("");
            genreFilter.getItems().addAll(genres);
            genreFilter.setValue(selectedGenre);
        } finally {
            updatingFilters = false;
        }
    }

    private void addBook() {
        openBookDialog(null, repository::add);
    }

    private void editBook() {
        Book selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInformation("Выберите книгу в таблице.");
            return;
        }
        openBookDialog(selected, repository::update);
    }

    private void openBookDialog(Book source, BookDialog.SaveBook save) {
        try {
            BookDialog.show(stage, source, repository.findAuthors(), repository.findGenres(), save).ifPresent(book -> {
                refresh();
                sortedItems.stream().filter(item -> item.getId() == book.getId()).findFirst()
                        .ifPresent(table.getSelectionModel()::select);
            });
        } catch (SQLException exception) {
            showError("Не удалось загрузить подсказки для формы", exception);
        }
    }

    private void deleteBook() {
        Book selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInformation("Выберите книгу в таблице.");
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Удалить книгу «" + selected.getTitle() + "»?", ButtonType.YES, ButtonType.NO);
        confirmation.setHeaderText("Подтверждение удаления");
        if (confirmation.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            try {
                repository.delete(selected.getId());
                refresh();
            } catch (SQLException exception) {
                showError("Не удалось удалить книгу", exception);
            }
        }
    }

    private void importCsv() {
        FileChooser chooser = csvChooser("Импорт книг из CSV");
        File file = chooser.showOpenDialog(stage);
        if (file == null) {
            return;
        }
        try {
            List<Book> books = csvService.importBooks(file.toPath());
            repository.addAll(books);
            refresh();
            showInformation("Импортировано книг: " + books.size());
        } catch (Exception exception) {
            showError("Не удалось импортировать CSV", exception);
        }
    }

    private void exportCsv() {
        FileChooser chooser = csvChooser("Экспорт каталога в CSV");
        chooser.setInitialFileName("books.csv");
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        try {
            csvService.exportBooks(file.toPath(), List.copyOf(sortedItems));
            showInformation("Экспортировано книг: " + items.size());
        } catch (Exception exception) {
            showError("Не удалось экспортировать CSV", exception);
        }
    }

    private FileChooser csvChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV-файлы", "*.csv"));
        return chooser;
    }

    private void showStatistics() {
        try {
            StatisticsDialog.show(stage, repository.countByGenre());
        } catch (SQLException exception) {
            showError("Не удалось построить статистику", exception);
        }
    }

    private void showInformation(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void showError(String header, Throwable exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR,
                exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(),
                ButtonType.OK);
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    private void showFatalError(String header, Throwable exception) {
        showError(header, exception);
        stage.close();
    }

    private void saveScreenshotIfRequested(Scene scene) {
        String argument = getParameters().getRaw().stream()
                .filter(value -> value.startsWith("--screenshot="))
                .findFirst()
                .orElse("");
        if (argument.isBlank()) {
            return;
        }
        Path path = Path.of(argument.substring("--screenshot=".length())).toAbsolutePath();
        Platform.runLater(() -> Platform.runLater(() -> {
            try {
                WritableImage image = scene.snapshot(null);
                ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", path.toFile());
            } catch (IOException exception) {
                exception.printStackTrace();
            } finally {
                Platform.exit();
            }
        }));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
