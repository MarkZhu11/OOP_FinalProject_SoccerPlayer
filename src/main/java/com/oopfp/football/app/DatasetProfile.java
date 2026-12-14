package com.oopfp.football.app;

import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.repository.RepositoryFactory;
import com.oopfp.football.service.shortlist.JsonShortlistStore;
import com.oopfp.football.service.shortlist.ShortlistStore;
import com.oopfp.football.service.xg.XgModelFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * What differs between the datasets the app can open: the sources it names, which providers' own xG it has,
 * whether my fitted xG models exist for it, and its shortlist file.
 *
 * @param name              short name, e.g. "merged"
 * @param sourcesLabel      the sources, as shown in the status bar
 * @param providerXgSources providers whose own xG is offered, in menu order
 * @param fittedXgModels    true when the dataset has coefficients for my models
 * @param shortlistFile     file name of the shortlist in the user's home folder
 */
public record DatasetProfile(String name, String sourcesLabel, List<DataSource> providerXgSources,
                             boolean fittedXgModels, String shortlistFile) {

    /** The files bundled in the jar (/data). */
    public static final DatasetProfile BUNDLED = new DatasetProfile("bundled",
            "Transfermarkt, StatsBomb Open Data, Wyscout", List.of(DataSource.STATSBOMB), true, "shortlist.json");

    /** The merged snapshot (data/merged), opened with FOOTBALL_DATA_DIR. */
    public static final DatasetProfile MERGED = new DatasetProfile("merged",
            "Transfermarkt, StatsBomb, Wyscout, Sofascore, Opta, Understat",
            List.of(DataSource.STATSBOMB, DataSource.SOFASCORE, DataSource.OPTA, DataSource.UNDERSTAT),
            true, "shortlist.json");

    /** A Sofascore-only snapshot, opened with SOFASCORE_DATA_DIR; its player IDs are Sofascore's own. */
    public static final DatasetProfile SOFASCORE = new DatasetProfile("sofascore", "Sofascore",
            List.of(DataSource.SOFASCORE), false, "shortlist-sofascore.json");

    public DatasetProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(sourcesLabel, "sourcesLabel");
        providerXgSources = List.copyOf(providerXgSources);
        Objects.requireNonNull(shortlistFile, "shortlistFile");
    }

    /** The xG models this dataset supports; reads the coefficients file only when fitted models exist. */
    public XgModelFactory xgModels(RepositoryFactory data) {
        return fittedXgModels ? new XgModelFactory(data.xgCoefficients(), providerXgSources)
                : XgModelFactory.providersOnly(providerXgSources);
    }

    /** The shortlist file in the user's home that belongs to this dataset's player IDs. */
    public ShortlistStore shortlistStore() {
        Path standard = JsonShortlistStore.inUserHome().file();
        return new JsonShortlistStore(standard.resolveSibling(shortlistFile));
    }
}
