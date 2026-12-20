package com.zombiebase.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.math.MathUtils

/**
 * All pixel art is generated in code from string maps, so the game needs no
 * external image assets (and has no asset licensing issues). Each character
 * in a row is one pixel; '.' is transparent. Textures use nearest-neighbor
 * filtering to keep the chunky pixel look when scaled up.
 */
object PixelArt {

    private fun hex(rgb: String): Color {
        val r = rgb.substring(0, 2).toInt(16) / 255f
        val g = rgb.substring(2, 4).toInt(16) / 255f
        val b = rgb.substring(4, 6).toInt(16) / 255f
        return Color(r, g, b, 1f)
    }

    fun texture(rows: Array<String>, palette: Map<Char, String>): Texture {
        val height = rows.size
        val width = rows.maxOf { it.length }
        val pixmap = Pixmap(width, height, Pixmap.Format.RGBA8888)
        for (y in rows.indices) {
            val row = rows[y]
            for (x in row.indices) {
                val c = row[x]
                if (c == '.') continue
                val colorHex = palette[c] ?: continue
                pixmap.setColor(hex(colorHex))
                pixmap.drawPixel(x, y)
            }
        }
        val texture = Texture(pixmap)
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        pixmap.dispose()
        return texture
    }

    /** Warm dirt/grass ground with speckles and worn patches, drawn scaled up. */
    fun groundTexture(): Texture {
        val w = 400
        val h = 225
        val pixmap = Pixmap(w, h, Pixmap.Format.RGBA8888)
        pixmap.setColor(hex("7a8c4f"))
        pixmap.fill()
        // worn dirt patches
        val patchColors = arrayOf("8a7a4a", "6d7f45", "97855a", "5f7340")
        repeat(90) {
            pixmap.setColor(hex(patchColors[MathUtils.random(patchColors.size - 1)]))
            val pw = MathUtils.random(8, 42)
            val ph = MathUtils.random(5, 20)
            pixmap.fillRectangle(MathUtils.random(0, w - pw), MathUtils.random(0, h - ph), pw, ph)
        }
        // speckles
        val speckleColors = arrayOf("93a55e", "66763c", "a08d5c", "55663a")
        repeat(2600) {
            pixmap.setColor(hex(speckleColors[MathUtils.random(speckleColors.size - 1)]))
            pixmap.drawPixel(MathUtils.random(0, w - 1), MathUtils.random(0, h - 1))
        }
        val texture = Texture(pixmap)
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        pixmap.dispose()
        return texture
    }

    val player: Texture by lazy {
        texture(
            arrayOf(
                "....kkkkkk....",
                "..kkkkkkkkkk..",
                "..kssssssssk..",
                "..ssssssssss..",
                "..seessssees..",
                "..ssssssssss..",
                "...ssssssss...",
                "..jjjjjjjjjj..",
                ".jjjjjjjjjjjjg",
                ".sjjjjjjjjjsgg",
                "..jjjjjjjjjj..",
                "..pppppppppp..",
                "..pppp..pppp..",
                "..ppp....ppp..",
                ".bbbb....bbbb."
            ),
            mapOf(
                'k' to "4a3220", // hair
                's' to "f0c08a", // skin
                'e' to "26221f", // eyes
                'j' to "3d6e9e", // jacket
                'g' to "3a3a3a", // gun
                'p' to "4c4c55", // pants
                'b' to "2b2b2b"  // boots
            )
        )
    }

    val zombie: Texture by lazy {
        texture(
            arrayOf(
                "....gggggg....",
                "..gggggggggg..",
                "..gggggggggg..",
                "..grrggggrrg..",
                "..gggggggggg..",
                "...ggddddgg...",
                "..tttttttttt..",
                ".ggttttttttgg.",
                ".ggttttttttgg.",
                "...tttttttt...",
                "..pppppppppp..",
                "..pppp..pppp..",
                "..ppp....ppp..",
                ".gggg....gggg."
            ),
            mapOf(
                'g' to "7fa653", // zombie skin
                'r' to "c23b2e", // red eyes
                'd' to "3d4a26", // mouth
                't' to "6b5a7a", // torn shirt
                'p' to "3f3a45"  // pants
            )
        )
    }

    val zombieBrute: Texture by lazy {
        texture(
            arrayOf(
                "...gggggggg...",
                ".gggggggggggg.",
                ".gggggggggggg.",
                ".grrggggggrrg.",
                ".gggggggggggg.",
                "..gggddddggg..",
                ".tttttttttttt.",
                "ggttttttttttgg",
                "ggttttttttttgg",
                "ggttttttttttgg",
                ".tttttttttttt.",
                ".pppppppppppp.",
                ".ppppp..ppppp.",
                ".pppp....pppp.",
                "ggggg....ggggg"
            ),
            mapOf(
                'g' to "5f7f3a",
                'r' to "e04a38",
                'd' to "2e3a1c",
                't' to "7a3b3b",
                'p' to "33303a"
            )
        )
    }

    val crate: Texture by lazy {
        texture(
            arrayOf(
                "wwwwwwwwwwww",
                "wWWWWWWWWWWw",
                "wWw......wWw",
                "wW.w....w.Ww",
                "wW..w..w..Ww",
                "wW...ww...Ww",
                "wW...ww...Ww",
                "wW..w..w..Ww",
                "wW.w....w.Ww",
                "wWw......wWw",
                "wWWWWWWWWWWw",
                "wwwwwwwwwwww"
            ),
            mapOf(
                'w' to "6e4f2a",
                'W' to "a67c44"
            )
        )
    }

    val medkit: Texture by lazy {
        texture(
            arrayOf(
                ".wwwwwwwwww.",
                "wwwwwwwwwwww",
                "wwwwwrrwwwww",
                "wwwwwrrwwwww",
                "wwwrrrrrrwww",
                "wwwrrrrrrwww",
                "wwwwwrrwwwww",
                "wwwwwrrwwwww",
                "wwwwwwwwwwww",
                ".wwwwwwwwww."
            ),
            mapOf(
                'w' to "e8e4da",
                'r' to "c23b2e"
            )
        )
    }

    /** The fortified base: stone walls, battlements, door, flag. */
    val base: Texture by lazy {
        texture(
            arrayOf(
                "..................ff..................",
                ".................ffff.................",
                ".................ffff.................",
                "..................pp..................",
                "..................pp..................",
                "..ss..ss..ss..ss..pp..ss..ss..ss..ss..",
                "..ss..ss..ss..ss..pp..ss..ss..ss..ss..",
                "..SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSssSssSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSwwwwwSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSwwwwwSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSwwwwwSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSwwwwwSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSwwwwwSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSwwwwwSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSwwwwwSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSwwwwwSSSSSSSSSSSSSSS..",
                "..SssSssSssSssSwwowwSssSssSssSssSssS..",
                "..SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSS..",
                ".gggggggggggggggggggggggggggggggggggg."
            ),
            mapOf(
                'f' to "c23b2e", // flag
                'p' to "5a4632", // pole
                's' to "8d9299", // stone light
                'S' to "6e747c", // stone dark
                'w' to "6e4f2a", // door wood
                'o' to "d9b84a", // door knob
                'g' to "55663a"  // ground shadow strip
            )
        )
    }

    val deadTree: Texture by lazy {
        texture(
            arrayOf(
                ".t......t...",
                "..t....t....",
                "...t..t.....",
                "....tt......",
                ".t...t...t..",
                "..t..t..t...",
                "...t.t.t....",
                "....ttt.....",
                ".....t......",
                ".....t......",
                "....ttt.....",
                "...ttttt...."
            ),
            mapOf('t' to "4a3a2c")
        )
    }
}
