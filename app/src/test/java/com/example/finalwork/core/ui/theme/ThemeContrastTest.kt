package com.example.finalwork.core.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 主题对比度回归：spec §5 要求正文 ≥ 4.5:1（WCAG AA），§4 把「深色主题下对比度不足」
 * 列为反目标。浅色/深色两个 scheme 的 error 色都必须能在对应 surface 上读清。
 */
class ThemeContrastTest {

    @Test
    fun lightErrorTextMeetsAaContrast() {
        val ratio = contrastRatio(LightColors.error, LightColors.surface)
        assertTrue("light error on surface contrast = $ratio, expected >= 4.5", ratio >= 4.5)
    }

    @Test
    fun darkErrorTextMeetsAaContrast() {
        val ratio = contrastRatio(DarkColors.error, DarkColors.surface)
        assertTrue("dark error on surface contrast = $ratio, expected >= 4.5", ratio >= 4.5)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val s = value.toDouble()
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
