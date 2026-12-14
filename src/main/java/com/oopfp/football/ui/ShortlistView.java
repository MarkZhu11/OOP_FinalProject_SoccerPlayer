package com.oopfp.football.ui;

import com.oopfp.football.model.Player;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/** UC11: the saved players. */
public class ShortlistView implements View {

    public static final String TITLE = "Shortlist";

    /** One row: the saved player and the day he was added. */
    public record Row(Player player, LocalDate added) {
    }

    private final Label info = Controls.muted("");
    private final TableView<Row> table;
    private final Button open = new Button("Open profile");
    private final Button compare = new Button("Add to comparison");
    private final Button remove = new Button("Remove");
    private final Button export = new Button("Export CSV");
    private final Label message = Controls.message();
    private final VBox root = new VBox(10);
    private Consumer<Player> onOpen = p -> { };
    private Consumer<Player> onRemove = p -> { };
    private Consumer<List<Player>> onCompare = list -> { };
    private Runnable onExport = () -> { };

    public ShortlistView() {
        table = Controls.table("No players yet: click \"Add to shortlist\" on a profile or a ranking", r -> onOpen.accept(r.player()),
                Controls.column("Player", 200, false, r -> r.player().getName()),
                Controls.column("Latest season", 90, false, r -> r.player().latestSeason().getSeason().label()),
                Controls.column("Club", 180, false, r -> r.player().latestSeason().getClub()),
                Controls.column("Competition", 130, false, r -> r.player().latestSeason().getCompetition().label()),
                Controls.column("Role", 110, false, r -> r.player().latestSeason().getRole().label()),
                Controls.column("Value", 80, true, r -> Formats.money(r.player().latestSeason().getMarketValueEur())),
                Controls.column("Added", 90, false, r -> r.added().toString()));
        VBox.setVgrow(table, Priority.ALWAYS);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        open.setDisable(true);
        remove.setDisable(true);
        compare.setDisable(true);
        compare.getStyleClass().add("primary");
        table.getSelectionModel().getSelectedItems().addListener((ListChangeListener<Row>) c -> {
            int n = table.getSelectionModel().getSelectedItems().size();
            open.setDisable(n != 1);
            remove.setDisable(n == 0);
            compare.setDisable(n == 0 || n > ComparisonSession.MAX_PLAYERS);
            compare.setText(n > 0 ? "Add to comparison (" + n + ")" : "Add to comparison");
        });
        compare.setOnAction(e -> onCompare.accept(table.getSelectionModel().getSelectedItems().stream()
                .map(Row::player).toList()));
        open.setOnAction(e -> onOpen.accept(table.getSelectionModel().getSelectedItem().player()));
        remove.setOnAction(e -> List.copyOf(table.getSelectionModel().getSelectedItems())
                .forEach(r -> onRemove.accept(r.player())));
        export.setOnAction(e -> onExport.run());
        HBox actions = new HBox(10, compare, open, remove, export, message);
        actions.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(Controls.heading("Shortlist"), info,
                Controls.muted("Select players (Ctrl/Cmd-click) and click \"Add to comparison\"; they join the players already in the comparison, with their latest detailed season (change it on the Compare page)."), table, actions);
    }

    public void setOnOpen(Consumer<Player> h) { onOpen = h; }
    public void setOnRemove(Consumer<Player> h) { onRemove = h; }
    public void setOnExport(Runnable h) { onExport = h; }
    public void setOnAddToComparison(Consumer<List<Player>> h) { onCompare = h; }

    public void render(List<Row> rows, String where) {
        table.getItems().setAll(rows);
        export.setDisable(rows.isEmpty());
        info.setText(rows.size() + " saved players. The list is kept between runs (" + where + ").");
    }

    public void showMessage(String text) {
        message.setText(text);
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
