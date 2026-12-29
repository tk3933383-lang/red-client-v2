package de.redclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"HUD", "Effekte", "Cosmetics"};
    // {id, Titel, Beschreibung}
    private static final String[][][] CARDS = {
        {{"fps", "FPS", "Bilder pro Sekunde"}, {"ping", "Ping", "Verbindung in ms"},
         {"clock", "Uhr", "Uhrzeit und Session"}, {"coords", "Koordinaten", "Deine Position"},
         {"keys", "Keystrokes", "Tasten anzeigen"}, {"cps", "CPS", "Klicks pro Sekunde"},
         {"ram", "RAM", "Speicherverbrauch"}, {"potions", "Tränke", "Effekte mit Zeit"},
         {"armor", "Rüstung", "Haltbarkeit"}, {"totems", "Totems", "Anzahl Totems"}},
        {{"hitboxColor", "Hitbox-Farbe", "Farbe der Hitbox"}, {"killColor", "Kill-Farbe", "Farbe des Strahls"},
         {"hit", "Hit-Effekt", "Rot beim Treffen"}, {"kill", "Kill-Effekt", "Lichtstrahl"},
         {"hitbox", "Hitbox", "Leuchtende Umrisse"}, {"jump", "Sprung-Kreis", "Ring beim Springen"},
         {"trail", "Lauf-Spur", "Spur beim Laufen"}, {"crosshair", "Crosshair", "Rotes Fadenkreuz"},
         {"zoom", "Zoom", "Maustaste 5 halten"}},
        {}
    };
    private int tab = 0;

    public MenuScreen() { super(Text.literal("RedClient")); }

    private int left() { return width / 2 - 170; }
    private int top() { return height / 2 - 102; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        var cfg = RedClient.config;
        int x = left(), y = top();
        ctx.fill(x, y, x + 340, y + 204, 0xF0180A0C);
        ctx.drawTextWithShadow(textRenderer, "RedClient", x + 10, y + 11, 0xFFFF3B3B);
        for (int i = 0; i < 3; i++) {
            int tx = x + 134 + i * 67;
            ctx.fill(tx, y + 6, tx + 63, y + 23, i == tab ? 0xFFE02828 : 0xFF2A1416);
            ctx.drawCenteredTextWithShadow(textRenderer, TABS[i], tx + 31, y + 11, 0xFFFFFFFF);
        }
        if (CARDS[tab].length == 0)
            ctx.drawCenteredTextWithShadow(textRenderer, "Kommt noch", width / 2, y + 100, 0xFFAAAAAA);
        for (int i = 0; i < CARDS[tab].length; i++) {
            String[] card = CARDS[tab][i];
            int cx = x + 8 + (i % 2) * 164, cy = y + 32 + (i / 2) * 33;
            boolean hover = mx >= cx && mx < cx + 160 && my >= cy && my < cy + 30;
            ctx.fill(cx, cy, cx + 160, cy + 30, hover ? 0xFF3A1C20 : 0xFF261214);
            ctx.drawTextWithShadow(textRenderer, card[1], cx + 6, cy + 5, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, card[2], cx + 6, cy + 17, 0xFF999999);
            if (card[0].endsWith("Color")) {
                int n = card[0].equals("killColor") ? cfg.killColor : cfg.hitboxColor;
                String name = WorldFx.NAMES[Math.floorMod(n, WorldFx.NAMES.length)];
                ctx.drawTextWithShadow(textRenderer, name, cx + 154 - textRenderer.getWidth(name), cy + 5, 0xFFFF3B3B);
            } else {
                boolean on = cfg.on(card[0]);
                ctx.fill(cx + 134, cy + 10, cx + 154, cy + 20, on ? 0xFFE02828 : 0xFF444048);
                int knob = cx + (on ? 145 : 135);
                ctx.fill(knob, cy + 11, knob + 8, cy + 19, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        int x = left(), y = top();
        for (int i = 0; i < 3; i++) {
            int tx = x + 134 + i * 67;
            if (mx >= tx && mx < tx + 63 && my >= y + 6 && my < y + 23) { tab = i; return true; }
        }
        for (int i = 0; i < CARDS[tab].length; i++) {
            int cx = x + 8 + (i % 2) * 164, cy = y + 32 + (i / 2) * 33;
            if (mx < cx || mx >= cx + 160 || my < cy || my >= cy + 30) continue;
            String id = CARDS[tab][i][0];
            var cfg = RedClient.config;
            if (id.equals("hitboxColor")) cfg.hitboxColor = (cfg.hitboxColor + 1) % WorldFx.NAMES.length;
            else if (id.equals("killColor")) cfg.killColor = (cfg.killColor + 1) % WorldFx.NAMES.length;
            else cfg.flip(id);
            if (id.equals("hit")) RedClient.applyHitColor();
            cfg.save();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldPause() { return false; }
}
