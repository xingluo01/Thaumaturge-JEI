package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.client.render.research.EntryIconRenderer;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.jei.ResearchJeiPlugin;
import com.xingluo01.thaumaturgejei.research.DisclosureGate;
import com.xingluo01.thaumaturgejei.research.ResearchLookup;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * 研究页左侧第四行及以下的「血缘最近前置研究」快速跳转槽位控件。
 *
 * <p>视觉与交互规则：
 * <ul>
 *   <li>底层复用 Thaumaturge 原生 {@link EntryIconRenderer} 绘制目标前置研究的 icon（支持物品、贴图、法术核心，
 *       无图标时回退为研究笔记）；</li>
 *   <li>当目标前置尚未解锁可读时，图标按锁定态压暗并叠加与魔导手册槽同款的问号覆盖层
 *       （{@code thaumaturge:textures/aspects/_unknown.png}），且悬停提示只显示上游原生 {@code ???}，
 *       不泄露未解锁前置的译名；</li>
 *   <li>无论目标前置是否解锁，均允许左键点击跳转到对应 JEI 研究页（进入后由目标页 {@link DisclosureGate}
 *       独立门控），方便玩家顺着最近前置一路回溯到已解锁入口；</li>
 *   <li>当血缘最近前置数量超过当前高度可容纳槽位时，末槽持有剩余列表并每 1.5 秒自动轮换（悬停暂停），
 *       左键点击时将当前展示项排在首位打开 JEI 列表。</li>
 * </ul>
 */
final class PrerequisiteSlotWidget implements IRecipeWidget, IJeiInputHandler {
    private static final int SLOT_SIZE = 16;
    /** 物品渲染深度位于 z=150，覆盖层与角标必须抬高到其上方。 */
    private static final float OVERLAY_Z = 200.0f;
    private static final float HOVER_Z = 205.0f;
    private static final float BADGE_Z = 210.0f;
    /** 末槽轮换间隔（毫秒），鼠标悬停时暂停轮换便于精确点击。 */
    private static final long CYCLE_INTERVAL_MS = 1500L;
    /** 多前置末槽右下角数字角标的缩放比例。 */
    private static final float BADGE_SCALE = 0.65f;
    /** 未解锁前置的压暗底色，与魔导手册槽问号覆盖层保持同款视觉语言。 */
    private static final int LOCKED_SCRIM_COLOR = 0x66181818;
    /** 悬停高亮色，提示槽位可点击。 */
    private static final int HOVER_HIGHLIGHT_COLOR = 0x55FFFFFF;
    private static final int BADGE_TEXT_COLOR = 0xFFFFFF;
    private static final ResourceLocation UNKNOWN_ICON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/aspects/_unknown.png");
    private static final Component UNKNOWN_TITLE =
            Component.translatable("tooltip.thaumaturge.aspect.unknown.short");
    private static final Component PREREQ_LABEL =
            Component.translatable("jei.thaumaturge_jei.prereq.label").withStyle(ChatFormatting.GRAY);
    private static final Component PREV_STAGE_LABEL =
            Component.translatable("jei.thaumaturge_jei.prereq.prev_stage").withStyle(ChatFormatting.GRAY);
    private static final Component CLICK_HINT =
            Component.translatable("jei.thaumaturge_jei.prereq.click_hint").withStyle(ChatFormatting.GREEN);

    private final ScreenPosition position;
    private final ScreenRectangle area;
    private final ResourceLocation currentEntryId;
    private final List<ResearchLookup.Reference> targets;
    private int displayIndex;
    private long lastSwitchMillis;

    PrerequisiteSlotWidget(
            int x,
            int y,
            ResourceLocation currentEntryId,
            List<ResearchLookup.Reference> targets) {
        this.position = new ScreenPosition(x, y);
        this.area = new ScreenRectangle(x, y, SLOT_SIZE, SLOT_SIZE);
        this.currentEntryId = currentEntryId;
        this.targets = List.copyOf(targets);
        this.displayIndex = 0;
        this.lastSwitchMillis = Util.getMillis();
    }

    @Override
    public ScreenPosition getPosition() {
        return position;
    }

    @Override
    public ScreenRectangle getScreenRectangle() {
        return area;
    }

    @Override
    public ScreenRectangle getArea() {
        return area;
    }

    @Override
    public void drawWidget(GuiGraphics guiGraphics, double mouseX, double mouseY) {
        if (targets.isEmpty()) {
            return;
        }
        boolean hovered = isInsideLocal(mouseX, mouseY);
        ResearchLookup.Reference target = currentTarget(hovered);
        Player player = currentPlayer();
        IResearchEntry targetEntry = ResearchAccess.lookup().entry(target.entryId());
        boolean readable = isTargetReadable(player, target, targetEntry);

        Object icon = resolveDisplayIcon(targetEntry);
        EntryIconRenderer.drawResearchIcon(guiGraphics, 0, 0, icon, !readable);

        if (!readable) {
            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            try {
                pose.translate(0.0f, 0.0f, OVERLAY_Z);
                guiGraphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, LOCKED_SCRIM_COLOR);
                RenderSystem.enableBlend();
                try {
                    guiGraphics.blit(
                            UNKNOWN_ICON_TEXTURE,
                            0,
                            0,
                            SLOT_SIZE,
                            SLOT_SIZE,
                            0.0f,
                            0.0f,
                            SLOT_SIZE,
                            SLOT_SIZE,
                            SLOT_SIZE,
                            SLOT_SIZE);
                } finally {
                    RenderSystem.disableBlend();
                }
            } finally {
                pose.popPose();
            }
        }

        if (hovered) {
            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            try {
                pose.translate(0.0f, 0.0f, HOVER_Z);
                guiGraphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, HOVER_HIGHLIGHT_COLOR);
            } finally {
                pose.popPose();
            }
        }

        if (targets.size() > 1) {
            drawCountBadge(guiGraphics, targets.size());
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (targets.isEmpty()) {
            return;
        }
        ResearchLookup.Reference target = currentTarget(true);
        Player player = currentPlayer();
        IResearchEntry targetEntry = ResearchAccess.lookup().entry(target.entryId());
        boolean readable = isTargetReadable(player, target, targetEntry);

        if (readable && targetEntry != null) {
            tooltip.add(Component.translatable(targetEntry.nameKey()));
        } else {
            tooltip.add(UNKNOWN_TITLE);
        }

        boolean sameEntryPrevStage = currentEntryId != null && currentEntryId.equals(target.entryId());
        tooltip.add(sameEntryPrevStage ? PREV_STAGE_LABEL : PREREQ_LABEL);
        tooltip.add(CLICK_HINT);

        if (targets.size() > 1) {
            tooltip.add(Component.translatable(
                            "jei.thaumaturge_jei.prereq.cycling_hint", displayIndex + 1, targets.size())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
        if (targets.isEmpty() || input == null) {
            return false;
        }
        InputConstants.Key key = input.getKey();
        if (key.getType() != InputConstants.Type.MOUSE
                || key.getValue() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (input.isSimulate()) {
            return true;
        }
        return ResearchJeiPlugin.openResearchPages(rotatedTargets());
    }

    private ResearchLookup.Reference currentTarget(boolean hovered) {
        if (targets.size() == 1) {
            return targets.get(0);
        }
        long now = Util.getMillis();
        if (hovered) {
            lastSwitchMillis = now;
        } else if (now - lastSwitchMillis >= CYCLE_INTERVAL_MS) {
            long steps = (now - lastSwitchMillis) / CYCLE_INTERVAL_MS;
            displayIndex = (int) ((displayIndex + steps) % targets.size());
            lastSwitchMillis = now;
        }
        return targets.get(displayIndex);
    }

    private List<ResearchLookup.Reference> rotatedTargets() {
        if (targets.size() <= 1 || displayIndex == 0) {
            return targets;
        }
        List<ResearchLookup.Reference> ordered = new ArrayList<>(targets.size());
        for (int offset = 0; offset < targets.size(); offset++) {
            ordered.add(targets.get((displayIndex + offset) % targets.size()));
        }
        return ordered;
    }

    private static Object resolveDisplayIcon(IResearchEntry targetEntry) {
        if (targetEntry != null) {
            Object resolved = EntryIconRenderer.resolveIcon(targetEntry, animationTick());
            if (resolved != null && !(resolved instanceof ItemStack stack && stack.isEmpty())) {
                return resolved;
            }
        }
        return new ItemStack(TTItems.RESEARCH_NOTE.get());
    }

    private static void drawCountBadge(GuiGraphics guiGraphics, int count) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null) {
            return;
        }
        Font font = client.font;
        String text = String.valueOf(count);
        int textWidth = font.width(text);
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        try {
            pose.translate(0.0f, 0.0f, BADGE_Z);
            pose.scale(BADGE_SCALE, BADGE_SCALE, 1.0f);
            int drawX = Math.round((SLOT_SIZE - 0.5f) / BADGE_SCALE) - textWidth;
            int drawY = Math.round((SLOT_SIZE - 0.5f) / BADGE_SCALE) - font.lineHeight + 1;
            guiGraphics.drawString(font, text, drawX, drawY, BADGE_TEXT_COLOR, true);
        } finally {
            pose.popPose();
        }
    }

    private static boolean isTargetReadable(
            Player player, ResearchLookup.Reference target, IResearchEntry targetEntry) {
        if (player == null || target == null || targetEntry == null) {
            return false;
        }
        int stageIndex = target.stageIndex();
        if (stageIndex < 0 || stageIndex >= targetEntry.stages().size()) {
            return false;
        }
        IResearchStage stage = targetEntry.stages().get(stageIndex);
        return DisclosureGate.isTextReadable(player, target.entryId(), stageIndex, targetEntry, stage);
    }

    private static long animationTick() {
        return Util.getMillis() / 50L;
    }

    private static boolean isInsideLocal(double mouseX, double mouseY) {
        return mouseX >= 0.0 && mouseX < SLOT_SIZE && mouseY >= 0.0 && mouseY < SLOT_SIZE;
    }

    private static Player currentPlayer() {
        Minecraft client = Minecraft.getInstance();
        return client == null ? null : client.player;
    }
}
