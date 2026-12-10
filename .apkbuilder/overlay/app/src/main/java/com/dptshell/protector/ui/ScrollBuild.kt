package com.dptshell.protector.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.dptshell.protector.ui.theme.IosPurple
import kotlinx.coroutines.delay

/**
 * العنصر "يُبنى" مع التمرير: يبدأ عند دخوله من أسفل الشاشة ويكتمل عند ارتفاعه،
 * ويرجع للخلف إذا مررت للأسفل مرة ثانية.
 *
 * @param order  ترتيب الدخول عند فتح الصفحة
 * @param move   false = ظهور بدون حركة (للبطاقات التي بداخلها عناصر متحركة)
 * @param outline يرسم إطار البطاقة تدريجياً أثناء بنائها
 */
@Composable
fun Modifier.scrollBuild(
    scroll: ScrollState,
    order: Int,
    move: Boolean = true,
    outline: Boolean = false,
): Modifier {
    val context = LocalContext.current
    // إذا المستخدم مطفّي الأنيميشن من النظام نعرض كل شيء ثابتاً
    val animationsOff = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    if (animationsOff) return this

    val view = LocalView.current
    var top by remember { mutableFloatStateOf(Float.NaN) }
    var focused by remember { mutableStateOf(false) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * 60L)
        enter.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }

    fun progress(): Float {
        if (focused) return 1f // الحقل الذي تكتب فيه يبقى واضحاً دائماً
        if (top.isNaN()) return 0f
        val screen = view.height.toFloat()
        val remaining = (scroll.maxValue - scroll.value).toFloat()
        // يكتمل عند 68% من الشاشة، والعناصر الأخيرة تكتمل عند نهاية التمرير
        val end = maxOf(screen * 0.68f, top - remaining)
        val raw = ((screen - top) / (screen - end).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return minOf(FastOutSlowInEasing.transform(raw), enter.value)
    }

    return this
        .onFocusChanged { focused = it.hasFocus }
        .onGloballyPositioned { top = it.positionInRoot().y } // قبل graphicsLayer: الموضع الأصلي
        .drawWithContent {
            drawContent()
            if (!outline) return@drawWithContent
            val p = progress()
            if (p <= 0f || p >= 1f) return@drawWithContent
            val full = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(24.dp.toPx())))
            }
            val measure = PathMeasure().apply { setPath(full, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * (p * 1.5f).coerceAtMost(1f), part, true)
            drawPath(
                part,
                color = androidx.compose.ui.graphics.Color(0xFFF39419),
                alpha = ((1f - p) * 3f).coerceAtMost(1f),
                style = Stroke(2.dp.toPx())
            )
        }
        .graphicsLayer {
            val p = progress()
            alpha = p
            if (move) {
                translationY = (1f - p) * 48.dp.toPx()
                scaleX = 0.9f + 0.1f * p
                scaleY = 0.9f + 0.1f * p
                rotationX = (1f - p) * -14f
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 12f * density
            }
        }
}
