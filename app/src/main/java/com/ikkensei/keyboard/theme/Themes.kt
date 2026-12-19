package com.ikkensei.keyboard.theme

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import com.ikkensei.keyboard.settings.KeyboardSettings
import com.ikkensei.keyboard.sound.SoundLibrary
import com.ikkensei.keyboard.sound.SoundPacks
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject

/** @param isOwn made or imported by the user, so it can be changed and removed */
data class InstalledTheme(val id: String, val theme: Theme, val isOwn: Boolean)

/** The built-in themes plus the user's own, which live in the app's private storage. */
class Themes(private val context: Context) {
    private val folder = File(context.filesDir, "themes")
    private val pictures = ThemePictures(context)
    private val sounds = SoundLibrary(context)
    private val packs = SoundPacks(context)

    val builtIn: List<InstalledTheme> get() = BUILT_IN.mapNotNull(::find)

    val own: List<InstalledTheme>
        get() = folder.list().orEmpty().filter { it.endsWith(JSON) }.mapNotNull { find(it.removeSuffix(JSON)) }
            .sortedBy { it.theme.name.lowercase() }

    fun find(id: String): InstalledTheme? = try {
        when {
            id in BUILT_IN -> {
                val json = context.assets.open("themes/$id$JSON").bufferedReader().use { it.readText() }
                InstalledTheme(id, Theme.parse(json), isOwn = false)
            }
            id.startsWith(OWN) -> InstalledTheme(id, Theme.parse(File(folder, id + JSON).readText()), isOwn = true)
            else -> null
        }
    } catch (_: IOException) {
        null // removed
    }

    fun findOrDefault(id: String?): InstalledTheme = id?.let(::find) ?: checkNotNull(find(DEFAULT))

    /** Saves [theme] as a new one of the user's own, or over the one with this [id]. */
    @Throws(IOException::class)
    fun save(theme: Theme, id: String = OWN + UUID.randomUUID()): InstalledTheme {
        folder.mkdirs()
        // In one step, so the keyboard never reads half a theme
        val fresh = File(folder, "$id.new")
        fresh.writeText(theme.toJson().toString())
        if (!fresh.renameTo(File(folder, id + JSON))) throw IOException("Can't save the theme")
        return InstalledTheme(id, theme, isOwn = true)
    }

    fun remove(installed: InstalledTheme) {
        if (installed.isOwn) File(folder, installed.id + JSON).delete()
        removeUnusedPictures()
    }

    fun removeUnusedPictures() = pictures.keepOnly(own.flatMapTo(HashSet()) { it.theme.all(Part.TEXTURE) })

    /** For a sound that is being removed. Keys that use it go back to the usual sound. */
    fun forgetSound(soundId: String) = own.filter { soundId in it.theme.all(Part.SOUND) }.forEach { (id, theme) ->
        save(theme.mapStyles { if (it[Part.SOUND] == soundId) it.with(Part.SOUND, null) else it }, id)
    }

    fun forgetSoundPack(packId: String) = own.filter { it.theme.soundPack == packId }.forEach { (id, theme) ->
        save(theme.copy(soundPack = null), id)
    }

    /** Writes a zip with everything the theme needs, so that it works on any phone with Ikkensei. Slow. */
    @Throws(IOException::class)
    fun export(theme: Theme, to: OutputStream) = ZipOutputStream(to).use { zip ->
        fun put(name: String, bytes: ByteArray) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
        }
        val json = theme.toJson()

        val pictureList = JSONObject()
        theme.all(Part.TEXTURE).forEach { id ->
            val file = pictures.file(id) ?: return@forEach
            pictureList.put(id, "pictures/$id")
            put("pictures/$id", file.readBytes())
        }
        if (pictureList.length() > 0) json.put("pictures", pictureList)

        val soundList = JSONObject()
        theme.all(Part.SOUND).mapNotNull(sounds::find).filter { it.file != null }.forEachIndexed { i, sound ->
            soundList.put(sound.id, JSONObject().put("file", "sounds/$i.wav").put("name", sound.name))
            put("sounds/$i.wav", checkNotNull(sound.file).readBytes())
        }
        if (soundList.length() > 0) json.put("sounds", soundList)

        theme.soundPack?.let(packs::find)?.folder?.let { pack ->
            json.put("sound_pack", PACK_FOLDER)
            pack.listFiles().orEmpty().forEach { put("$PACK_FOLDER/${it.name}", it.readBytes()) }
        }
        put(PackArchive.MANIFEST, json.toString(2).toByteArray())
    }

    /** Checks a theme in a zip and adds it with its pictures and sounds. Slow: call it off the main thread. */
    @Throws(IOException::class)
    fun import(uri: Uri): InstalledTheme {
        val work = File(context.cacheDir, "theme-${UUID.randomUUID()}")
        work.mkdirs()
        try {
            val zip = File(work, "pack.zip")
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
            input.use { from ->
                zip.outputStream().use { PackArchive.copyLimited(from, it, PackArchive.MAX_ZIP_BYTES, "it is too big") }
            }
            return PackArchive(zip).use { import(it, work) }
        } finally {
            work.deleteRecursively()
            removeUnusedPictures() // of a theme that turned out to be unusable
        }
    }

    private fun import(archive: PackArchive, work: File): InstalledTheme {
        val manifest = archive.readManifest()
        val theme = Theme.parse(manifest)
        val files = ThemeFiles.of(theme, JSONObject(manifest), isSound = { id -> sounds.builtIn.any { it.id == id } })
        val file = File(work, "file")

        val newPictures = files.pictures.mapValues { (_, name) ->
            archive.copyFile(name, file)
            try {
                pictures.add(file)
            } catch (e: IOException) {
                throw PackException("“$name” isn't a picture this phone can show", e)
            }
        }
        val soundPack = theme.soundPack?.let { name ->
            if (packs.builtIn.any { it.id == name }) name
            else archive.inside(name).use { packs.import(it, File(work, "sound_pack")).id }
        }
        val newSounds = files.sounds.mapValues { (_, sound) ->
            archive.copyFile(sound.file, file)
            try {
                sounds.add(Uri.fromFile(file), sound.name).id
            } catch (e: IOException) {
                throw PackException("“${sound.file}” isn't a sound this phone can play", e)
            }
        }
        return save(
            theme.copy(soundPack = soundPack).mapStyles { style ->
                style.with(Part.TEXTURE, style[Part.TEXTURE]?.let { newPictures[it] ?: it })
                    .with(Part.SOUND, style[Part.SOUND]?.let { newSounds[it] ?: it })
            },
        )
    }

    /** Sounds could be chosen before there were themes. Turns such a choice into a theme, once. */
    fun adoptOldSounds(settings: KeyboardSettings) {
        val prefs = settings.prefs
        val old = prefs.all.filterKeys { it.startsWith(OLD_KEY_SOUND) || it == OLD_DEFAULT_SOUND || it == OLD_SOUND_PACK }
        if (old.isEmpty()) return
        var theme = findOrDefault(null).theme.copy(name = context.getString(R.string.theme_adopted), description = null, soundPack = old[OLD_SOUND_PACK]?.toString())
        // A pack used to win over the sound for all keys
        if (theme.soundPack == null) theme = theme.with(listOf(Theme.ALL), Part.SOUND, old[OLD_DEFAULT_SOUND]?.toString())
        for ((key, sound) in old) if (key.startsWith(OLD_KEY_SOUND)) {
            val target = key.removePrefix(OLD_KEY_SOUND)
            val name = if (target.startsWith("action:")) target.removePrefix("action:").lowercase() else target.removePrefix("text:")
            theme = theme.with(listOf(name), Part.SOUND, sound.toString())
        }
        settings.useTheme(save(theme).id)
        prefs.edit { old.keys.forEach(::remove) }
    }

    companion object {
        private const val OLD_KEY_SOUND = "key_sound:"
        private const val OLD_DEFAULT_SOUND = "default_key_sound"
        private const val OLD_SOUND_PACK = "sound_pack"
        const val DEFAULT = "ikkensei"
        private val BUILT_IN = listOf(DEFAULT, "typewriter", "techno", "neko", "galaxy")
        private const val OWN = "own-"
        private const val JSON = ".json"
        private const val PACK_FOLDER = "sound_pack"
    }
}

/** The files a theme brings along, by the names that its keys use for them. */
class ThemeFiles(val pictures: Map<String, String>, val sounds: Map<String, Sound>) {
    class Sound(val file: String, val name: String)

    companion object {
        private const val MAX_FILES = 64
        private const val MAX_SOUND_NAME_LENGTH = 40

        /** @param isSound whether the app has a sound with this id itself */
        @Throws(PackException::class)
        fun of(theme: Theme, json: JSONObject, isSound: (String) -> Boolean): ThemeFiles {
            val pictureList = json.optJSONObject("pictures") ?: JSONObject()
            val soundList = json.optJSONObject("sounds") ?: JSONObject()
            val pictures = LinkedHashMap<String, String>()
            for (id in theme.all(Part.TEXTURE)) {
                val file = pictureList.optString(id)
                if (file.isNotEmpty()) pictures[id] = file
                else if (id != Part.NO_TEXTURE && id !in Textures.NAMES) {
                    throw PackException("there is no texture “$id”. Use a name from “pictures”, or one of: ${Textures.NAMES.joinToString()}")
                }
            }
            val sounds = LinkedHashMap<String, Sound>()
            for (id in theme.all(Part.SOUND)) {
                // Either just a file, or an object with its name too
                val detail = soundList.optJSONObject(id)
                val file = detail?.optString("file") ?: soundList.optString(id)
                val name = detail?.optString("name")?.trim()?.take(MAX_SOUND_NAME_LENGTH)?.ifEmpty { null } ?: id
                if (file.isNotEmpty()) sounds[id] = Sound(file, name)
                else if (!isSound(id)) throw PackException("there is no sound “$id”. Use a name from “sounds”, or one of the app's own")
            }
            if (pictures.size > MAX_FILES || sounds.size > MAX_FILES) throw PackException("it has more than $MAX_FILES pictures or sounds")
            return ThemeFiles(pictures, sounds)
        }
    }
}
