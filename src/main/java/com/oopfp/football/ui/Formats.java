package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

/** Number and text formatting shared by the views. */
public final class Formats {

    public static final String NA = "n/a";

    private Formats() {
    }

    /** Whole numbers without decimals, others with 2; a missing value is "n/a", never 0. */
    public static String value(OptionalDouble v) {
        if (v.isEmpty()) {
            return NA;
        }
        double d = v.getAsDouble();
        if (d == Math.rint(d) && Math.abs(d) < 1e12) {
            return String.format(Locale.ROOT, "%.0f", d);
        }
        return String.format(Locale.ROOT, "%.2f", d);
    }

    public static String money(OptionalLong eur) {
        if (eur.isEmpty()) {
            return NA;
        }
        long v = eur.getAsLong();
        if (v >= 1_000_000) {
            return String.format(Locale.ROOT, "€%.1fm", v / 1_000_000.0);
        }
        return String.format(Locale.ROOT, "€%dk", v / 1000);
    }

    public static String age(OptionalDouble age) {
        return age.isEmpty() ? NA : String.format(Locale.ROOT, "%.0f", Math.floor(age.getAsDouble()));
    }

    public static String height(OptionalInt cm) {
        return cm.isEmpty() ? NA : cm.getAsInt() + " cm";
    }

    /** "2015-16 La Liga (FC Barcelona)" */
    public static String seasonChoice(PlayerSeason ps) {
        String club = ps.getClub().isEmpty() ? "" : " (" + ps.getClub() + ")";
        return ps.getSeason().label() + " " + ps.getCompetition().label() + club;
    }

    /** xG and other small decimals: 2 places; NaN = n/a. */
    public static String xg(double v) {
        return Double.isFinite(v) ? String.format(Locale.ROOT, "%.2f", v) : NA;
    }

    /** One decimal place; NaN = n/a. */
    public static String one(double v) {
        return Double.isFinite(v) ? String.format(Locale.ROOT, "%.1f", v) : NA;
    }

    /** "+1.25" / "-0.40" */
    public static String signed(double v) {
        return Double.isFinite(v) ? String.format(Locale.ROOT, "%+.2f", v) : NA;
    }

    /** A 0-100 number as "12.5%". */
    public static String pct(double v) {
        return Double.isFinite(v) ? String.format(Locale.ROOT, "%.1f%%", v) : NA;
    }

    /** Euros as "€45.0m" from a double. */
    public static String money(double eur) {
        return Double.isFinite(eur) ? money(OptionalLong.of(Math.round(eur))) : NA;
    }
}
