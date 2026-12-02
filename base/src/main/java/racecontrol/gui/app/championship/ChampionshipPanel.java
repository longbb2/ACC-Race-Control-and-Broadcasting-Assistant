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
import racecontrol.client.extension.championship.ChampionshipExtension;
import racecontrol.client.extension.championship.ChampionshipProjection.ClassProjection;
import racecontrol.client.extension.championship.ChampionshipProjection.Result;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_DARK_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_PURPLE;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.LPButton;
import racecontrol.gui.lpui.LPContainer;
import racecontrol.gui.lpui.LPLabel;
import racecontrol.gui.lpui.LPTextField;
import racecontrol.client.extension.championship.ChampionshipProjection.DriverProjection;
import java.util.List;
import static racecontrol.gui.LookAndFeel.COLOR_ACCENT;
import static racecontrol.gui.LookAndFeel.COLOR_WHITE;
import racecontrol.gui.lpui.table.LPTable;

/**
 * Shows the projected championship standings with one tab per class.
 *
 * @author Leonard
 */
public class ChampionshipPanel
        extends LPContainer {

    private final LPTable table = new LPTable();
    private final ChampionshipTableModel model = new ChampionshipTableModel();
    private final List<LPButton> classButtons = new ArrayList<>();
    private final List<String> classNames = new ArrayList<>();
    private String selectedClass = "";
    private final LPButton summaryButton = new LPButton("Race summary");
    private boolean showSummary = false;
    private final LPLabel notesLabel = new LPLabel("");
    private final LPTextField notesField = new LPTextField();
    private final LPButton notesButton = new LPButton("Save note");
    private final LPLabel notesStatus = new LPLabel("");
    private DriverProjection selectedDriver = null;
    private static final float NOTES_HEIGHT = LINE_HEIGHT * 2.4f;

    public ChampionshipPanel() {
        setName("Championship");
        table.setTableModel(model);
        table.setCellClickAction((column, row) -> selectDriver(model.getRow(row)));
        addComponent(table);
        summaryButton.setAction(this::toggleSummary);
        addComponent(summaryButton);
        addComponent(notesLabel);
        addComponent(notesField);
        notesButton.setAction(this::saveNote);
        addComponent(notesButton);
        addComponent(notesStatus);
        rebuildClassButtons();
    }

    @Override
    public void draw(PApplet applet) {
        applet.fill(COLOR_DARK_GRAY);
        applet.noStroke();
        applet.rect(0, 0, getWidth(), getHeight());

        ChampionshipExtension ext = ChampionshipExtension.getInstance();
        if (!ext.hasData()) {
            applet.fill(COLOR_LIGHT_GRAY);
            applet.textAlign(CENTER, CENTER);
            applet.textFont(LookAndFeel.fontMedium());
            applet.text("No championship data loaded.",
                    getWidth() / 2f, getHeight() / 2f - LINE_HEIGHT / 2f);
            applet.textFont(LookAndFeel.fontRegular());
            applet.text("Load a points file and at least one class standings file in Settings > Championship.",
                    getWidth() / 2f, getHeight() / 2f + LINE_HEIGHT / 2f);
            return;
        }

        // legend on the right of the class buttons.
        applet.textFont(LookAndFeel.fontRegular());
        applet.textAlign(RIGHT, CENTER);
        String legend = "Projected if the race finished now";
        float x = getWidth() - 10;
        applet.fill(COLOR_LIGHT_GRAY);
        applet.text(legend, x, LINE_HEIGHT / 2f);
        x -= applet.textWidth(legend) + 20;
        applet.fill(COLOR_PURPLE);
        String bonus = "P = pole   FL = fastest lap   OT = most places gained";
        if (x - applet.textWidth(bonus) > classButtons.size() * 150 + 20) {
            applet.text(bonus, x, LINE_HEIGHT / 2f);
        }

        if (showSummary) {
            drawSummary(applet);
            applet.fill(COLOR_ACCENT);
            applet.rect(summaryButton.getPosX(), LINE_HEIGHT - 4, summaryButton.getWidth(), 4);
            return;
        }
        // underline for the selected class.
        for (int i = 0; i < classButtons.size(); i++) {
            if (classNames.get(i).equals(selectedClass)) {
                LPButton b = classButtons.get(i);
                applet.fill(ChampionshipColumns.classColor(selectedClass));
                applet.rect(b.getPosX(), LINE_HEIGHT - 4, b.getWidth(), 4);
            }
        }
    }

    @Override
    public void onResize(float w, float h) {
        layoutButtons();
        boolean notes = ChampionshipExtension.getInstance().hasSeason() && !showSummary;
        float notesH = notes ? NOTES_HEIGHT : 0;
        table.setPosition(10, LINE_HEIGHT + 5);
        table.setSize(w - 20, h - LINE_HEIGHT - 15 - notesH);
        table.setVisible(!showSummary);
        notesLabel.setVisible(notes);
        notesField.setVisible(notes);
        notesButton.setVisible(notes);
        notesStatus.setVisible(notes);
        float y = h - notesH + 2;
        notesLabel.setPosition(10, y);
        notesLabel.setSize(w - 20, LINE_HEIGHT);
        notesField.setPosition(10, y + LINE_HEIGHT);
        notesField.setSize(w - 20 - 130, LINE_HEIGHT * 0.9f);
        notesButton.setPosition(w - 10 - 120, y + LINE_HEIGHT);
        notesButton.setSize(120, LINE_HEIGHT * 0.9f);
        notesStatus.setPosition(w / 2f, y);
        notesStatus.setSize(w / 2f - 10, LINE_HEIGHT);
        notesStatus.setHAlign(RIGHT);
        summaryButton.setVisible(ChampionshipExtension.getInstance().hasSeason());
    }

    private void toggleSummary() {
        showSummary = !showSummary;
        onResize(getWidth(), getHeight());
        refresh();
    }

    private void selectDriver(DriverProjection p) {
        if (p == null) {
            return;
        }
        selectedDriver = p;
        notesLabel.setText("#" + p.driver.carNumber + " " + p.driver.name + " - notes");
        notesField.setValue(p.driver.notes);
        notesStatus.setText("");
        invalidate();
    }

    private void saveNote() {
        if (selectedDriver == null) {
            notesLabel.setText("Click a driver in the table first.");
            return;
        }
        String error = ChampionshipExtension.getInstance()
                .setNotes(selectedDriver.driver.carNumber, notesField.getValue());
        notesLabel.setText("#" + selectedDriver.driver.carNumber + " "
                + selectedDriver.driver.name + " - "
                + (error.isEmpty() ? "note saved to the season file" : error));
    }

    private float summaryScroll = 0;

    @Override
    public void onMouseScroll(int scrollDir) {
        if (showSummary) {
            summaryScroll = Math.max(0, summaryScroll + scrollDir * LINE_HEIGHT * 3);
            invalidate();
        }
    }

    private void drawSummary(PApplet applet) {
        List<List<String>> summary = ChampionshipExtension.getInstance().getLastSummary();
        applet.textAlign(LEFT, CENTER);
        if (summary.isEmpty()) {
            applet.fill(COLOR_LIGHT_GRAY);
            applet.textFont(LookAndFeel.fontRegular());
            applet.text("No race summary yet. Press Save race in Settings > Championship after the flag.",
                    20, LINE_HEIGHT * 2);
            return;
        }
        float[] colX = {20, 120, 230, 560, 660, 780};
        // total height of the summary to limit scrolling.
        float total = 0;
        for (List<String> row : summary) {
            total += LINE_HEIGHT * (row.size() == 1 ? 0.95f : 0.8f);
        }
        float maxScroll = Math.max(0, total + LINE_HEIGHT * 2.6f - getHeight());
        summaryScroll = Math.min(summaryScroll, maxScroll);
        float y = LINE_HEIGHT * 1.6f - summaryScroll;
        for (List<String> row : summary) {
            if (y < LINE_HEIGHT * 1.2f || y > getHeight() - LINE_HEIGHT * 0.5f) {
                y += LINE_HEIGHT * (row.size() == 1 ? 0.95f : 0.8f);
                continue;
            }
            boolean title = row.size() == 1;
            boolean header = !row.isEmpty() && (row.get(0).equals("Pos"));
            applet.textFont(title || header ? LookAndFeel.fontMedium() : LookAndFeel.fontRegular());
            applet.fill(title ? COLOR_ACCENT : (header ? COLOR_LIGHT_GRAY : COLOR_WHITE));
            for (int c = 0; c < row.size() && c < colX.length; c++) {
                applet.text(row.get(c), colX[c], y);
            }
            y += LINE_HEIGHT * (title ? 0.95f : 0.8f);
        }
    }

    private void layoutButtons() {
        float x = 10;
        for (LPButton b : classButtons) {
            b.setPosition(x, 0);
            b.setSize(140, LINE_HEIGHT);
            x += 150;
        }
        summaryButton.setPosition(x + 20, 0);
        summaryButton.setSize(140, LINE_HEIGHT);
    }

    /**
     * Recreates the class buttons after the loaded classes changed.
     */
    public final void rebuildClassButtons() {
        classButtons.forEach(this::removeComponent);
        classButtons.clear();
        classNames.clear();
        Result result = ChampionshipExtension.getInstance().getResult();
        for (ClassProjection cp : result.classes) {
            LPButton button = new LPButton(cp.name);
            button.setAction(() -> selectClass(cp.name));
            classButtons.add(button);
            classNames.add(cp.name);
            addComponent(button);
        }
        if (!classNames.contains(selectedClass)) {
            selectedClass = classNames.isEmpty() ? "" : classNames.get(0);
        }
        table.setVisible(!classNames.isEmpty());
        layoutButtons();
        onResize(getWidth(), getHeight());
        refresh();
    }

    private void selectClass(String name) {
        selectedClass = name;
        if (showSummary) {
            showSummary = false;
            onResize(getWidth(), getHeight());
        }
        refresh();
    }

    /**
     * Updates the table with the latest projection.
     */
    public void refresh() {
        Result result = ChampionshipExtension.getInstance().getResult();
        ClassProjection selected = null;
        for (ClassProjection cp : result.classes) {
            if (cp.name.equals(selectedClass)) {
                selected = cp;
            }
        }
        // rebuild buttons if classes changed without an event.
        if (result.classes.size() != classNames.size()) {
            model.setClass(selected);
            if (!classNames.isEmpty() || !result.classes.isEmpty()) {
                // avoid recursion: only rebuild when names differ.
                List<String> names = new ArrayList<>();
                result.classes.forEach(c -> names.add(c.name));
                if (!names.equals(classNames)) {
                    rebuildClassButtons();
                    return;
                }
            }
        }
        summaryButton.setBackgroundColor(showSummary ? COLOR_GRAY : COLOR_DARK_GRAY);
        summaryButton.setVisible(ChampionshipExtension.getInstance().hasSeason());
        for (int i = 0; i < classButtons.size(); i++) {
            boolean active = classNames.get(i).equals(selectedClass) && !showSummary;
            classButtons.get(i).setBackgroundColor(active ? COLOR_GRAY : COLOR_DARK_GRAY);
        }
        model.setClass(selected);
        invalidate();
    }
}
