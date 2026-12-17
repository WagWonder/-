package ru.coursework.bookcatalog.model;

import java.util.Arrays;

public enum BookStatus {
    PLANNED("В планах"),
    READING("Читаю"),
    READ("Прочитана"),
    LENT("Выдана");

    private final String displayName;

    BookStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static BookStatus fromDisplayName(String value) {
        return Arrays.stream(values())
                .filter(status -> status.displayName.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElse(PLANNED);
    }

    @Override
    public String toString() {
        return displayName;
    }
}
