package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Shot;

import java.util.OptionalDouble;

/** The event provider's own xG. */
public class ProviderXgModel extends AbstractXgModel {

    private final DataSource source;

    public ProviderXgModel() {
        this(DataSource.STATSBOMB);
    }

    public ProviderXgModel(DataSource source) {
        this.source = source;
    }

    @Override
    public String name() {
        return source.label() + " xG";
    }

    @Override
    public String description() {
        return source == DataSource.STATSBOMB
                ? "StatsBomb's own model (uses defender and goalkeeper positions)"
                : "Expected goals published for " + source.label() + " shots";
    }

    @Override
    protected OptionalDouble nonPenaltyXg(Shot shot) {
        return shot.getSource() == source ? shot.getProviderXg() : OptionalDouble.empty();
    }

    @Override
    public boolean supports(Shot shot) {
        return shot.getSource() == source && xg(shot).isPresent();
    }

    @Override
    protected OptionalDouble penaltyXg(Shot shot) {
        if (source != DataSource.STATSBOMB || shot.getSource() == DataSource.SOFASCORE) {
            return nonPenaltyXg(shot);
        }
        return super.penaltyXg(shot);
    }
}
