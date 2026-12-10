package com.dptshell.protector.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

val LocalBackdrop = staticCompositionLocalOf<Backdrop> { error("No backdrop") }

/** Colored background that the glass refracts; content is drawn above it as a sibling. */
@Composable
fun GlassRoot(content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(Color.Black)
        )
        CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
    }
}

@Composable
fun Modifier.glass(
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    tint: Color = Color(0xFF1C1C1E)
): Modifier = drawBackdrop(
    backdrop = LocalBackdrop.current,
    shape = { shape },
    effects = {
        vibrancy()
        blur(4.dp.toPx())
        lens(16.dp.toPx(), 32.dp.toPx())
    },
    onDrawSurface = { drawRect(tint) }
)

/**
 * شريط ضباب ثابت أعلى الشاشة: يضبّب ويلوّن ما يمر خلفه من محتوى حقيقي (وليس زخرفة منفصلة)
 * بأقصى قوة عند الحافة العلوية، ثم يتلاشى هذا الأثر تدريجياً حتى يختفي تماماً عند أسفل
 * هذا الشريط فقط - لا يتلاشى من الأعلى أو من الجانبين.
 *
 * يُمرَّر له [backdrop] خاص بمصدر المحتوى المراد تضبيبه (وليس [LocalBackdrop] العام)، لذا
 * يجب أن يكون هذا الـ [backdrop] مسجَّلاً عبر `Modifier.layerBackdrop(backdrop)` على نفس
 * العمود/المحتوى القابل للتمرير الذي يقع خلف هذا الشريط، حتى يعرض فعلاً تلك البكسلات الحقيقية
 * وهي تمرّ تحته أثناء التمرير.
 */
@Composable
fun TopFadeBlur(
    backdrop: Backdrop,
    height: Dp,
    modifier: Modifier = Modifier,
    tint: Color = Color.Black.copy(alpha = 0.55f)
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            // عزل هذا الشريط في طبقة خاصة حتى يُطبَّق قناع التلاشي أدناه على نتيجته هو فقط
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // قناع شفافية رأسي: معتم بالكامل من الأعلى حتى 60% من الارتفاع، ثم يتلاشى
                // تدريجياً إلى شفاف تماماً عند الحافة السفلية فقط
                drawRect(
                    brush = Brush.verticalGradient(
                        0.6f to Color.Black,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    vibrancy()
                    blur(20.dp.toPx())
                    lens(8.dp.toPx(), 16.dp.toPx())
                },
                onDrawSurface = { drawRect(tint) }
            )
    )
}

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.White.copy(alpha = 0.12f),
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.05f else 1f, spring(0.4f, 400f), label = "press")
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .heightIn(min = 50.dp)
            .drawBackdrop(
                backdrop = LocalBackdrop.current,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(2.dp.toPx())
                    lens(12.dp.toPx(), 24.dp.toPx())
                },
                layerBlock = { scaleX = scale; scaleY = scale },
                onDrawSurface = { drawRect(tint) }
            )
            .clickable(source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalContentColor provides Color.White.copy(alpha = if (enabled) 1f else 0.4f)
        ) { content() }
    }
}
