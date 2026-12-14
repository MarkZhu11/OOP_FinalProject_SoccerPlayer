package com.oopfp.football.support;

import com.oopfp.football.service.shortlist.Shortlist;
import com.oopfp.football.service.shortlist.ShortlistEntry;
import com.oopfp.football.service.shortlist.ShortlistStore;

import java.util.ArrayList;
import java.util.List;

/** Test double: keeps the last saved list in memory and counts saves. */
public class InMemoryShortlistStore implements ShortlistStore {

    private List<ShortlistEntry> saved = new ArrayList<>();
    public int saves;

    @Override
    public Shortlist load() {
        Shortlist s = new Shortlist();
        saved.forEach(s::add);
        return s;
    }

    @Override
    public void save(Shortlist list) {
        saved = new ArrayList<>(list.entries());
        saves++;
    }
}
