package com.java.myapplication

import kotlin.math.roundToInt

/**
 * 凯利公式风险评估计算结果
 *
 * @param kellyFraction 凯利比例（建议投入资金比例，0~1 之间的小数）
 * @param recommendAmount 建议投入金额（本金 × 凯利比例）
 * @param conservativeAmount 保守方案金额（半凯利）
 * @param aggressiveAmount 激进方案金额（3/4 凯利）
 * @param riskLevel 风险等级
 * @param riskLevelDesc 风险等级说明
 * @param edgeAmount 期望收益（每投入 1 元的净期望收益）
 * @param isPositive 是否为正期望（值得下注）
 * @param breakthroughProb 盈亏平衡胜率（低于此胜率必亏）
 * @param maxConsecutiveLoss 连续全亏多少次后本金减半（通俗解释用）
 * @param halfKellyDrawdown 半凯利相对全凯利的大致回撤说明
 */
data class KellyResult(
    val kellyFraction: Double,
    val recommendAmount: Double,
    val conservativeAmount: Double,
    val aggressiveAmount: Double,
    val riskLevel: RiskLevel,
    val riskLevelDesc: String,
    val edgeAmount: Double,
    val isPositive: Boolean,
    val breakEvenWinRate: Double,
    val maxConsecutiveLoss: Int
)

enum class RiskLevel {
    NO_BET,      // 不建议下注（负期望或零期望）
    LOW,         // 低风险
    MEDIUM,      // 中等风险
    HIGH,        // 高风险
    EXTREME      // 极高风险
}

/**
 * 赔率类型
 */
enum class OddsType(val label: String) {
    NET("净赔率"),      // 净赔率：赢一次净赚的倍数（投 1 赢赚 2）
    GROSS("含本金赔率")  // 含本金赔率：赢一次总共收回的倍数（投 1 赢回 3，净赚 2）
}

object KellyCalculator {

    /**
     * 计算凯利公式
     *
     * @param principal 本金（元），必须 > 0
     * @param winRate   胜率，0~1 之间的小数（例如 0.6 表示 60%）
     * @param odds      赔率，含义由 oddsType 决定
     * @param oddsType  赔率类型：净赔率 或 含本金赔率
     */
    fun calculate(
        principal: Double,
        winRate: Double,
        odds: Double,
        oddsType: OddsType = OddsType.NET
    ): KellyResult {
        require(principal > 0) { "本金必须大于 0" }
        require(winRate > 0 && winRate < 1) { "胜率必须在 0 到 1 之间" }
        require(odds > 0) { "赔率必须大于 0" }

        val p = winRate               // 获胜概率
        val q = 1.0 - p               // 失败概率

        // 统一转成「净赔率 b」（赢一次净赚的倍数）
        val b = when (oddsType) {
            OddsType.NET -> odds                    // 净赔率，直接用
            OddsType.GROSS -> {
                // 含本金赔率：投 1 赢回 odds，净赚 odds - 1
                require(odds > 1) { "含本金赔率必须大于 1（否则无盈利）" }
                odds - 1
            }
        }

        // 凯利公式核心：f* = (b*p - q) / b
        // b*p 是期望的净收益，q 是失败损失，除以 b 归一化到投入比例
        val kellyFraction = (b * p - q) / b

        // 期望收益（每投入 1 元的净期望收益，正值说明长期有利）
        val edge = b * p - q

        val isPositive = kellyFraction > 0

        // 建议投入金额（凯利比例 × 本金）
        val recommendAmount = if (isPositive) principal * kellyFraction else 0.0
        // 保守方案：半凯利（业界常用，降低波动）
        val conservativeAmount = if (isPositive) principal * kellyFraction * 0.5 else 0.0
        // 激进方案：3/4 凯利（比满凯利更稳，但比半凯利更进取）
        val aggressiveAmount = if (isPositive) principal * kellyFraction * 0.75 else 0.0

        val (level, desc) = assessRisk(kellyFraction, isPositive)

        // 盈亏平衡胜率：使 f*=0 的胜率，即 p = 1/(b+1)
        // 低于这个胜率，期望为负，长期必亏
        val breakEvenWinRate = 1.0 / (b + 1.0)

        // 连续全亏次数：若按满凯利下注，连输多少次后本金腰斩（约损失 50%）
        // 每次亏损 f* 比例，连输 n 次后剩 (1 - f*)^n，求剩 50% 时的 n
        val maxConsecutiveLoss = if (isPositive && kellyFraction > 0 && kellyFraction < 1) {
            val n = kotlin.math.ln(0.5) / kotlin.math.ln(1.0 - kellyFraction)
            kotlin.math.ceil(n).toInt()
        } else {
            0
        }

        return KellyResult(
            kellyFraction = kellyFraction,
            recommendAmount = recommendAmount,
            conservativeAmount = conservativeAmount,
            aggressiveAmount = aggressiveAmount,
            riskLevel = level,
            riskLevelDesc = desc,
            edgeAmount = edge,
            isPositive = isPositive,
            breakEvenWinRate = breakEvenWinRate,
            maxConsecutiveLoss = maxConsecutiveLoss
        )
    }

    private fun assessRisk(fraction: Double, isPositive: Boolean): Pair<RiskLevel, String> {
        if (!isPositive) {
            return RiskLevel.NO_BET to "负期望，长期必亏，不建议参与"
        }
        return when {
            fraction <= 0.05 -> RiskLevel.LOW to "低风险：凯利比例很低，可稳健投入"
            fraction <= 0.15 -> RiskLevel.MEDIUM to "中等风险：凯利比例适中，注意控制仓位"
            fraction <= 0.30 -> RiskLevel.HIGH to "高风险：凯利比例偏高，波动较大"
            else -> RiskLevel.EXTREME to "极高风险：凯利比例过高，建议谨慎或采用半凯利"
        }
    }

    /**
     * 格式化为百分比字符串
     */
    fun toPercent(fraction: Double): String {
        val pct = (fraction * 100 * 100).roundToInt() / 100.0
        return "${pct}%"
    }

    /**
     * 格式化胜率（0~1 小数 → 百分比），带两位
     */
    fun winRateToPercent(rate: Double): String {
        val pct = (rate * 100 * 100).roundToInt() / 100.0
        return "${pct}%"
    }
}

fun RiskLevel.label(): String = when (this) {
    RiskLevel.NO_BET -> "不建议参与"
    RiskLevel.LOW -> "低风险"
    RiskLevel.MEDIUM -> "中等风险"
    RiskLevel.HIGH -> "高风险"
    RiskLevel.EXTREME -> "极高风险"
}