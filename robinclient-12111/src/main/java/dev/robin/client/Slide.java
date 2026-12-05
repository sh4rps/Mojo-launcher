package dev.robin.client;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/** Integer slider. */
public final class Slide extends SliderWidget {
    private final String name, suffix; private final int min, max; private final Consumer<Integer> set;
    public Slide(int x, int y, int w, String name, int min, int max, int cur, String suffix, Consumer<Integer> set) {
        super(x, y, w, 20, Text.empty(), (Math.max(min, Math.min(max, cur)) - min) / (double) (max - min));
        this.name = name; this.suffix = suffix; this.min = min; this.max = max; this.set = set; updateMessage();
    }
    private int val() { return min + (int) Math.round(value * (max - min)); }
    @Override protected void updateMessage() { setMessage(Text.literal(name + ": " + val() + suffix)); }
    @Override protected void applyValue() { set.accept(val()); }
}
