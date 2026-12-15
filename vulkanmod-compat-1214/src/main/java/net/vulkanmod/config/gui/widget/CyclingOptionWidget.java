package net.vulkanmod.config.gui.widget;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.vulkanmod.config.gui.GuiRenderer;
import net.vulkanmod.config.option.CyclingOption;
import net.vulkanmod.vulkan.util.ColorUtil;
import org.jetbrains.annotations.NotNull;

public class CyclingOptionWidget extends OptionWidget<CyclingOption<?>> {
    private final Button leftButton;
    private final Button rightButton;

    private boolean focused;

    public CyclingOptionWidget(CyclingOption<?> option, Component name) {
        super(option, name);
        this.leftButton = new Button(Button.Direction.LEFT);
        this.rightButton = new Button(Button.Direction.RIGHT);
    }

    @Override
    public void setDimensions(int x, int y, int width, int height) {
        super.setDimensions(x, y, width, height);

        this.leftButton.setDimensions(this.controlX, 16);
        this.rightButton.setDimensions(this.controlX + this.controlWidth - 16, 16);
    }

    public void renderControls(double mouseX, double mouseY) {
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        this.renderBars();

        this.leftButton.setStatus(option.index() > 0);
        this.rightButton.setStatus(option.index() < option.getValues().length - 1);

        int color = this.active ? 0xFFFFFF : 0xA0A0A0;
        Font textRenderer = Minecraft.getInstance().font;
        int x = this.controlX + this.controlWidth / 2;
        int y = this.y + (this.height - 9) / 2;
        GuiRenderer.drawScrollingString(textRenderer, this.getDisplayedValue(), x, y, (rightButton.x - (leftButton.x + leftButton.width) - 12), color);

        this.leftButton.renderButton(GuiRenderer.guiGraphics.pose(), mouseX, mouseY);
        this.rightButton.renderButton(GuiRenderer.guiGraphics.pose(), mouseX, mouseY);
    }

    public void renderBars() {
        int count = option.getValues().length;
        int current = option.index();

        int margin = 30;
        int padding = 4;

        int barWidth = (this.controlWidth - (2 * margin) - (padding * count)) / count;
        int color = ColorUtil.ARGB.pack(1.0f, 1.0f, 1.0f, 0.4f);
        int activeColor = ColorUtil.ARGB.pack(1.0f, 1.0f, 1.0f, 1.0f);

        if (barWidth <= 0)
            return;

        for (int i = 0; i < count; i++) {
            float x0 = this.controlX + margin + i * (barWidth + padding);
            float y0 = this.y + this.height - 5.0f;

            int c = i == current ? activeColor : color;
            GuiRenderer.fill(x0, y0, x0 + barWidth, y0 + 1.5f, c);
        }
    }

    public void setActive(boolean active) {
        this.active = active;

        this.leftButton.active &= active;
        this.rightButton.active &= active;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (leftButton.isHovered(mouseX, mouseY)) {
            option.prevValue();
        }
        else if (rightButton.isHovered(mouseX, mouseY)) {
            option.nextValue();
        }
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {

    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double deltaX, double deltaY) {

    }

    @Override
    public void setFocused(boolean bl) {
        this.focused = bl;
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    class Button {
        int x;
        int width;
        boolean active;
        Direction direction;

        Button(Direction direction) {
            this.active = true;
            this.direction = direction;
        }

        public void setDimensions(int x, int width) {
            this.x = x;
            this.width = width;
        }

        boolean isHovered(double mouseX, double mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        }

        void setStatus(boolean status) {
            this.active = status;
        }

        void renderButton(PoseStack matrices, double mouseX, double mouseY) {
            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION);

            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            float f = this.isHovered(mouseX, mouseY) && this.active ? 5.0f : 4.5f;

            Matrix4f matrix4f = matrices.last().pose();

            RenderSystem.setShader(CoreShaders.POSITION);
            RenderSystem.enableBlend();

            if(this.isHovered(mouseX, mouseY) && this.active)
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            else if(this.active)
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.8f);
            else
                RenderSystem.setShaderColor(0.3f, 0.3f, 0.3f, 0.8f);

            float[][] vertices = getVertices(f);


            float[][] vertices = getVertices(f);


            GuiRenderer.submitPolygon(CustomRenderPipelines.GUI_TRIANGLES, TextureSetup.noTexture(), vertices, color);
        }

        private float[] @NotNull [] getVertices(float f) {
            float w = f - 1.0f;
            float yC = y + height * 0.5f;
            float xC = x + width * 0.5f;
            if (this.direction == Direction.LEFT) {
                vertices = new float[][]{
                        {xC - w, yC},
                        {xC + w, yC + f},
                        {xC + w, yC - f},
                };
            }
            else {
                vertices = new float[][]{
                        {xC + w, yC},
                        {xC - w, yC - f},
                        {xC - w, yC + f},
                };
            }
            return vertices;
        }

        enum Direction {
            LEFT,
            RIGHT
        }
    }

}
