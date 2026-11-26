package com.xingluo01.thaumaturgejei;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(ThaumaturgeJei.MOD_ID)
public final class ThaumaturgeJei {
    public static final String MOD_ID = "thaumaturge_jei";

    public ThaumaturgeJei(IEventBus modEventBus) {
        // 注册入口：新增 DeferredRegister 时在此挂到 modEventBus。
    }
}
