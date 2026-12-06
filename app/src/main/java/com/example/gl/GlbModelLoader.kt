package com.example.gl

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class GlbMatKind {
    PAINT,
    GLASS,
    BODY,
}

class GlbCpuPrimitive(
    val matKind: GlbMatKind,
    val vertices11: FloatArray,
    val vertexCount: Int,
)

class GlbCpuNode(
    val name: String,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val isWheel: Boolean,
    val isFrontWheel: Boolean,
    val isSteeringWheel: Boolean,
    val primitives: List<GlbCpuPrimitive>,
)

class GlbCpuModel(
    val name: String,
    val nodes: List<GlbCpuNode>,
    val widthX: Float,
    val heightY: Float,
    val lengthZ: Float,
    val minY: Float,
) {
    fun uploadToGpu(): GlbGpuModel {
        val gpuNodes = nodes.map { n ->
            val gpuPrims = n.primitives.map { p ->
                GlbGpuPrimitive(p.matKind, MeshBuffer(p.vertices11, p.vertexCount))
            }
            GlbGpuNode(
                name = n.name,
                tx = n.tx,
                ty = n.ty,
                tz = n.tz,
                isWheel = n.isWheel,
                isFrontWheel = n.isFrontWheel,
                isSteeringWheel = n.isSteeringWheel,
                primitives = gpuPrims,
            )
        }
        return GlbGpuModel(name, gpuNodes, widthX, heightY, lengthZ, minY)
    }

    /**
     * Estampa toda a malha 3D do modelo glTF diretamente em um MeshBuilder estático de terreno/cidade,
     * preservando normais suaves, cores originais e zero draw calls extras por frame.
     */
    fun stampInto(
        mb: MeshBuilder,
        wx: Float,
        wy: Float,
        wz: Float,
        yawRad: Float = 0f,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        scaleZ: Float = 1f,
        paintR: Float = 1f,
        paintG: Float = 1f,
        paintB: Float = 1f,
        groundShiftY: Float = -minY,
    ) {
        val c = cos(yawRad)
        val s = sin(yawRad)
        for (node in nodes) {
            val ntx = node.tx
            val nty = node.ty + groundShiftY
            val ntz = node.tz
            for (prim in node.primitives) {
                val arr = prim.vertices11
                val isPaint = prim.matKind == GlbMatKind.PAINT
                val vCount = prim.vertexCount
                var idx = 0
                for (i in 0 until vCount) {
                    val lx = (arr[idx] + ntx) * scaleX
                    val ly = (arr[idx + 1] + nty) * scaleY
                    val lz = (arr[idx + 2] + ntz) * scaleZ
                    val nx0 = arr[idx + 3]
                    val ny0 = arr[idx + 4]
                    val nz0 = arr[idx + 5]
                    val r0 = arr[idx + 6]
                    val g0 = arr[idx + 7]
                    val b0 = arr[idx + 8]
                    val u0 = arr[idx + 9]
                    val v0 = arr[idx + 10]
                    idx += 11

                    // Rotação em torno de Y: +Z frente -> (sin yaw, cos yaw)
                    val px = wx + lx * c + lz * s
                    val py = wy + ly
                    val pz = wz - lx * s + lz * c

                    val rnx0 = (nx0 * c + nz0 * s) / scaleX.coerceAtLeast(0.01f)
                    val rny0 = ny0 / scaleY.coerceAtLeast(0.01f)
                    val rnz0 = (-nx0 * s + nz0 * c) / scaleZ.coerceAtLeast(0.01f)
                    val nLen = kotlin.math.sqrt(rnx0 * rnx0 + rny0 * rny0 + rnz0 * rnz0)
                    val rnx = if (nLen > 1e-4f) rnx0 / nLen else 0f
                    val rny = if (nLen > 1e-4f) rny0 / nLen else 1f
                    val rnz = if (nLen > 1e-4f) rnz0 / nLen else 0f

                    val fr = if (isPaint) r0 * paintR else r0
                    val fg = if (isPaint) g0 * paintG else g0
                    val fb = if (isPaint) b0 * paintB else b0
                    mb.pushVertex(px, py, pz, rnx, rny, rnz, fr, fg, fb, u0, v0)
                }
            }
        }
    }
}

class GlbGpuPrimitive(
    val matKind: GlbMatKind,
    val buffer: MeshBuffer,
) {
    fun release() = buffer.release()
}

class GlbGpuNode(
    val name: String,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val isWheel: Boolean,
    val isFrontWheel: Boolean,
    val isSteeringWheel: Boolean,
    val primitives: List<GlbGpuPrimitive>,
)

class GlbGpuModel(
    val name: String,
    val nodes: List<GlbGpuNode>,
    val widthX: Float,
    val heightY: Float,
    val lengthZ: Float,
    val minY: Float,
) {
    fun release() {
        for (n in nodes) {
            for (p in n.primitives) {
                p.release()
            }
        }
    }
}

object GlbModelLoader {
    private const val TAG = "GlbModelLoader"
    private const val GLB_MAGIC = 0x46546C67
    private const val CHUNK_JSON = 0x4E4F534A
    private const val CHUNK_BIN = 0x004E4942

    fun loadCpuModel(context: Context, assetFileName: String): GlbCpuModel? {
        return runCatching {
            val rawBytes = context.assets.open("models/$assetFileName").use { it.readBytes() }
            parseGlbBytes(assetFileName, rawBytes)
        }.onFailure { err ->
            Log.e(TAG, "Erro ao carregar GLB $assetFileName: ${err.message}")
        }.getOrNull()
    }

    internal fun parseGlbBytes(name: String, bytes: ByteArray): GlbCpuModel? {
        if (bytes.size < 20) return null
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = header.getInt(0)
        val version = header.getInt(4)
        if (magic != GLB_MAGIC || version != 2) return null

        var offset = 12
        var jsonStr: String? = null
        var binOffset = -1
        var binLength = 0

        while (offset + 8 <= bytes.size) {
            val chunkLen = header.getInt(offset)
            val chunkType = header.getInt(offset + 4)
            val dataStart = offset + 8
            if (dataStart + chunkLen > bytes.size) break
            when (chunkType) {
                CHUNK_JSON -> jsonStr = String(bytes, dataStart, chunkLen, Charsets.UTF_8)
                CHUNK_BIN -> {
                    binOffset = dataStart
                    binLength = chunkLen
                }
            }
            offset = dataStart + chunkLen
        }

        if (jsonStr == null || binOffset < 0 || binOffset + binLength > bytes.size) return null
        val root = JSONObject(jsonStr)
        val binBuf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val accessors = root.optJSONArray("accessors") ?: return null
        val bufferViews = root.optJSONArray("bufferViews") ?: return null
        val meshes = root.optJSONArray("meshes") ?: return null
        val nodesJson = root.optJSONArray("nodes") ?: return null
        val materials = root.optJSONArray("materials")

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        val parsedNodes = ArrayList<GlbCpuNode>(nodesJson.length())

        for (ni in 0 until nodesJson.length()) {
            val nObj = nodesJson.getJSONObject(ni)
            val meshIdx = nObj.optInt("mesh", -1)
            if (meshIdx < 0) continue

            val nodeName = nObj.optString("name", "Node_$ni")
            val lowName = nodeName.lowercase()
            val isWheel = lowName.startsWith("wheel") || lowName.startsWith("trailer_wheel")
            val isFrontWheel = isWheel && (
                lowName.contains("wheel_1") ||
                    lowName.contains("_fl") ||
                    lowName.contains("_fr") ||
                    lowName.contains("front")
                )
            val isSteeringWheel = lowName == "steering_wheel"

            val transArr = nObj.optJSONArray("translation")
            val tx = transArr?.optDouble(0, 0.0)?.toFloat() ?: 0f
            val ty = transArr?.optDouble(1, 0.0)?.toFloat() ?: 0f
            val tz = transArr?.optDouble(2, 0.0)?.toFloat() ?: 0f

            val primsJson = meshes.getJSONObject(meshIdx).getJSONArray("primitives")
            val parsedPrims = ArrayList<GlbCpuPrimitive>(primsJson.length())

            for (pi in 0 until primsJson.length()) {
                val pObj = primsJson.getJSONObject(pi)
                val attrs = pObj.getJSONObject("attributes")
                val posAccIdx = attrs.getInt("POSITION")
                val nrmAccIdx = attrs.optInt("NORMAL", -1)
                val colAccIdx = attrs.optInt("COLOR_0", -1)
                val indAccIdx = pObj.optInt("indices", -1)
                val matIdx = pObj.optInt("material", -1)

                val matName = if (materials != null && matIdx in 0 until materials.length()) {
                    materials.getJSONObject(matIdx).optString("name", "body")
                } else {
                    "body"
                }
                val matKind = when {
                    matName.equals("paint", ignoreCase = true) -> GlbMatKind.PAINT
                    matName.equals("glass", ignoreCase = true) -> GlbMatKind.GLASS
                    else -> GlbMatKind.BODY
                }

                val posData = readFloatVec3Accessor(binBuf, binOffset, accessors, bufferViews, posAccIdx)
                val nrmData = if (nrmAccIdx >= 0) {
                    readFloatVec3Accessor(binBuf, binOffset, accessors, bufferViews, nrmAccIdx)
                } else {
                    null
                }
                val colData = if (colAccIdx >= 0) {
                    readFloatVec3Accessor(binBuf, binOffset, accessors, bufferViews, colAccIdx)
                } else {
                    null
                }
                val indices = if (indAccIdx >= 0) {
                    readIndexAccessor(binBuf, binOffset, accessors, bufferViews, indAccIdx)
                } else {
                    IntArray(posData.size / 3) { it }
                }

                val triVerts = indices.size
                val outFloats = FloatArray(triVerts * 11)
                var outPos = 0

                for (ii in indices.indices) {
                    val vi = indices[ii]
                    val pBase = vi * 3
                    val vx = posData[pBase]
                    val vy = posData[pBase + 1]
                    val vz = posData[pBase + 2]

                    val wx = vx + tx
                    val wy = vy + ty
                    val wz = vz + tz
                    if (wx < minX) minX = wx
                    if (wx > maxX) maxX = wx
                    if (wy < minY) minY = wy
                    if (wy > maxY) maxY = wy
                    if (wz < minZ) minZ = wz
                    if (wz > maxZ) maxZ = wz

                    var nx = if (nrmData != null) nrmData[pBase] else 0f
                    var ny = if (nrmData != null) nrmData[pBase + 1] else 1f
                    var nz = if (nrmData != null) nrmData[pBase + 2] else 0f
                    if (!nx.isFinite() || !ny.isFinite() || !nz.isFinite()) {
                        nx = 0f; ny = 1f; nz = 0f
                    }

                    val r = if (colData != null) colData[pBase].coerceIn(0f, 1f) else 1f
                    val g = if (colData != null) colData[pBase + 1].coerceIn(0f, 1f) else 1f
                    val b = if (colData != null) colData[pBase + 2].coerceIn(0f, 1f) else 1f

                    outFloats[outPos++] = vx
                    outFloats[outPos++] = vy
                    outFloats[outPos++] = vz
                    outFloats[outPos++] = nx
                    outFloats[outPos++] = ny
                    outFloats[outPos++] = nz
                    outFloats[outPos++] = r
                    outFloats[outPos++] = g
                    outFloats[outPos++] = b
                    outFloats[outPos++] = 0f
                    outFloats[outPos++] = 0f
                }

                parsedPrims.add(GlbCpuPrimitive(matKind, outFloats, triVerts))
            }

            if (parsedPrims.isNotEmpty()) {
                parsedNodes.add(
                    GlbCpuNode(
                        name = nodeName,
                        tx = tx,
                        ty = ty,
                        tz = tz,
                        isWheel = isWheel,
                        isFrontWheel = isFrontWheel,
                        isSteeringWheel = isSteeringWheel,
                        primitives = parsedPrims,
                    )
                )
            }
        }

        if (parsedNodes.isEmpty()) return null
        val safeMinY = if (minY.isFinite()) minY else 0f
        return GlbCpuModel(
            name = name,
            nodes = parsedNodes,
            widthX = max(0.01f, maxX - minX),
            heightY = max(0.01f, maxY - safeMinY),
            lengthZ = max(0.01f, maxZ - minZ),
            minY = safeMinY,
        )
    }

    private fun readFloatVec3Accessor(
        binBuf: ByteBuffer,
        binBase: Int,
        accessors: org.json.JSONArray,
        bufferViews: org.json.JSONArray,
        accIdx: Int,
    ): FloatArray {
        val acc = accessors.getJSONObject(accIdx)
        val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
        val byteOff = binBase + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val stride = bv.optInt("byteStride", 12).coerceAtLeast(12)
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val pos = byteOff + i * stride
            out[i * 3] = binBuf.getFloat(pos)
            out[i * 3 + 1] = binBuf.getFloat(pos + 4)
            out[i * 3 + 2] = binBuf.getFloat(pos + 8)
        }
        return out
    }

    private fun readIndexAccessor(
        binBuf: ByteBuffer,
        binBase: Int,
        accessors: org.json.JSONArray,
        bufferViews: org.json.JSONArray,
        accIdx: Int,
    ): IntArray {
        val acc = accessors.getJSONObject(accIdx)
        val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
        val byteOff = binBase + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val out = IntArray(count)
        when (compType) {
            5123 -> { // UNSIGNED_SHORT
                for (i in 0 until count) {
                    out[i] = binBuf.getShort(byteOff + i * 2).toInt() and 0xFFFF
                }
            }
            5125 -> { // UNSIGNED_INT
                for (i in 0 until count) {
                    out[i] = binBuf.getInt(byteOff + i * 4)
                }
            }
            else -> { // UNSIGNED_BYTE
                for (i in 0 until count) {
                    out[i] = binBuf.get(byteOff + i).toInt() and 0xFF
                }
            }
        }
        return out
    }
}
