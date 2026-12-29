package com.projectmediapro.app.playback.effects

import com.projectmediapro.app.data.media.ProjectMediaStorage
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Atomic disk store for frozen 320x320 single-channel object mattes (`*.zmat`).
 *
 * Binary layout (102,412 bytes exact):
 * - Bytes `0..3`: ASCII magic `"ZMAT"`
 * - Bytes `4..7`: Big-endian `Int` width (`320`)
 * - Bytes `8..11`: Big-endian `Int` height (`320`)
 * - Bytes `12..102411`: Row-major unsigned alpha bytes (`0..255`, row 0 = top)
 *
 * Stored inside [ProjectMediaStorage] under `<projectId>/<clipId>_roto.zmat` so project
 * duplication and deletion automatically carry/clean up frozen mattes and path containment
 * is strictly enforced.
 */
object FrozenMatteStore {
    const val MATTE_SIZE: Int = AutoCutoutMath.INPUT_SIZE
    const val HEADER_BYTES: Int = 12
    const val PAYLOAD_BYTES: Int = AutoCutoutMath.PIXEL_COUNT
    const val TOTAL_FILE_BYTES: Long = (HEADER_BYTES + PAYLOAD_BYTES).toLong()

    private const val MAGIC_0: Byte = 'Z'.code.toByte()
    private const val MAGIC_1: Byte = 'M'.code.toByte()
    private const val MAGIC_2: Byte = 'A'.code.toByte()
    private const val MAGIC_3: Byte = 'T'.code.toByte()
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")

    fun relativePath(projectId: String, clipId: String): String? {
        if (!SAFE_ID_REGEX.matches(projectId) || !SAFE_ID_REGEX.matches(clipId)) return null
        return "$projectId/${clipId}_roto.zmat"
    }

    /**
     * Atomically writes a 320x320 alpha matte into [mediaStorage] and returns its relative URI
     * on success, or `null` if validation or disk I/O fails.
     */
    fun saveMatte(
        mediaStorage: ProjectMediaStorage,
        projectId: String,
        clipId: String,
        alphaBytes: ByteArray,
    ): String? {
        if (alphaBytes.size != PAYLOAD_BYTES) return null
        val rel = relativePath(projectId, clipId) ?: return null
        val target = mediaStorage.resolve(rel) ?: return null
        val parent = target.parentFile ?: return null
        val temp = File(parent, ".${target.name}.tmp")
        return try {
            if (!parent.exists() && !parent.mkdirs() && !parent.isDirectory) return null
            val encoded = encodeMatteBytes(alphaBytes)
            temp.writeBytes(encoded)
            // POSIX rename(2) atomically replaces target on the same filesystem without a delete gap.
            if (!temp.renameTo(target)) {
                temp.delete()
                return null
            }
            rel
        } catch (_: IOException) {
            temp.delete()
            null
        } catch (_: SecurityException) {
            temp.delete()
            null
        }
    }

    /**
     * Reads and validates a frozen `.zmat` file from [absolutePath]. Returns a `102,400`-byte
     * alpha array or `null` if missing, corrupted, or wrong dimensions.
     */
    fun loadMatte(absolutePath: String?): ByteArray? {
        if (absolutePath.isNullOrBlank()) return null
        val file = File(absolutePath)
        if (!file.isFile || file.length() != TOTAL_FILE_BYTES) return null
        return try {
            decodeMatteBytes(file.readBytes())
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    internal fun encodeMatteBytes(alphaBytes: ByteArray): ByteArray {
        require(alphaBytes.size == PAYLOAD_BYTES) {
            "Expected $PAYLOAD_BYTES matte bytes, got ${alphaBytes.size}"
        }
        val out = ByteArray(HEADER_BYTES + PAYLOAD_BYTES)
        out[0] = MAGIC_0
        out[1] = MAGIC_1
        out[2] = MAGIC_2
        out[3] = MAGIC_3
        val header = ByteBuffer.wrap(out, 4, 8).order(ByteOrder.BIG_ENDIAN)
        header.putInt(MATTE_SIZE)
        header.putInt(MATTE_SIZE)
        System.arraycopy(alphaBytes, 0, out, HEADER_BYTES, PAYLOAD_BYTES)
        return out
    }

    internal fun decodeMatteBytes(encoded: ByteArray): ByteArray? {
        if (encoded.size != HEADER_BYTES + PAYLOAD_BYTES) return null
        if (encoded[0] != MAGIC_0 || encoded[1] != MAGIC_1 || encoded[2] != MAGIC_2 || encoded[3] != MAGIC_3) {
            return null
        }
        val header = ByteBuffer.wrap(encoded, 4, 8).order(ByteOrder.BIG_ENDIAN)
        val width = header.int
        val height = header.int
        if (width != MATTE_SIZE || height != MATTE_SIZE) return null
        return encoded.copyOfRange(HEADER_BYTES, encoded.size)
    }
}
