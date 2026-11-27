package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.client.screen.research.EntryDetailScreen;
import com.leclowndu93150.thaumaturge.client.screen.research.ThaumonomiconBrowserScreen;
import com.leclowndu93150.thaumaturge.content.research.book.ThaumonomiconItem;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.research.DisclosureGate;
import java.util.Optional;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * 研究页左侧第三行「魔导手册」交互槽位控件。
 *
 * <p>视觉与交互规则：
 * <ul>
 *   <li>玩家持有魔导手册（背包/主副手含 {@link ThaumonomiconItem} 及其子类）且研究可读时：
 *       全彩点亮，悬停高亮，左键点击直接跳转到魔导手册对应研究书页；</li>
 *   <li>未持有魔导手册时：在书本图标上方叠加灰度覆盖层，不可点击；</li>
 *   <li>研究未解锁（不可读）时：叠加神秘使原生未知问号覆盖层（{@code thaumaturge:textures/aspects/_unknown.png}），
 *       不可点击，且悬停提示严格只显示上游原生遮蔽文本，不泄露任何条目信息。</li>
 * </ul>
 */
final class ThaumonomiconSlotWidget implements IRecipeWidget, IJeiInputHandler {
    private static final int SLOT_SIZE = 16;
    /** 物品渲染深度位于 z=150，覆盖层与问号图标必须抬高到其上方才能正确遮盖。 */
    private static final float OVERLAY_Z = 200.0f;
    /** 未持有魔导手册时的灰度覆盖层颜色。 */
    private static final int GRAY_OVERLAY_COLOR = 0xAA3A3A3A;
    /** 持有手册但研究未解锁时的轻压暗底色，使问号覆盖层更清晰。 */
    private static final int LOCKED_SCRIM_COLOR = 0x66181818;
    /** 点亮态鼠标悬停高亮色，与原版/JEI 物品槽交互反馈一致。 */
    private static final int HOVER_HIGHLIGHT_COLOR = 0x55FFFFFF;
    private static final ResourceLocation UNKNOWN_ICON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/aspects/_unknown.png");
    private static final Component OPEN_HINT =
            Component.translatable("jei.thaumaturge_jei.book.open_hint").withStyle(ChatFormatting.GREEN);
    private static final Component MISSING_HINT =
            Component.translatable("jei.thaumaturge_jei.book.missing_hint").withStyle(ChatFormatting.GRAY);

    private final ScreenPosition position;
    private final ScreenRectangle area;
    private final ResourceLocation entryId;
    private final int stageIndex;

    ThaumonomiconSlotWidget(int x, int y, ResourceLocation entryId, int stageIndex) {
        this.position = new ScreenPosition(x, y);
        this.area = new ScreenRectangle(x, y, SLOT_SIZE, SLOT_SIZE);
        this.entryId = entryId;
        this.stageIndex = stageIndex;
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
        Player player = currentPlayer();
        ItemStack carried = findCarriedThaumonomicon(player);
        boolean hasBook = !carried.isEmpty();
        boolean readable = isCurrentlyReadable(player);
        ItemStack displayStack = hasBook ? carried : defaultBookStack();

        guiGraphics.renderItem(displayStack, 0, 0);

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        try {
            pose.translate(0.0f, 0.0f, OVERLAY_Z);
            if (!hasBook) {
                guiGraphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, GRAY_OVERLAY_COLOR);
            }
            if (!readable) {
                if (hasBook) {
                    guiGraphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, LOCKED_SCRIM_COLOR);
                }
                RenderSystem.enableBlend();
                guiGraphics.blit(
                        UNKNOWN_ICON_TEXTURE,
                        0,
                        0,
                        0.0f,
                        0.0f,
                        SLOT_SIZE,
                        SLOT_SIZE,
                        SLOT_SIZE,
                        SLOT_SIZE);
                RenderSystem.disableBlend();
            } else if (hasBook && isInsideWidget(mouseX, mouseY)) {
                guiGraphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, HOVER_HIGHLIGHT_COLOR);
            }
        } finally {
            pose.popPose();
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (!isInsideWidget(mouseX, mouseY)) {
            return;
        }
        Player player = currentPlayer();
        if (!isCurrentlyReadable(player)) {
            tooltip.addAll(DisclosureGate.unknownItemTooltip());
            return;
        }
        ItemStack carried = findCarriedThaumonomicon(player);
        boolean hasBook = !carried.isEmpty();
        ItemStack displayStack = hasBook ? carried : defaultBookStack();
        tooltip.add(displayStack.getHoverName());
        tooltip.add(hasBook ? OPEN_HINT : MISSING_HINT);
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
        if (input == null) {
            return false;
        }
        InputConstants.Key key = input.getKey();
        if (key.getType() != InputConstants.Type.MOUSE || key.getValue() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        Player player = currentPlayer();
        if (player == null || findCarriedThaumonomicon(player).isEmpty() || !isCurrentlyReadable(player)) {
            return false;
        }
        if (!input.isSimulate()) {
            openEntryScreen(player);
        }
        return true;
    }

    private void openEntryScreen(Player player) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || entryId == null) {
            return;
        }
        Optional<Holder.Reference<IResearchEntry>> holderOpt = player.registryAccess()
                .lookup(IResearchEntry.REGISTRY_KEY)
                .flatMap(lookup -> lookup.get(ResourceKey.create(IResearchEntry.REGISTRY_KEY, entryId)));
        if (holderOpt.isEmpty()) {
            return;
        }
        // 以 ThaumonomiconBrowserScreen 作为父界面，与上游 reopen() 保持一致：点返回键回到研究树，按 ESC 直接关闭。
        ThaumonomiconBrowserScreen browser = new ThaumonomiconBrowserScreen();
        client.setScreen(new EntryDetailScreen(holderOpt.get(), entryId, browser));
    }

    private boolean isCurrentlyReadable(Player player) {
        if (player == null || entryId == null) {
            return false;
        }
        IResearchEntry entry = ResearchAccess.lookup().entry(entryId);
        if (entry == null || stageIndex < 0 || stageIndex >= entry.stages().size()) {
            return false;
        }
        IResearchStage stage = entry.stages().get(stageIndex);
        return DisclosureGate.isTextReadable(player, entryId, stageIndex, entry, stage);
    }

    /** 检查玩家主手、副手与物品栏中是否持有任一魔导手册（含普通版与作弊版）。 */
    static ItemStack findCarriedThaumonomicon(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof ThaumonomiconItem) {
            return main;
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() instanceof ThaumonomiconItem) {
            return offhand;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.getItem() instanceof ThaumonomiconItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack defaultBookStack() {
        return new ItemStack(TTItems.THAUMONOMICON.get());
    }

    private static Player currentPlayer() {
        Minecraft client = Minecraft.getInstance();
        return client == null ? null : client.player;
    }

    private static boolean isInsideWidget(double mouseX, double mouseY) {
        return mouseX >= 0.0 && mouseX < SLOT_SIZE && mouseY >= 0.0 && mouseY < SLOT_SIZE;
    }
}
