/*
 * Copyright (c) 2021 Leonard Schüngel
 * 
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.livetiming.timing.tablemodels;

import java.util.ArrayList;
import java.util.List;
import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import racecontrol.client.model.Car;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_ORANGE;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import racecontrol.gui.app.livetiming.timing.TrackOrder;
import racecontrol.gui.lpui.table.LPTable;
import racecontrol.utility.TimeUtils;
import racecontrol.gui.app.analysis.AnalysisColumns;
import racecontrol.gui.app.championship.ChampionshipColumns;
import static java.util.stream.Collectors.toList;
import racecontrol.gui.lpui.table.LPTableColumn;
import static processing.core.PConstants.RIGHT;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.BestLaptime;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.CarNumberColumn;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.ConstructorColumn;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.CurrentLaptime;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.LapCount;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.LastLaptime;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.NameColumn;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.OvertakeIndicator;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.PitFlagColumn;
import racecontrol.gui.app.livetiming.timing.tablemodels.columns.PositionColumn;

/**
 *
 * @author Leonard
 */
public class RaceTableModel
        extends LiveTimingTableModel {

    @Override
    public LPTableColumn[] getColumns() {
        boolean track = TrackOrder.isTrackOrder();
        List<LPTableColumn> columns = new ArrayList<>();
        columns.add(new PositionColumn());
        columns.add(new NameColumn());
        columns.add(new ConstructorColumn());
        columns.add(new CarNumberColumn());
        columns.add(new PitFlagColumn());
        columns.add(new OvertakeIndicator());
        if (track) {
            columns.add(new LPTableColumn("Down")
                    .setMinWidth(75)
                    .setMaxWidth(75)
                    .setPriority(5)
                    .setCellRenderer(this::lapsDownRenderer));
        }
        columns.add(new LPTableColumn(track ? "Gap ahead" : "Gap")
                .setMinWidth(track ? 125 : 100)
                .setMaxWidth(track ? 125 : 100)
                .setPriority(10)
                .setTextAlign(RIGHT)
                .setCellRenderer(track
                        ? this::trackGapRenderer
                        : (applet, context) -> gapRenderer(applet, context)));
        columns.add(new LPTableColumn("To Leader")
                .setMinWidth(100)
                .setMaxWidth(150)
                .setPriority(10)
                .setTextAlign(RIGHT)
                .setCellRenderer((applet, context) -> gapToLeaderRenderer(applet, context)));
        columns.add(new CurrentLaptime());
        columns.add(new LastLaptime());
        columns.add(new BestLaptime());
        columns.add(new LapCount());
        LPTableColumn[] base = AnalysisColumns.appendIfEnabled(
                columns.toArray(new LPTableColumn[0]), () -> entries);
        return ChampionshipColumns.appendIfEnabled(base);
    }

    /**
     * Shows how many laps a car is behind the leader. Lapped cars are
     * highlighted so they stand out between the cars of the lead lap.
     */
    private void lapsDownRenderer(PApplet applet, LPTable.RenderContext context) {
        Car car = (Car) context.object;
        int down = TrackOrder.lapsDown(car, TrackOrder.findLeader(entries));
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontMedium());
        if (down > 0) {
            applet.fill(COLOR_ORANGE);
            applet.text("-" + down + "L", context.width / 2f, context.height / 2f);
        } else {
            applet.fill(COLOR_GRAY);
            applet.text("--", context.width / 2f, context.height / 2f);
        }
    }

    /**
     * Gap to the car that is physically in front, whatever lap it is on.
     */
    private void trackGapRenderer(PApplet applet, LPTable.RenderContext context) {
        Car car = (Car) context.object;
        int row = entries.indexOf(car);
        String text = "--";
        applet.fill(COLOR_WHITE);
        if (row > 0 && entries.get(row - 1).id == car.carAhead
                && car.gapAhead != Integer.MAX_VALUE && car.gapAhead >= 0) {
            text = TimeUtils.asGap(car.gapAhead);
            if (car.gapAhead < 1000) {
                applet.fill(COLOR_ORANGE);
            }
        }
        applet.textAlign(RIGHT, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        applet.text(text, context.width - 20, context.height / 2f);
    }

    @Override
    public String getName() {
        return "Race";
    }

    @Override
    public void sort() {
        if (TrackOrder.isTrackOrder()) {
            entries = TrackOrder.sortByTrackPosition(entries);
            return;
        }
        entries = entries.stream()
                .sorted((car1, car2) -> Integer.compare(car1.realtimePosition, car2.realtimePosition))
                .collect(toList());
    }
}
