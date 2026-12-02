/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.championship;

import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import static processing.core.PConstants.LEFT;
import static processing.core.PConstants.RIGHT;
import racecontrol.client.extension.championship.ChampionshipExtension;
import racecontrol.client.extension.championship.ChampionshipProjection.DriverProjection;
import racecontrol.client.extension.championship.ChampionshipProjection.Result;
import racecontrol.client.model.Car;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_GREEN;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_PURPLE;
import static racecontrol.gui.LookAndFeel.COLOR_RED;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import static racecontrol.gui.LookAndFeel.COLOR_YELLOW;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.table.LPTable;
import racecontrol.gui.lpui.table.LPTableColumn;

/**
 * Table columns and drawing helpers for the championship projection.
 *
 * @author Leonard
 */
public class ChampionshipColumns {

    /**
     * Colors used for the classes, in the order of the class slots.
     */
    private static final int[] CLASS_COLORS = {
        0xff558ccc, // blue
        0xfffc8800, // orange
        0xff00aa59, // green
        0xffe100ff // purple
    };

    private ChampionshipColumns() {
    }

    /**
     * Columns appended to the live timing race table.
     */
    public static LPTableColumn[] liveTimingColumns() {
        LPTableColumn[] base = baseLiveTimingColumns();
        if (!ChampionshipExtension.getInstance().hasSeason()) {
            return base;
        }
        LPTableColumn[] all = new LPTableColumn[base.length + 1];
        System.arraycopy(base, 0, all, 0, base.length);
        all[base.length] = new LPTableColumn("Notes")
                .setMinWidth(LINE_HEIGHT * 8)
                .setGrowthRate(3)
                .setPriority(1)
                .setCellRenderer(ChampionshipColumns::notesRenderer);
        return all;
    }

    private static void notesRenderer(PApplet applet, LPTable.RenderContext context) {
        Car car = (Car) context.object;
        String text = ChampionshipExtension.getInstance().getNotes(car.carNumber);
        applet.fill(COLOR_LIGHT_GRAY);
        applet.textAlign(LEFT, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        String t = text;
        if (applet.textWidth(t) > context.width - 20) {
            while (t.length() > 1 && applet.textWidth(t + "...") > context.width - 20) {
                t = t.substring(0, t.length() - 1);
            }
            t = t + "...";
        }
        applet.text(t, 10, context.height / 2f);
    }

    private static LPTableColumn[] baseLiveTimingColumns() {
        return new LPTableColumn[]{
            new LPTableColumn("Class")
            .setMinWidth(LINE_HEIGHT * 2.5f)
            .setMaxWidth(LINE_HEIGHT * 2.5f)
            .setPriority(2)
            .setCellRenderer(ChampionshipColumns::classRenderer),
            new LPTableColumn("C.Pos")
            .setMinWidth(LINE_HEIGHT * 1.4f)
            .setMaxWidth(LINE_HEIGHT * 1.6f)
            .setPriority(3)
            .setCellRenderer(ChampionshipColumns::classPositionRenderer),
            new LPTableColumn("+Pts")
            .setMinWidth(LINE_HEIGHT * 2.6f)
            .setMaxWidth(LINE_HEIGHT * 3f)
            .setPriority(5)
            .setCellRenderer(ChampionshipColumns::pointsGainedRenderer),
            new LPTableColumn("Total")
            .setMinWidth(LINE_HEIGHT * 1.6f)
            .setMaxWidth(LINE_HEIGHT * 2f)
            .setPriority(5)
            .setCellRenderer(ChampionshipColumns::totalRenderer),
            new LPTableColumn("Champ")
            .setMinWidth(LINE_HEIGHT * 2.2f)
            .setMaxWidth(LINE_HEIGHT * 2.4f)
            .setPriority(6)
            .setCellRenderer(ChampionshipColumns::standingRenderer)
        };
    }

    /**
     * Returns the projection for the car in a render context or null.
     */
    private static DriverProjection projection(LPTable.RenderContext context) {
        if (!(context.object instanceof Car)) {
            return null;
        }
        Car car = (Car) context.object;
        Result result = ChampionshipExtension.getInstance().getResult();
        return result.forCar(car.carNumber);
    }

    public static int classColor(String className) {
        var classes = ChampionshipExtension.getInstance().getLoadedClasses();
        for (int i = 0; i < classes.size(); i++) {
            if (classes.get(i).name.equals(className)) {
                return CLASS_COLORS[i % CLASS_COLORS.length];
            }
        }
        return COLOR_GRAY;
    }

    private static void noData(PApplet applet, LPTable.RenderContext context) {
        applet.fill(COLOR_GRAY);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        applet.text("--", context.width / 2f, context.height / 2f);
    }

    public static void drawClassBadge(PApplet applet, String className,
            float x, float y, float w, float h) {
        applet.noStroke();
        applet.fill(classColor(className));
        applet.rect(x, y, w, h, 3);
        applet.fill(COLOR_WHITE);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontMedium());
        String text = className;
        while (text.length() > 1 && applet.textWidth(text) > w - 6) {
            text = text.substring(0, text.length() - 1);
        }
        applet.text(text, x + w / 2f, y + h / 2f - 2);
    }

    private static void classRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = projection(context);
        if (p == null) {
            noData(applet, context);
            return;
        }
        drawClassBadge(applet, p.driver.className, 4, 5,
                context.width - 8, context.height - 10);
    }

    private static void classPositionRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = projection(context);
        if (p == null || !p.inSession) {
            noData(applet, context);
            return;
        }
        applet.fill(p.classPosition <= 3 ? COLOR_YELLOW : COLOR_WHITE);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontMedium());
        applet.text(String.valueOf(p.classPosition), context.width / 2f, context.height / 2f);
    }

    private static void pointsGainedRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = projection(context);
        if (p == null) {
            noData(applet, context);
            return;
        }
        drawPointsGained(applet, p, context.width, context.height, RIGHT);
    }

    /**
     * Draws "+25" followed by bonus markers.
     */
    public static void drawPointsGained(PApplet applet, DriverProjection p,
            float width, float height, int align) {
        String bonus = p.bonusLabel();
        applet.textFont(LookAndFeel.fontMedium());
        String pts = "+" + p.pointsGained();
        applet.textFont(LookAndFeel.fontRegular());
        float bonusWidth = bonus.isEmpty() ? 0 : applet.textWidth(bonus) + 8;
        applet.textFont(LookAndFeel.fontMedium());
        float ptsWidth = applet.textWidth(pts);
        float right = width - 10;
        float x = align == RIGHT ? right - bonusWidth - ptsWidth : 10;
        applet.fill(p.pointsGained() > 0 ? COLOR_GREEN : COLOR_LIGHT_GRAY);
        applet.textAlign(LEFT, CENTER);
        applet.text(pts, x, height / 2f);
        if (!bonus.isEmpty()) {
            applet.textFont(LookAndFeel.fontRegular());
            applet.fill(COLOR_PURPLE);
            applet.text(bonus, x + ptsWidth + 8, height / 2f);
        }
    }

    private static void totalRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = projection(context);
        if (p == null) {
            noData(applet, context);
            return;
        }
        applet.fill(COLOR_WHITE);
        applet.textAlign(RIGHT, CENTER);
        applet.textFont(LookAndFeel.fontMedium());
        applet.text(String.valueOf(p.projectedTotal), context.width - 10, context.height / 2f);
    }

    private static void standingRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = projection(context);
        if (p == null) {
            noData(applet, context);
            return;
        }
        drawStanding(applet, p, context.width, context.height);
    }

    /**
     * Draws "P3" with a green up or red down arrow and the number of places
     * gained or lost.
     */
    public static void drawStanding(PApplet applet, DriverProjection p, float width, float height) {
        String text = "P" + p.projectedStanding;
        applet.textFont(LookAndFeel.fontMedium());
        applet.fill(p.projectedStanding == 1 ? COLOR_YELLOW : COLOR_WHITE);
        applet.textAlign(LEFT, CENTER);
        float x = 10;
        applet.text(text, x, height / 2f);
        x += Math.max(applet.textWidth("P00"), applet.textWidth(text)) + 6;
        drawChange(applet, p.standingChange(), x, height);
    }

    /**
     * Draws an arrow and number for a change in position.
     */
    public static void drawChange(PApplet applet, int change, float x, float height) {
        float cy = height / 2f;
        float s = 6;
        applet.noStroke();
        applet.textFont(LookAndFeel.fontRegular());
        applet.textAlign(LEFT, CENTER);
        if (change > 0) {
            applet.fill(COLOR_GREEN);
            applet.triangle(x, cy + s * 0.6f, x + s * 2, cy + s * 0.6f, x + s, cy - s);
            applet.text(String.valueOf(change), x + s * 2 + 4, cy);
        } else if (change < 0) {
            applet.fill(COLOR_RED);
            applet.triangle(x, cy - s * 0.6f, x + s * 2, cy - s * 0.6f, x + s, cy + s);
            applet.text(String.valueOf(-change), x + s * 2 + 4, cy);
        } else {
            applet.fill(COLOR_GRAY);
            applet.rect(x, cy - 1.5f, s * 2, 3);
        }
    }

    /**
     * Appends the championship columns to an array of columns if enabled.
     */
    public static LPTableColumn[] appendIfEnabled(LPTableColumn[] columns) {
        if (!ChampionshipExtension.getInstance().showColumns()) {
            return columns;
        }
        LPTableColumn[] extra = liveTimingColumns();
        LPTableColumn[] all = new LPTableColumn[columns.length + extra.length];
        System.arraycopy(columns, 0, all, 0, columns.length);
        System.arraycopy(extra, 0, all, columns.length, extra.length);
        return all;
    }
}
