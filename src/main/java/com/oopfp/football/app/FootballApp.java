package com.oopfp.football.app;

import com.oopfp.football.repository.DataLoadException;
import com.oopfp.football.ui.MainWindow;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.nio.file.Path;

/** JavaFX entry point: loads the dataset (SD0) and opens the main window. */
public class FootballApp extends Application {

    @Override
    public void start(Stage stage) {
        AppContext ctx;
        try {
            ctx = loadContext();
        } catch (DataLoadException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.setHeaderText("The dataset could not be loaded");
            alert.showAndWait();
            Platform.exit();
            return;
        }
        if (ctx.badRowCount() > 0) {
            System.err.println("Skipped " + ctx.badRowCount() + " malformed data rows");
        }
        MainWindow window = new MainWindow(ctx);
        Scene scene = new Scene(window.root(), 1280, 820);
        scene.getStylesheets().add(FootballApp.class.getResource("/ui/app.css").toExternalForm());
        stage.setTitle("Attacking Player Comparison");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }

    /** FOOTBALL_DATA_DIR opens the merged snapshot, SOFASCORE_DATA_DIR a Sofascore one; otherwise the bundled data. */
    private static AppContext loadContext() {
        String merged = System.getenv("FOOTBALL_DATA_DIR");
        if (merged != null && !merged.isBlank()) {
            return AppContext.open(Path.of(merged), DatasetProfile.MERGED);
        }
        String sofa = System.getenv("SOFASCORE_DATA_DIR");
        if (sofa != null && !sofa.isBlank()) {
            return AppContext.open(Path.of(sofa), DatasetProfile.SOFASCORE);
        }
        return AppContext.bundled();
    }
}
