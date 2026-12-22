package com.mdhaarishussain.findyourshot

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.os.SystemClock
import com.mdhaarishussain.findyourshot.core.Finder
import java.nio.FloatBuffer

/** Runs the three small models on the phone itself, on its ordinary processor. */
class PhoneModels private constructor(private val env: OrtEnvironment, private val crop: OrtSession, private val things: OrtSession, private val rating: OrtSession) : Finder.Models {
    /** How long each model took last time, in milliseconds. */
    val took = LinkedHashMap<String, Long>()

    override fun crops(picture: FloatArray, w: Int, h: Int, boxes: FloatArray): FloatArray = timed("crops") {
        tensor(picture, 1, 3, h.toLong(), w.toLong()).use { p -> tensor(boxes, boxes.size / 4L, 4).use { b -> crop.run(mapOf("image" to p, "boxes" to b)).use { floats(it) } } }
    }

    override fun things(picture: FloatArray, side: Int): FloatArray = timed("things") {
        tensor(picture, 1, 3, side.toLong(), side.toLong()).use { p -> things.run(mapOf(things.inputNames.first() to p)).use { floats(it) } }
    }

    override fun rating(picture: FloatArray): Float = timed("rating") { tensor(picture, 1, 3, 224, 224).use { p -> rating.run(mapOf("image" to p)).use { floats(it)[0] } } }

    private fun tensor(v: FloatArray, vararg shape: Long) = OnnxTensor.createTensor(env, FloatBuffer.wrap(v), shape)
    private fun floats(r: OrtSession.Result): FloatArray { val b = (r.get(0) as OnnxTensor).floatBuffer; return FloatArray(b.remaining()).also { b.get(it) } }
    private inline fun <T> timed(name: String, work: () -> T): T { val t = SystemClock.elapsedRealtime(); return work().also { took[name] = SystemClock.elapsedRealtime() - t } }

    companion object {
        fun load(context: Context): PhoneModels {
            val env = OrtEnvironment.getEnvironment()
            fun open(name: String) = OrtSession.SessionOptions().use { o ->
                o.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
                env.createSession(context.assets.open("models/$name.onnx").use { it.readBytes() }, o)
            }
            return PhoneModels(env, open("crop"), open("things"), open("rating"))
        }
    }
}
