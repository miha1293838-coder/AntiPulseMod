package com.antipulse.mod.gui;

import com.antipulse.mod.modules.ModuleManager;
import com.antipulse.mod.render.ThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class AntiPulseGui extends Screen {

    public AntiPulseGui() {
        super(Text.literal("AntiPulse Visuals"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, new Color(0, 0, 0, 110).getRGB());

        int panelWidth = 175;
        int headerHeight = 24;
        int itemHeight = 20;
        List<String> names = new ArrayList<>(ModuleManager.MODULES.keySet());
        int totalHeight = headerHeight + names.size() * itemHeight + 6;

        int x = (this.width - panelWidth) / 2;
        int y = (this.height - totalHeight) / 2;

        context.fill(x, y, x + panelWidth, y + totalHeight, ThemeManager.BACKGROUND.getRGB());
        context.fillGradient(x, y, x + panelWidth, y + 2, ThemeManager.PRIMARY.getRGB(), ThemeManager.SECONDARY.getRGB());
        context.drawCenteredTextWithShadow(this.textRenderer, "ANTIPULSE // VISUALS", x + panelWidth / 2, y + 8, Color.WHITE.getRGB());

        int currentY = y + headerHeight;
        for (String modName : names) {
            boolean enabled = ModuleManager.isEnabled(modName);
            boolean hovered = mouseX >= x + 4 && mouseX <= x + panelWidth - 4 && mouseY >= currentY && mouseY <= currentY + itemHeight - 2;

            int btnColor = enabled ? ThemeManager.PRIMARY.getRGB() : (hovered ? new Color(35, 38, 48).getRGB() : new Color(24, 26, 34).getRGB());
            context.fill(x + 4, currentY, x + panelWidth - 4, currentY + itemHeight - 2, btnColor);

            if (enabled) {
                context.fillGradient(x + 4, currentY, x + 6, currentY + itemHeight - 2, ThemeManager.SECONDARY.getRGB(), Color.WHITE.getRGB());
            }

            int textColor = enabled ? Color.WHITE.getRGB() : new Color(160, 165, 175).getRGB();
            context.drawTextWithShadow(this.textRenderer, modName, x + 12, currentY + 5, textColor);

            String status = enabled ? "ON" : "OFF";
            context.drawTextWithShadow(this.textRenderer, status, x + panelWidth - this.textRenderer.getWidth(status) - 10, currentY + 5, textColor);

            currentY += itemHeight;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int panelWidth = 175;
            int headerHeight = 24;
            int itemHeight = 20;
            List<String> names = new ArrayList<>(ModuleManager.MODULES.keySet());
            int totalHeight = headerHeight + names.size() * itemHeight + 6;

            int x = (this.width - panelWidth) / 2;
            int y = (this.height - totalHeight) / 2;

            int currentY = y + headerHeight;
            for (String modName : names) {
                if (mouseX >= x + 4 && mouseX <= x + panelWidth - 4 && mouseY >= currentY && mouseY <= currentY + itemHeight - 2) {
                    ModuleManager.toggle(modName);
                    return true;
                }
                currentY += itemHeight;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

