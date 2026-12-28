package dev.robin.client.gui;

/** One clickable rectangle registered during render(), checked in mouseClicked(). Lets every Robin
 * Client screen use plain `ctx.fill`/`drawText` for its custom look without needing a full vanilla
 * Widget subclass for every button. */
public record ClickRegion(int x, int y, int w, int h, Runnable action) {
    public boolean hit(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
