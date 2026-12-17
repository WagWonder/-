package ru.coursework.bookcatalog.repository;

import ru.coursework.bookcatalog.model.Book;
import ru.coursework.bookcatalog.model.BookStatus;
import ru.coursework.bookcatalog.model.PublicationYear;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BookRepository {
    private static final String INSERT_BOOK = """
            INSERT INTO books(title, author, publication_year, genre, status, notes)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    private final String connectionUrl;

    public BookRepository(Path databasePath) {
        Path absolute = databasePath.toAbsolutePath();
        try {
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось создать каталог базы данных", exception);
        }
        this.connectionUrl = "jdbc:sqlite:" + absolute;
    }

    public void initialize() throws SQLException {
        initialize(List.of());
    }

    public void initializeWithDemoData() throws SQLException {
        initialize(List.of(
                new Book("Мастер и Маргарита", "Михаил Булгаков", 1967,
                        "Роман", BookStatus.READ, "Демонстрационная запись"),
                new Book("Преступление и наказание", "Фёдор Достоевский", 1866,
                        "Роман", BookStatus.READING, ""),
                new Book("Мы", "Евгений Замятин", 1924, "Антиутопия", BookStatus.PLANNED, ""),
                new Book("Вишнёвый сад", "Антон Чехов", 1904, "Пьеса", BookStatus.LENT, "")));
    }

    private void initialize(List<Book> initialBooks) throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS books (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
                    author TEXT NOT NULL CHECK (length(trim(author)) > 0),
                    publication_year INTEGER,
                    genre TEXT NOT NULL DEFAULT '',
                    status TEXT NOT NULL,
                    notes TEXT NOT NULL DEFAULT '',
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """;
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            boolean newCatalog;
            try (ResultSet tables = statement.executeQuery(
                    "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'books'")) {
                newCatalog = !tables.next();
            }
            statement.execute(sql);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_books_title ON books(title)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_books_author ON books(author)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_books_genre ON books(genre)");
            if (newCatalog && !initialBooks.isEmpty()) {
                insertBooks(connection, initialBooks);
            }
            connection.commit();
        }
    }

    public List<Book> findAll(String search, String genre, BookStatus status) throws SQLException {
        String normalizedSearch = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
        String normalizedGenre = genre == null ? "" : genre.trim();
        StringBuilder sql = new StringBuilder("""
                SELECT id, title, author, publication_year, genre, status, notes
                FROM books
                WHERE 1 = 1
                """);
        if (!normalizedGenre.isBlank()) {
            sql.append(" AND genre = ?");
        }
        if (status != null) {
            sql.append(" AND status = ?");
        }
        sql.append(" ORDER BY title COLLATE NOCASE, author COLLATE NOCASE");

        try (Connection connection = connect(); PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            if (!normalizedGenre.isBlank()) {
                statement.setString(index++, normalizedGenre);
            }
            if (status != null) {
                statement.setString(index, status.name());
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Book> result = new ArrayList<>();
                while (resultSet.next()) {
                    Book book = readBook(resultSet);
                    String searchable = (book.getTitle() + " " + book.getAuthor()).toLowerCase(Locale.ROOT);
                    if (normalizedSearch.isBlank() || searchable.contains(normalizedSearch)) {
                        result.add(book);
                    }
                }
                return result;
            }
        }
    }

    public Book add(Book book) throws SQLException {
        validate(book);
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(INSERT_BOOK, Statement.RETURN_GENERATED_KEYS)) {
            bindBook(statement, book);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    book.setId(keys.getLong(1));
                }
            }
            return book;
        }
    }

    public void addAll(List<Book> books) throws SQLException {
        books.forEach(BookRepository::validate);
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                insertBooks(connection, books);
                connection.commit();
            } catch (SQLException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    private static void insertBooks(Connection connection, List<Book> books) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_BOOK)) {
            for (Book book : books) {
                bindBook(statement, book);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public void update(Book book) throws SQLException {
        validate(book);
        if (book.getId() <= 0) {
            throw new IllegalArgumentException("Для изменения книги требуется идентификатор");
        }
        String sql = """
                UPDATE books
                SET title = ?, author = ?, publication_year = ?, genre = ?, status = ?, notes = ?
                WHERE id = ?
                """;
        try (Connection connection = connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bindBook(statement, book);
            statement.setLong(7, book.getId());
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Книга не найдена: " + book.getId());
            }
        }
    }

    public void delete(long id) throws SQLException {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM books WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public long countAll() throws SQLException {
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM books")) {
            return resultSet.next() ? resultSet.getLong(1) : 0;
        }
    }

    public List<String> findGenres() throws SQLException {
        return findLabels("SELECT DISTINCT genre FROM books WHERE trim(genre) <> '' ORDER BY genre COLLATE NOCASE");
    }

    public List<String> findAuthors() throws SQLException {
        return findLabels("SELECT DISTINCT author FROM books ORDER BY author COLLATE NOCASE");
    }

    private List<String> findLabels(String sql) throws SQLException {
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            List<String> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(resultSet.getString(1));
            }
            return result;
        }
    }

    public Map<String, Integer> countByGenre() throws SQLException {
        String sql = """
                SELECT CASE WHEN trim(genre) = '' THEN 'Без жанра' ELSE genre END AS display_genre,
                       COUNT(*) AS amount
                FROM books
                GROUP BY display_genre
                ORDER BY amount DESC, display_genre COLLATE NOCASE
                """;
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            Map<String, Integer> result = new LinkedHashMap<>();
            while (resultSet.next()) {
                result.put(resultSet.getString("display_genre"), resultSet.getInt("amount"));
            }
            return result;
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(connectionUrl);
    }

    private static void bindBook(PreparedStatement statement, Book book) throws SQLException {
        statement.setString(1, book.getTitle().trim());
        statement.setString(2, book.getAuthor().trim());
        if (book.getPublicationYear() == null) {
            statement.setNull(3, java.sql.Types.INTEGER);
        } else {
            statement.setInt(3, book.getPublicationYear());
        }
        statement.setString(4, book.getGenre().trim());
        statement.setString(5, book.getStatus().name());
        statement.setString(6, book.getNotes().trim());
    }

    private static Book readBook(ResultSet resultSet) throws SQLException {
        int year = resultSet.getInt("publication_year");
        Integer publicationYear = resultSet.wasNull() ? null : year;
        return new Book(
                resultSet.getLong("id"),
                resultSet.getString("title"),
                resultSet.getString("author"),
                publicationYear,
                resultSet.getString("genre"),
                BookStatus.valueOf(resultSet.getString("status")),
                resultSet.getString("notes")
        );
    }

    private static void validate(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("Книга не задана");
        }
        if (book.getTitle().isBlank()) {
            throw new IllegalArgumentException("Название книги не может быть пустым");
        }
        if (book.getAuthor().isBlank()) {
            throw new IllegalArgumentException("Автор не может быть пустым");
        }
        PublicationYear.validate(book.getPublicationYear());
    }
}
