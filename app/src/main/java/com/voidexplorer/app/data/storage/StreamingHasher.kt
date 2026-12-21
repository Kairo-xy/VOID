package com.voidexplorer.app.data.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.domain.clean.DuplicateHashProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.RandomAccessFile
import java.security.MessageDigest

class StreamingHasher(private val context: Context) : DuplicateHashProvider {

    companion object {
        const val BUFFER_SIZE = 64 * 1024 // 64 KB fixed buffer
        const val PARTIAL_CHUNK_SIZE = 64 * 1024L // first 64 KB + last 64 KB
    }

    override suspend fun computePartialHash(node: VoidFileNode): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(node.uri)
            val digest = MessageDigest.getInstance("SHA-256")
            // Include file size to strengthen partial fingerprint
            digest.update(node.sizeBytes.toString().toByteArray())

            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val totalSize = if (node.sizeBytes > 0L) node.sizeBytes else afd.length
                val buffer = ByteArray(BUFFER_SIZE)
                afd.createInputStream().use { input ->
                    // Head 64 KB
                    var headRemaining = PARTIAL_CHUNK_SIZE.toInt()
                    while (headRemaining > 0) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer, 0, minOf(buffer.size, headRemaining))
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        headRemaining -= read
                    }

                    // Tail 64 KB (if file is larger than 128 KB)
                    if (totalSize > PARTIAL_CHUNK_SIZE * 2) {
                        val skipTarget = totalSize - (PARTIAL_CHUNK_SIZE * 2)
                        var skipped = 0L
                        while (skipped < skipTarget) {
                            currentCoroutineContext().ensureActive()
                            val s = input.skip(skipTarget - skipped)
                            if (s <= 0L) {
                                // Fallback read-and-discard in case skip returns 0
                                val r = input.read(buffer, 0, minOf(buffer.size.toLong(), skipTarget - skipped).toInt())
                                if (r <= 0) break
                                skipped += r
                            } else {
                                skipped += s
                            }
                        }
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            digest.update(buffer, 0, read)
                        }
                    } else {
                        // File <= 128 KB: hash remaining bytes as well
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            digest.update(buffer, 0, read)
                        }
                    }
                }
            } ?: return@withContext null

            digest.digest().toHex()
        }.getOrNull()
    }

    override suspend fun computeFullHash(node: VoidFileNode): String? {
        return computeStreamHash(Uri.parse(node.uri), "SHA-256")
    }

    suspend fun computeStreamHash(
        uri: Uri,
        algorithm: String = "SHA-256",
        onProgress: ((bytesRead: Long) -> Unit)? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val digest = MessageDigest.getInstance(algorithm)
            val buffer = ByteArray(BUFFER_SIZE)
            var totalRead = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    totalRead += read
                    onProgress?.invoke(totalRead)
                }
            } ?: return@withContext null
            digest.digest().toHex()
        }.getOrNull()
    }

    suspend fun compareBytes(uriA: Uri, uriB: Uri): Boolean = withContext(Dispatchers.IO) {
        val resolver: ContentResolver = context.contentResolver
        try {
            val bufA = ByteArray(BUFFER_SIZE)
            val bufB = ByteArray(BUFFER_SIZE)
            resolver.openInputStream(uriA)?.use { inA ->
                resolver.openInputStream(uriB)?.use { inB ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val readA = readFullyChunk(inA, bufA)
                        val readB = readFullyChunk(inB, bufB)
                        if (readA != readB) return@withContext false
                        if (readA == 0) return@withContext true
                        for (i in 0 until readA) {
                            if (bufA[i] != bufB[i]) return@withContext false
                        }
                    }
                    true
                } ?: false
            } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    private fun readFullyChunk(stream: java.io.InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = stream.read(buffer, offset, buffer.size - offset)
            if (read <= 0) break
            offset += read
        }
        return offset
    }

    private fun ByteArray.toHex(): String {
        val chars = "0123456789abcdef"
        val out = StringBuilder(size * 2)
        for (b in this) {
            val v = b.toInt() and 0xFF
            out.append(chars[v ushr 4])
            out.append(chars[v and 0x0F])
        }
        return out.toString()
    }
}
