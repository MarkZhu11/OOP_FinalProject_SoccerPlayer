package com.oopfp.football.app;

import com.oopfp.football.model.StatOrigin;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.repository.XgCoefficientCsvLoader;
import com.oopfp.football.service.xg.LogisticCoefficients;
import com.oopfp.football.service.xg.XgModel;
import com.oopfp.football.service.xg.XgModelFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dataset differences live in DatasetProfile / StatOrigin data, not in flags or switches. */
class DatasetProfileTest {

    private static final LogisticCoefficients COEF =
            new XgCoefficientCsvLoader().loadCoefficients("/data/xg_logistic_coefficients.csv");

    private static List<String> names(XgModelFactory f) {
        return f.all().stream().map(XgModel::name).toList();
    }

    @Test
    @DisplayName("DP-01 each profile lists its xG models: fitted models around the providers' own xG")
    void xgModelsPerProfile() {
        assertEquals(List.of("Model v2", "StatsBomb xG", "Logistic v1"),
                names(new XgModelFactory(COEF, DatasetProfile.BUNDLED.providerXgSources())));
        assertEquals(List.of("Model v2", "StatsBomb xG", "Sofascore xG", "Opta xG", "Understat xG", "Logistic v1"),
                names(new XgModelFactory(COEF, DatasetProfile.MERGED.providerXgSources())));
        assertEquals(List.of("Sofascore xG"),
                names(XgModelFactory.providersOnly(DatasetProfile.SOFASCORE.providerXgSources())));
    }

    @Test
    @DisplayName("DP-02 a dataset without fitted models refuses Model v2 instead of guessing")
    void providersOnlyRefusesFittedModels() {
        XgModelFactory f = XgModelFactory.providersOnly(List.of(DataSource.SOFASCORE));
        assertThrows(IllegalArgumentException.class, () -> f.create(XgModelFactory.Type.PIPELINE_V2));
        assertEquals("Sofascore xG", f.create(XgModelFactory.Type.PROVIDER).name());
    }

    @Test
    @DisplayName("DP-03 the merged profile names all six sources; shortlist files differ only for Sofascore IDs")
    void labelsAndShortlists() {
        for (String s : List.of("Transfermarkt", "StatsBomb", "Wyscout", "Sofascore", "Opta", "Understat")) {
            assertTrue(DatasetProfile.MERGED.sourcesLabel().contains(s), s);
        }
        assertEquals(DatasetProfile.BUNDLED.shortlistFile(), DatasetProfile.MERGED.shortlistFile());
        assertTrue(!DatasetProfile.SOFASCORE.shortlistFile().equals(DatasetProfile.BUNDLED.shortlistFile()));
    }

    @Test
    @DisplayName("DP-04 every origin names the minutes column that covers its values")
    void minutesColumns() {
        assertEquals("sofascore_minutes", StatOrigin.SOFASCORE.minutesColumn());
        assertEquals("sofascore_minutes", StatOrigin.SOFASCORE_ESTIMATE.minutesColumn());
        assertEquals("opta_minutes", StatOrigin.OPTA.minutesColumn());
        assertEquals("opta_model_minutes", StatOrigin.OPTA_MODEL.minutesColumn());
        assertEquals("", StatOrigin.TRANSFERMARKT.minutesColumn());
        assertEquals("", StatOrigin.STATSBOMB.minutesColumn());
    }
}
