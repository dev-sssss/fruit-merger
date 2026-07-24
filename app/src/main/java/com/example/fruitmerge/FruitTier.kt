package com.example.fruitmerge

import androidx.compose.ui.graphics.Color

enum class FruitTier(val radius: Float, val drawScale: Float, val score: Int, val color: Color, val label: String, val spriteId: Int) {
    BLUEBERRY(15f, 1.4f, 2, Color(0xFF3B82F6), "🫐", 0),
    CHERRY(21f, 1.7f, 4, Color(0xFFEF4444), "🍒", 2),
    LIME(27f, 1.4f, 8, Color(0xFF4ADE80), "🍋", 12),
    PLUM(33f, 1.45f, 16, Color(0xFF7E22CE), "🟣", 9),
    ORANGE(39f, 1.45f, 32, Color(0xFFFB923C), "🍊", 19),
    APPLE(45f, 1.45f, 64, Color(0xFFDC2626), "🍎", 17),
    PEAR(52f, 1.6f, 128, Color(0xFFBEF264), "🍐", 18),
    PEACH(59f, 1.45f, 256, Color(0xFFFCA5A5), "🍑", 16),
    PINEAPPLE(66f, 1.6f, 512, Color(0xFFFACC15), "🍍", 26),
    MELON(73f, 1.45f, 1024, Color(0xFF67E8F9), "🍈", 10),
    WATERMELON(82.5f, 1.45f, 2048, Color(0xFF16A34A), "🍉", 29)
}
