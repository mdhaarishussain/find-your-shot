package com.mdhaarishussain.findyourshot

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import com.mdhaarishussain.findyourshot.core.edit.Cube

/** Shows the camera's moving picture through a look. The phone's own window drawing does the work, which it can from Android 13 on. */
object LiveLook {
    val works get() = Build.VERSION.SDK_INT >= 33

    /** Lays a look over a view, or takes it away with null. Does nothing on a phone that can't. */
    fun over(v: View, c: Cube?) { if (Build.VERSION.SDK_INT >= 33) runCatching { New.over(v, c) }.onFailure { android.util.Log.e(ShotModel.TAG, "live look", it) } }
}

/** Kept apart, because older phones don't know these classes. */
@RequiresApi(33)
private object New {
    fun over(v: View, c: Cube?) = v.setRenderEffect(if (c == null) null else make(c))

    private fun make(c: Cube): RenderEffect {
        val n = c.side; val px = IntArray(n * n * n)
        for (b in 0 until n) for (g in 0 until n) for (r in 0 until n) { val i = ((b * n + g) * n + r) * 3; px[g * n * n + b * n + r] = (255 shl 24) or ((c.v[i] * 255 + .5f).toInt() shl 16) or ((c.v[i + 1] * 255 + .5f).toInt() shl 8) or (c.v[i + 2] * 255 + .5f).toInt() }
        val table = BitmapShader(Bitmap.createBitmap(px, n * n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        val s = RuntimeShader(CODE); s.setInputBuffer("table", table); s.setFloatUniform("side", n.toFloat())
        return RenderEffect.createRuntimeShaderEffect(s, "content")
    }

    /** The table lies flat, its layers of blue side by side, and the two nearest layers are mixed. */
    private const val CODE = """
        uniform shader content; uniform shader table; uniform float side;
        half4 main(float2 p) {
            half4 c = content.eval(p); float3 q = clamp(float3(c.rgb), 0.0, 1.0) * (side - 1.0); float k = min(floor(q.b), side - 2.0);
            half3 a = table.eval(float2(k * side + q.r + 0.5, q.g + 0.5)).rgb, b = table.eval(float2((k + 1.0) * side + q.r + 0.5, q.g + 0.5)).rgb;
            return half4(mix(a, b, half(q.b - k)), c.a);
        }"""
}
