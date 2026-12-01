package com.antipulse.mod.render;

import java.awt.Color;

public class ThemeManager {
    public static final Color PRIMARY = new Color(45, 130, 255);
    public static final Color SECONDARY = new Color(175, 65, 255);
    public static final Color BACKGROUND = new Color(16, 18, 24, 215);

    public static int getPulseColor(int offset) {
        double wave = Math.sin((System.currentTimeMillis() + offset * 150L) / 600.0);
        float factor = (float) ((wave + 1.0) / 2.0);

        int r = (int) (PRIMARY.getRed() + (SECONDARY.getRed() - PRIMARY.getRed()) * factor);
        int g = (int) (PRIMARY.getGreen() + (SECONDARY.getGreen() - PRIMARY.getGreen()) * factor);
        int b = (int) (PRIMARY.getBlue() + (SECONDARY.getBlue() - PRIMARY.getBlue()) * factor);

        return new Color(r, g, b, 255).getRGB();
    }
}
