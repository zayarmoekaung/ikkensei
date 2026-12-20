package com.ikkensei.keyboard.sound

import android.content.Context
import android.media.SoundPool
import android.net.Uri
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONObject

/** A pack that is ready to use, either from the app's assets or from [folder] if it was imported. */
class InstalledPack(val id: String, val pack: SoundPack, val folder: File?)

/** The built-in sound packs plus the imported ones, which live in the app's private storage. */
class SoundPacks(private val context: Context) {
    private val importedFolder = File(context.filesDir, "sound_packs")

    val builtIn: List<InstalledPack> get() = listOf("typewriter", "techno").mapNotNull(::find)

    val imported: List<InstalledPack>
        get() = importedFolder.list().orEmpty().mapNotNull(::find).sortedBy { it.pack.name.lowercase() }

    fun find(id: String): InstalledPack? = try {
        if (id.startsWith(IMPORTED_PREFIX)) {
            val folder = File(importedFolder, id)
            InstalledPack(id, SoundPack.parse(File(folder, PackArchive.MANIFEST).readText()), folder)
        } else {
            val json = context.assets.open("$ASSETS/$id/${PackArchive.MANIFEST}").bufferedReader().use { it.readText() }
            InstalledPack(id, SoundPack.parse(json), folder = null)
        }
    } catch (_: IOException) {
        null // removed, or still being imported
    }

    /** Loads every sound into [pool] and returns the sample number of each. */
    fun load(installed: InstalledPack, pool: SoundPool): Map<String, Int> = installed.pack.sounds.mapValues { (_, sound) ->
        if (installed.folder != null) pool.load(File(installed.folder, sound.file).path, 1)
        else context.assets.openFd("$ASSETS/${installed.id}/${sound.file}").use { pool.load(it, 1) }
    }

    /** The sound named [id] in the pack, as samples. */
    fun read(installed: InstalledPack, id: String): PcmClip {
        val name = installed.pack.sounds.getValue(id).file
        val input = if (installed.folder != null) File(installed.folder, name).inputStream()
        else context.assets.open("$ASSETS/${installed.id}/$name")
        return PcmClip.fromWav(input.use { it.readBytes() })
    }

    /**
     * Checks a zip and converts its sounds. Slow: call it off the main thread.
     * Nothing is left behind if any part of the pack is unusable.
     */
    @Throws(IOException::class)
    fun import(uri: Uri): InstalledPack {
        val work = File(context.cacheDir, "pack-${UUID.randomUUID()}")
        work.mkdirs()
        try {
            val zip = File(work, "pack.zip")
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
            input.use { from ->
                zip.outputStream().use { PackArchive.copyLimited(from, it, PackArchive.MAX_ZIP_BYTES, "it is too big") }
            }
            return PackArchive(zip).use { import(it, File(work, "unpacked")) }
        } finally {
            work.deleteRecursively()
        }
    }

    /** Adds the pack in [archive], or finds it if it was added before. Uses [work], a folder that the caller removes. */
    @Throws(IOException::class)
    fun import(archive: PackArchive, work: File): InstalledPack {
        val ready = File(work, "ready")
        ready.mkdirs()
        val manifest = archive.readManifest()
        val pack = SoundPack.parse(manifest)
        val json = JSONObject(manifest)
        pack.sounds.entries.forEachIndexed { index, (id, sound) ->
            val original = File(work, "sound")
            archive.copyFile(sound.file, original)
            // Our own file names, so nothing the zip says ends up in a path
            val converted = "$index.wav"
            File(ready, converted).writeBytes(convert(original, sound).toWav())
            json.getJSONObject("sounds").getJSONObject(id).put("file", converted)
        }
        File(ready, PackArchive.MANIFEST).writeText(json.toString())
        // Themes bring their pack along, so the same one can arrive many times
        imported.find { it.folder != null && sameFiles(it.folder, ready) }?.let { return it }
        val id = IMPORTED_PREFIX + UUID.randomUUID()
        importedFolder.mkdirs()
        if (!ready.renameTo(File(importedFolder, id))) throw IOException("Can't save the pack")
        return find(id) ?: throw IOException("Can't read the saved pack")
    }

    private fun sameFiles(one: File, other: File): Boolean {
        val names = one.list().orEmpty().toSet()
        return names == other.list().orEmpty().toSet() && names.all { name ->
            val a = File(one, name)
            val b = File(other, name)
            a.length() == b.length() && a.readBytes().contentEquals(b.readBytes())
        }
    }

    private fun convert(file: File, sound: SoundPack.Sound): PcmClip {
        val clip = try {
            AudioDecoder.decode(context, Uri.fromFile(file))
        } catch (e: IOException) {
            throw PackException("“${sound.file}” isn't a sound this phone can play", e)
        }
        // Sounds that repeat must stay exactly as they were made, or there would be a gap each time round
        val ready = if (sound.once) clip.toKeySound() else clip.toLoop()
        return ready ?: throw PackException("“${sound.file}” is silent")
    }

    fun remove(installed: InstalledPack) {
        installed.folder?.deleteRecursively()
    }

    private companion object {
        const val ASSETS = "sound_packs"
        const val IMPORTED_PREFIX = "imported-"
    }
}
