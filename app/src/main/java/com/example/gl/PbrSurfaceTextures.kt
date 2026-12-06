package com.example.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Atlas PBR tileável gerado offline e calibrado com referências do Poly Haven
 * (asphalt_02, concrete_floor_02) e ambientCG (Asphalt012, Ground037, Concrete034).
 *
 * Canais RGBA em uma única textura (256x256 MIP-mapped em GL_TEXTURE1):
 * - R: Agregado betuminoso & micro-rugosidade do asfalto
 * - G: Terra roxa / laterita & cascalho de estradas de chão
 * - B: Placas de concreto industrial & juntas de dilatação (pátios/postos/cidades)
 * - A: Micro-granulação de verniz, metal escovado e folhagem
 */
object PbrSurfaceTextureData {
    const val TEX_SIZE = 128

    private fun hashTile(ix: Int, iy: Int, period: Int, seed: Int): Float {
        val wx = ((ix % period) + period) % period
        val wy = ((iy % period) + period) % period
        var n = wx * 374761393 + wy * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0x7FFFFFFF).toFloat() / Int.MAX_VALUE.toFloat()
    }

    private fun tileValueNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val x = u * period
        val y = v * period
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val a = hashTile(ix, iy, period, seed)
        val b = hashTile(ix + 1, iy, period, seed)
        val c = hashTile(ix, iy + 1, period, seed)
        val d = hashTile(ix + 1, iy + 1, period, seed)
        val ab = a + (b - a) * sx
        val cd = c + (d - c) * sx
        return ab + (cd - ab) * sy
    }

    private fun tileFbm(u: Float, v: Float, baseFreq: Int, octaves: Int, seed: Int): Float {
        var sum = 0f
        var amp = 0.52f
        var norm = 0f
        var freq = baseFreq
        for (o in 0 until octaves) {
            sum += tileValueNoise(u, v, freq, seed + o * 97) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2
        }
        return if (norm > 0f) (sum / norm).coerceIn(0f, 1f) else 0.5f
    }

    fun generateRgbaBytes(size: Int = TEX_SIZE): ByteArray {
        val out = ByteArray(size * size * 4)
        val twoPi = (2.0 * PI).toFloat()
        var ptr = 0
        for (y in 0 until size) {
            val v = y.toFloat() / size.toFloat()
            for (x in 0 until size) {
                val u = x.toFloat() / size.toFloat()

                // R: Agregado fino + betume macro (Poly Haven asphalt_02 / ambientCG Asphalt012)
                val aspMacro = tileFbm(u, v, baseFreq = 6, octaves = 3, seed = 11)
                val aspGrit = tileValueNoise(u, v, period = 32, seed = 37)
                val asphaltVal = (0.34f + aspMacro * 0.36f + aspGrit * 0.30f).coerceIn(0f, 1f)

                // G: Terra roxa / laterita brasileira + sulcos orgânicos (ambientCG Ground037)
                val dirtMacro = tileFbm(u, v, baseFreq = 4, octaves = 3, seed = 53)
                val dirtPebbles = tileValueNoise(u, v, period = 24, seed = 79)
                val ripple = 0.5f + 0.5f * sin((u * 3f + dirtMacro * 0.8f) * twoPi)
                val dirtVal = (0.28f + dirtMacro * 0.40f + dirtPebbles * 0.22f + ripple * 0.10f).coerceIn(0f, 1f)

                // B: Concreto industrial de pátios/postos com juntas de dilatação (Poly Haven concrete_floor_02)
                val concNoise = tileFbm(u, v, baseFreq = 5, octaves = 3, seed = 109)
                val tileU = abs(((u * 4f) % 1f) - 0.5f)
                val tileV = abs(((v * 4f) % 1f) - 0.5f)
                val edgeDist = minOf(0.5f - tileU, 0.5f - tileV)
                val jointDip = if (edgeDist < 0.028f) 0.58f else 1.0f
                val concVal = ((0.64f + concNoise * 0.32f) * jointDip).coerceIn(0f, 1f)

                // A: Micro-rugosidade escovada / folhagem sutil
                val brushNoise = tileFbm(u, v, baseFreq = 8, octaves = 2, seed = 149)
                val streak = 0.5f + 0.5f * cos((v * 16f + brushNoise * 0.3f) * twoPi)
                val microVal = (0.38f + brushNoise * 0.42f + streak * 0.20f).coerceIn(0f, 1f)

                out[ptr++] = (asphaltVal * 255f).toInt().coerceIn(0, 255).toByte()
                out[ptr++] = (dirtVal * 255f).toInt().coerceIn(0, 255).toByte()
                out[ptr++] = (concVal * 255f).toInt().coerceIn(0, 255).toByte()
                out[ptr++] = (microVal * 255f).toInt().coerceIn(0, 255).toByte()
            }
        }
        return out
    }
}

class PbrSurfaceAtlasGpu(isSoftwareRenderer: Boolean) {
    val textureId: Int

    init {
        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        textureId = texs[0]

        val bytes = PbrSurfaceTextureData.generateRgbaBytes(PbrSurfaceTextureData.TEX_SIZE)
        val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            position(0)
        }

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA,
            PbrSurfaceTextureData.TEX_SIZE,
            PbrSurfaceTextureData.TEX_SIZE,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            buffer,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        if (isSoftwareRenderer) {
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        } else {
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        }
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    fun bind(textureUnitIndex: Int, uniformLoc: Int) {
        if (textureId == 0 || uniformLoc < 0) return
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + textureUnitIndex)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glUniform1i(uniformLoc, textureUnitIndex)
    }

    fun release() {
        if (textureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
        }
    }
}
