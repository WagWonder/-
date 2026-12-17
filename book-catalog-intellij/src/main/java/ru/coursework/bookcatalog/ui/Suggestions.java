package ru.coursework.bookcatalog.ui;

import java.text.Collator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class Suggestions {
    private static final List<String> AUTHORS = List.of(
            "Александр Пушкин", "Антон Чехов", "Анна Ахматова", "Артур Конан Дойл",
            "Агата Кристи", "Джек Лондон", "Джордж Оруэлл", "Иван Тургенев",
            "Лев Толстой", "Максим Горький", "Михаил Булгаков", "Михаил Лермонтов",
            "Николай Гоголь", "Сергей Есенин", "Фёдор Достоевский");
    private static final List<String> GENRES = List.of(
            "Антиутопия", "Биография", "Детектив", "Драма", "Исторический роман",
            "Научная фантастика", "Повесть", "Поэзия", "Приключения", "Пьеса",
            "Рассказ", "Роман", "Сказка", "Триллер", "Фантастика", "Фэнтези");
    private static final int LIMIT = 8;

    private final List<String> values;

    private Suggestions(List<String> saved, List<String> defaults) {
        Map<String, String> unique = new TreeMap<>(Collator.getInstance(Locale.forLanguageTag("ru")));
        for (String value : saved) {
            if (!value.isBlank()) {
                unique.putIfAbsent(normalize(value), value.strip());
            }
        }
        for (String value : defaults) {
            unique.putIfAbsent(normalize(value), value);
        }
        values = List.copyOf(unique.values());
    }

    static Suggestions authors(List<String> saved) {
        return new Suggestions(saved, AUTHORS);
    }

    static Suggestions genres(List<String> saved) {
        return new Suggestions(saved, GENRES);
    }

    List<String> matching(String text) {
        String entered = text.strip();
        String prefix = normalize(entered);
        if (prefix.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(value -> {
                    String normalized = normalize(value);
                    return !value.equals(entered)
                            && (normalized.startsWith(prefix) || normalized.contains(" " + prefix)
                            || normalized.contains("-" + prefix));
                })
                .limit(LIMIT)
                .toList();
    }

    private static String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT).replace('ё', 'е');
    }
}
