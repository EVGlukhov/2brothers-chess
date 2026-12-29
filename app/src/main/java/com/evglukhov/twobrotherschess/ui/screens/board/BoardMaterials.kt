package com.evglukhov.twobrotherschess.ui.screens.board

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.android.TextureHelper
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberMaterialLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.IOException
import org.json.JSONException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal const val CHESS_MODEL_ASSET = "models/chess_start_position.glb"
private const val JSON_LENGTH_OFFSET = 12
private const val JSON_START = 20
private const val CHUNK_HEADER = 8

// Linear RGB and gloss values are the material palette.
@Suppress("MagicNumber")
private enum class Finish(val source: String, val tint: FloatArray, val gloss: Float) {
    White("white_glb", floatArrayOf(.94f, .57f, .30f), .64f),
    Black("black_glb", floatArrayOf(.039f, .030f, .026f), .32f),
    Gold("MAT_Polished_Gold", floatArrayOf(1f, .65f, .16f), 1f),
    Frame("MAT_Frame_Walnut", floatArrayOf(.42f, .31f, .27f), .10f),
    Walnut("MAT_Dark_Walnut_glb", floatArrayOf(.65f, .60f, .56f), .09f),
    Maple("MAT_Maple_Light_glb", floatArrayOf(.76f, .58f, .52f), .14f)
}

// Read the original embedded PNGs off the render thread. gltfio does not expose
// the source samplers when replacing a material on an existing renderable.
private fun readGrain(assets: AssetManager): Map<String, Bitmap> {
    val bytes = assets.open(CHESS_MODEL_ASSET).use { it.readBytes() }
    val length = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(JSON_LENGTH_OFFSET)
    val glb = JSONObject(String(bytes, JSON_START, length, Charsets.UTF_8))
    val binaryStart = JSON_START + length + CHUNK_HEADER
    val materials = glb.getJSONArray("materials")
    return buildMap {
        for (i in 0 until materials.length()) {
            val material = materials.getJSONObject(i)
            val texture = material.getJSONObject("pbrMetallicRoughness")
                .optJSONObject("baseColorTexture") ?: continue
            val source = glb.getJSONArray("textures").getJSONObject(texture.getInt("index")).getInt("source")
            val image = glb.getJSONArray("images").getJSONObject(source)
            val view = glb.getJSONArray("bufferViews").getJSONObject(image.getInt("bufferView"))
            val offset = binaryStart + view.optInt("byteOffset")
            val grain = checkNotNull(BitmapFactory.decodeByteArray(bytes, offset, view.getInt("byteLength")))
            put(material.getString("name"), grain)
        }
    }
}

internal class BoardMaterials(private val engine: Engine) {
    private val textures = mutableMapOf<String, Texture>()
    private val instances = mutableMapOf<String, MaterialInstance>()

    fun prepare(loader: MaterialLoader, grain: Map<String, Bitmap>) {
        val solid = loader.createMaterial("materials/studio.filamat")
        val wood = loader.createMaterial("materials/wood.filamat")
        val sampler = TextureSampler(
            TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
            TextureSampler.MagFilter.LINEAR,
            TextureSampler.WrapMode.REPEAT
        )
        for (finish in Finish.entries) {
            val bitmap = grain[finish.source]
            val instance = loader.createInstance(if (bitmap == null) solid else wood)
            val (red, green, blue) = finish.tint
            instance.setParameter("tint", red, green, blue)
            instance.setParameter("gloss", finish.gloss)
            if (bitmap != null) {
                val texture = textures.getOrPut(finish.source) { upload(bitmap) }
                instance.setParameter("grain", texture, sampler)
            }
            instances[finish.source] = instance
        }
    }

    private fun upload(bitmap: Bitmap): Texture {
        val texture = Texture.Builder()
            .width(bitmap.width).height(bitmap.height)
            .levels(Int.SIZE_BITS - maxOf(bitmap.width, bitmap.height).countLeadingZeroBits())
            .usage(Texture.Usage.DEFAULT or Texture.Usage.GEN_MIPMAPPABLE)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.SRGB8_A8)
            .build(engine)
        TextureHelper.setBitmap(engine, texture, 0, bitmap)
        texture.generateMipmaps(engine)
        return texture
    }

    fun bind(model: ModelNode) {
        val manager = engine.renderableManager
        for (node in model.renderableNodes) {
            val id = manager.getInstance(node.entity)
            for (slot in 0 until manager.getPrimitiveCount(id)) {
                val source = manager.getMaterialInstanceAt(id, slot).name
                instances[source]?.let { manager.setMaterialInstanceAt(id, slot, it) }
            }
        }
    }

    fun releaseTextures() {
        textures.values.forEach(engine::destroyTexture)
        textures.clear()
    }
}

// Keep materials alive across scene switches. Dispose in reverse order:
// model, material loader (instances and materials), textures, then engine.
@Composable
internal fun rememberBoardMaterials(engine: Engine, retry: Int): Result<BoardMaterials>? {
    val assets = LocalContext.current.assets
    val materials = remember(engine) { BoardMaterials(engine) }
    DisposableEffect(materials) { onDispose { materials.releaseTextures() } }
    val loader = rememberMaterialLoader(engine)
    var result by remember(engine) { mutableStateOf<Result<BoardMaterials>?>(null) }
    LaunchedEffect(engine, retry) {
        if (result?.isSuccess == true) return@LaunchedEffect
        result = null
        result = try {
            val grain = withContext(Dispatchers.IO) { readGrain(assets) }
            materials.prepare(loader, grain)
            Result.success(materials)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: IOException) {
            Result.failure(failure)
        } catch (failure: JSONException) {
            Result.failure(failure)
        } catch (failure: IllegalStateException) {
            Result.failure(failure)
        } catch (failure: IllegalArgumentException) {
            Result.failure(failure)
        }
    }
    return result
}
