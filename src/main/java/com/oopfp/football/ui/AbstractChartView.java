package com.oopfp.football.ui;

import com.oopfp.football.service.RadarData;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/**
 * Base of the chart views: {@link #draw} clears the canvas, draws the frame, then the series, so a chart only
 * implements {@link #drawSeries}. Colours come from the current {@link Theme}.
 */
public abstract class AbstractChartView {

    protected final Canvas canvas;
    protected Theme theme = Theme.LIGHT;
    private RadarData last;

    protected AbstractChartView(double width, double height) {
        this.canvas = new Canvas(width, height);
    }

    /** Shared setting S5: recolours the chart and redraws what it showed. */
    public void setTheme(Theme theme) {
        this.theme = theme;
        if (last != null) {
            draw(last);
        }
    }

    public final void draw(RadarData data) {
        last = data;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        drawFrame(data);
        drawSeries(data);
    }

    /** Axes, grid and labels. Default: nothing. */
    protected void drawFrame(RadarData data) {
    }

    protected abstract void drawSeries(RadarData data);
}
