package com.oopfp.football.ui;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/** UC6: the search box at the top of the window and the result list that drops down under it. */
public class SearchView implements View {

    private final TextField query = new TextField();
    private final ListView<Player> results = new ListView<>();
    private final Label message = new Label();
    private final HBox bar = new HBox(10);
    private final VBox dropdown = new VBox(4);
    private Consumer<String> onQueryChanged = q -> { };
    private Consumer<Player> onPlayerSelected = p -> { };
    private boolean selecting;

    public SearchView() {
        query.setPromptText("Search a player (2+ letters, Enter = best match)");
        query.setId("search-box");
        query.setPrefColumnCount(28);
        query.getStyleClass().add("search-box");
        query.textProperty().addListener((obs, old, text) -> {
            if (!selecting) {
                onQueryChanged.accept(text);
            }
        });
        query.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                clearResults();
                return;
            }
            if (results.getItems().isEmpty()) {
                return;
            }
            if (e.getCode() == KeyCode.ENTER) {
                results.getSelectionModel().select(0);
            } else if (e.getCode() == KeyCode.DOWN) {
                results.requestFocus();
                if (results.getSelectionModel().isEmpty()) {
                    results.getSelectionModel().select(0);
                }
            }
        });
        results.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                clearResults();
                query.requestFocus();
            }
        });
        results.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) {
                    setText(null);
                    return;
                }
                PlayerSeason latest = p.latestSeason();
                setText(p.getName() + "\n" + latest.getClub() + " · " + latest.getRole().label()
                        + " · " + latest.getSeason().label());
            }
        });
        results.getSelectionModel().selectedItemProperty().addListener((obs, old, p) -> {
            if (p != null) {
                onPlayerSelected.accept(p);
                close(p);
            }
        });
        message.getStyleClass().add("muted");
        results.setPrefHeight(320);
        VBox.setVgrow(results, Priority.ALWAYS);
        dropdown.getStyleClass().add("search-dropdown");
        dropdown.setPadding(new Insets(8));
        dropdown.setMaxWidth(440);
        dropdown.setMaxHeight(380);
        dropdown.getChildren().addAll(message, results);
        showDropdown(false);

        Label appName = new Label("Attacking Player Comparison");
        appName.getStyleClass().add("app-name");
        bar.getStyleClass().add("top-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(8, 14, 8, 14));
        bar.getChildren().addAll(appName, query);
    }

    public void setOnQueryChanged(Consumer<String> handler) {
        this.onQueryChanged = handler;
    }

    public void setOnPlayerSelected(Consumer<Player> handler) {
        this.onPlayerSelected = handler;
    }

    public void showResults(List<Player> players) {
        message.setText(players.size() + (players.size() == 1 ? " player" : " players") + "  ·  Esc closes");
        results.getItems().setAll(players);
        showDropdown(true);
    }

    public void clearResults() {
        message.setText("");
        results.getItems().clear();
        showDropdown(false);
    }

    public void showMessage(String text) {
        results.getItems().clear();
        message.setText(text);
        showDropdown(true);
    }

    public void typeQuery(String text) {
        query.setText(text);
    }

    public void selectResult(int index) {
        results.getSelectionModel().select(index);
    }

    /** The result list; MainWindow lays it over the pages, under the search box. */
    public Parent dropdown() {
        return dropdown;
    }

    /** After a pick: the box shows the player's name and the list closes. */
    private void close(Player p) {
        selecting = true;
        try {
            Platform.runLater(() -> {
                results.getSelectionModel().clearSelection();
                results.getItems().clear();
            });
            query.setText(p.getName());
            query.positionCaret(query.getText().length());
        } finally {
            selecting = false;
        }
        showDropdown(false);
    }

    private void showDropdown(boolean on) {
        dropdown.setVisible(on);
        dropdown.setManaged(on);
    }

    @Override
    public String title() {
        return "Search";
    }

    /** Puts a control at the right end of the top bar (the theme button, S5). */
    public void addToBarEnd(Node node) {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        bar.getChildren().addAll(gap, node);
    }

    @Override
    public Parent root() {
        return bar;
    }
}
