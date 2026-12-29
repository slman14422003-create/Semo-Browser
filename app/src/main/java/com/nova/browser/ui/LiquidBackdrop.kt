package com.nova.browser

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

val LocalPageBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val LENS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;
uniform float amount;

float sdf(float2 p, float2 h, float r) {
    float2 q = abs(p) - (h - float2(r));
    return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);
}

float2 grad(float2 p, float2 h, float r) {
    float2 q = abs(p) - (h - float2(r));
    if (q.x >= 0.0 || q.y >= 0.0) return sign(p) * normalize(max(q, 0.0) + 0.0001);
    float x = step(q.y, q.x);
    return sign(p) * float2(x, 1.0 - x);
}

half4 main(float2 coord) {
    float2 h = size * 0.5;
    float2 p = coord - h;
    float sd = sdf(p, h, radius);
    if (-sd >= depth) return content.eval(coord);
    float x = 1.0 - -min(sd, 0.0) / depth;
    float d = (1.0 - sqrt(1.0 - x * x)) * amount;
    float2 g = grad(p, h, min(radius * 1.5, min(h.x, h.y)));
    return content.eval(coord - d * g);
}
"""

@Composable
fun Modifier.liquidBar(): Modifier {
    val backdrop = LocalPageBackdrop.current
    val ios = LocalIos.current
    if (backdrop == null || !Adaptive.blurOk) return clip(IosShape.pill)
        .background(if (ios.dark) Color(0xD11C1C1E) else Color(0xD1F9F9FB))
        .border(0.75.dp, if (ios.dark) Color(0x40FFFFFF) else Color(0x26000000), IosShape.pill)
    val layer = rememberGraphicsLayer()
    val lens = remember { RuntimeShader(LENS) }
    var position by remember { mutableStateOf(Offset.Zero) }
    val tint = if (ios.dark) Color(0x801C1C1E) else Color(0x73FFFFFF)
    val rim = if (ios.dark) Color(0x40FFFFFF) else Color(0xB3FFFFFF)
    return onGloballyPositioned { position = it.positionInRoot() }
        .clip(IosShape.pill)
        .drawBehind {
            val blur = 5.dp.toPx()
            lens.setFloatUniform("size", size.width, size.height)
            lens.setFloatUniform("radius", size.minDimension / 2f)
            lens.setFloatUniform("depth", 18.dp.toPx())
            lens.setFloatUniform("amount", 20.dp.toPx())
            val saturate = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.5f) })
            val frost = RenderEffect.createColorFilterEffect(
                saturate, RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
            )
            layer.renderEffect = RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(lens, "content"), frost
            ).asComposeRenderEffect()
            layer.record {
                translate(backdrop.origin.x - position.x, backdrop.origin.y - position.y) { drawLayer(backdrop.layer) }
            }
            drawLayer(layer)
            drawRect(tint)
        }
        .border(0.75.dp, rim, IosShape.pill)
}
