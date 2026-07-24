package com.yourname.remotephone

import okhttp3.*
import org.json.JSONObject
import okio.ByteString
import java.util.concurrent.TimeUnit

/**
 * Connects to the relay server as role "phone". Fires callbacks for
 * signaling (WebRTC SDP/ICE) and file-browser request messages.
 */
class SignalingClient(
    private val relayUrl: String,
    private val token: String,
    private val listener: Listener
) {
    interface Listener {
        fun onConnected()
        fun onDisconnected()
        fun onWebrtcAnswer(sdp: String, type: String)
        fun onWebrtcIce(candidate: String, sdpMid: String?, sdpMLineIndex: Int?)
        fun onFileListRequest(path: String)
        fun onFileDownloadRequest(path: String)
        fun onToggleMic()
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private var ws: WebSocket? = null

    fun connect() {
        val request = Request.Builder().url(relayUrl).build()
        ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val hello = JSONObject().apply {
                    put("type", "hello")
                    put("role", "phone")
                    put("token", token)
                }
                webSocket.send(hello.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                listener.onDisconnected()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                listener.onDisconnected()
            }
        })
    }

    private fun handleMessage(text: String) {
        val msg = JSONObject(text)
        when (msg.optString("type")) {
            "hello-ack" -> listener.onConnected()
            "webrtc-answer" -> {
                val sdp = msg.getJSONObject("sdp")
                listener.onWebrtcAnswer(sdp.getString("sdp"), sdp.getString("type"))
            }
            "webrtc-ice" -> {
                val cand = msg.optJSONObject("candidate") ?: return
                listener.onWebrtcIce(
                    cand.getString("candidate"),
                    cand.optString("sdpMid", null),
                    if (cand.has("sdpMLineIndex")) cand.getInt("sdpMLineIndex") else null
                )
            }
            "file-list-request" -> listener.onFileListRequest(msg.getString("path"))
            "file-download-request" -> listener.onFileDownloadRequest(msg.getString("path"))
            "toggle-mic" -> listener.onToggleMic()
        }
    }

    fun sendOffer(sdp: String, type: String) {
        val msg = JSONObject().apply {
            put("type", "webrtc-offer")
            put("sdp", JSONObject().apply {
                put("sdp", sdp)
                put("type", type)
            })
        }
        ws?.send(msg.toString())
    }

    fun sendIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int?) {
        val msg = JSONObject().apply {
            put("type", "webrtc-ice")
            put("candidate", JSONObject().apply {
                put("candidate", candidate)
                sdpMid?.let { put("sdpMid", it) }
                sdpMLineIndex?.let { put("sdpMLineIndex", it) }
            })
        }
        ws?.send(msg.toString())
    }

    fun sendJson(obj: JSONObject) {
        ws?.send(obj.toString())
    }

    fun sendBinaryChunk(bytes: ByteString) {
        ws?.send(bytes)
    }

    fun close() {
        ws?.close(1000, "bye")
    }
}
