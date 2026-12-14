package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.service.export.Table;
import com.oopfp.football.service.export.TableExporter;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Setting S4: one controller for every Export button. Asks where to save, then writes the table. */
public class ExportController {

    private final FootballAnalytics analytics;
    private final TableExporter format;
    private final Supplier<Window> owner;

    public ExportController(FootballAnalytics analytics, TableExporter format, Supplier<Window> owner) {
        this.analytics = Objects.requireNonNull(analytics);
        this.format = Objects.requireNonNull(format);
        this.owner = Objects.requireNonNull(owner);
    }

    /** Opens a save dialog; {@code message} gets "Saved to ..." or the error. */
    public void export(Table table, Consumer<String> message) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export table");
        chooser.setInitialFileName(fileName(table.title()) + "." + format.extension());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(format.extension().toUpperCase() + " file",
                "*." + format.extension()));
        File f = chooser.showSaveDialog(owner.get());
        if (f != null) {
            exportTo(table, f.toPath(), message);
        }
    }

    /** Writes without a dialog (used by export() and by scripted checks). */
    public void exportTo(Table table, Path file, Consumer<String> message) {
        try {
            analytics.export(table, format, file);
            message.accept("Saved " + table.rows().size() + " rows to " + file.getFileName());
        } catch (IOException e) {
            message.accept("Could not save the file: " + e.getMessage());
        }
    }

    /** "Ranking: Goals | season = 2015-16" -> "Ranking_Goals_season_2015-16" */
    static String fileName(String title) {
        String s = title.replaceAll("[^A-Za-z0-9.-]+", "_").replaceAll("^_+|_+$", "");
        if (s.isEmpty()) {
            return "table";
        }
        return s.length() > 60 ? s.substring(0, 60) : s;
    }
}
