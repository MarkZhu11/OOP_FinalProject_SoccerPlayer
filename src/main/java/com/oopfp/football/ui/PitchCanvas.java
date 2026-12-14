package com.oopfp.football.ui;

import com.oopfp.football.model.shot.PitchPoint;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.service.shot.ShotPoint;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;

import java.util.List;
import java.util.function.Consumer;

/**
 * The attacking half of a 105 x 68 m pitch, goal at the top, one dot per shot (UC10). Dot size grows with xG;
 * colour shows the outcome. Clicking a dot selects that shot.
 */
public class PitchCanvas extends Canvas {

    private static final double HALF = PitchPoint.LENGTH / 2;     // 52.5 m deep
    private List<ShotPoint> points = List.of();
    private ShotPoint selected;
    private Theme theme = Theme.LIGHT;
    private Consumer<ShotPoint> onSelect = p -> { };

    public PitchCanvas(double width) {
        super(width, width * HALF / PitchPoint.WIDTH);
        setOnMouseClicked(e -> {
            ShotPoint hit = nearest(e.getX(), e.getY());
            if (hit != null) {
                select(hit);
                onSelect.accept(hit);
            }
        });
        draw();
    }

    public void setOnSelect(Consumer<ShotPoint> h) {
        onSelect = h;
    }

    public void setPoints(List<ShotPoint> points) {
        this.points = List.copyOf(points);
        this.selected = null;
        draw();
    }

    public void select(ShotPoint p) {
        selected = p;
        draw();
    }

    /** Shared setting S5: field, lines and dot colours follow the theme. */
    public void setTheme(Theme theme) {
        this.theme = theme;
        draw();
    }

    public Color colour(ShotOutcome o) {
        return theme.outcome(o);
    }

    // pitch metres -> canvas pixels: across = y (0..68), down = distance from the goal line
    private double px(PitchPoint p) {
        return p.y() / PitchPoint.WIDTH * getWidth();
    }

    private double py(PitchPoint p) {
        return Math.min(PitchPoint.LENGTH - p.x(), HALF) / HALF * getHeight();
    }

    private double m() {          // pixels per metre
        return getWidth() / PitchPoint.WIDTH;
    }

    private static double radius(ShotPoint p, double m) {
        double xg = p.xg().orElse(0.02);          // a shot the model cannot value is drawn small
        return 3 + 14 * Math.sqrt(xg) * m / 8;
    }

    private ShotPoint nearest(double x, double y) {
        ShotPoint best = null;
        double bestD = Double.MAX_VALUE;
        for (ShotPoint p : points) {
            double dx = px(p.shot().getLocation()) - x;
            double dy = py(p.shot().getLocation()) - y;
            double d = Math.hypot(dx, dy);
            if (d <= radius(p, m()) + 3 && d < bestD) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth(), h = getHeight(), m = m();
        g.setFill(theme.pitchField());
        g.fillRect(0, 0, w, h);
        g.setStroke(theme.pitchLine());
        g.setLineWidth(1.5);
        g.strokeRect(1, 1, w - 2, h - 2);
        double cx = w / 2;
        // penalty area 40.32 x 16.5, goal area 18.32 x 5.5, goal 7.32, spot at 11 m, arc r = 9.15
        g.strokeRect(cx - 20.16 * m, 1, 40.32 * m, 16.5 * m);
        g.strokeRect(cx - 9.16 * m, 1, 18.32 * m, 5.5 * m);
        g.setLineWidth(4);
        g.strokeLine(cx - 3.66 * m, 1, cx + 3.66 * m, 1);
        g.setLineWidth(1.5);
        g.setFill(theme.pitchLine());
        g.fillOval(cx - 2, 11 * m - 2, 4, 4);
        g.strokeArc(cx - 9.15 * m, 11 * m - 9.15 * m, 18.3 * m, 18.3 * m, 217, 106, ArcType.OPEN);
        g.strokeArc(cx - 9.15 * m, h - 9.15 * m, 18.3 * m, 18.3 * m, 0, 180, ArcType.OPEN);

        // big chances last, so small dots are not hidden under them
        List<ShotPoint> order = points.stream()
                .sorted((a, b) -> Double.compare(b.xg().orElse(0), a.xg().orElse(0))).toList();
        for (ShotPoint p : order) {
            double r = radius(p, m);
            double x = px(p.shot().getLocation()), y = py(p.shot().getLocation());
            Color c = colour(p.shot().getOutcome());
            g.setFill(c.deriveColor(0, 1, 1, p.shot().isGoal() ? 0.85 : 0.45));
            g.fillOval(x - r, y - r, 2 * r, 2 * r);
            g.setStroke(c.darker());
            g.setLineWidth(1);
            g.strokeOval(x - r, y - r, 2 * r, 2 * r);
        }
        if (selected != null) {
            double r = radius(selected, m) + 4;
            double x = px(selected.shot().getLocation()), y = py(selected.shot().getLocation());
            g.setStroke(theme.text());
            g.setLineWidth(2.5);
            g.strokeOval(x - r, y - r, 2 * r, 2 * r);
        }
    }
}
