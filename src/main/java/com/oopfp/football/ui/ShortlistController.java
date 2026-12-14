package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.Player;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.shortlist.Shortlist;
import com.oopfp.football.service.shortlist.ShortlistEntry;

import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** UC11: add from any screen, remove, open, export. */
public class ShortlistController {

    private final FootballAnalytics analytics;
    private final ShortlistView view;
    private final ExportController exporter;
    private final String where;

    /** @param where where the list is saved, shown to the user (e.g. the file name) */
    public ShortlistController(FootballAnalytics analytics, ShortlistView view, ExportController exporter, String where) {
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.exporter = Objects.requireNonNull(exporter);
        this.where = Objects.requireNonNull(where);
        refresh();
    }

    /** From the Profile or Rankings screen; {@code message} tells the user what happened. */
    public void add(Player p, Consumer<String> message) {
        if (p == null) {
            return;
        }
        if (!analytics.isOnShortlist(p) && analytics.isShortlistFull()) {
            message.accept("The shortlist is full (at most " + Shortlist.MAX_SIZE + " players): remove one first");
            return;
        }
        try {
            boolean added = analytics.addToShortlist(p);
            message.accept(added ? p.getName() + " added to the shortlist" : p.getName() + " is already on the shortlist");
        } catch (UncheckedIOException e) {
            message.accept("Could not save the shortlist, so " + p.getName() + " was not added: " + e.getMessage());
        }
        refresh();
    }

    public void onRemove(Player p) {
        try {
            if (analytics.removeFromShortlist(p)) {
                view.showMessage(p.getName() + " removed");
            }
        } catch (UncheckedIOException e) {
            view.showMessage("Could not save the shortlist, so " + p.getName() + " was not removed: " + e.getMessage());
        }
        refresh();
    }

    public void onExport() {
        exporter.export(Tables.ofShortlist(analytics.shortlistEntries()), view::showMessage);
    }

    public void refresh() {
        Map<Integer, Player> byId = analytics.shortlistPlayers().stream()
                .collect(Collectors.toMap(Player::getId, Function.identity(), (a, b) -> a));
        List<ShortlistView.Row> rows = new ArrayList<>();
        for (ShortlistEntry e : analytics.shortlistEntries()) {
            Player p = byId.get(e.playerId());
            if (p != null) {            // a saved id missing from the data is skipped, not shown broken
                rows.add(new ShortlistView.Row(p, e.added()));
            }
        }
        view.render(rows, where);
    }
}
