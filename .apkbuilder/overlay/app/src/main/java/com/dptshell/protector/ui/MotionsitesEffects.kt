package com.dptshell.protector.ui

// تأثيران منقولان إلى Compose من مكتبة MotionSites المجانية (رخصة MIT، © 2026 MotionSites)
// https://github.com/Motionsites-AI/claude-skill

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/** Scroll-linked word reveal: الكلمات تضوي وحدة ورا الثانية حسب التمرير. */
@Composable
fun WordRevealText(text: String, scroll: ScrollState, modifier: Modifier = Modifier, color: Color = Color.White) {
    val view = LocalView.current
    val words = remember(text) { text.split(" ") }
    var top by remember { mutableFloatStateOf(Float.NaN) }
    var height by remember { mutableIntStateOf(0) }

    // عدد الكلمات المضيئة (مع كسر للتدرج)
    val lit by remember(words) {
        derivedStateOf {
            if (top.isNaN()) return@derivedStateOf 0f
            val screen = view.height.toFloat()
            val remaining = (scroll.maxValue - scroll.value).toFloat()
            val start = screen * 0.8f
            val end = maxOf(screen * 0.2f - height, top - remaining)
            val p = ((start - top) / (start - end).coerceAtLeast(1f)).coerceIn(0f, 1f)
            p * (words.size + 2)
        }
    }

    Text(
        text = buildAnnotatedString {
            words.forEachIndexed { i, word ->
                val a = 0.18f + 0.82f * (lit - i).coerceIn(0f, 1f)
                withStyle(SpanStyle(color = color.copy(alpha = a))) { append(word) }
                if (i < words.lastIndex) append(" ")
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.onGloballyPositioned {
            top = it.positionInRoot().y
            height = it.size.height
        }
    )
}

/**
 * Stacking cards: البطاقة الخارجة من الأعلى تتأخر وتصغر، فتنزلق التالية فوكها.
 * يبدأ فقط بعد ما يظهر أسفل البطاقة حتى ما تتغطى كلمات ما انقرت.
 */
@Composable
fun Modifier.stackAway(scroll: ScrollState): Modifier {
    val view = LocalView.current
    var bottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    return this
        .onGloballyPositioned { bottom = it.positionInParent().y + it.size.height }
        .graphicsLayer {
            val past = (scroll.value - (bottom - view.height * 0.65f)).coerceAtLeast(0f)
            val t = (past / (view.height * 0.4f)).coerceIn(0f, 1f)
            translationY = past * 0.35f
            scaleX = 1f - 0.08f * t
            scaleY = 1f - 0.08f * t
            alpha = 1f - 0.45f * t
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
}
