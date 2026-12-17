package ru.coursework.bookcatalog.service;

import ru.coursework.bookcatalog.model.Book;
import ru.coursework.bookcatalog.model.BookStatus;
import ru.coursework.bookcatalog.model.PublicationYear;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class CsvService {
    private static final char DELIMITER = ';';
    private static final List<String> HEADER = List.of("Название", "Автор", "Год", "Жанр", "Статус", "Примечание");

    public void exportBooks(Path path, List<Book> books) throws IOException {
        StringBuilder output = new StringBuilder("\uFEFF").append(String.join(";", HEADER)).append("\r\n");
        for (Book book : books) {
            List<String> fields = List.of(
                    book.getTitle(),
                    book.getAuthor(),
                    book.getPublicationYear() == null ? "" : book.getPublicationYear().toString(),
                    book.getGenre(),
                    book.getStatus().getDisplayName(),
                    book.getNotes()
            );
            for (int index = 0; index < fields.size(); index++) {
                if (index > 0) {
                    output.append(DELIMITER);
                }
                output.append(escape(fields.get(index)));
            }
            output.append("\r\n");
        }
        Files.writeString(path, output, StandardCharsets.UTF_8);
    }

    public List<Book> importBooks(Path path) throws IOException {
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        List<List<String>> records = parse(text);
        List<Book> books = new ArrayList<>();
        for (int index = 0; index < records.size(); index++) {
            List<String> record = records.get(index);
            if (record.stream().allMatch(String::isBlank)) {
                continue;
            }
            if (record.size() == HEADER.size() && books.isEmpty() && isHeader(record)) {
                continue;
            }
            if (record.size() != HEADER.size()) {
                throw new IOException("В строке " + (index + 1) + " должно быть 6 полей");
            }
            Integer year = parseYear(record.get(2), index + 1);
            Book book = new Book(
                    record.get(0),
                    record.get(1),
                    year,
                    record.get(3),
                    BookStatus.fromDisplayName(record.get(4)),
                    record.get(5)
            );
            if (book.getTitle().isBlank() || book.getAuthor().isBlank()) {
                throw new IOException("В строке " + (index + 1) + " не заполнено название или автор");
            }
            books.add(book);
        }
        return books;
    }

    private static boolean isHeader(List<String> record) {
        for (int index = 0; index < HEADER.size(); index++) {
            if (!HEADER.get(index).equalsIgnoreCase(record.get(index).strip())) {
                return false;
            }
        }
        return true;
    }

    private static Integer parseYear(String value, int line) throws IOException {
        try {
            return PublicationYear.parse(value);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Некорректный год в строке " + line + ": " + value);
        }
    }

    private static String escape(String value) {
        String safe = value == null ? "" : value;
        if (safe.indexOf(DELIMITER) >= 0 || safe.contains("\"") || safe.contains("\r") || safe.contains("\n")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    static List<List<String>> parse(String text) throws IOException {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;

        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (quoted) {
                if (current == '"') {
                    if (index + 1 < text.length() && text.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.isEmpty()) {
                quoted = true;
            } else if (current == DELIMITER) {
                record.add(field.toString());
                field.setLength(0);
            } else if (current == '\r' || current == '\n') {
                if (current == '\r' && index + 1 < text.length() && text.charAt(index + 1) == '\n') {
                    index++;
                }
                record.add(field.toString());
                field.setLength(0);
                records.add(record);
                record = new ArrayList<>();
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw new IOException("CSV содержит незакрытую кавычку");
        }
        if (!field.isEmpty() || !record.isEmpty()) {
            record.add(field.toString());
            records.add(record);
        }
        return records;
    }
}
