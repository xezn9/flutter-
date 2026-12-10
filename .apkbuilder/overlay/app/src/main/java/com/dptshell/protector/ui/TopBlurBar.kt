package com.dptshell.protector.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

// القيم بمقياس شاشة عرضها 1080 (نفس مقياس LiquidMenu) — عدّلها لتغيير الشكل
private const val BAR_HEIGHT = 320f   // ارتفاع المستطيل من أعلى الشاشة
private const val FADE_START = 110f   // من هنا تبدأ الضبابية تختفي تدريجياً للأسفل
private const val BLUR_RADIUS = 48f   // قوة الضبابية
private const val TINT_ALPHA = 0.18f  // تعتيم خفيف
private const val SHOW_AFTER = 100f   // مسافة التمرير حتى تظهر الضبابية كاملة

/** ضبابية متدرجة: نصف قطرها كامل بالأعلى ويصل للصفر عند الحافة السفلية (Android 13+). */
private const val PROGRESSIVE_BLUR = """
uniform shader content;
uniform float2 size;
uniform float2 dir;
uniform float radius;
uniform float fadeStart;

half4 main(float2 p) {
    float r = radius * (1.0 - smoothstep(fadeStart, size.y, p.y));
    if (r < 0.5) return content.eval(p);
    half4 sum = half4(0.0);
    float total = 0.0;
    for (int i = -24; i <= 24; i++) {
        float x = float(i) / 24.0;
        float w = exp(-2.0 * x * x);
        float2 q = clamp(p + dir * (x * r), float2(0.5), size - 0.5);
        sum += content.eval(q) * w;
        total += w;
    }
    return sum / total;
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun progressiveBlur(w: Float, h: Float, radius: Float, fadeStart: Float): RenderEffect {
    fun pass(dx: Float, dy: Float) = android.graphics.RenderEffect.createRuntimeShaderEffect(
        RuntimeShader(PROGRESSIVE_BLUR).apply {
            setFloatUniform("size", w, h)
            setFloatUniform("dir", dx, dy)
            setFloatUniform("radius", radius)
            setFloatUniform("fadeStart", fadeStart)
        },
        "content"
    )
    return android.graphics.RenderEffect
        .createChainEffect(pass(0f, 1f), pass(1f, 0f))
        .asComposeRenderEffect()
}

/**
 * مستطيل ملصوق بأعلى الشاشة يعرض نسخة مضببة من [source] (محتوى الصفحة).
 * لا يستقبل اللمس، فالأزرار والتمرير تحته تعمل بشكل عادي.
 */
@Composable
fun TopBlurBar(
    source: GraphicsLayer,
    scroll: () -> Int,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val approxHeight = (LocalConfiguration.current.screenWidthDp * BAR_HEIGHT / 1080f).dp

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(approxHeight)
            // مخفي والصفحة بأعلاها (الأزرار واضحة)، ويظهر تدريجياً مع رفعها
            .graphicsLayer {
                val shown = (scroll() / (size.width * SHOW_AFTER / 1080f)).coerceIn(0f, 1f)
                this.alpha = alpha() * shown
            }
    ) {
        val u = constraints.maxWidth / 1080f
        val w = constraints.maxWidth.toFloat()
        val h = with(density) { approxHeight.roundToPx() }.toFloat()
        val fadeStart = h * FADE_START / BAR_HEIGHT
        val sdk = Build.VERSION.SDK_INT

        val effect = remember(w, h) {
            when {
                sdk >= 33 -> progressiveBlur(w, h, BLUR_RADIUS * u, fadeStart)
                sdk >= 31 -> BlurEffect(BLUR_RADIUS * u / 2f, BLUR_RADIUS * u / 2f, TileMode.Clamp)
                else -> null
            }
        }

        if (effect != null) {
            // على Android 12 لا توجد ضبابية متدرجة، فنخفي الأسفل بقناع شفافية
            val mask = if (sdk >= 33) Modifier else Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Black, Color.Transparent),
                            startY = fadeStart, endY = size.height
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            Box(Modifier.fillMaxSize().then(mask)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            renderEffect = effect
                        }
                        .drawBehind {
                            scroll() // إعادة الرسم مع التمرير
                            drawLayer(source)
                        }
                )
            }
        }

        // Android 11 وأقدم: تعتيم متدرج فقط
        val top = if (effect != null) TINT_ALPHA else 0.85f
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = top), Color.Transparent)))
        )
    }
}
