package com.oopfp.football.ui;

import com.oopfp.football.model.shot.ShotOutcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Shared setting S5: light/dark theme (no JavaFX toolkit needed; Color is a plain value). */
class ThemeSettingTest {

    @Test
    @DisplayName("TH-01 a new listener hears the current theme once; toggle goes LIGHT -> DARK -> LIGHT")
    void toggleNotifies() {
        ThemeSetting setting = new ThemeSetting(Theme.LIGHT);
        List<Theme> heard = new ArrayList<>();
        setting.subscribe(heard::add);
        setting.toggle();
        setting.toggle();
        assertEquals(List.of(Theme.LIGHT, Theme.DARK, Theme.LIGHT), heard);
        assertEquals(Theme.LIGHT, setting.current());
    }

    @Test
    @DisplayName("TH-02 setting the theme that is already on does not notify")
    void sameThemeIsSilent() {
        ThemeSetting setting = new ThemeSetting(Theme.DARK);
        List<Theme> heard = new ArrayList<>();
        setting.subscribe(heard::add);
        setting.set(Theme.DARK);
        assertEquals(List.of(Theme.DARK), heard);
    }

    @Test
    @DisplayName("TH-03 each theme has 4 different player colours, 4 different shot colours, and a CSS class only for dark")
    void themesAreComplete() {
        for (Theme t : Theme.values()) {
            Set<Object> series = new HashSet<>();
            for (int i = 0; i < t.seriesCount(); i++) {
                series.add(t.series(i));
            }
            assertEquals(4, series.size(), t.name());
            assertEquals(t.series(0), t.series(4), "colours wrap after 4");
            Set<Object> shots = new HashSet<>();
            for (ShotOutcome o : List.of(ShotOutcome.GOAL, ShotOutcome.SAVED, ShotOutcome.BLOCKED, ShotOutcome.OFF_TARGET)) {
                shots.add(t.outcome(o));
            }
            assertEquals(4, shots.size(), t.name());
        }
        assertEquals("", Theme.LIGHT.styleClass());
        assertEquals("dark", Theme.DARK.styleClass());
        assertNotEquals(Theme.LIGHT.pitchField(), Theme.DARK.pitchField());
    }
}
