/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.analysis;

import java.util.ArrayList;
import java.util.List;
import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import static processing.core.PConstants.LEFT;
import racecontrol.client.extension.analysis.RaceAnalysisExtension.FeedEntry;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GREEN;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.table.LPTable;
import racecontrol.gui.lpui.table.LPTableColumn;
import racecontrol.gui.lpui.table.LPTableModel;

/**
 * Table model for the overtake feed. Newest overtake first.
 *
 * @author Leonard
 */
public class FeedTableModel
        extends LPTableModel {

    private List<FeedEntry> rows = new ArrayList<>();

    public void setRows(List<FeedEntry> rows) {
        this.rows = rows;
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
            new LPTableColumn("Lap")
            .setMinWidth(LINE_HEIGHT * 2)
            .setMaxWidth(LINE_HEIGHT * 2)
            .setPriority(100)
            .setCellRenderer((a, c) -> text(a, c, "L" + row(c).lap, CENTER, COLOR_LIGHT_GRAY)),
            new LPTableColumn("Passes")
            .setMinWidth(LINE_HEIGHT * 8)
            .setGrowthRate(1)
            .setPriority(100)
            .setCellRenderer((a, c) -> text(a, c,
            "#" + row(c).passerNumber + " " + row(c).passerName, LEFT, COLOR_GREEN)),
            new LPTableColumn("")
            .setMinWidth(LINE_HEIGHT * 1.2f)
            .setMaxWidth(LINE_HEIGHT * 1.2f)
            .setPriority(100)
            .setCellRenderer((a, c) -> text(a, c, "for", CENTER, COLOR_LIGHT_GRAY)),
            new LPTableColumn("Position")
            .setMinWidth(LINE_HEIGHT * 2)
            .setMaxWidth(LINE_HEIGHT * 2)
            .setPriority(100)
            .setCellRenderer((a, c) -> text(a, c, "P" + row(c).position, CENTER, COLOR_WHITE)),
            new LPTableColumn("Passed")
            .setMinWidth(LINE_HEIGHT * 8)
            .setGrowthRate(1)
            .setPriority(100)
            .setCellRenderer((a, c) -> text(a, c,
            "#" + row(c).passedNumber + " " + row(c).passedName, LEFT, COLOR_WHITE))
        };
    }

    private FeedEntry row(LPTable.RenderContext context) {
        return (FeedEntry) context.object;
    }

    private void text(PApplet applet, LPTable.RenderContext context, String text,
            int align, int color) {
        applet.fill(color);
        applet.textFont(LookAndFeel.fontRegular());
        applet.textAlign(align, CENTER);
        float pad = 10;
        String t = text;
        if (applet.textWidth(t) > context.width - pad * 2) {
            while (t.length() > 1 && applet.textWidth(t + "...") > context.width - pad * 2) {
                t = t.substring(0, t.length() - 1);
            }
            t = t + "...";
        }
        applet.text(t, align == LEFT ? pad : context.width / 2f, context.height / 2f);
    }

    @Override
    public float getRowHeight(int rowIndex) {
        return LINE_HEIGHT;
    }
}
