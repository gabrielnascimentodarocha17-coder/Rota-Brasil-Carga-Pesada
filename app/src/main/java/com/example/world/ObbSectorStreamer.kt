package com.example.world

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.floor

data class WorldSector(
    val sectorX: Int,
    val sectorZ: Int,
    val biome: BiomeType,
    val gridSize: Int,
    val heights: FloatArray,
) {
    fun sampleHeight(localU: Float, localV: Float): Float {
        val u = localU.coerceIn(0f, 1f) * (gridSize - 1)
        val v = localV.coerceIn(0f, 1f) * (gridSize - 1)
        val ix = u.toInt().coerceIn(0, gridSize - 2)
        val iz = v.toInt().coerceIn(0, gridSize - 2)
        val fx = u - ix
        val fz = v - iz
        val h00 = heights[iz * gridSize + ix]
        val h10 = heights[iz * gridSize + ix + 1]
        val h01 = heights[(iz + 1) * gridSize + ix]
        val h11 = heights[(iz + 1) * gridSize + ix + 1]
        val h0 = h00 + (h10 - h00) * fx
        val h1 = h01 + (h11 - h01) * fx
        return h0 + (h1 - h0) * fz
    }
}

private data class ObbSectorEntry(
    val sectorX: Int,
    val sectorZ: Int,
    val biomeId: Int,
    val offset: Long,
    val length: Int,
)

/**
 * Gerencia o streaming dinâmico por setores a partir do arquivo OBB (formato RBOBB1).
 * Mantém apenas a grade 3x3 de setores ao redor do caminhão na memória RAM.
 */
class ObbSectorStreamer(private val context: Context) {

    companion object {
        private const val OBB_MAGIC = "RBOBB1\u0000\u0000"
        private const val SECTOR_SIZE_WORLD = 120f
        private const val GRID_SIZE = 17
        private const val MAX_CACHED_SECTORS = 9
    }

    private val indexMap = HashMap<Long, ObbSectorEntry>()
    private val activeCache = LinkedHashMap<Long, WorldSector>(16, 0.75f, true)
    private var obbFile: File? = null

    var isObbReady: Boolean = false
        private set

    var obbFileName: String = ""
        private set

    var totalSectorCount: Int = 0
        private set

    fun loadedSectorCount(): Int = synchronized(activeCache) { activeCache.size }

    suspend fun initializeObb(): Boolean = withContext(Dispatchers.IO) {
        val obbDir = context.obbDir ?: File(context.filesDir, "obb")
        if (!obbDir.exists()) obbDir.mkdirs()

        val expectedName = "main.1.${context.packageName}.obb"
        val externalObb = File(obbDir, expectedName)
        val fallbackObb = File(context.filesDir, expectedName)

        val target = when {
            externalObb.exists() && externalObb.length() > 64 -> externalObb
            fallbackObb.exists() && fallbackObb.length() > 64 -> fallbackObb
            else -> {
                // Auto-gera o arquivo OBB binário na primeira inicialização caso o usuário tenha instalado só o APK pelo celular
                val dest = try {
                    externalObb.createNewFile()
                    externalObb
                } catch (_: Exception) {
                    fallbackObb
                }
                generateLocalObb(dest)
                dest
            }
        }

        obbFile = target
        obbFileName = target.name
        parseObbIndex(target)
        isObbReady = indexMap.isNotEmpty()
        isObbReady
    }

    private fun generateLocalObb(dest: File) {
        val sectors = mutableListOf<Triple<Int, Int, ByteArray>>()
        for (sz in -10..12) {
            for (sx in -8..9) {
                val payload = compressSectorPayload(sx, sz)
                sectors.add(Triple(sx, sz, payload))
            }
        }

        val headerSize = 16
        val entrySize = 20
        var cursor = headerSize + sectors.size * entrySize

        dest.outputStream().buffered().use { out ->
            out.write(OBB_MAGIC.toByteArray(Charsets.US_ASCII))
            val headerBuf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            headerBuf.putInt(1)
            headerBuf.putInt(sectors.size)
            out.write(headerBuf.array())

            val entryBuf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
            for ((sx, sz, payload) in sectors) {
                val biome = BrazilMapCatalog.classifyBiome(
                    sx * SECTOR_SIZE_WORLD + SECTOR_SIZE_WORLD * 0.5f,
                    sz * SECTOR_SIZE_WORLD + SECTOR_SIZE_WORLD * 0.5f,
                )
                entryBuf.clear()
                entryBuf.putInt(sx)
                entryBuf.putInt(sz)
                entryBuf.putInt(biome.id)
                entryBuf.putInt(cursor)
                entryBuf.putInt(payload.size)
                out.write(entryBuf.array())
                cursor += payload.size
            }

            for ((_, _, payload) in sectors) {
                out.write(payload)
            }
        }
    }

    private fun compressSectorPayload(sx: Int, sz: Int): ByteArray {
        val rawBuf = ByteBuffer.allocate(GRID_SIZE * GRID_SIZE * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (gz in 0 until GRID_SIZE) {
            for (gx in 0 until GRID_SIZE) {
                val wx = sx * SECTOR_SIZE_WORLD + (gx.toFloat() / (GRID_SIZE - 1)) * SECTOR_SIZE_WORLD
                val wz = sz * SECTOR_SIZE_WORLD + (gz.toFloat() / (GRID_SIZE - 1)) * SECTOR_SIZE_WORLD
                rawBuf.putFloat(BrazilMapCatalog.terrainHeight(wx, wz))
            }
        }
        val input = rawBuf.array()
        val deflater = Deflater(Deflater.BEST_SPEED)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val tmp = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(tmp)
            out.write(tmp, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun parseObbIndex(file: File) {
        indexMap.clear()
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(16)
            raf.readFully(header)
            val magic = String(header, 0, 8, Charsets.US_ASCII)
            if (magic != OBB_MAGIC) return

            val hb = ByteBuffer.wrap(header, 8, 8).order(ByteOrder.LITTLE_ENDIAN)
            hb.int // version
            val count = hb.int
            totalSectorCount = count

            val entryBytes = ByteArray(count * 20)
            raf.readFully(entryBytes)
            val eb = ByteBuffer.wrap(entryBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val sx = eb.int
                val sz = eb.int
                val biomeId = eb.int
                val offset = eb.int.toLong() and 0xFFFFFFFFL
                val length = eb.int
                indexMap[sectorKey(sx, sz)] = ObbSectorEntry(sx, sz, biomeId, offset, length)
            }
        }
    }

    @Volatile private var lastStreamedSx = Int.MIN_VALUE
    @Volatile private var lastStreamedSz = Int.MIN_VALUE
    @Volatile private var cachedSnapshot: Array<WorldSector> = emptyArray()

    suspend fun streamAround(worldX: Float, worldZ: Float): List<WorldSector> {
        val centerSx = floor(worldX / SECTOR_SIZE_WORLD).toInt()
        val centerSz = floor(worldZ / SECTOR_SIZE_WORLD).toInt()
        if (centerSx == lastStreamedSx && centerSz == lastStreamedSz && loadedSectorCount() >= 9) {
            return emptyList()
        }
        return withContext(Dispatchers.IO) {
            lastStreamedSx = centerSx
            lastStreamedSz = centerSz
            val loaded = mutableListOf<WorldSector>()
            for (dz in -1..1) {
                for (dx in -1..1) {
                    val sx = centerSx + dx
                    val sz = centerSz + dz
                    loaded.add(getOrLoadSector(sx, sz))
                }
            }
            loaded
        }
    }

    fun getCachedSector(sx: Int, sz: Int): WorldSector? {
        val snap = cachedSnapshot
        for (i in snap.indices) {
            val s = snap[i]
            if (s.sectorX == sx && s.sectorZ == sz) return s
        }
        return null
    }

    fun sampleTerrainHeight(worldX: Float, worldZ: Float): Float {
        val sx = floor(worldX / SECTOR_SIZE_WORLD).toInt()
        val sz = floor(worldZ / SECTOR_SIZE_WORLD).toInt()
        val cached = getCachedSector(sx, sz)
        if (cached != null) {
            val u = (worldX - sx * SECTOR_SIZE_WORLD) / SECTOR_SIZE_WORLD
            val v = (worldZ - sz * SECTOR_SIZE_WORLD) / SECTOR_SIZE_WORLD
            return cached.sampleHeight(u, v)
        }
        return BrazilMapCatalog.terrainHeight(worldX, worldZ)
    }

    private fun getOrLoadSector(sx: Int, sz: Int): WorldSector {
        val key = sectorKey(sx, sz)
        synchronized(activeCache) {
            activeCache[key]?.let { return it }
        }

        val entry = indexMap[key]
        val sector = if (entry != null && obbFile != null) {
            readSectorFromObb(obbFile!!, entry)
        } else {
            generateProceduralFallbackSector(sx, sz)
        }

        synchronized(activeCache) {
            activeCache[key] = sector
            while (activeCache.size > MAX_CACHED_SECTORS) {
                val eldestKey = activeCache.keys.firstOrNull() ?: break
                activeCache.remove(eldestKey)
            }
            cachedSnapshot = activeCache.values.toTypedArray()
        }
        return sector
    }

    private fun readSectorFromObb(file: File, entry: ObbSectorEntry): WorldSector {
        return try {
            val compressed = ByteArray(entry.length)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(entry.offset)
                raf.readFully(compressed)
            }
            val inflater = Inflater()
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream(GRID_SIZE * GRID_SIZE * 4)
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0) break
                out.write(buf, 0, n)
            }
            inflater.end()

            val raw = out.toByteArray()
            val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val heights = FloatArray(GRID_SIZE * GRID_SIZE) {
                if (bb.remaining() >= 4) bb.float else 0f
            }
            WorldSector(
                sectorX = entry.sectorX,
                sectorZ = entry.sectorZ,
                biome = BiomeType.fromId(entry.biomeId),
                gridSize = GRID_SIZE,
                heights = heights,
            )
        } catch (_: Exception) {
            generateProceduralFallbackSector(entry.sectorX, entry.sectorZ)
        }
    }

    private fun generateProceduralFallbackSector(sx: Int, sz: Int): WorldSector {
        val heights = FloatArray(GRID_SIZE * GRID_SIZE)
        for (gz in 0 until GRID_SIZE) {
            for (gx in 0 until GRID_SIZE) {
                val wx = sx * SECTOR_SIZE_WORLD + (gx.toFloat() / (GRID_SIZE - 1)) * SECTOR_SIZE_WORLD
                val wz = sz * SECTOR_SIZE_WORLD + (gz.toFloat() / (GRID_SIZE - 1)) * SECTOR_SIZE_WORLD
                heights[gz * GRID_SIZE + gx] = BrazilMapCatalog.terrainHeight(wx, wz)
            }
        }
        val biome = BrazilMapCatalog.classifyBiome(
            sx * SECTOR_SIZE_WORLD + SECTOR_SIZE_WORLD * 0.5f,
            sz * SECTOR_SIZE_WORLD + SECTOR_SIZE_WORLD * 0.5f,
        )
        return WorldSector(sx, sz, biome, GRID_SIZE, heights)
    }

    private fun sectorKey(sx: Int, sz: Int): Long =
        (sx.toLong() shl 32) or (sz.toLong() and 0xFFFFFFFFL)
}
