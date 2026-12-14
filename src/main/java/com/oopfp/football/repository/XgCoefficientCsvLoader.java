package com.oopfp.football.repository;

import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.service.xg.LogisticCoefficients;

import java.util.List;

/** Reads xg_logistic_coefficients.csv (source, term, coefficient) into {@link LogisticCoefficients}. */
public class XgCoefficientCsvLoader extends CsvLoader<XgCoefficientCsvLoader.Row> {

    /** One line of the file. */
    public record Row(DataSource source, String term, double value) {
    }

    @Override
    protected Row mapRow(CsvRow row) {
        return new Row(DataSource.fromCode(row.getString("source")), row.getString("term"),
                row.getDouble("coefficient").orElseThrow(() -> new IllegalArgumentException("coefficient is empty")));
    }

    /** @throws DataLoadException when the file is missing; IllegalArgumentException when a term is missing */
    public LogisticCoefficients loadCoefficients(String resource) {
        List<Row> rows = load(resource);
        LogisticCoefficients.Builder b = new LogisticCoefficients.Builder();
        rows.forEach(r -> b.add(r.source(), r.term(), r.value()));
        return b.build();
    }
}
