package ru.coursework.bookcatalog.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.Map;

public final class StatisticsDialog {
    private StatisticsDialog() {
    }

    public static void show(Stage owner, Map<String, Integer> statistics) {
        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("Статистика каталога");

        PieChart chart = new PieChart(FXCollections.observableArrayList(
                statistics.entrySet().stream()
                        .map(entry -> new PieChart.Data(entry.getKey(), entry.getValue()))
                        .toList()
        ));
        chart.setTitle("Количество книг по жанрам");
        chart.setLabelsVisible(true);

        int total = statistics.values().stream().mapToInt(Integer::intValue).sum();
        Label summary = new Label("Всего книг: " + total + "   Жанров: " + statistics.size());
        summary.getStyleClass().add("statistics-summary");
        Button close = new Button("Закрыть");
        close.setOnAction(event -> stage.close());

        VBox bottom = new VBox(12, summary, close);
        bottom.setPadding(new Insets(0, 20, 18, 20));
        BorderPane root = new BorderPane(chart);
        root.setBottom(bottom);
        root.getStyleClass().add("page");
        Scene scene = new Scene(root, 680, 520);
        scene.getStylesheets().add(StatisticsDialog.class.getResource("/styles/app.css").toExternalForm());
        stage.setScene(scene);
        stage.showAndWait();
    }
}
