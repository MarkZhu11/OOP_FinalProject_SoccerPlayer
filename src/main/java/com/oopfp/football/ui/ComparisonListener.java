package com.oopfp.football.ui;

/** Observer of the {@link ComparisonSession}. */
@FunctionalInterface
public interface ComparisonListener {

    void onComparisonChanged(ComparisonSession session);
}
