package com.xingluo01.thaumaturgejei.stability;

import com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;

/**
 * 共享同一注魔稳定衰减公式与归属规则的稳定物分组，作为 JEI 注魔稳定物类别的 recipe 模型。
 *
 * <p>公式与上游 {@code InfusionStabilitySurvey} 保持一致：每多一对同 identity 稳定物，边际贡献乘以
 * {@link #DIMINISHING_FACTOR}（0.75），因此理论上限为 {@code 4 × baseAmount}，第 8–10 对恒达上限 90%–94.4%。
 *
 * @see docs/INFUSION_STABILITY.md
 */
public record StabilityGroup(
        String id,
        float baseAmount,
        SharingRule sharingRule,
        List<ItemStack> items) {
    /** 上游 {@code InfusionStabilitySurvey.DIMINISHING_FACTOR}。 */
    public static final double DIMINISHING_FACTOR = 0.75d;
    /** 工程推荐放置对数（对应理论上限 90.0%–94.4%）。 */
    public static final int RECOMMENDED_MIN_PAIRS = 8;
    public static final int RECOMMENDED_MAX_PAIRS = 10;

    /** 同公式稳定物的衰减归属与配对约束分类（外置为多条短行语言键，适配窄文本框）。 */
    public enum SharingRule {
        /** 头颅类：上游将全部 AbstractSkullBlock 归一化为 SKELETON_SKULL，跨种共享同一衰减序列。 */
        SKULL_SHARED(List.of(
                "jei.thaumaturge_jei.stability.rule.skull.1",
                "jei.thaumaturge_jei.stability.rule.skull.2")),
        /** 牛脂蜡烛：每种颜色各自独立计算衰减，镜像须同色。 */
        CANDLE_PER_COLOR(List.of(
                "jei.thaumaturge_jei.stability.rule.candle.1",
                "jei.thaumaturge_jei.stability.rule.candle.2")),
        /** 烛台：需插蜡烛生效；镜像须同类烛台且同色蜡烛，按所插蜡烛共享衰减。 */
        CANDLE_HOLDER(List.of(
                "jei.thaumaturge_jei.stability.rule.holder.1",
                "jei.thaumaturge_jei.stability.rule.holder.2",
                "jei.thaumaturge_jei.stability.rule.holder.3")),
        /** 其他稳定物（含数据包扩展与第三方接口实现）：同方块成对且共享衰减，不同方块各自独立。 */
        BLOCK_INDIVIDUAL(List.of(
                "jei.thaumaturge_jei.stability.rule.block.1",
                "jei.thaumaturge_jei.stability.rule.block.2"));

        private final List<String> translationKeys;

        SharingRule(List<String> translationKeys) {
            this.translationKeys = List.copyOf(translationKeys);
        }

        public List<String> translationKeys() {
            return translationKeys;
        }
    }

    public StabilityGroup {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("StabilityGroup id must not be blank");
        }
        if (!Float.isFinite(baseAmount) || baseAmount <= 0.0f) {
            throw new IllegalArgumentException("StabilityGroup baseAmount must be finite and > 0: " + baseAmount);
        }
        if (sharingRule == null) {
            throw new IllegalArgumentException("StabilityGroup sharingRule must not be null");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** 第 {@code pairIndex} 对（1 基）的边际稳定贡献：{@code a × 0.75^(k-1)}。 */
    public double marginalGain(int pairIndex) {
        if (pairIndex < 1) {
            return 0.0d;
        }
        return baseAmount * Math.pow(DIMINISHING_FACTOR, pairIndex - 1);
    }

    /** 放置 {@code pairs} 对时的累计稳定贡献：{@code 4a × (1 - 0.75^n)}。 */
    public double cumulativeGain(int pairs) {
        if (pairs < 1) {
            return 0.0d;
        }
        return asymptoticLimit() * (1.0d - Math.pow(DIMINISHING_FACTOR, pairs));
    }

    /** 无穷多对时的理论上限：{@code a / (1 - 0.75) = 4a}。 */
    public double asymptoticLimit() {
        return baseAmount / (1.0d - DIMINISHING_FACTOR);
    }

    /**
     * 单侧缺失镜像时的真实扣分绝对值：上游 {@code InfusionStabilitySurvey} 对非稳定物镜像位按默认
     * {@code IInfusionStabiliser.DEFAULT_STABILIZATION (0.1)} 建档，并扣 {@code -max(amountA, amountB)}，
     * 因此基础值低于 0.1 的稳定物（如镶嵌 0.025）缺镜像仍扣 0.1。
     */
    public float missingMirrorPenalty() {
        return Math.max(baseAmount, IInfusionStabiliser.DEFAULT_STABILIZATION);
    }

    /** 格式化基础参数与上限（去多余尾零，例如 {@code 0.1}、{@code 0.15}、{@code 0.025}）。 */
    public static String formatCompact(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        BigDecimal rounded = BigDecimal.valueOf(value)
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros();
        return rounded.toPlainString();
    }

    /** 格式化速查表中的边际与累计贡献（固定 3 位小数，视觉对齐）。 */
    public static String formatGain(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
