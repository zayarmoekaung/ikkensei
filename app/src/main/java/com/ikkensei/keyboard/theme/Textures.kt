package com.ikkensei.keyboard.theme

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Patterns for keys, made by the app itself. Each is a see-through tile that only lightens and
 * darkens, so it works with every color, and its edges meet when it is repeated.
 */
object Textures {
    const val SIZE = 128

    /** Not a tile, but light falling on the whole key. KeyDrawable draws it. */
    const val GLASS = "glass"

    /** How much each pixel lightens (up to 1) or darkens (down to -1). */
    private val patterns: Map<String, (Int, Int) -> Float> = linkedMapOf(
        "paper" to { x, y -> noise(x, y, 64, 1) * 0.35f + noise(x, y, 32, 2) * 0.3f },
        "wood" to { x, y -> wave(y / 16f + noise(x, y, 2, 3) * 0.9f + noise(x, y, 4, 4) * 0.35f) * 0.4f + noise(x, y * 4, 8, 5) * 0.15f },
        "metal" to { x, y -> noise(x, y, 1, 64, 6) * 0.45f + noise(x, y, 4, 128, 7) * 0.25f },
        "leather" to { x, y -> cells(x, y).let { (near, next) -> if (next - near < 2.2f) -0.6f else 0.28f - near * 0.04f } },
        "marble" to { x, y ->
            val vein = 1 - abs(wave((x + y) / 64f + noise(x, y, 3, 8) * 0.9f + noise(x, y, 8, 9) * 0.35f))
            -vein * vein * vein * vein * 0.6f + noise(x, y, 4, 10) * 0.1f
        },
        "carbon" to { x, y ->
            val across = (x / 8 + y / 8) % 2 == 0
            val bulge = 0.4f + 0.6f * wave((if (across) x % 8 else y % 8) / 14f)
            (if (across) 0.28f else -0.32f) * bulge
        },
        "circuit" to { x, y -> circuit[y * SIZE + x] },
        "stars" to { x, y -> stars[y * SIZE + x] },
        "dots" to { x, y -> if (hypot(x % 16 - 7.5f, y % 16 - 7.5f) < 4.2f) 0.5f else 0f },
        "stripes" to { x, y -> if ((x + y) % 16 < 8) 0.3f else -0.12f },
        "checks" to { x, y -> if ((x / 16 + y / 16) % 2 == 0) 0.3f else -0.2f },
        "scanlines" to { _, y -> if (y % 8 < 4) -0.35f else 0.1f },
    )

    val NAMES: List<String> = listOf(GLASS) + patterns.keys

    private val tiles = HashMap<String, Bitmap>()

    @Synchronized
    fun tile(name: String): Bitmap? {
        if (name !in patterns) return null
        return tiles.getOrPut(name) { Bitmap.createBitmap(pixels(name), SIZE, SIZE, Bitmap.Config.ARGB_8888) }
    }

    /** White or black in every pixel, as see-through as the pattern is weak there. */
    fun pixels(name: String): IntArray {
        val pattern = patterns.getValue(name)
        return IntArray(SIZE * SIZE) { i ->
            val light = pattern(i % SIZE, i / SIZE).coerceIn(-1f, 1f)
            val alpha = (abs(light) * 255).toInt() shl 24
            if (light > 0) alpha or 0xFFFFFF else alpha
        }
    }

    private fun wave(turns: Float) = sin(2 * PI * turns).toFloat()

    private fun noise(x: Int, y: Int, cells: Int, seed: Int) = noise(x, y, cells, cells, seed)

    /** Soft random hills from -1 to 1 that repeat after [SIZE], with so many of them [across] and [down]. */
    private fun noise(x: Int, y: Int, across: Int, down: Int, seed: Int): Float {
        val u = x * across / SIZE.toFloat()
        val v = y * down / SIZE.toFloat()
        val left = u.toInt()
        val top = v.toInt()
        fun at(i: Int, j: Int) = random((left + i) % across, (top + j) % down, seed)
        fun smooth(t: Float) = t * t * (3 - 2 * t)
        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        val s = smooth(u - left)
        return mix(mix(at(0, 0), at(1, 0), s), mix(at(0, 1), at(1, 1), s), smooth(v - top))
    }

    /** Always the same for the same place, so a texture never changes. */
    private fun random(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 32767.5f - 1
    }

    /** Distance to the nearest and the next of some scattered points, for a grain like skin. */
    private fun cells(x: Int, y: Int): Pair<Float, Float> {
        val size = 16
        val count = SIZE / size
        var near = Float.MAX_VALUE
        var next = Float.MAX_VALUE
        for (i in -1..1) for (j in -1..1) {
            val column = x / size + i
            val row = y / size + j
            val a = Math.floorMod(column, count)
            val b = Math.floorMod(row, count)
            val distance = hypot(
                (column + 0.5f + random(a, b, 11) * 0.45f) * size - x,
                (row + 0.5f + random(a, b, 12) * 0.45f) * size - y,
            )
            if (distance < near) {
                next = near
                near = distance
            } else if (distance < next) {
                next = distance
            }
        }
        return near to next
    }

    /** Tracks that turn corners, with a pad at each end. */
    private val circuit by lazy {
        val map = FloatArray(SIZE * SIZE)
        fun dot(x: Int, y: Int, radius: Int, light: Float) {
            for (i in -radius..radius) for (j in -radius..radius) {
                if (i * i + j * j <= radius * radius + 1) map[Math.floorMod(y + j, SIZE) * SIZE + Math.floorMod(x + i, SIZE)] = light
            }
        }
        val random = Random(7)
        repeat(11) {
            var x = random.nextInt(8) * 16 + 8
            var y = random.nextInt(8) * 16 + 8
            dot(x, y, 3, 0.6f)
            var across = random.nextBoolean()
            repeat(3) {
                val step = if (random.nextBoolean()) 1 else -1
                repeat(16 * (1 + random.nextInt(2))) {
                    if (across) x += step else y += step
                    dot(x, y, 0, 0.45f)
                }
                across = !across
            }
            dot(x, y, 3, 0.6f)
        }
        map
    }

    private val stars by lazy {
        val map = FloatArray(SIZE * SIZE)
        val random = Random(5)
        repeat(70) { n ->
            val x = random.nextInt(SIZE)
            val y = random.nextInt(SIZE)
            val light = 0.35f + random.nextFloat() * 0.65f
            val reach = if (n % 9 == 0) 4 else 1
            for (i in -reach..reach) {
                val faded = light * (1 - abs(i) / (reach + 1f))
                for ((a, b) in listOf(x + i to y, x to y + i)) {
                    val at = Math.floorMod(b, SIZE) * SIZE + Math.floorMod(a, SIZE)
                    map[at] = maxOf(map[at], faded)
                }
            }
        }
        map
    }
}
