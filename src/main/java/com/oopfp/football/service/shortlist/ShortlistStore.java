package com.oopfp.football.service.shortlist;

/** Where the shortlist is kept between runs: a JSON file in the app, memory in the tests. */
public interface ShortlistStore {

    /** The saved list; an empty list when nothing was saved yet. */
    Shortlist load();

    /** @throws java.io.UncheckedIOException when the list cannot be written */
    void save(Shortlist list);
}
