/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.analysis;

import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import racecontrol.client.extension.analysis.RaceAnalysisExtension;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_DARK_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.LPContainer;
import racecontrol.gui.lpui.table.LPTable;

/**
 * Page with the running list of on track overtakes.
 *
 * @author Leonard
 */
public class FeedPanel
        extends LPContainer {

    private final LPTable table = new LPTable();
    private final FeedTableModel model = new FeedTableModel();
    private int lastCount = -1;

    public FeedPanel() {
        setName("Race Feed");
        table.setTableModel(model);
        addComponent(table);
    }

    @Override
    public void draw(PApplet applet) {
        applet.fill(COLOR_DARK_GRAY);
        applet.noStroke();
        applet.rect(0, 0, getWidth(), getHeight());
        applet.fill(COLOR_LIGHT_GRAY);
        applet.textFont(LookAndFeel.fontRegular());
        applet.textAlign(CENTER, CENTER);
        if (model.getRowCount() == 0) {
            applet.text("No overtakes yet. On track passes show up here during a race "
                    + "(pit stop changes are left out).", getWidth() / 2f, getHeight() / 2f);
        }
    }

    @Override
    public void onResize(float w, float h) {
        table.setPosition(10, 10);
        table.setSize(w - 20, h - 20);
    }

    public void refresh() {
        var feed = RaceAnalysisExtension.getInstance().getFeed();
        if (feed.size() == lastCount) {
            return;
        }
        lastCount = feed.size();
        model.setRows(feed);
        table.invalidate();
        invalidate();
    }
}
