package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.DataSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Factory for the xG models: callers ask for a {@link Type} and never call a model constructor themselves.
 * Which providers' own xG is offered comes from the dataset (a list of {@link DataSource}s), not from code.
 */
public class XgModelFactory {

    /** The kinds of model the user can switch between. */
    public enum Type {
        PROVIDER, LOGISTIC_V1, PIPELINE_V2
    }

    /** {@code null} when the dataset has no fitted models (only the providers' own xG). */
    private final LogisticCoefficients coefficients;
    private final List<DataSource> providerSources;

    /** My fitted models plus StatsBomb's own xG (the bundled dataset). */
    public XgModelFactory(LogisticCoefficients coefficients) {
        this(coefficients, List.of(DataSource.STATSBOMB));
    }

    /**
     * My fitted models plus one provider model per source.
     *
     * @param providerSources event providers whose own xG is offered, in menu order; the first one is
     *                        {@link Type#PROVIDER}
     */
    public XgModelFactory(LogisticCoefficients coefficients, List<DataSource> providerSources) {
        this(providerSources, Objects.requireNonNull(coefficients, "coefficients"));
    }

    private XgModelFactory(List<DataSource> providerSources, LogisticCoefficients coefficients) {
        this.coefficients = coefficients;
        this.providerSources = List.copyOf(providerSources);
        if (this.providerSources.isEmpty()) {
            throw new IllegalArgumentException("at least one provider source is needed");
        }
    }

    /** Only the providers' own xG: for a dataset without coefficients for my models. */
    public static XgModelFactory providersOnly(List<DataSource> providerSources) {
        return new XgModelFactory(providerSources, null);
    }

    public XgModel create(Type type) {
        return switch (Objects.requireNonNull(type, "type")) {
            case PROVIDER -> new ProviderXgModel(providerSources.get(0));
            case LOGISTIC_V1 -> new LogisticXgModel(fitted(type));
            case PIPELINE_V2 -> {
                fitted(type);
                yield new PipelineXgModel();
            }
        };
    }

    private LogisticCoefficients fitted(Type type) {
        if (coefficients == null) {
            throw new IllegalArgumentException("No fitted xG model in this dataset: " + type);
        }
        return coefficients;
    }

    /** One instance of every model offered, the default (Model v2 when fitted) first. */
    public List<XgModel> all() {
        List<XgModel> out = new ArrayList<>();
        if (coefficients != null) {
            out.add(create(Type.PIPELINE_V2));
        }
        providerSources.forEach(s -> out.add(new ProviderXgModel(s)));
        if (coefficients != null) {
            out.add(create(Type.LOGISTIC_V1));
        }
        return List.copyOf(out);
    }
}
