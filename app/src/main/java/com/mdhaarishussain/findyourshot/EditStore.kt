package com.mdhaarishussain.findyourshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.mdhaarishussain.findyourshot.core.Json
import com.mdhaarishussain.findyourshot.core.edit.Cube
import com.mdhaarishussain.findyourshot.core.edit.Edit
import com.mdhaarishussain.findyourshot.core.edit.Looks
import java.io.File
import java.io.IOException

/** One finish that was kept: the edit as numbers, where its photo is and which copy it was saved to. */
class Kept(val id: String, val photo: Uri, val turn: Int?, val copy: Uri?, val at: Long)

/** Remembers finishes on the phone, so that a photo can be opened again and its finish changed. The photos themselves stay where they are. */
class EditStore(private val context: Context) {
    private val root = File(context.filesDir, "finishes"); private val looks = File(context.filesDir, "looks")
    private fun dir(id: String) = File(root, id.replace(Regex("[^0-9a-z-]"), "")).also { it.mkdirs() }

    fun newId() = "${System.currentTimeMillis()}"

    fun keep(k: Kept, edit: Edit, small: Bitmap?) {
        val d = dir(k.id); write(File(d, "edit.json"), edit.write()); write(File(d, "about.json"), Json.write(Json.map("photo", k.photo.toString(), "turn", k.turn, "copy", k.copy?.toString(), "at", k.at)))
        if (small != null) File(d, "small.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        all().drop(60).forEach { forget(it.id) }
    }

    fun all(): List<Kept> = root.listFiles().orEmpty().mapNotNull { d ->
        runCatching { val m = Json.read(File(d, "about.json").readText()); Kept(d.name, Uri.parse(Json.get(m, "photo") as String), (Json.get(m, "turn") as? Double)?.toInt(), (Json.get(m, "copy") as? String)?.let(Uri::parse), (Json.get(m, "at") as Double).toLong()) }.getOrNull()
    }.sortedByDescending { it.at }

    fun edit(id: String): Edit = Edit.read(File(dir(id), "edit.json").readText())
    fun small(id: String): Bitmap? = BitmapFactory.decodeFile(File(dir(id), "small.jpg").path)
    fun forget(id: String) { dir(id).deleteRecursively() }

    /** A place for a photo that only this app has, like a shot whose frame can still be moved. */
    fun photoFile(id: String) = File(dir(id), "photo.jpg")

    /** Folders that no finish belongs to, left behind when the app was stopped halfway. @param before only those begun before this time */
    fun tidy(before: Long, except: String?) { root.listFiles().orEmpty().forEach { d -> if (d.name != except && (d.name.toLongOrNull() ?: 0) < before && !File(d, "about.json").exists()) d.deleteRecursively() } }

    // ---- the finish that isn't saved yet ----

    /** An open photo with its changes, put down in case the phone stops the app while it is in the background. */
    class Draft(val id: String, val photo: Uri, val turn: Int?, val kept: Kept?, val edit: Edit)
    private val draft = File(context.filesDir, "draft.json")

    // Closing one photo and putting the next one down can happen at the same moment, on two threads. So looking whose draft it is and changing it is one step.
    fun putDown(d: Draft) = synchronized(draft) { write(draft, Json.write(Json.map("id", d.id, "photo", d.photo.toString(), "turn", d.turn, "kept", d.kept != null, "copy", d.kept?.copy?.toString(), "at", d.kept?.at, "edit", d.edit.write()))) }
    /** Puts one down again that was taken up and not opened, unless another has taken its place. */
    fun putBack(d: Draft) = synchronized(draft) { if (!draft.exists()) putDown(d) }
    /** Reads it and forgets it at once, so that a photo that stops the app can't do so at every start. */
    fun takeUp(): Draft? {
        val t = synchronized(draft) { if (!draft.exists()) return null; runCatching { draft.readText() }.getOrNull().also { draft.delete() } }
        return runCatching {
            val m = Json.read(t!!); val id = Json.get(m, "id") as String; val photo = Uri.parse(Json.get(m, "photo") as String); val turn = (Json.get(m, "turn") as? Double)?.toInt()
            Draft(id, photo, turn, if (Json.get(m, "kept") == true) Kept(id, photo, turn, (Json.get(m, "copy") as? String)?.let(Uri::parse), (Json.get(m, "at") as Double).toLong()) else null, Edit.read(Json.get(m, "edit") as String))
        }.getOrNull()
    }
    /** @param id only when it belongs to this finish */
    fun dropDraft(id: String) { synchronized(draft) { if (waiting() == id) draft.delete() } }
    /** Whose folder has to stay because its finish is put down. */
    fun waiting(): String? = runCatching { Json.get(Json.read(draft.readText()), "id") as? String }.getOrNull()

    // ---- loaded looks ----

    private val read = HashMap<String, Cube?>()

    /** The table for a look: one of ours, or a loaded file. */
    @Synchronized fun cube(look: String?): Cube? = when {
        look == null -> null
        look.startsWith("file:") -> read.getOrPut(look) { runCatching { Cube.read(File(looks, look.removePrefix("file:")).readText()) }.getOrNull() }
        else -> Looks.cube(look)
    }

    fun loaded(): List<String> = looks.listFiles().orEmpty().filter { it.name.endsWith(".cube") }.sortedByDescending { it.lastModified() }.map { "file:" + it.name }

    /** Copies a .cube file into the app after checking that it can be read. @return the look's name for [cube] */
    fun load(uri: Uri): String {
        val name = (context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Look").removeSuffix(".cube").removeSuffix(".CUBE").replace(Regex("[/\\\\:\\p{Cntrl}]"), " ").trim().take(40).ifEmpty { "Look" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { s -> val b = s.readNBytesUpTo(40_000_000); if (b.size >= 40_000_000) throw IOException("This look is too big"); b } ?: throw IOException("The file could not be opened")
        val text = bytes.decodeToString(); val table = Cube.read(text)
        // Another look under a name that is taken gets a name of its own, because older finishes may still need the first one.
        looks.mkdirs(); var f = File(looks, "$name.cube"); var i = 2; while (f.exists() && f.readText() != text) f = File(looks, "$name ${i++}.cube")
        f.writeText(text); synchronized(this) { read["file:${f.name}"] = table }; return "file:${f.name}"
    }

    private fun java.io.InputStream.readNBytesUpTo(most: Int): ByteArray { val o = java.io.ByteArrayOutputStream(); val b = ByteArray(1 shl 16); while (o.size() < most) { val n = read(b); if (n < 0) break; o.write(b, 0, n) }; return o.toByteArray() }

    private fun write(f: File, text: String) { val t = File(f.path + ".new"); t.writeText(text); if (!t.renameTo(f)) throw IOException("No room to remember this finish") }
}
