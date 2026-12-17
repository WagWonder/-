package ru.coursework.bookcatalog.model;

import java.util.Objects;

public final class Book {
    private long id;
    private String title;
    private String author;
    private Integer publicationYear;
    private String genre;
    private BookStatus status;
    private String notes;

    public Book(long id, String title, String author, Integer publicationYear,
                String genre, BookStatus status, String notes) {
        this.id = id;
        this.title = normalize(title);
        this.author = normalize(author);
        this.publicationYear = publicationYear;
        this.genre = normalize(genre);
        this.status = status == null ? BookStatus.PLANNED : status;
        this.notes = normalize(notes);
    }

    public Book(String title, String author, Integer publicationYear,
                String genre, BookStatus status, String notes) {
        this(0, title, author, publicationYear, genre, status, notes);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = normalize(title);
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = normalize(author);
    }

    public Integer getPublicationYear() {
        return publicationYear;
    }

    public void setPublicationYear(Integer publicationYear) {
        this.publicationYear = publicationYear;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = normalize(genre);
    }

    public BookStatus getStatus() {
        return status;
    }

    public void setStatus(BookStatus status) {
        this.status = status == null ? BookStatus.PLANNED : status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = normalize(notes);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof Book book)) {
            return false;
        }
        return id == book.id
                && Objects.equals(title, book.title)
                && Objects.equals(author, book.author)
                && Objects.equals(publicationYear, book.publicationYear)
                && Objects.equals(genre, book.genre)
                && status == book.status
                && Objects.equals(notes, book.notes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, author, publicationYear, genre, status, notes);
    }
}
