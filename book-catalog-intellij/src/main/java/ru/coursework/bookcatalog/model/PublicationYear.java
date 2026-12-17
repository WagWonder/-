package ru.coursework.bookcatalog.model;

public final class PublicationYear {
    public static final String ERROR_MESSAGE = "Укажите целый год от 0 до 2100 или оставьте поле пустым.";

    private PublicationYear() {
    }

    public static Integer parse(String text) {
        if (text.isBlank()) {
            return null;
        }
        final int year;
        try {
            year = Integer.parseInt(text.strip());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(ERROR_MESSAGE, exception);
        }
        validate(year);
        return year;
    }

    public static void validate(Integer year) {
        if (year != null && (year < 0 || year > 2100)) {
            throw new IllegalArgumentException(ERROR_MESSAGE);
        }
    }
}
