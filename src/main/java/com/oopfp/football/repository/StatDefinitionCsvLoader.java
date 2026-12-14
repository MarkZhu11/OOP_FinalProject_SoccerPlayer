package com.oopfp.football.repository;

import com.oopfp.football.model.Availability;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatKind;

/** Turns one row of stat_definitions.csv into a {@link StatDefinition}. */
public class StatDefinitionCsvLoader extends CsvLoader<StatDefinition> {

    @Override
    protected StatDefinition mapRow(CsvRow row) {
        return new StatDefinition(
                row.getString("key"),
                row.getString("label"),
                StatCategory.valueOf(row.getString("category")),
                StatKind.valueOf(row.getString("kind")),
                row.getBoolean("higher_is_better"),
                Availability.fromCode(row.getString("availability")),
                row.getBoolean("radar_axis"),
                row.getString("description"));
    }
}
