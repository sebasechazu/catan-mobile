package ovejasyladrillos.app.tablero

import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndexBuffer
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager.PrimitiveType
import com.google.android.filament.VertexBuffer
import com.google.android.filament.VertexBuffer.AttributeType
import com.google.android.filament.VertexBuffer.VertexAttribute
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.geometries.Geometry
import io.github.sceneview.math.normalToTangent
import io.github.sceneview.node.RenderableNode
import io.github.sceneview.safeDestroyIndexBuffer
import io.github.sceneview.safeDestroyVertexBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer

/**
 * Una malla con todo calculado, que solo falta mandar a la placa. Se arma en cualquier hilo: el camino
 * de SceneView hace estas cuentas en el de la pantalla, y con un tablero entero la congelaba.
 */
class ReadyMesh(vertices: List<Geometry.Vertex>, indices: List<Int>) {
    private val vertexCount = vertices.size
    private val indexCount = indices.size
    private val positions = floats(vertexCount * 3)
    private val tangents = floats(vertexCount * 4)
    private val uvs = floats(vertexCount * 2)
    private val triangles: IntBuffer = bytes(indexCount).asIntBuffer()
    private val box: Box

    init {
        var low = Float3(Float.MAX_VALUE)
        var high = Float3(-Float.MAX_VALUE)
        // Los vértices de una misma cara comparten la normal, y pasarla a tangente es lo que más cuesta.
        var normal: Float3? = null
        val tangent = FloatArray(4)
        for (vertex in vertices) {
            val p = vertex.position
            positions.put(p.x).put(p.y).put(p.z)
            low = Float3(minOf(low.x, p.x), minOf(low.y, p.y), minOf(low.z, p.z))
            high = Float3(maxOf(high.x, p.x), maxOf(high.y, p.y), maxOf(high.z, p.z))
            val n = checkNotNull(vertex.normal)
            if (n != normal) {
                val q = normalToTangent(n)
                tangent[0] = q.x; tangent[1] = q.y; tangent[2] = q.z; tangent[3] = q.w
                normal = n
            }
            tangents.put(tangent)
            val uv = checkNotNull(vertex.uvCoordinate)
            uvs.put(uv.x).put(uv.y)
        }
        for (i in indices) triangles.put(i)
        listOf(positions, tangents, uvs, triangles).forEach { it.rewind() }
        val center = (low + high) * 0.5f
        val half = (high - low) * 0.5f
        box = Box(center.x, center.y, center.z, half.x, half.y, half.z)
    }

    /** Se llama desde el hilo de la pantalla, que es el del motor. El nodo se queda con [material]. */
    fun upload(engine: Engine, material: MaterialInstance): MeshNode {
        val vertexBuffer = VertexBuffer.Builder()
            .bufferCount(3)
            .vertexCount(vertexCount)
            .attribute(VertexAttribute.POSITION, 0, AttributeType.FLOAT3)
            .attribute(VertexAttribute.TANGENTS, 1, AttributeType.FLOAT4)
            .normalized(VertexAttribute.TANGENTS)
            .attribute(VertexAttribute.UV0, 2, AttributeType.FLOAT2)
            .build(engine)
        listOf(positions, tangents, uvs).forEachIndexed { i, data -> vertexBuffer.setBufferAt(engine, i, data) }
        val indexBuffer = IndexBuffer.Builder()
            .indexCount(indexCount)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        indexBuffer.setBuffer(engine, triangles)
        return MeshNode(engine, vertexBuffer, indexBuffer, box, material)
    }

    private companion object {
        fun bytes(count: Int): ByteBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        fun floats(count: Int): FloatBuffer = bytes(count).asFloatBuffer()
    }
}

/** Una malla ya en la placa. Al destruirla libera también sus datos y su material. */
class MeshNode(
    engine: Engine,
    private val vertexBuffer: VertexBuffer,
    private val indexBuffer: IndexBuffer,
    box: Box,
    material: MaterialInstance,
) : RenderableNode(
    engine,
    EntityManager.get().create(),
    1,
    box,
    listOf(material),
    true,
    { geometry(0, PrimitiveType.TRIANGLES, vertexBuffer, indexBuffer) },
) {
    override fun destroy() {
        if (isDestroyed) return
        super.destroy()
        engine.safeDestroyVertexBuffer(vertexBuffer)
        engine.safeDestroyIndexBuffer(indexBuffer)
    }
}
