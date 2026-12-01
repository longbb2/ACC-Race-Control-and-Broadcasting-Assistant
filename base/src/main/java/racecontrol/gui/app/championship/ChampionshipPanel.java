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

    public ChampionshipPanel() {
        setName("Championship");
        table.setTableModel(model);
        addComponent(table);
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
        table.setPosition(10, LINE_HEIGHT + 5);
        table.setSize(w - 20, h - LINE_HEIGHT - 15);
    }

    private void layoutButtons() {
        float x = 10;
        for (LPButton b : classButtons) {
            b.setPosition(x, 0);
            b.setSize(140, LINE_HEIGHT);
            x += 150;
        }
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
        refresh();
    }

    private void selectClass(String name) {
        selectedClass = name;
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
        for (int i = 0; i < classButtons.size(); i++) {
            boolean active = classNames.get(i).equals(selectedClass);
            classButtons.get(i).setBackgroundColor(active ? COLOR_GRAY : COLOR_DARK_GRAY);
        }
        model.setClass(selected);
        invalidate();
    }
}
