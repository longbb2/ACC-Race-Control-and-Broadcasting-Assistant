/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.analysis;

import java.util.List;
import java.util.function.Supplier;
import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import static processing.core.PConstants.RIGHT;
import racecontrol.client.extension.analysis.RaceAnalysis.Prediction;
import racecontrol.client.extension.analysis.RaceAnalysis.Status;
import racecontrol.client.extension.analysis.RaceAnalysisExtension;
import racecontrol.client.model.Car;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_GREEN;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_ORANGE;
import static racecontrol.gui.LookAndFeel.COLOR_PURPLE;
import static racecontrol.gui.LookAndFeel.COLOR_RED;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.table.LPTable;
import racecontrol.gui.lpui.table.LPTableColumn;
import racecontrol.utility.TimeUtils;

/**
 * Pace, trend and catch columns for the live timing race table.
 *
 * @author Leonard
 */
public class AnalysisColumns {

    private AnalysisColumns() {
    }

    /**
     * Appends the analysis columns if they are enabled in the settings.
     *
     * @param columns the existing columns.
     * @param cars supplies the cars shown in the table, to find the best pace.
     */
    public static LPTableColumn[] appendIfEnabled(LPTableColumn[] columns, Supplier<List<Car>> cars) {
        if (!RaceAnalysisExtension.getInstance().showColumns()) {
            return columns;
        }
        LPTableColumn[] extra = new LPTableColumn[]{
            new LPTableColumn("Pace")
            .setMinWidth(LINE_HEIGHT * 3.2f)
            .setMaxWidth(LINE_HEIGHT * 3.4f)
            .setPriority(1)
            .setCellRenderer((a, c) -> paceRenderer(a, c, cars)),
            new LPTableColumn("Trend")
            .setMinWidth(LINE_HEIGHT * 2.6f)
            .setMaxWidth(LINE_HEIGHT * 2.8f)
            .setPriority(3)
            .setCellRenderer(AnalysisColumns::trendRenderer),
            new LPTableColumn("Catch")
            .setMinWidth(LINE_HEIGHT * 3f)
            .setMaxWidth(LINE_HEIGHT * 3.2f)
            .setPriority(4)
            .setCellRenderer(AnalysisColumns::catchRenderer)
        };
        LPTableColumn[] all = new LPTableColumn[columns.length + extra.length];
        System.arraycopy(columns, 0, all, 0, columns.length);
        System.arraycopy(extra, 0, all, columns.length, extra.length);
        return all;
    }

    private static void paceRenderer(PApplet applet, LPTable.RenderContext context,
            Supplier<List<Car>> cars) {
        Car car = (Car) context.object;
        RaceAnalysisExtension ext = RaceAnalysisExtension.getInstance();
        int pace = ext.pace(car);
        applet.textAlign(RIGHT, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        if (pace <= 0) {
            applet.fill(COLOR_GRAY);
            applet.text("--", context.width - 15, context.height / 2f);
            return;
        }
        applet.fill(pace == ext.bestPace(cars.get()) ? COLOR_PURPLE : COLOR_WHITE);
        applet.text(TimeUtils.asLapTime(pace), context.width - 15, context.height / 2f);
    }

    private static void trendRenderer(PApplet applet, LPTable.RenderContext context) {
        Car car = (Car) context.object;
        Prediction p = RaceAnalysisExtension.getInstance().prediction(car);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        boolean hasRate = p.status == Status.CLOSING || p.status == Status.NO_CATCH
                || p.status == Status.LOSING;
        if (!hasRate || Math.abs(p.closingRate) < 0.05) {
            applet.fill(COLOR_GRAY);
            applet.text("--", context.width / 2f, context.height / 2f);
            return;
        }
        boolean closing = p.closingRate > 0;
        applet.noStroke();
        applet.fill(closing ? COLOR_GREEN : COLOR_RED);
        float cx = 12, cy = context.height / 2f, s = 5;
        if (closing) {
            applet.triangle(cx - s, cy + s * 0.6f, cx + s, cy + s * 0.6f, cx, cy - s * 0.8f);
        } else {
            applet.triangle(cx - s, cy - s * 0.6f, cx + s, cy - s * 0.6f, cx, cy + s * 0.8f);
        }
        applet.textAlign(RIGHT, CENTER);
        applet.text(String.format("%.1f", Math.abs(p.closingRate)), context.width - 8, context.height / 2f);
    }

    private static void catchRenderer(PApplet applet, LPTable.RenderContext context) {
        Car car = (Car) context.object;
        Prediction p = RaceAnalysisExtension.getInstance().prediction(car);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        String text;
        switch (p.status) {
            case CLOSING:
                applet.fill(COLOR_GREEN);
                text = "L" + p.catchLap;
                applet.textFont(LookAndFeel.fontMedium());
                break;
            case IN_RANGE:
                applet.fill(COLOR_ORANGE);
                text = "in range";
                break;
            case NO_CATCH:
                applet.fill(COLOR_LIGHT_GRAY);
                text = "no catch";
                break;
            default:
                applet.fill(COLOR_GRAY);
                text = "--";
        }
        applet.text(text, context.width / 2f, context.height / 2f);
    }
}
