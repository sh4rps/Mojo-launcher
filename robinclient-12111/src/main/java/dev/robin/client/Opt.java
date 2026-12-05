package dev.robin.client;

/** One setting of a module. */
public final class Opt {
    public enum Kind { TOGGLE, SLIDER, CYCLE, COLOR }
    public final Kind kind; public final String key, label; public final int min, max, def; public final String[] names; public final String suffix;
    private Opt(Kind k, String key, String label, int min, int max, int def, String[] names, String suffix) {
        this.kind = k; this.key = key; this.label = label; this.min = min; this.max = max; this.def = def; this.names = names; this.suffix = suffix;
    }
    public static Opt toggle(String key, String label, boolean def) { return new Opt(Kind.TOGGLE, key, label, 0, 1, def ? 1 : 0, null, ""); }
    public static Opt slider(String key, String label, int min, int max, int def, String suffix) { return new Opt(Kind.SLIDER, key, label, min, max, def, null, suffix); }
    public static Opt cycle(String key, String label, int def, String... names) { return new Opt(Kind.CYCLE, key, label, 0, names.length - 1, def, names, ""); }
    public static Opt color(String key, String label, int def) { return new Opt(Kind.COLOR, key, label, 0, 0xFFFFFF, def, null, ""); }
}
