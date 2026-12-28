package dev.robin.client.module;

import dev.robin.client.module.hud.*;
import dev.robin.client.module.performance.*;
import dev.robin.client.module.pvp.*;
import dev.robin.client.module.utility.*;
import dev.robin.client.module.visual.*;
import dev.robin.client.gui.ThemeModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Environment(EnvType.CLIENT)
public class ModuleManager {
    public static final ModuleManager INSTANCE = new ModuleManager();

    private final List<Module> modules = new ArrayList<>();
    private final Map<Integer, Boolean> keyWasDown = new LinkedHashMap<>();

    public ThemeModule theme;
    public CrosshairModule crosshair;

    private ModuleManager() {
        registerAll();
    }

    private void register(Module m) { modules.add(m); }

    private void registerAll() {
        // HUD
        register(new FpsCounterModule());
        register(new CpsCounterModule());
        register(new PingDisplayModule());
        register(new KeystrokesModule());
        register(new CoordinatesModule());
        register(new ArmorStatusModule());
        register(new PotionStatusModule());
        register(new DirectionHudModule());
        register(new SpeedDisplayModule());
        register(new StopwatchModule());
        register(new TargetInfoModule());
        register(new ComboCounterModule());
        register(new KillCounterModule());
        register(new SessionStatsModule());
        register(new CustomTextHudModule());

        // PvP
        crosshair = new CrosshairModule();
        register(crosshair);
        register(new HitColorModule());
        register(new CustomHitSoundsModule());
        register(new DamageIndicatorModule());
        register(new TargetHudModule());
        register(new ReachDisplayModule());
        register(new AttackEffectsModule());
        register(new ShieldStatusModule());
        register(new TotemCounterModule());
        register(new CustomNametagsModule());
        register(new ParticleCustomizerModule());
        register(new HitAnimationModule());

        // Performance
        register(new FpsOptimizerModule());
        register(new EntityRenderDistanceModule());
        register(new ParticleReductionModule());
        register(new AnimationOptimizerModule());
        register(new ChunkRenderOptimizationModule());
        register(new MemoryUsageModule());
        register(new DynamicFpsModule());
        register(new BackgroundFpsLimiterModule());
        register(new CustomRenderDistanceModule());

        // Visual
        register(new FullbrightModule());
        register(new CustomChatAppearanceModule());
        register(new EntityHighlightModule());
        register(new CustomSkyModule());
        register(new CustomWeatherModule());
        register(new CustomFogModule());
        register(new CustomBlockOutlineModule());
        register(new CustomEnchantGlintModule());
        register(new CustomFireOverlayModule());
        register(new CustomWaterOverlayModule());
        register(new CustomGuiBackgroundModule());

        // Utility
        register(new AutoGGModule());
        register(new QuickMessageModule());
        register(new ChatCustomizerModule());
        register(new ScreenshotManagerModule());
        register(new ZoomModule());
        register(new ToggleSprintModule());
        register(new ToggleSneakModule());
        register(new ItemCounterModule());
        register(new ServerInfoModule());

        theme = new ThemeModule();
        register(theme);
    }

    public List<Module> getAll() { return modules; }

    public List<Module> getVisible() {
        return modules.stream().filter(m -> !m.isHidden()).collect(Collectors.toList());
    }

    public List<Module> getByCategory(Category c) {
        return modules.stream().filter(m -> !m.isHidden() && m.getCategory() == c).collect(Collectors.toList());
    }

    public List<Module> search(String query) {
        String q = query.toLowerCase();
        return modules.stream().filter(m -> !m.isHidden() &&
                (m.getName().toLowerCase().contains(q) || m.getDescription().toLowerCase().contains(q)))
                .collect(Collectors.toList());
    }

    public Module find(String name) {
        for (Module m : modules) if (m.getName().equalsIgnoreCase(name)) return m;
        return null;
    }

    /** Called every client tick (when no screen that would steal typed input is open). */
    public void tickKeybinds(MinecraftClient client) {
        for (Module m : modules) {
            if (m.getKeyCode() == -1) continue;
            long handle = client.getWindow().getHandle();
            boolean down = InputUtil.isKeyPressed(handle, m.getKeyCode());
            boolean was = keyWasDown.getOrDefault(m.getKeyCode(), false);
            if (m.isHoldMode()) {
                if (down != m.isEnabled()) m.setEnabled(down);
            } else if (down && !was) {
                m.toggle();
            }
            keyWasDown.put(m.getKeyCode(), down);
        }
        for (Module m : modules) {
            if (m.isEnabled()) m.onTick();
        }
    }

    public void unbindKey(int keyCode) {
        for (Module m : modules) if (m.getKeyCode() == keyCode) m.setKeyCode(-1);
    }
}
