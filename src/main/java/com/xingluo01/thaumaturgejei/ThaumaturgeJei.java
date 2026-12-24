package com.xingluo01.thaumaturgejei;

import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ThaumaturgeJei.MOD_ID)
public final class ThaumaturgeJei {
    public static final String MOD_ID = "thaumaturge_jei";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ThaumaturgeJei(IEventBus modEventBus) {
        // 注册入口：新增 DeferredRegister 时在此挂到 modEventBus。
        NeoForge.EVENT_BUS.addListener(ThaumaturgeJei::onDatapackSync);
    }

    /**
     * 26.1.2 客户端不再持有完整 {@code RecipeManager}，研究索引所需的配方要在数据包同步时显式请求。
     *
     * <p>请求原版 7 种配方类型与 Thaumaturge 自身 6 种配方类型：上层的 JEI 与 Thaumaturge 也会各自请求
     * 同样的类型，这里重复请求在 {@code ReferenceSet} 里去重，任一方调整请求列表时索引也不会缺配方。
     */
    private static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(
                RecipeType.CRAFTING,
                RecipeType.STONECUTTING,
                RecipeType.SMELTING,
                RecipeType.SMOKING,
                RecipeType.BLASTING,
                RecipeType.CAMPFIRE_COOKING,
                RecipeType.SMITHING);
        event.sendRecipes(
                TTRecipeTypes.DUST_TRIGGER.get(),
                TTRecipeTypes.INFUSION.get(),
                TTRecipeTypes.INFUSION_ENCHANTMENT.get(),
                TTRecipeTypes.RUNIC_AUGMENT.get(),
                TTRecipeTypes.CRUCIBLE.get(),
                TTRecipeTypes.ARCANE.get());
    }
}
