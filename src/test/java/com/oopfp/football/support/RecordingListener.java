package com.oopfp.football.support;

import com.oopfp.football.ui.ComparisonListener;
import com.oopfp.football.ui.ComparisonSession;

/** Counts notifications, for the Observer tests. */
public class RecordingListener implements ComparisonListener {

    public int calls;

    @Override
    public void onComparisonChanged(ComparisonSession session) {
        calls++;
    }
}
