package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.similarity.SimilarPlayer;
import com.oopfp.football.service.similarity.SimilarityModel;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** UC9: the most similar players and the model choice. */
public class SimilarPlayersView implements View {

    public static final String TITLE = "Similar";

    private final Label heading = new Label("Select a player on the left to see similar players");
    private final ComboBox<SimilarityModel> model = new ComboBox<>();
    private final TableView<SimilarPlayer> table = new TableView<>();
    private final Button open = new Button("Open profile");
    private final Button add = new Button("Add to comparison");
    private final Label message = new Label();
    private final VBox root = new VBox(10);
    private boolean updating;

    private Consumer<SimilarityModel> onModelSelected = m -> { };
    private Consumer<SimilarPlayer> onOpen = p -> { };
    private Consumer<SimilarPlayer> onAdd = p -> { };

    public SimilarPlayersView(List<SimilarityModel> models) {
        heading.getStyleClass().add("heading");
        model.getItems().setAll(models);
        model.setCellFactory(lv -> modelCell());
        model.setButtonCell(modelCell());
        model.getSelectionModel().selectFirst();
        model.valueProperty().addListener((o, old, m) -> {
            if (!updating && m != null) {
                onModelSelected.accept(m);
            }
        });

        TableColumn<SimilarPlayer, String> rank = column("#", 40,
                sp -> String.valueOf(table.getItems().indexOf(sp) + 1));
        TableColumn<SimilarPlayer, String> name = column("Player", 220, sp -> sp.season().getPlayer().getName());
        TableColumn<SimilarPlayer, String> club = column("Club", 180, sp -> sp.season().getClub());
        TableColumn<SimilarPlayer, String> comp = column("Competition", 140,
                sp -> sp.season().getCompetition().label());
        TableColumn<SimilarPlayer, String> role = column("Role", 110, sp -> sp.season().getRole().label());
        TableColumn<SimilarPlayer, String> score = column("Similarity", 100,
                sp -> String.format(Locale.ROOT, "%.3f", sp.similarity()));
        table.getColumns().setAll(List.of(rank, name, club, comp, role, score));
        table.setPlaceholder(new Label("No results yet"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, sel) -> {
            open.setDisable(sel == null);
            add.setDisable(sel == null);
        });
        table.setRowFactory(tv -> {
            var row = new TableRow<SimilarPlayer>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    onOpen.accept(row.getItem());
                }
            });
            return row;
        });
        open.setDisable(true);
        add.setDisable(true);
        open.setOnAction(e -> onOpen.accept(table.getSelectionModel().getSelectedItem()));
        add.setOnAction(e -> onAdd.accept(table.getSelectionModel().getSelectedItem()));
        message.getStyleClass().add("message");
        Label hint = new Label("Score: higher = more similar. Euclidean = 1 / (1 + distance); Cosine = cosine of the angle."
                + " Profiles are percentiles on the radar's per-90 count axes (finishing is left out); candidates are qualified players of the same season.");
        hint.getStyleClass().add("muted");
        hint.setWrapText(true);

        HBox top = new HBox(10, new Label("Similarity model"), model);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(10, open, add, message);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(table, Priority.ALWAYS);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(heading, top, hint, table, actions);
    }

    public void setOnModelSelected(Consumer<SimilarityModel> h) { onModelSelected = h; }
    public void setOnOpen(Consumer<SimilarPlayer> h) { onOpen = h; }
    public void setOnAdd(Consumer<SimilarPlayer> h) { onAdd = h; }

    public void render(PlayerSeason target, List<SimilarPlayer> list, SimilarityModel current) {
        updating = true;
        try {
            model.setValue(current);
        } finally {
            updating = false;
        }
        heading.setText("Players most similar to " + target.label() + " · " + target.getCompetition().label()
                + "  (" + current.name() + ")");
        table.getItems().setAll(list);
        message.setText(list.isEmpty() ? "No comparable players found" : "");
    }

    public void showMessage(String text) {
        message.setText(text);
    }

    /** The profile's season cannot be compared: clear the old list and say why. */
    public void showUnavailable(PlayerSeason target, String reason) {
        heading.setText("Similar players · " + target.label() + " · " + target.getCompetition().label());
        table.getItems().clear();
        message.setText(reason);
    }

    /** For scripted checks. */
    public void chooseModel(String name) {
        model.getItems().stream().filter(m -> m.name().equals(name)).findFirst().ifPresent(model::setValue);
    }

    private static TableColumn<SimilarPlayer, String> column(String title, double width,
                                                             Function<SimilarPlayer, String> f) {
        TableColumn<SimilarPlayer, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(f.apply(cd.getValue())));
        c.setPrefWidth(width);
        c.setSortable(false);
        return c;
    }

    private static ListCell<SimilarityModel> modelCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(SimilarityModel m, boolean empty) {
                super.updateItem(m, empty);
                setText(empty || m == null ? null : m.name());
            }
        };
    }

    @Override
    public String title() {
        return TITLE;
    }

    @Override
    public Parent root() {
        return root;
    }
}
