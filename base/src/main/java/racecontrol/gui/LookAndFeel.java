/*
 * Copyright (c) 2021 Leonard Schüngel
 * 
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui;

import java.util.logging.Level;
import java.util.logging.Logger;
import processing.core.PApplet;
import processing.core.PFont;

/**
 *
 * @author Leonard
 */
public class LookAndFeel {

    /**
     * This classes logger.
     */
    private static final Logger LOG = Logger.getLogger(LookAndFeel.class.getName());

    /**
     * Brand accent colour (rgb 224, 227, 32) used for selected and hovered
     * interface elements.
     */
    public static final int COLOR_ACCENT = 0xffe0e320;
    /**
     * Dark variant of the accent colour for backgrounds that keep white text.
     */
    public static final int COLOR_ACCENT_DARK = 0xff74760f;
    public static final int COLOR_ACCENT_DARKER = 0xff4d4e0c;
    /**
     * Text colour used on top of the accent colour.
     */
    public static final int COLOR_ACCENT_TEXT = 0xff1a1a1a;
    public static final int COLOR_RED = 0xffe00000;
    public static final int COLOR_DARK_RED = 0xffb10808;
    public static final int COLOR_GREEN = 0xff00aa59;
    public static final int COLOR_GREEN_FLAG = 0xff00aa59;
    public static final int COLOR_YELLOW = 0xffffff00;
    public static final int COLOR_PURPLE = 0xffe100ff;
    public static final int COLOR_ORANGE = 0xfffc8800;
    public static final int COLOR_BLUE = 0xff558ccc;
    public static final int COLOR_DARK_BLUE = 0xff224c66;
    public static final int COLOR_GT4 = 0xff262660;
    public static final int COLOR_PORSCHE_CUP = 0xff457c45;
    public static final int COLOR_PORSCHE_CUP21 = 0xff284c28;
    public static final int COLOR_SUPER_TROFEO = 0xffccba00;
    public static final int COLOR_SUPER_TROFEO22 = 0xff988a00;
    public static final int COLOR_FERRARI_CHALLENGE = 0xffB90000;
    public static final int COLOR_TCX = 0xff007CA7;
    public static final int COLOR_WHITE = 0xffffffff;
    public static final int COLOR_BLACK = 0xff000000;
    public static final int COLOR_LIGHT_GRAY = 0xffbcbcbc;
    public static final int COLOR_MEDIUM_GRAY = 0xffdadada;
    public static final int COLOR_GRAY = 0xff3c3c3c;
    public static final int COLOR_DARK_GRAY = 0xff202020;
    public static final int COLOR_MEDIUM_DARK_GRAY = 0xff1d1d1d;
    public static final int COLOR_DARK_DARK_GRAY = 0xff0e0e0e;
    public static final int COLOR_PRACTICE = 0xfff75151;
    public static final int COLOR_QUALIFYING = 0xff5cadff;
    public static final int COLOR_RACE = 0xff79e463;
    public static final int COLOR_LAPPING = 0xffff8900;
    public static final int COLOR_LAPPED = 0xff00bcff;
    public static final int COLOR_DRIVER_SILVER = 0xff666666;
    public static final int TRANSPARENT_WHITE = 0x14ffffff;
    public static final int TRANSPARENT_RED = 0x96ff0000;
    public static final int TRANSPARENT_BLACK = 0x96000000;
    public static final int TEXT_SIZE = 20;
    public static final int LINE_HEIGHT = 40;
    public static final float FONT_BASELINE_OFFSET = 0.16f;

    private static PFont FONT_MEDIUM;
    private static PFont FONT_REGULAR;

    public static void init(PApplet base) {
        PFont fontMedium;
        PFont fontRegular;
        try {
            // Prefer the Roboto based fonts which support Vietnamese and
            // other accented characters. Fall back to Heebo if missing.
            String medium = "data/font/RaceControlRoboto-SemiBold.ttf";
            String regular = "data/font/RaceControlRoboto-Regular.ttf";
            if (!new java.io.File(medium).exists() || !new java.io.File(regular).exists()) {
                medium = "data/font/Heebo-SemiBold.ttf";
                regular = "data/font/Heebo-Regular.ttf";
            }
            fontMedium = base.createFont(medium, TEXT_SIZE, true);
            fontRegular = base.createFont(regular, TEXT_SIZE, true);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Font not found.", e);
            fontMedium = base.createFont("Arial", TEXT_SIZE, true);
            fontRegular = base.createFont("Arial", TEXT_SIZE, true);
        }
        FONT_MEDIUM = fontMedium;
        FONT_REGULAR = fontRegular;

    }

    public static PFont fontMedium() {
        return FONT_MEDIUM;
    }

    public static PFont fontRegular() {
        return FONT_REGULAR;
    }
}
