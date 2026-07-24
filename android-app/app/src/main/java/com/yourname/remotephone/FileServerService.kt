package com.yourname.remotephone

import android.content.Context
import android.os.Environment
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Handles file-list and file-download requests coming from the web client.
 * Uses plain java.io.File against external storage - simplest path for a
 * personal sideloaded app. If you need broader access on Android 11+ you'll
 * want SAF (Storage Access Framework) or MANAGE_EXTERNAL_STORAGE instead;
 * see android-kotlin/README.md.
 */
object FileServerService {

    private const val CHUNK_SIZE = 256 * 1024 // 256KB per chunk, base64-encoded

    fun handleListRequest(context: Context, signaling: SignalingClient, path: String) {
        val root = Environment.getExternalStorageDirectory()
        val target = if (path == "/" || path.isEmpty()) root else File(root, path.removePrefix("/"))

        val entries = JSONArray()
        target.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            ?.forEach { f ->
                val relPath = "/" + f.relativeTo(root).path
                entries.put(JSONObject().apply {
                    put("name", f.name)
                    put("path", relPath)
                    put("isDir", f.isDirectory)
                    put("size", if (f.isFile) f.length() else JSONObject.NULL)
                })
            }

        val msg = JSONObject().apply {
            put("type", "file-list")
            put("path", path)
            put("entries", entries)
        }
        signaling.sendJson(msg)
    }

    fun handleDownloadRequest(context: Context, signaling: SignalingClient, path: String) {
        val root = Environment.getExternalStorageDirectory()
        val file = File(root, path.removePrefix("/"))
        if (!file.exists() || !file.isFile) return

        file.inputStream().use { input ->
            val buffer = ByteArray(CHUNK_SIZE)
            var seq = 0
            var bytesRead: Int
            var totalSent = 0L
            while (true) {
                bytesRead = input.read(buffer)
                if (bytesRead <= 0) break
                totalSent += bytesRead
                val done = totalSent >= file.length()
                val chunkB64 = Base64.encodeToString(buffer, 0, bytesRead, Base64.NO_WRAP)

                val msg = JSONObject().apply {
                    put("type", "file-chunk")
                    put("path", path)
                    put("seq", seq)
                    put("data", chunkB64)
                    put("done", done)
                }
                signaling.sendJson(msg)
                seq++
            }
        }
    }
}
