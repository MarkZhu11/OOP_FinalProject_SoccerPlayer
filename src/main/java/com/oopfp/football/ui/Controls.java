package com.oopfp.football.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Helpers that build the same kinds of controls for every screen. */
public final class Controls {

    private Controls() {
    }

    /** A text column; {@code right} aligns numbers to the right. */
    public static <T> TableColumn<T, String> column(String title, double width, boolean right, Function<T, String> text) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(text.apply(cd.getValue())));
        if (right) {
            c.setStyle("-fx-alignment: CENTER-RIGHT;");
        }
        return c;
    }

    /** A number column that sorts as numbers (NaN = empty, sorted last). */
    public static <T> TableColumn<T, Number> numberColumn(String title, double width, Function<T, Double> value,
                                                           Function<Double, String> format) {
        TableColumn<T, Number> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(value.apply(cd.getValue())));
        c.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(Number n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null || Double.isNaN(n.doubleValue()) ? (empty ? null : Formats.NA)
                        : format.apply(n.doubleValue()));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
        return c;
    }

    /** A table with these columns, a placeholder, and a double-click handler. */
    @SafeVarargs
    public static <T> TableView<T> table(String placeholder, Consumer<T> onDoubleClick, TableColumn<T, ?>... columns) {
        TableView<T> t = new TableView<>();
        t.getColumns().setAll(List.of(columns));
        t.setPlaceholder(new Label(placeholder));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        if (onDoubleClick != null) {
            t.setRowFactory(tv -> {
                TableRow<T> row = new TableRow<>();
                row.setOnMouseClicked(e -> {
                    if (e.getClickCount() == 2 && !row.isEmpty()) {
                        onDoubleClick.accept(row.getItem());
                    }
                });
                return row;
            });
        }
        return t;
    }

    /** A combo box that shows each item with {@code text}. */
    public static <T> ComboBox<T> combo(List<T> items, Function<T, String> text) {
        ComboBox<T> c = new ComboBox<>();
        c.getItems().setAll(items);
        c.setCellFactory(lv -> cell(text));
        c.setButtonCell(cell(text));
        if (!items.isEmpty()) {
            c.getSelectionModel().selectFirst();
        }
        return c;
    }

    /** A combo box whose first entry is "Any" (an empty Optional), then the items. */
    public static <T> ComboBox<Optional<T>> anyCombo(List<T> items, Function<T, String> text) {
        List<Optional<T>> all = new ArrayList<>();
        all.add(Optional.empty());
        items.forEach(i -> all.add(Optional.of(i)));
        return combo(all, o -> o.map(text).orElse("Any"));
    }

    private static <T> ListCell<T> cell(Function<T, String> text) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : text.apply(item));
            }
        };
    }

    public static Label heading(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("heading");
        l.setWrapText(true);
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setWrapText(true);
        return l;
    }

    public static Label message() {
        Label l = new Label();
        l.getStyleClass().add("message");
        l.setWrapText(true);
        return l;
    }

    /** A small upper-case title that starts a group of settings. */
    public static Label section(String text) {
        Label l = new Label(text.toUpperCase(Locale.ROOT));
        l.getStyleClass().add("section-title");
        return l;
    }
}
