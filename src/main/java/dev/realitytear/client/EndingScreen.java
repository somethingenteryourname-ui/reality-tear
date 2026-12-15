package dev.realitytear.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** The credits after escaping. Press Esc to skip. */
public class EndingScreen extends Screen {

    private static final String[][] LINES = {
            {"T", "R E A L I T Y   T E A R"},
            {" ", ""},
            {"g", "You escaped the reflection."},
            {" ", ""},
            {"w", "A tear opened in front of you."},
            {"w", "It closed before you could go through."},
            {"w", "You studied what it left behind,"},
            {"w", "learned how it happened,"},
            {"w", "and tore it open again with your own hands."},
            {" ", ""},
            {"w", "On the other side was the Fracture:"},
            {"w", "the broken stitching behind the world."},
            {"w", "You pulled out its four stitches"},
            {"w", "and the seam let you go."},
            {" ", ""},
            {" ", ""},
            {"p", "The figure on the other side was you."},
            {"p", "It always was."},
            {" ", ""},
            {" ", ""},
            {"g", "Now you're back in the grass, under the sun."},
            {"g", "Everything feels more real than it ever did."},
            {" ", ""},
            {"d", "...but a reflection would feel real too,"},
            {"d", "wouldn't it?"},
            {" ", ""},
            {" ", ""},
            {" ", ""},
            {"T", "Reality Tear"},
            {"w", "Created by Vorinity_"},
            {" ", ""},
            {"d", "Thanks for playing."},
            {" ", ""},
            {"d", "(The tear you opened is still there.)"},
    };

    private final long opened = System.currentTimeMillis();
    private boolean done;

    public EndingScreen() {
        super(Text.literal("Reality Tear"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static int color(String kind) {
        return switch (kind) {
            case "T" -> 0xFFD7A6FF;
            case "g" -> 0xFFFFF2B0;
            case "p" -> 0xFFB04DFF;
            case "d" -> 0xFF888888;
            default -> 0xFFE8E8E8;
        };
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0xFF000000);
        double secs = (System.currentTimeMillis() - opened) / 1000.0;
        // a few drifting "stars"
        for (int i = 0; i < 60; i++) {
            int x = (int) ((i * 97 + secs * (3 + i % 5)) % Math.max(1, this.width));
            int y = (int) ((i * 53) % Math.max(1, this.height));
            int a = 60 + (int) (60 * Math.sin(secs * 2 + i));
            ctx.fill(x, y, x + 1, y + 1, (Math.max(0, Math.min(255, a)) << 24) | 0xD7A6FF);
        }
        int lineH = 14;
        double y0 = this.height + 10 - secs * 22;
        for (int i = 0; i < LINES.length; i++) {
            int y = (int) (y0 + i * lineH);
            if (y < -lineH || y > this.height + lineH) continue;
            String kind = LINES[i][0];
            String s = LINES[i][1];
            if (s.isEmpty()) continue;
            if (kind.equals("T")) {
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(this.width / 2f, y);
                ctx.getMatrices().scale(2f, 2f);
                ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(s), 0, 0, color(kind));
                ctx.getMatrices().popMatrix();
            } else {
                ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(s), this.width / 2, y, color(kind));
            }
        }
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("Esc to skip"), 6, this.height - 12, 0xFF555555);
        done = y0 + LINES.length * lineH < -20;
    }

    @Override
    public void tick() {
        if (done) this.close();
    }
}
