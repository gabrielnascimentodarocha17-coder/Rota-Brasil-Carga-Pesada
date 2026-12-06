package com.example.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dados brutos de malha preparados fora da thread OpenGL (zero alocação em Object/Boxed Float).
 */
class RawMeshData(
    val vertices: FloatArray,
    val vertexCount: Int,
    val drawMode: Int = GLES30.GL_TRIANGLES,
) {
    fun upload(): MeshBuffer = MeshBuffer(vertices, vertexCount, drawMode)
}

/**
 * Buffer de vértices residente na GPU via VBO + VAO (OpenGL ES 3.0).
 * Evita cópias de memória CPU->GPU a cada chamada de desenho.
 */
class MeshBuffer(
    vertexData: FloatArray,
    val vertexCount: Int,
    private val drawMode: Int = GLES30.GL_TRIANGLES,
) {
    private var vaoId: Int = 0
    private var vboId: Int = 0
    private var released: Boolean = false

    init {
        if (vertexCount > 0 && vertexData.isNotEmpty()) {
            val vaos = IntArray(1)
            val vbos = IntArray(1)
            GLES30.glGenVertexArrays(1, vaos, 0)
            GLES30.glGenBuffers(1, vbos, 0)
            vaoId = vaos[0]
            vboId = vbos[0]

            val floatLen = vertexCount * 11
            val fb = ByteBuffer
                .allocateDirect(floatLen * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
            fb.put(vertexData, 0, floatLen)
            fb.position(0)

            GLES30.glBindVertexArray(vaoId)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floatLen * 4, fb, GLES30.GL_STATIC_DRAW)

            val stride = 11 * 4
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, stride, 9 * 4)

            GLES30.glBindVertexArray(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        }
    }

    fun draw() {
        if (released || vertexCount <= 0 || vaoId == 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(drawMode, 0, vertexCount)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        if (released) return
        released = true
        if (vaoId != 0) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
            vaoId = 0
        }
        if (vboId != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }
}

/**
 * Construtor de malhas com array primitivo contíguo (sem boxing de Float/ArrayList).
 */
class MeshBuilder(initialVerts: Int = 256) {
    private var data = FloatArray(initialVerts.coerceAtLeast(16) * 11)
    private var floatPos = 0
    var count: Int = 0
        private set

    private fun ensureCapacity(extraFloats: Int) {
        val needed = floatPos + extraFloats
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        u: Float = 0f, v: Float = 0f,
    ) {
        ensureCapacity(11)
        var p = floatPos
        data[p++] = x; data[p++] = y; data[p++] = z
        data[p++] = nx; data[p++] = ny; data[p++] = nz
        data[p++] = r; data[p++] = g; data[p++] = b
        data[p++] = u; data[p++] = v
        floatPos = p
        count++
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        fun quad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx2: Float, cy2: Float, cz2: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            shade: Float,
        ) {
            val cr = r * shade; val cg = g * shade; val cb = b * shade
            pushVertex(ax, ay, az, nx, ny, nz, cr, cg, cb)
            pushVertex(bx, by, bz, nx, ny, nz, cr, cg, cb)
            pushVertex(cx2, cy2, cz2, nx, ny, nz, cr, cg, cb)
            pushVertex(ax, ay, az, nx, ny, nz, cr, cg, cb)
            pushVertex(cx2, cy2, cz2, nx, ny, nz, cr, cg, cb)
            pushVertex(dx, dy, dz, nx, ny, nz, cr, cg, cb)
        }

        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, 0.96f)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, 0.88f)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, 0.90f)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, 0.90f)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, 1.00f)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, 0.72f)
    }

    fun addRotatedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        r: Float, g: Float, b: Float,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val y0 = cy - hy
        val y1 = cy + hy
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        fun wx(lx: Float, lz: Float): Float = cx + lx * rightX + lz * fwdX
        fun wz(lx: Float, lz: Float): Float = cz + lx * rightZ + lz * fwdZ

        val x00 = wx(-hx, -hz); val z00 = wz(-hx, -hz)
        val x10 = wx(hx, -hz); val z10 = wz(hx, -hz)
        val x11 = wx(hx, hz); val z11 = wz(hx, hz)
        val x01 = wx(-hx, hz); val z01 = wz(-hx, hz)

        fun quad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx2: Float, cy2: Float, cz2: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            shade: Float,
        ) {
            val cr = r * shade; val cg = g * shade; val cb = b * shade
            pushVertex(ax, ay, az, nx, ny, nz, cr, cg, cb)
            pushVertex(bx, by, bz, nx, ny, nz, cr, cg, cb)
            pushVertex(cx2, cy2, cz2, nx, ny, nz, cr, cg, cb)
            pushVertex(ax, ay, az, nx, ny, nz, cr, cg, cb)
            pushVertex(cx2, cy2, cz2, nx, ny, nz, cr, cg, cb)
            pushVertex(dx, dy, dz, nx, ny, nz, cr, cg, cb)
        }

        quad(x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, fwdX, 0f, fwdZ, 0.96f)
        quad(x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, -fwdX, 0f, -fwdZ, 0.88f)
        quad(x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, -rightX, 0f, -rightZ, 0.90f)
        quad(x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, rightX, 0f, rightZ, 0.90f)
        quad(x01, y1, z01, x11, y1, z11, x10, y1, z10, x00, y1, z00, 0f, 1f, 0f, 1.00f)
        quad(x00, y0, z00, x10, y0, z10, x11, y0, z11, x01, y0, z01, 0f, -1f, 0f, 0.72f)
    }

    fun addTriangle(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float, g: Float, b: Float,
        shadeA: Float = 1f, shadeB: Float = 1f, shadeC: Float = 1f,
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        pushVertex(ax, ay, az, nx, ny, nz, r * shadeA, g * shadeA, b * shadeA)
        pushVertex(bx, by, bz, nx, ny, nz, r * shadeB, g * shadeB, b * shadeB)
        pushVertex(cx, cy, cz, nx, ny, nz, r * shadeC, g * shadeC, b * shadeC)
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float,
        shadeBottom: Float = 1f,
        shadeTop: Float = 1f,
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        val r0 = r * shadeBottom; val g0 = g * shadeBottom; val b0 = b * shadeBottom
        val r1 = r * shadeTop; val g1 = g * shadeTop; val b1 = b * shadeTop
        pushVertex(ax, ay, az, nx, ny, nz, r0, g0, b0)
        pushVertex(bx, by, bz, nx, ny, nz, r0, g0, b0)
        pushVertex(cx, cy, cz, nx, ny, nz, r1, g1, b1)
        pushVertex(ax, ay, az, nx, ny, nz, r0, g0, b0)
        pushVertex(cx, cy, cz, nx, ny, nz, r1, g1, b1)
        pushVertex(dx, dy, dz, nx, ny, nz, r1, g1, b1)
    }

    /**
     * Prisma/casco chanfrado com base e topo independentes (ideal para cabines, para-choques, capôs e coberturas).
     */
    fun addTaperedBox(
        cx: Float, baseY: Float, cz: Float,
        botSx: Float, botSz: Float,
        topSx: Float, topSz: Float,
        height: Float,
        topShiftZ: Float = 0f,
        topShiftX: Float = 0f,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.84f,
        aoTop: Float = 1.0f,
    ) {
        val y0 = baseY
        val y1 = baseY + height
        val bx = botSx * 0.5f; val bz = botSz * 0.5f
        val tx = topSx * 0.5f; val tz = topSz * 0.5f
        val tcx = cx + topShiftX; val tcz = cz + topShiftZ

        // 4 vértices da base
        val b0x = cx - bx; val b0z = cz - bz
        val b1x = cx + bx; val b1z = cz - bz
        val b2x = cx + bx; val b2z = cz + bz
        val b3x = cx - bx; val b3z = cz + bz

        // 4 vértices do topo
        val t0x = tcx - tx; val t0z = tcz - tz
        val t1x = tcx + tx; val t1z = tcz - tz
        val t2x = tcx + tx; val t2z = tcz + tz
        val t3x = tcx - tx; val t3z = tcz + tz

        // Frente (+Z)
        addQuad(b3x, y0, b3z, b2x, y0, b2z, t2x, y1, t2z, t3x, y1, t3z, r, g, b, aoBottom, aoTop)
        // Traseira (-Z)
        addQuad(b1x, y0, b1z, b0x, y0, b0z, t0x, y1, t0z, t1x, y1, t1z, r, g, b, aoBottom, aoTop)
        // Esquerda (-X)
        addQuad(b0x, y0, b0z, b3x, y0, b3z, t3x, y1, t3z, t0x, y1, t0z, r, g, b, aoBottom, aoTop)
        // Direita (+X)
        addQuad(b2x, y0, b2z, b1x, y0, b1z, t1x, y1, t1z, t2x, y1, t2z, r, g, b, aoBottom, aoTop)
        // Topo
        addQuad(t3x, y1, t3z, t2x, y1, t2z, t1x, y1, t1z, t0x, y1, t0z, r, g, b, aoTop, aoTop)
        // Fundo
        addQuad(b0x, y0, b0z, b1x, y0, b1z, b2x, y0, b2z, b3x, y0, b3z, r, g, b, aoBottom * 0.85f, aoBottom * 0.85f)
    }

    /**
     * Caixa ou prisma rotacionado no plano XZ com suporte a afunilamento e AO vertical.
     */
    fun addRotatedTaperedBox(
        cx: Float, baseY: Float, cz: Float,
        botSx: Float, botSz: Float,
        topSx: Float, topSz: Float,
        height: Float,
        yawRad: Float,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.78f,
        aoTop: Float = 1.0f,
    ) {
        val fwdX = sin(yawRad); val fwdZ = cos(yawRad)
        val rightX = cos(yawRad); val rightZ = -sin(yawRad)
        fun wx(lx: Float, lz: Float): Float = cx + lx * rightX + lz * fwdX
        fun wz(lx: Float, lz: Float): Float = cz + lx * rightZ + lz * fwdZ

        val y0 = baseY; val y1 = baseY + height
        val bx = botSx * 0.5f; val bz = botSz * 0.5f
        val tx = topSx * 0.5f; val tz = topSz * 0.5f

        val b0x = wx(-bx, -bz); val b0z = wz(-bx, -bz)
        val b1x = wx(bx, -bz); val b1z = wz(bx, -bz)
        val b2x = wx(bx, bz); val b2z = wz(bx, bz)
        val b3x = wx(-bx, bz); val b3z = wz(-bx, bz)

        val t0x = wx(-tx, -tz); val t0z = wz(-tx, -tz)
        val t1x = wx(tx, -tz); val t1z = wz(tx, -tz)
        val t2x = wx(tx, tz); val t2z = wz(tx, tz)
        val t3x = wx(-tx, tz); val t3z = wz(-tx, tz)

        addQuad(b3x, y0, b3z, b2x, y0, b2z, t2x, y1, t2z, t3x, y1, t3z, r, g, b, aoBottom, aoTop)
        addQuad(b1x, y0, b1z, b0x, y0, b0z, t0x, y1, t0z, t1x, y1, t1z, r, g, b, aoBottom, aoTop)
        addQuad(b0x, y0, b0z, b3x, y0, b3z, t3x, y1, t3z, t0x, y1, t0z, r, g, b, aoBottom, aoTop)
        addQuad(b2x, y0, b2z, b1x, y0, b1z, t1x, y1, t1z, t2x, y1, t2z, r, g, b, aoBottom, aoTop)
        addQuad(t3x, y1, t3z, t2x, y1, t2z, t1x, y1, t1z, t0x, y1, t0z, r, g, b, aoTop, aoTop)
    }

    /**
     * Telhado duas águas rotacionado no plano XZ para casas, comércios e galpões brasileiros.
     */
    fun addRotatedGableRoof(
        cx: Float, baseY: Float, cz: Float,
        width: Float, depth: Float, ridgeHeight: Float,
        yawRad: Float,
        r: Float, g: Float, b: Float,
        ridgeAlongZ: Boolean = true,
    ) {
        val fwdX = sin(yawRad); val fwdZ = cos(yawRad)
        val rightX = cos(yawRad); val rightZ = -sin(yawRad)
        fun wx(lx: Float, lz: Float): Float = cx + lx * rightX + lz * fwdX
        fun wz(lx: Float, lz: Float): Float = cz + lx * rightZ + lz * fwdZ

        val hx = width * 0.5f; val hz = depth * 0.5f
        val y0 = baseY; val y1 = baseY + ridgeHeight
        val c00x = wx(-hx, -hz); val c00z = wz(-hx, -hz)
        val c10x = wx(hx, -hz); val c10z = wz(hx, -hz)
        val c11x = wx(hx, hz); val c11z = wz(hx, hz)
        val c01x = wx(-hx, hz); val c01z = wz(-hx, hz)

        if (ridgeAlongZ) {
            val r0x = wx(0f, -hz); val r0z = wz(0f, -hz)
            val r1x = wx(0f, hz); val r1z = wz(0f, hz)
            addQuad(c00x, y0, c00z, c01x, y0, c01z, r1x, y1, r1z, r0x, y1, r0z, r, g, b, 0.90f, 1.02f)
            addQuad(c11x, y0, c11z, c10x, y0, c10z, r0x, y1, r0z, r1x, y1, r1z, r, g, b, 0.90f, 1.02f)
            addTriangle(c01x, y0, c01z, c11x, y0, c11z, r1x, y1, r1z, r * 0.86f, g * 0.86f, b * 0.86f)
            addTriangle(c10x, y0, c10z, c00x, y0, c00z, r0x, y1, r0z, r * 0.86f, g * 0.86f, b * 0.86f)
        } else {
            val r0x = wx(-hx, 0f); val r0z = wz(-hx, 0f)
            val r1x = wx(hx, 0f); val r1z = wz(hx, 0f)
            addQuad(c01x, y0, c01z, c11x, y0, c11z, r1x, y1, r1z, r0x, y1, r0z, r, g, b, 0.90f, 1.02f)
            addQuad(c10x, y0, c10z, c00x, y0, c00z, r0x, y1, r0z, r1x, y1, r1z, r, g, b, 0.90f, 1.02f)
            addTriangle(c00x, y0, c00z, c01x, y0, c01z, r0x, y1, r0z, r * 0.86f, g * 0.86f, b * 0.86f)
            addTriangle(c11x, y0, c11z, c10x, y0, c10z, r1x, y1, r1z, r * 0.86f, g * 0.86f, b * 0.86f)
        }
    }

    /**
     * Caixa chanfrada High-Poly com bordas em 45° e normais face-locked (sem efeito almofada nas faces planas,
     * mas com brilho especular contínuo arredondado em todas as quinas e arestas).
     */
    fun addBeveledBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        bevel: Float,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.80f,
        aoTop: Float = 1.0f,
    ) {
        addRotatedBeveledBox(cx, cy, cz, sx, sy, sz, bevel, 0f, r, g, b, aoBottom, aoTop)
    }

    fun addRotatedBeveledBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        bevel: Float,
        yawRad: Float,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.80f,
        aoTop: Float = 1.0f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val bv = bevel.coerceAtMost(minOf(hx, hy, hz) * 0.42f)
        if (bv <= 0.002f) {
            if (yawRad == 0f) addBox(cx, cy, cz, sx, sy, sz, r, g, b)
            else addRotatedBox(cx, cy, cz, sx, sy, sz, yawRad, r, g, b)
            return
        }
        val ix = hx - bv
        val iy = hy - bv
        val iz = hz - bv

        val fwdX = sin(yawRad); val fwdZ = cos(yawRad)
        val rightX = cos(yawRad); val rightZ = -sin(yawRad)

        fun vtx(lx: Float, ly: Float, lz: Float, nx: Float, ny: Float, nz: Float, shade: Float) {
            val wx = cx + lx * rightX + lz * fwdX
            val wy = cy + ly
            val wz = cz + lx * rightZ + lz * fwdZ
            val wnx = nx * rightX + nz * fwdX
            val wnz = nx * rightZ + nz * fwdZ
            val tY = ((ly + hy) / sy.coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
            val ao = aoBottom + (aoTop - aoBottom) * tY
            val s = shade * ao
            pushVertex(wx, wy, wz, wnx, ny, wnz, r * s, g * s, b * s)
        }

        fun quadN(
            ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float,
            bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float,
            cx2: Float, cy2: Float, cz2: Float, ncx: Float, ncy: Float, ncz: Float,
            dx: Float, dy: Float, dz: Float, ndx: Float, ndy: Float, ndz: Float,
            shade: Float,
        ) {
            vtx(ax, ay, az, nax, nay, naz, shade)
            vtx(bx, by, bz, nbx, nby, nbz, shade)
            vtx(cx2, cy2, cz2, ncx, ncy, ncz, shade)
            vtx(ax, ay, az, nax, nay, naz, shade)
            vtx(cx2, cy2, cz2, ncx, ncy, ncz, shade)
            vtx(dx, dy, dz, ndx, ndy, ndz, shade)
        }

        fun triN(
            ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float,
            bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float,
            cx2: Float, cy2: Float, cz2: Float, ncx: Float, ncy: Float, ncz: Float,
            shade: Float,
        ) {
            vtx(ax, ay, az, nax, nay, naz, shade)
            vtx(bx, by, bz, nbx, nby, nbz, shade)
            vtx(cx2, cy2, cz2, ncx, ncy, ncz, shade)
        }

        // 6 faces planas internas com normais perpendiculares puras
        quadN(-ix, -iy, hz, 0f, 0f, 1f, ix, -iy, hz, 0f, 0f, 1f, ix, iy, hz, 0f, 0f, 1f, -ix, iy, hz, 0f, 0f, 1f, 0.98f)
        quadN(ix, -iy, -hz, 0f, 0f, -1f, -ix, -iy, -hz, 0f, 0f, -1f, -ix, iy, -hz, 0f, 0f, -1f, ix, iy, -hz, 0f, 0f, -1f, 0.90f)
        quadN(-hx, -iy, -iz, -1f, 0f, 0f, -hx, -iy, iz, -1f, 0f, 0f, -hx, iy, iz, -1f, 0f, 0f, -hx, iy, -iz, -1f, 0f, 0f, 0.93f)
        quadN(hx, -iy, iz, 1f, 0f, 0f, hx, -iy, -iz, 1f, 0f, 0f, hx, iy, -iz, 1f, 0f, 0f, hx, iy, iz, 1f, 0f, 0f, 0.93f)
        quadN(-ix, hy, iz, 0f, 1f, 0f, ix, hy, iz, 0f, 1f, 0f, ix, hy, -iz, 0f, 1f, 0f, -ix, hy, -iz, 0f, 1f, 0f, 1.00f)
        quadN(-ix, -hy, -iz, 0f, -1f, 0f, ix, -hy, -iz, 0f, -1f, 0f, ix, -hy, iz, 0f, -1f, 0f, -ix, -hy, iz, 0f, -1f, 0f, 0.78f)

        // 4 chanfros superiores
        quadN(-ix, iy, hz, 0f, 0f, 1f, ix, iy, hz, 0f, 0f, 1f, ix, hy, iz, 0f, 1f, 0f, -ix, hy, iz, 0f, 1f, 0f, 0.99f)
        quadN(ix, iy, -hz, 0f, 0f, -1f, -ix, iy, -hz, 0f, 0f, -1f, -ix, hy, -iz, 0f, 1f, 0f, ix, hy, -iz, 0f, 1f, 0f, 0.96f)
        quadN(-hx, iy, iz, -1f, 0f, 0f, -hx, iy, -iz, -1f, 0f, 0f, -ix, hy, -iz, 0f, 1f, 0f, -ix, hy, iz, 0f, 1f, 0f, 0.97f)
        quadN(hx, iy, -iz, 1f, 0f, 0f, hx, iy, iz, 1f, 0f, 0f, ix, hy, iz, 0f, 1f, 0f, ix, hy, -iz, 0f, 1f, 0f, 0.97f)

        // 4 chanfros inferiores
        quadN(-ix, -hy, iz, 0f, -1f, 0f, ix, -hy, iz, 0f, -1f, 0f, ix, -iy, hz, 0f, 0f, 1f, -ix, -iy, hz, 0f, 0f, 1f, 0.88f)
        quadN(ix, -hy, -iz, 0f, -1f, 0f, -ix, -hy, -iz, 0f, -1f, 0f, -ix, -iy, -hz, 0f, 0f, -1f, ix, -iy, -hz, 0f, 0f, -1f, 0.84f)
        quadN(-ix, -hy, -iz, 0f, -1f, 0f, -ix, -hy, iz, 0f, -1f, 0f, -hx, -iy, iz, -1f, 0f, 0f, -hx, -iy, -iz, -1f, 0f, 0f, 0.86f)
        quadN(ix, -hy, iz, 0f, -1f, 0f, ix, -hy, -iz, 0f, -1f, 0f, hx, -iy, -iz, 1f, 0f, 0f, hx, -iy, iz, 1f, 0f, 0f, 0.86f)

        // 4 chanfros verticais das quinas
        quadN(ix, -iy, hz, 0f, 0f, 1f, hx, -iy, iz, 1f, 0f, 0f, hx, iy, iz, 1f, 0f, 0f, ix, iy, hz, 0f, 0f, 1f, 0.96f)
        quadN(-hx, -iy, iz, -1f, 0f, 0f, -ix, -iy, hz, 0f, 0f, 1f, -ix, iy, hz, 0f, 0f, 1f, -hx, iy, iz, -1f, 0f, 0f, 0.96f)
        quadN(hx, -iy, -iz, 1f, 0f, 0f, ix, -iy, -hz, 0f, 0f, -1f, ix, iy, -hz, 0f, 0f, -1f, hx, iy, -iz, 1f, 0f, 0f, 0.92f)
        quadN(-ix, -iy, -hz, 0f, 0f, -1f, -hx, -iy, -iz, -1f, 0f, 0f, -hx, iy, -iz, -1f, 0f, 0f, -ix, iy, -hz, 0f, 0f, -1f, 0.92f)

        // 8 vértices triangulares chanfrados
        triN(ix, iy, hz, 0f, 0f, 1f, hx, iy, iz, 1f, 0f, 0f, ix, hy, iz, 0f, 1f, 0f, 0.98f)
        triN(-hx, iy, iz, -1f, 0f, 0f, -ix, iy, hz, 0f, 0f, 1f, -ix, hy, iz, 0f, 1f, 0f, 0.98f)
        triN(hx, iy, -iz, 1f, 0f, 0f, ix, iy, -hz, 0f, 0f, -1f, ix, hy, -iz, 0f, 1f, 0f, 0.95f)
        triN(-ix, iy, -hz, 0f, 0f, -1f, -hx, iy, -iz, -1f, 0f, 0f, -ix, hy, -iz, 0f, 1f, 0f, 0.95f)

        triN(hx, -iy, iz, 1f, 0f, 0f, ix, -iy, hz, 0f, 0f, 1f, ix, -hy, iz, 0f, -1f, 0f, 0.87f)
        triN(-ix, -iy, hz, 0f, 0f, 1f, -hx, -iy, iz, -1f, 0f, 0f, -ix, -hy, iz, 0f, -1f, 0f, 0.87f)
        triN(ix, -iy, -hz, 0f, 0f, -1f, hx, -iy, -iz, 1f, 0f, 0f, ix, -hy, -iz, 0f, -1f, 0f, 0.84f)
        triN(-hx, -iy, -iz, -1f, 0f, 0f, -ix, -iy, -hz, 0f, 0f, -1f, -ix, -hy, -iz, 0f, -1f, 0f, 0.84f)
    }

    /**
     * Segmento cilíndrico/cônico suave entre dois pontos 3D arbitrários (troncos curvos, galhos, escapamentos, braços hidráulicos).
     */
    fun addSmoothCylinderSegment(
        x0: Float, y0: Float, z0: Float, r0: Float,
        x1: Float, y1: Float, z1: Float, r1: Float,
        segments: Int,
        rCol: Float, gCol: Float, bCol: Float,
        shade0: Float = 0.84f, shade1: Float = 1.0f,
        capStart: Boolean = false, capEnd: Boolean = false,
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        val ax = dx / len; val ay = dy / len; val az = dz / len

        // Base ortonormal perpendicular ao eixo
        val refX = if (kotlin.math.abs(ay) < 0.88f) 0f else 1f
        val refY = if (kotlin.math.abs(ay) < 0.88f) 1f else 0f
        val refZ = 0f
        var ux = refY * az - refZ * ay
        var uy = refZ * ax - refX * az
        var uz = refX * ay - refY * ax
        val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-5f)
        ux /= uLen; uy /= uLen; uz /= uLen

        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux

        val twoPi = 2f * PI.toFloat()
        val slopeTilt = (r0 - r1) / len
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * twoPi
            val a1 = ((i + 1).toFloat() / segments) * twoPi
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val rx0 = ux * c0 + vx * s0; val ry0 = uy * c0 + vy * s0; val rz0 = uz * c0 + vz * s0
            val rx1 = ux * c1 + vx * s1; val ry1 = uy * c1 + vy * s1; val rz1 = uz * c1 + vz * s1

            var nx0 = rx0 + ax * slopeTilt; var ny0 = ry0 + ay * slopeTilt; var nz0 = rz0 + az * slopeTilt
            val n0L = sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0).coerceAtLeast(1e-5f)
            nx0 /= n0L; ny0 /= n0L; nz0 /= n0L

            var nx1 = rx1 + ax * slopeTilt; var ny1 = ry1 + ay * slopeTilt; var nz1 = rz1 + az * slopeTilt
            val n1L = sqrt(nx1 * nx1 + ny1 * ny1 + nz1 * nz1).coerceAtLeast(1e-5f)
            nx1 /= n1L; ny1 /= n1L; nz1 /= n1L

            val p00x = x0 + rx0 * r0; val p00y = y0 + ry0 * r0; val p00z = z0 + rz0 * r0
            val p10x = x0 + rx1 * r0; val p10y = y0 + ry1 * r0; val p10z = z0 + rz1 * r0
            val p01x = x1 + rx0 * r1; val p01y = y1 + ry0 * r1; val p01z = z1 + rz0 * r1
            val p11x = x1 + rx1 * r1; val p11y = y1 + ry1 * r1; val p11z = z1 + rz1 * r1

            val cr0 = rCol * shade0; val cg0 = gCol * shade0; val cb0 = bCol * shade0
            val cr1 = rCol * shade1; val cg1 = gCol * shade1; val cb1 = bCol * shade1

            pushVertex(p00x, p00y, p00z, nx0, ny0, nz0, cr0, cg0, cb0)
            pushVertex(p10x, p10y, p10z, nx1, ny1, nz1, cr0, cg0, cb0)
            pushVertex(p11x, p11y, p11z, nx1, ny1, nz1, cr1, cg1, cb1)

            pushVertex(p00x, p00y, p00z, nx0, ny0, nz0, cr0, cg0, cb0)
            pushVertex(p11x, p11y, p11z, nx1, ny1, nz1, cr1, cg1, cb1)
            pushVertex(p01x, p01y, p01z, nx0, ny0, nz0, cr1, cg1, cb1)

            if (capStart && r0 > 0.001f) {
                pushVertex(x0, y0, z0, -ax, -ay, -az, cr0, cg0, cb0)
                pushVertex(p10x, p10y, p10z, -ax, -ay, -az, cr0, cg0, cb0)
                pushVertex(p00x, p00y, p00z, -ax, -ay, -az, cr0, cg0, cb0)
            }
            if (capEnd && r1 > 0.001f) {
                pushVertex(x1, y1, z1, ax, ay, az, cr1, cg1, cb1)
                pushVertex(p01x, p01y, p01z, ax, ay, az, cr1, cg1, cb1)
                pushVertex(p11x, p11y, p11z, ax, ay, az, cr1, cg1, cb1)
            }
        }
    }

    /**
     * Superfície revolucionada (torno/lathe) ao longo do eixo Z com normais suaves calculadas do perfil.
     * Ideal para tanques cilíndricos com calotas abauladas, reservatórios de ar e faróis redondos.
     */
    fun addLatheZ(
        centerY: Float,
        pointsZ: FloatArray,
        pointsRx: FloatArray,
        pointsRy: FloatArray,
        segments: Int,
        rCol: Float, gCol: Float, bCol: Float,
        shades: FloatArray? = null,
    ) {
        val ringCount = pointsZ.size
        if (ringCount < 2) return
        val twoPi = 2f * PI.toFloat()

        // Tangentes no plano (radius, z) para normais suaves em cada anel
        val nzProfile = FloatArray(ringCount)
        val nrProfile = FloatArray(ringCount)
        for (k in 0 until ringCount) {
            val prev = (k - 1).coerceAtLeast(0)
            val next = (k + 1).coerceAtMost(ringCount - 1)
            val dz = pointsZ[next] - pointsZ[prev]
            val dr = ((pointsRx[next] + pointsRy[next]) - (pointsRx[prev] + pointsRy[prev])) * 0.5f
            val len = hypot(dz, dr).coerceAtLeast(1e-5f)
            // Normal perpendicular à tangente (dr, dz) apontando para fora
            nrProfile[k] = dz / len
            nzProfile[k] = -dr / len
        }

        for (k in 0 until ringCount - 1) {
            val z0 = pointsZ[k]; val z1 = pointsZ[k + 1]
            val rx0 = pointsRx[k]; val ry0 = pointsRy[k]
            val rx1 = pointsRx[k + 1]; val ry1 = pointsRy[k + 1]
            val s0 = shades?.get(k) ?: 1f
            val s1 = shades?.get(k + 1) ?: 1f

            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi
                val c0 = cos(a0); val si0 = sin(a0)
                val c1 = cos(a1); val si1 = sin(a1)

                fun pushRingVert(rx: Float, ry: Float, z: Float, nr: Float, nz: Float, c: Float, s: Float, shade: Float) {
                    var nx = c * nr; var ny = s * nr; var nzz = nz
                    val nl = sqrt(nx * nx + ny * ny + nzz * nzz).coerceAtLeast(1e-5f)
                    nx /= nl; ny /= nl; nzz /= nl
                    pushVertex(c * rx, centerY + s * ry, z, nx, ny, nzz, rCol * shade, gCol * shade, bCol * shade)
                }

                if (rx0 > 0.001f || ry0 > 0.001f) {
                    pushRingVert(rx0, ry0, z0, nrProfile[k], nzProfile[k], c0, si0, s0)
                    pushRingVert(rx0, ry0, z0, nrProfile[k], nzProfile[k], c1, si1, s0)
                    pushRingVert(rx1, ry1, z1, nrProfile[k + 1], nzProfile[k + 1], c1, si1, s1)
                }
                if (rx1 > 0.001f || ry1 > 0.001f) {
                    pushRingVert(rx0, ry0, z0, nrProfile[k], nzProfile[k], c0, si0, s0)
                    pushRingVert(rx1, ry1, z1, nrProfile[k + 1], nzProfile[k + 1], c1, si1, s1)
                    pushRingVert(rx1, ry1, z1, nrProfile[k + 1], nzProfile[k + 1], c0, si0, s1)
                }
            }
        }
    }

    /**
     * Superfície revolucionada (torno/lathe) ao longo do eixo X com normais suaves (pneus e rodas High-Poly).
     */
    fun addLatheX(
        offsetX: Float,
        pointsX: FloatArray,
        pointsRadius: FloatArray,
        segments: Int,
        rCol: Float, gCol: Float, bCol: Float,
        shades: FloatArray? = null,
    ) {
        val ringCount = pointsX.size
        if (ringCount < 2) return
        val twoPi = 2f * PI.toFloat()

        val nxProfile = FloatArray(ringCount)
        val nrProfile = FloatArray(ringCount)
        for (k in 0 until ringCount) {
            val prev = (k - 1).coerceAtLeast(0)
            val next = (k + 1).coerceAtMost(ringCount - 1)
            val dx = pointsX[next] - pointsX[prev]
            val dr = pointsRadius[next] - pointsRadius[prev]
            val len = hypot(dx, dr).coerceAtLeast(1e-5f)
            nrProfile[k] = dx / len
            nxProfile[k] = -dr / len
        }

        for (k in 0 until ringCount - 1) {
            val x0 = offsetX + pointsX[k]; val x1 = offsetX + pointsX[k + 1]
            val r0 = pointsRadius[k]; val r1 = pointsRadius[k + 1]
            val s0 = shades?.get(k) ?: 1f
            val s1 = shades?.get(k + 1) ?: 1f

            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi
                val c0 = cos(a0); val si0 = sin(a0)
                val c1 = cos(a1); val si1 = sin(a1)

                fun pushRingVert(x: Float, rad: Float, nxP: Float, nrP: Float, c: Float, s: Float, shade: Float) {
                    var nx = nxP; var ny = c * nrP; var nz = s * nrP
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    nx /= nl; ny /= nl; nz /= nl
                    pushVertex(x, c * rad, s * rad, nx, ny, nz, rCol * shade, gCol * shade, bCol * shade)
                }

                if (r0 > 0.001f) {
                    pushRingVert(x0, r0, nxProfile[k], nrProfile[k], c0, si0, s0)
                    pushRingVert(x0, r0, nxProfile[k], nrProfile[k], c1, si1, s0)
                    pushRingVert(x1, r1, nxProfile[k + 1], nrProfile[k + 1], c1, si1, s1)
                }
                if (r1 > 0.001f) {
                    pushRingVert(x0, r0, nxProfile[k], nrProfile[k], c0, si0, s0)
                    pushRingVert(x1, r1, nxProfile[k + 1], nrProfile[k + 1], c1, si1, s1)
                    pushRingVert(x1, r1, nxProfile[k + 1], nrProfile[k + 1], c0, si0, s1)
                }
            }
        }
    }

    /**
     * Lona/teto arqueado suave com malha subdividida e normais interpoladas.
     */
    fun addSmoothArchedRoof(
        cx: Float, baseY: Float, cz: Float,
        width: Float, length: Float, archHeight: Float,
        stepsX: Int, stepsZ: Int,
        r: Float, g: Float, b: Float,
        aoEdge: Float = 0.84f, aoTop: Float = 1.04f,
    ) {
        val hw = width * 0.5f
        val hl = length * 0.5f
        val cols = stepsX + 1
        val rows = stepsZ + 1
        val px = FloatArray(cols)
        val py = FloatArray(cols)
        val nx = FloatArray(cols)
        val ny = FloatArray(cols)
        val shade = FloatArray(cols)

        for (ix in 0..stepsX) {
            val u = (ix.toFloat() / stepsX) * 2f - 1f // -1..+1
            val arch = (1f - u * u).coerceAtLeast(0f)
            px[ix] = cx + u * hw
            py[ix] = baseY + arch * archHeight
            // Derivada dy/dx = (-2u / hw) * archHeight -> normal (-dy/dx, 1)
            val slope = (-2f * u * archHeight) / hw.coerceAtLeast(0.01f)
            val len = hypot(slope, 1f)
            nx[ix] = -slope / len
            ny[ix] = 1f / len
            shade[ix] = aoEdge + (aoTop - aoEdge) * arch
        }

        for (iz in 0 until rows - 1) {
            val z0 = cz - hl + (iz.toFloat() / stepsZ) * length
            val z1 = cz - hl + ((iz + 1).toFloat() / stepsZ) * length
            for (ix in 0 until stepsX) {
                val r0 = r * shade[ix]; val g0 = g * shade[ix]; val b0 = b * shade[ix]
                val r1 = r * shade[ix + 1]; val g1 = g * shade[ix + 1]; val b1 = b * shade[ix + 1]
                pushVertex(px[ix], py[ix], z0, nx[ix], ny[ix], 0f, r0, g0, b0)
                pushVertex(px[ix + 1], py[ix + 1], z0, nx[ix + 1], ny[ix + 1], 0f, r1, g1, b1)
                pushVertex(px[ix + 1], py[ix + 1], z1, nx[ix + 1], ny[ix + 1], 0f, r1, g1, b1)

                pushVertex(px[ix], py[ix], z0, nx[ix], ny[ix], 0f, r0, g0, b0)
                pushVertex(px[ix + 1], py[ix + 1], z1, nx[ix + 1], ny[ix + 1], 0f, r1, g1, b1)
                pushVertex(px[ix], py[ix], z1, nx[ix], ny[ix], 0f, r0, g0, b0)
            }
        }
        // Fechamento frontal e traseiro em leque
        for (ix in 0 until stepsX) {
            val xMid = cx
            pushVertex(xMid, baseY, cz + hl, 0f, 0f, 1f, r * aoEdge, g * aoEdge, b * aoEdge)
            pushVertex(px[ix], py[ix], cz + hl, 0f, 0f, 1f, r * shade[ix], g * shade[ix], b * shade[ix])
            pushVertex(px[ix + 1], py[ix + 1], cz + hl, 0f, 0f, 1f, r * shade[ix + 1], g * shade[ix + 1], b * shade[ix + 1])

            pushVertex(xMid, baseY, cz - hl, 0f, 0f, -1f, r * aoEdge, g * aoEdge, b * aoEdge)
            pushVertex(px[ix + 1], py[ix + 1], cz - hl, 0f, 0f, -1f, r * shade[ix + 1], g * shade[ix + 1], b * shade[ix + 1])
            pushVertex(px[ix], py[ix], cz - hl, 0f, 0f, -1f, r * shade[ix], g * shade[ix], b * shade[ix])
        }
    }

    /**
     * Volume orgânico High-Poly com normais interpoladas suaves por vértice (copas densas de árvores e rochas naturais).
     */
    fun addSmoothOrganicCluster(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rings: Int, slices: Int,
        seed: Int, jitter: Float,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.72f,
    ) {
        val twoPi = 2f * PI.toFloat()
        val pi = PI.toFloat()
        val px = FloatArray((rings + 1) * slices)
        val py = FloatArray((rings + 1) * slices)
        val pz = FloatArray((rings + 1) * slices)
        val nx = FloatArray((rings + 1) * slices)
        val ny = FloatArray((rings + 1) * slices)
        val nz = FloatArray((rings + 1) * slices)
        val shade = FloatArray((rings + 1) * slices)

        val invRx2 = 1f / (rx * rx).coerceAtLeast(1e-4f)
        val invRy2 = 1f / (ry * ry).coerceAtLeast(1e-4f)
        val invRz2 = 1f / (rz * rz).coerceAtLeast(1e-4f)

        for (ir in 0..rings) {
            val v = ir.toFloat() / rings
            val phi = -pi * 0.5f + v * pi
            val cosPhi = cos(phi)
            val sinPhi = sin(phi)
            for (isL in 0 until slices) {
                val idx = ir * slices + isL
                val a = (isL.toFloat() / slices) * twoPi
                // Perturbação coerente entre anéis adjacentes para silhueta orgânica sem quinas abruptas
                val wave = sin(a * 3f + seed * 0.71f) * cos(phi * 2f + seed * 0.37f) * 0.55f +
                    cos(a * 5f - seed * 1.13f) * 0.45f
                val rnd = if (ir == 0 || ir == rings) 0f else wave * jitter
                val scale = 1f + rnd
                val vx = cos(a) * cosPhi * rx * scale
                val vy = sinPhi * ry * (1f + rnd * 0.65f)
                val vz = sin(a) * cosPhi * rz * scale
                px[idx] = cx + vx
                py[idx] = cy + vy
                pz[idx] = cz + vz

                var gnx = vx * invRx2
                var gny = vy * invRy2
                var gnz = vz * invRz2
                val nLen = sqrt(gnx * gnx + gny * gny + gnz * gnz).coerceAtLeast(1e-5f)
                gnx /= nLen; gny /= nLen; gnz /= nLen
                nx[idx] = gnx; ny[idx] = gny; nz[idx] = gnz
                shade[idx] = aoBottom + (1f - aoBottom) * v
            }
        }

        fun pushIdx(idx: Int) {
            val s = shade[idx]
            pushVertex(px[idx], py[idx], pz[idx], nx[idx], ny[idx], nz[idx], r * s, g * s, b * s)
        }

        for (ir in 0 until rings) {
            for (isL in 0 until slices) {
                val nextL = (isL + 1) % slices
                val i00 = ir * slices + isL
                val i10 = ir * slices + nextL
                val i01 = (ir + 1) * slices + isL
                val i11 = (ir + 1) * slices + nextL
                if (ir > 0) {
                    pushIdx(i00); pushIdx(i10); pushIdx(i11)
                }
                if (ir < rings - 1) {
                    pushIdx(i00); pushIdx(i11); pushIdx(i01)
                }
            }
        }
    }


    fun addCone(
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float,
    ) {
        val tipY = baseY + height
        val twoPi = 2f * PI.toFloat()
        val slopeY = radius / hypot(radius, height).coerceAtLeast(1e-4f)
        val slopeR = height / hypot(radius, height).coerceAtLeast(1e-4f)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * twoPi
            val a1 = ((i + 1).toFloat() / segments) * twoPi
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val cm = cos((a0 + a1) * 0.5f); val sm = sin((a0 + a1) * 0.5f)
            pushVertex(cx + c0 * radius, baseY, cz + s0 * radius, c0 * slopeR, slopeY, s0 * slopeR, r * 0.88f, g * 0.88f, b * 0.88f)
            pushVertex(cx + c1 * radius, baseY, cz + s1 * radius, c1 * slopeR, slopeY, s1 * slopeR, r * 0.88f, g * 0.88f, b * 0.88f)
            pushVertex(cx, tipY, cz, cm * slopeR, slopeY, sm * slopeR, r * 1.04f, g * 1.04f, b * 1.04f)
        }
    }

    fun buildRaw(): RawMeshData = RawMeshData(data.copyOf(floatPos), count)

    fun build(): MeshBuffer = MeshBuffer(data, count)
}

object MeshPrimitives {

    fun createUnitBox(r: Float = 1f, g: Float = 1f, b: Float = 1f): MeshBuffer {
        val mb = MeshBuilder(36)
        mb.addBox(0f, 0f, 0f, 1f, 1f, 1f, r, g, b)
        return mb.build()
    }

    fun createBeveledUnitBox(bevel: Float = 0.08f, r: Float = 1f, g: Float = 1f, b: Float = 1f): MeshBuffer {
        val mb = MeshBuilder(180)
        mb.addBeveledBox(0f, 0f, 0f, 1f, 1f, 1f, bevel, r, g, b, aoBottom = 0.88f, aoTop = 1.0f)
        return mb.build()
    }

    /**
     * Esfera unitária suave High-Poly (diâmetro 1.0) para partículas volumétricas, faróis, tanques e domos.
     */
    fun createUnitSphere(rings: Int = 12, slices: Int = 20, r: Float = 1f, g: Float = 1f, b: Float = 1f): MeshBuffer {
        val mb = MeshBuilder(rings * slices * 6)
        mb.addSmoothOrganicCluster(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, rings, slices, seed = 1, jitter = 0f, r = r, g = g, b = b, aoBottom = 0.90f)
        return mb.build()
    }

    /**
     * Malha radial UV [0..1] para sombras direcionais projetadas no solo (surfaceMode = 7).
     */
    fun createShadowPatchMesh(segments: Int = 32): MeshBuffer {
        val mb = MeshBuilder(segments * 3)
        val twoPi = 2f * PI.toFloat()
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * twoPi
            val a1 = ((i + 1).toFloat() / segments) * twoPi
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            mb.pushVertex(0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 1f, 0.5f, 0.5f)
            mb.pushVertex(c1 * 0.5f, 0f, s1 * 0.5f, 0f, 1f, 0f, 1f, 1f, 1f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
            mb.pushVertex(c0 * 0.5f, 0f, s0 * 0.5f, 0f, 1f, 0f, 1f, 1f, 1f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
        }
        return mb.build()
    }

    fun createTexturedQuad(flipHorizontal: Boolean = true): MeshBuffer {
        val mb = MeshBuilder(6)
        val u0 = if (flipHorizontal) 1f else 0f
        val u1 = if (flipHorizontal) 0f else 1f
        mb.pushVertex(-0.5f, -0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u0, 0f)
        mb.pushVertex(0.5f, -0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u1, 0f)
        mb.pushVertex(0.5f, 0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u1, 1f)

        mb.pushVertex(-0.5f, -0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u0, 0f)
        mb.pushVertex(0.5f, 0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u1, 1f)
        mb.pushVertex(-0.5f, 0.5f, 0f, 0f, 0f, -1f, 1f, 1f, 1f, u0, 1f)
        return mb.build()
    }

    fun createUnitCylinder(segments: Int = 28, axis: Char = 'Y'): MeshBuffer {
        val mb = MeshBuilder(segments * 12)
        val r = 0.5f
        val h = 0.5f
        val twoPi = 2f * PI.toFloat()

        fun emit(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, shade: Float) {
            when (axis) {
                'X' -> mb.pushVertex(py, px, pz, ny, nx, nz, shade, shade, shade)
                'Z' -> mb.pushVertex(px, pz, py, nx, nz, ny, shade, shade, shade)
                else -> mb.pushVertex(px, py, pz, nx, ny, nz, shade, shade, shade)
            }
        }

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * twoPi
            val a1 = ((i + 1).toFloat() / segments) * twoPi
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            emit(c0 * r, -h, s0 * r, c0, 0f, s0, 0.94f)
            emit(c1 * r, -h, s1 * r, c1, 0f, s1, 0.94f)
            emit(c1 * r, h, s1 * r, c1, 0f, s1, 1.00f)

            emit(c0 * r, -h, s0 * r, c0, 0f, s0, 0.94f)
            emit(c1 * r, h, s1 * r, c1, 0f, s1, 1.00f)
            emit(c0 * r, h, s0 * r, c0, 0f, s0, 1.00f)

            emit(0f, h, 0f, 0f, 1f, 0f, 1.00f)
            emit(c0 * r, h, s0 * r, 0f, 1f, 0f, 0.96f)
            emit(c1 * r, h, s1 * r, 0f, 1f, 0f, 0.96f)

            emit(0f, -h, 0f, 0f, -1f, 0f, 0.86f)
            emit(c1 * r, -h, s1 * r, 0f, -1f, 0f, 0.84f)
            emit(c0 * r, -h, s0 * r, 0f, -1f, 0f, 0.84f)
        }
        return mb.build()
    }

    /**
     * Volante High-Poly com aro toroidal cilíndrico suave (tubo em 12 segmentos x 32 passos),
     * miolo anatômico chanfrado e raios com acabamento metálico.
     */
    fun createSteeringWheelMesh(segments: Int = 32): MeshBuffer {
        val tubeSegs = 12
        val mb = MeshBuilder(segments * tubeSegs * 6 + 320)
        val majorR = 0.455f
        val minorR = 0.044f
        val twoPi = 2f * PI.toFloat()

        for (i in 0 until segments) {
            val u0 = (i.toFloat() / segments) * twoPi
            val u1 = ((i + 1).toFloat() / segments) * twoPi
            val cu0 = cos(u0); val su0 = sin(u0)
            val cu1 = cos(u1); val su1 = sin(u1)

            for (j in 0 until tubeSegs) {
                val v0 = (j.toFloat() / tubeSegs) * twoPi
                val v1 = ((j + 1).toFloat() / tubeSegs) * twoPi
                val cv0 = cos(v0); val sv0 = sin(v0)
                val cv1 = cos(v1); val sv1 = sin(v1)

                fun pushTorusVert(cu: Float, su: Float, cv: Float, sv: Float) {
                    val rad = majorR + cv * minorR
                    val px = cu * rad
                    val py = su * rad
                    val pz = sv * minorR
                    val nx = cu * cv
                    val ny = su * cv
                    val nz = sv
                    val stitchTone = if (sv < 0f) 0.16f else 0.11f
                    mb.pushVertex(px, py, pz, nx, ny, nz, stitchTone, stitchTone + 0.01f, stitchTone + 0.03f)
                }

                pushTorusVert(cu0, su0, cv0, sv0)
                pushTorusVert(cu1, su1, cv0, sv0)
                pushTorusVert(cu1, su1, cv1, sv1)

                pushTorusVert(cu0, su0, cv0, sv0)
                pushTorusVert(cu1, su1, cv1, sv1)
                pushTorusVert(cu0, su0, cv1, sv1)
            }
        }
        // Miolo central chanfrado, buzina em relevo e 3 raios ergonômicos
        mb.addBeveledBox(0f, -0.02f, 0f, 0.25f, 0.22f, 0.095f, 0.025f, 0.17f, 0.19f, 0.22f)
        mb.addBox(0f, 0.01f, -0.048f, 0.085f, 0.052f, 0.016f, 0.84f, 0.88f, 0.92f)
        mb.addSmoothCylinderSegment(0f, -0.10f, 0f, 0.042f, 0f, -0.45f, 0f, 0.032f, 10, 0.48f, 0.50f, 0.55f)
        mb.addSmoothCylinderSegment(-0.10f, -0.02f, 0f, 0.038f, -0.44f, -0.02f, 0f, 0.030f, 10, 0.48f, 0.50f, 0.55f)
        mb.addSmoothCylinderSegment(0.10f, -0.02f, 0f, 0.038f, 0.44f, -0.02f, 0f, 0.030f, 10, 0.48f, 0.50f, 0.55f)
        return mb.build()
    }

    fun createSkyDome(
        zenithR: Float, zenithG: Float, zenithB: Float,
        horizonR: Float, horizonG: Float, horizonB: Float,
    ): MeshBuffer {
        val rings = 18
        val slices = 40
        val mb = MeshBuilder(rings * slices * 6)
        val twoPi = 2f * PI.toFloat()

        for (r in 0 until rings) {
            val t0 = r.toFloat() / rings
            val t1 = (r + 1).toFloat() / rings
            val phi0 = (t0 - 0.12f) * (PI.toFloat() * 0.56f)
            val phi1 = (t1 - 0.12f) * (PI.toFloat() * 0.56f)

            val y0 = sin(phi0); val rad0 = cos(phi0)
            val y1 = sin(phi1); val rad1 = cos(phi1)

            val mix0 = t0.coerceIn(0f, 1f)
            val mix1 = t1.coerceIn(0f, 1f)
            val cr0 = horizonR + (zenithR - horizonR) * mix0
            val cg0 = horizonG + (zenithG - horizonG) * mix0
            val cb0 = horizonB + (zenithB - horizonB) * mix0
            val cr1 = horizonR + (zenithR - horizonR) * mix1
            val cg1 = horizonG + (zenithG - horizonG) * mix1
            val cb1 = horizonB + (zenithB - horizonB) * mix1

            for (s in 0 until slices) {
                val a0 = (s.toFloat() / slices) * twoPi
                val a1 = ((s + 1).toFloat() / slices) * twoPi
                val x00 = cos(a0) * rad0; val z00 = sin(a0) * rad0
                val x10 = cos(a1) * rad0; val z10 = sin(a1) * rad0
                val x01 = cos(a0) * rad1; val z01 = sin(a0) * rad1
                val x11 = cos(a1) * rad1; val z11 = sin(a1) * rad1

                mb.pushVertex(x00, y0, z00, 0f, 1f, 0f, cr0, cg0, cb0)
                mb.pushVertex(x01, y1, z01, 0f, 1f, 0f, cr1, cg1, cb1)
                mb.pushVertex(x11, y1, z11, 0f, 1f, 0f, cr1, cg1, cb1)

                mb.pushVertex(x00, y0, z00, 0f, 1f, 0f, cr0, cg0, cb0)
                mb.pushVertex(x11, y1, z11, 0f, 1f, 0f, cr1, cg1, cb1)
                mb.pushVertex(x10, y0, z10, 0f, 1f, 0f, cr0, cg0, cb0)
            }
        }
        return mb.build()
    }

    /**
     * Gera malha High-Poly contínua do terreno em thread secundária com normais interpoladas suaves.
     */
    fun createGroundPatchRaw(
        centerX: Float,
        centerZ: Float,
        halfSpan: Float,
        steps: Int,
        heightSampler: (Float, Float) -> Float,
        colorSampler: (Float, Float) -> FloatArray,
    ): RawMeshData {
        val cols = steps + 1
        val total = cols * cols
        val heights = FloatArray(total)
        val normalsX = FloatArray(total)
        val normalsY = FloatArray(total)
        val normalsZ = FloatArray(total)
        val colorsR = FloatArray(total)
        val colorsG = FloatArray(total)
        val colorsB = FloatArray(total)

        val stepSize = (halfSpan * 2f) / steps
        for (iz in 0..steps) {
            val z = centerZ - halfSpan + iz * stepSize
            for (ix in 0..steps) {
                val x = centerX - halfSpan + ix * stepSize
                val idx = iz * cols + ix
                heights[idx] = heightSampler(x, z)
                val col = colorSampler(x, z)
                colorsR[idx] = col[0]
                colorsG[idx] = col[1]
                colorsB[idx] = col[2]
            }
        }

        val invTwoStep = 1f / (stepSize * 2f)
        for (iz in 0..steps) {
            val zPrev = (iz - 1).coerceAtLeast(0)
            val zNext = (iz + 1).coerceAtMost(steps)
            for (ix in 0..steps) {
                val idx = iz * cols + ix
                val hL = heights[iz * cols + (ix - 1).coerceAtLeast(0)]
                val hR = heights[iz * cols + (ix + 1).coerceAtMost(steps)]
                val hD = heights[zPrev * cols + ix]
                val hU = heights[zNext * cols + ix]
                val dx = (hL - hR) * invTwoStep
                val dz = (hD - hU) * invTwoStep
                val len = sqrt(dx * dx + 1f + dz * dz)
                normalsX[idx] = dx / len
                normalsY[idx] = 1f / len
                normalsZ[idx] = dz / len
            }
        }

        val mb = MeshBuilder(steps * steps * 6)
        for (iz in 0 until steps) {
            val z0 = centerZ - halfSpan + iz * stepSize
            val z1 = z0 + stepSize
            for (ix in 0 until steps) {
                val x0 = centerX - halfSpan + ix * stepSize
                val x1 = x0 + stepSize
                val i00 = iz * cols + ix
                val i10 = i00 + 1
                val i01 = i00 + cols
                val i11 = i01 + 1

                fun push(x: Float, z: Float, idx: Int) {
                    mb.pushVertex(
                        x, heights[idx], z,
                        normalsX[idx], normalsY[idx], normalsZ[idx],
                        colorsR[idx], colorsG[idx], colorsB[idx],
                    )
                }
                if (((ix + iz) and 1) == 0) {
                    push(x0, z0, i00); push(x0, z1, i01); push(x1, z1, i11)
                    push(x0, z0, i00); push(x1, z1, i11); push(x1, z0, i10)
                } else {
                    push(x0, z0, i00); push(x0, z1, i01); push(x1, z0, i10)
                    push(x1, z0, i10); push(x0, z1, i01); push(x1, z1, i11)
                }
            }
        }
        return mb.buildRaw()
    }
}
