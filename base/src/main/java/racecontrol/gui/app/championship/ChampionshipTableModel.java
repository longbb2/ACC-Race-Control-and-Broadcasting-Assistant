/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.championship;

import java.util.ArrayList;
import java.util.List;
import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import static processing.core.PConstants.LEFT;
import static processing.core.PConstants.RIGHT;
import racecontrol.client.extension.championship.ChampionshipProjection.ClassProjection;
import racecontrol.client.extension.championship.ChampionshipProjection.DriverProjection;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_RED;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import static racecontrol.gui.LookAndFeel.COLOR_YELLOW;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.table.LPTable;
import racecontrol.gui.lpui.table.LPTableColumn;
import racecontrol.gui.lpui.table.LPTableModel;

/**
 * Table model for the projected championship standings of one class.
 *
 * @author Leonard
 */
public class ChampionshipTableModel
        extends LPTableModel {

    private List<DriverProjection> rows = new ArrayList<>();

    public void setClass(ClassProjection projection) {
        rows = projection == null ? new ArrayList<>() : projection.standings;
    }

    public DriverProjection getRow(int index) {
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public Object getValueAt(int column, int row) {
        return rows.get(row);
    }

    @Override
    public LPTableColumn[] getColumns() {
        return new LPTableColumn[]{
            new LPTableColumn("Pos")
            .setMinWidth(LINE_HEIGHT * 1.2f)
            .setMaxWidth(LINE_HEIGHT * 1.2f)
            .setPriority(1000)
            .setCellRenderer(this::positionRenderer),
            new LPTableColumn("")
            .setMinWidth(LINE_HEIGHT * 1.4f)
            .setMaxWidth(LINE_HEIGHT * 1.4f)
            .setPriority(900)
            .setCellRenderer(this::changeRenderer),
            new LPTableColumn("Was")
            .setMinWidth(LINE_HEIGHT * 1.5f)
            .setMaxWidth(LINE_HEIGHT * 1.5f)
            .setCellRenderer((a, c) -> text(a, c, "P" + row(c).currentStanding, CENTER, false)),
            new LPTableColumn("#")
            .setMinWidth(LINE_HEIGHT * 2f)
            .setMaxWidth(LINE_HEIGHT * 2f)
            .setPriority(800)
            .setCellRenderer((a, c) -> text(a, c, "#" + row(c).driver.carNumber, CENTER, false)),
            new LPTableColumn("Driver")
            .setMinWidth(LINE_HEIGHT * 5)
            .setGrowthRate(3)
            .setPriority(1000)
            .setCellRenderer((a, c) -> text(a, c, row(c).driver.name, LEFT, false)),
            new LPTableColumn("Car")
            .setMinWidth(LINE_HEIGHT * 4)
            .setGrowthRate(2)
            .setPriority(-10)
            .setCellRenderer((a, c) -> text(a, c, row(c).driver.carName, LEFT, false)),
            new LPTableColumn("Points")
            .setMinWidth(LINE_HEIGHT * 2)
            .setMaxWidth(LINE_HEIGHT * 2)
            .setPriority(700)
            .setCellRenderer((a, c) -> text(a, c, String.valueOf(row(c).driver.points), RIGHT, false)),
            new LPTableColumn("Race")
            .setMinWidth(LINE_HEIGHT * 1.8f)
            .setMaxWidth(LINE_HEIGHT * 1.8f)
            .setPriority(700)
            .setCellRenderer(this::racePositionRenderer),
            new LPTableColumn("+Pts")
            .setMinWidth(LINE_HEIGHT * 3)
            .setMaxWidth(LINE_HEIGHT * 3.5f)
            .setPriority(800)
            .setCellRenderer(this::gainedRenderer),
            new LPTableColumn("Total")
            .setMinWidth(LINE_HEIGHT * 2)
            .setMaxWidth(LINE_HEIGHT * 2)
            .setPriority(1000)
            .setCellRenderer((a, c) -> text(a, c, String.valueOf(row(c).projectedTotal), RIGHT, true)),
            new LPTableColumn("Gap")
            .setMinWidth(LINE_HEIGHT * 2)
            .setMaxWidth(LINE_HEIGHT * 2)
            .setPriority(600)
            .setCellRenderer(this::gapRenderer),
            new LPTableColumn("Notes")
            .setMinWidth(LINE_HEIGHT * 6)
            .setGrowthRate(4)
            .setPriority(-20)
            .setCellRenderer((a, c) -> text(a, c, row(c).driver.notes, LEFT, false))
        };
    }

    private DriverProjection row(LPTable.RenderContext context) {
        return (DriverProjection) context.object;
    }

    private void text(PApplet applet, LPTable.RenderContext context,
            String text, int align, boolean bold) {
        DriverProjection p = row(context);
        applet.fill(p.inSession ? COLOR_WHITE : COLOR_LIGHT_GRAY);
        applet.textFont(bold ? LookAndFeel.fontMedium() : LookAndFeel.fontRegular());
        applet.textAlign(align, CENTER);
        float pad = 10;
        // shorten text that does not fit.
        String t = text;
        if (applet.textWidth(t) > context.width - pad * 2) {
            while (t.length() > 1 && applet.textWidth(t + "...") > context.width - pad * 2) {
                t = t.substring(0, t.length() - 1);
            }
            t = t + "...";
        }
        float x = align == LEFT ? pad : (align == RIGHT ? context.width - pad - 5 : context.width / 2f);
        applet.text(t, x, context.height / 2f);
    }

    private void positionRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = row(context);
        applet.noStroke();
        applet.fill(p.projectedStanding == 1 ? COLOR_YELLOW : COLOR_RED);
        applet.rect(1, 1, context.width - 2, context.height - 2);
        applet.fill(p.projectedStanding == 1 ? 0xff000000 : COLOR_WHITE);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontMedium());
        applet.text(String.valueOf(p.projectedStanding), context.width / 2f, context.height / 2f);
    }

    private void changeRenderer(PApplet applet, LPTable.RenderContext context) {
        ChampionshipColumns.drawChange(applet, row(context).standingChange(), 10, context.height);
    }

    private void racePositionRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = row(context);
        if (!p.inSession) {
            applet.fill(COLOR_GRAY);
            applet.textFont(LookAndFeel.fontRegular());
            applet.textAlign(CENTER, CENTER);
            applet.text("--", context.width / 2f, context.height / 2f);
            return;
        }
        text(applet, context, "P" + p.classPosition, CENTER, true);
    }

    private void gainedRenderer(PApplet applet, LPTable.RenderContext context) {
        ChampionshipColumns.drawPointsGained(applet, row(context),
                context.width, context.height, LEFT);
    }

    private void gapRenderer(PApplet applet, LPTable.RenderContext context) {
        DriverProjection p = row(context);
        if (rows.isEmpty() || rows.get(0) == p) {
            text(applet, context, "--", RIGHT, false);
            return;
        }
        int gap = rows.get(0).projectedTotal - p.projectedTotal;
        text(applet, context, "-" + gap, RIGHT, false);
    }

    @Override
    public float getRowHeight(int rowIndex) {
        return LINE_HEIGHT;
    }
}
