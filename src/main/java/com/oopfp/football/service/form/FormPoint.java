package com.oopfp.football.service.form;

import com.oopfp.football.model.Appearance;

import java.util.OptionalDouble;

/**
 * One match on the form line: the value in that match and the rolling average of the last N matches
 * (empty while the metric has no value, e.g. xG in a Champions League match).
 */
public record FormPoint(Appearance appearance, OptionalDouble value, OptionalDouble rollingAverage) {
}
