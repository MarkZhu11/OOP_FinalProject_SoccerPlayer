package com.oopfp.football.service;

import com.oopfp.football.model.StatDefinition;

import java.util.OptionalDouble;

/** One statistic and its value in the chosen scale; an empty value is shown as "n/a". */
public record StatValue(StatDefinition stat, OptionalDouble value) {
}
