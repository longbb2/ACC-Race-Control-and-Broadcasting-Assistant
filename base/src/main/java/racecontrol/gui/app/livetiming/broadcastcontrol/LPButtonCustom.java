/*
 * Copyright (c) 2021 Leonard Schüngel
 * 
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.livetiming.broadcastcontrol;

import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_RED;
import racecontrol.gui.lpui.LPButton;

/**
 *
 * @author Leonard
 */
public class LPButtonCustom
        extends LPButton {

    private String text;

    public LPButtonCustom(String text) {
        super(text);
        this.text = text;
    }

    @Override
    public void draw(PApplet applet) {
        if (isEnabled()) {
            if (isMouseOver()) {
                applet.fill(LookAndFeel.COLOR_ACCENT_DARK);
            } else {
                applet.fill(COLOR_GRAY);
            }
        } else {
            // a disabled custom button is the currently selected one.
            applet.fill(LookAndFeel.COLOR_ACCENT);
        }

        applet.noStroke();
        applet.rect(0, 2, getWidth(), getHeight() - 4);
        
        applet.fill(isEnabled() ? LookAndFeel.COLOR_WHITE : LookAndFeel.COLOR_ACCENT_TEXT);
        applet.textAlign(CENTER, CENTER);
        applet.textFont(LookAndFeel.fontRegular());
        applet.text(text, getWidth() / 2f, getHeight() / 2f);
    }

}
