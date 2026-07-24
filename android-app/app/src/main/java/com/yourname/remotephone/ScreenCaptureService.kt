package com.yourname.remotephone

import android.app.*
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import org.webrtc.*

/**
 * Foreground service that:
 *  - captures the screen via MediaProjection and streams it as a WebRTC video track
 *  - optionally adds a mic audio track (only while toggled on from the client -
 *    this keeps the mic-in-use indicator honest and tied to actual use)
 *  - drives the WebRTC PeerConnection using SignalingClient for SDP/ICE exchange
 *
 * NOTE: this file omits some boilerplate (EGL/video sink wiring details vary
 * slightly by webrtc-sdk version) - treat it as the structural skeleton to
 * fill in against whatever WebRTC AAR version you pick.
 */
class ScreenCaptureService : Service(), SignalingClient.Listener {

    companion object {
        const val CHANNEL_ID = "remote_phone_screen"
        const val NOTIF_ID = 1
        var mediaProjection: MediaProjection? = null // set by MainActivity after permission grant
        var relayUrl: String = ""
        var pairToken: String = ""
    }

    private lateinit var signaling: SignalingClient
    private lateinit var peerConnectionFactory: PeerConnectionFactory
    private var peerConnection: PeerConnection? = null
    private var videoCapturer: VideoCapturer? = null
    private var audioTrack: AudioTrack? = null
    private var micEnabled = false

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification("Screen sharing active"))
        initWebRtc()
        signaling = SignalingClient(relayUrl, pairToken, this)
        signaling.connect()
    }

    private fun buildNotification(text: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Remote control", NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(NotificationManager::class.java)).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Remote Phone Control")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true)
            .build()
    }

    private fun initWebRtc() {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(applicationContext)
                .createInitializationOptions()
        )
        peerConnectionFactory = PeerConnectionFactory.builder().createPeerConnectionFactory()
    }

    private fun startPeerConnection() {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
            // Add your coturn TURN server here too, mirroring web/app.js config.
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)

        peerConnection = peerConnectionFactory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    signaling.sendIceCandidate(candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex)
                }
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
                override fun onSignalingChange(state: PeerConnection.SignalingState) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {}
                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
                override fun onAddStream(stream: MediaStream) {}
                override fun onRemoveStream(stream: MediaStream) {}
                override fun onDataChannel(channel: DataChannel) {}
                override fun onRenegotiationNeeded() {}
                override fun onTrack(transceiver: RtpTransceiver) {}
            }
        )

        addScreenTrack()
        createAndSendOffer()
    }

    private fun addScreenTrack() {
        val projection = mediaProjection ?: return
        val eglBase = EglBase.create()
        val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)

        videoCapturer = ScreenCapturerAndroid(projection, object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        })

        val videoSource = peerConnectionFactory.createVideoSource(true)
        videoCapturer?.initialize(surfaceTextureHelper, applicationContext, videoSource.capturerObserver)
        videoCapturer?.startCapture(1280, 720, 30)

        val videoTrack = peerConnectionFactory.createVideoTrack("screen0", videoSource)
        peerConnection?.addTrack(videoTrack, listOf("stream0"))
    }

    /** Call this when the client sends "toggle-mic" */
    private fun toggleMic() {
        if (!micEnabled) {
            val audioConstraints = MediaConstraints()
            val audioSource = peerConnectionFactory.createAudioSource(audioConstraints)
            audioTrack = peerConnectionFactory.createAudioTrack("mic0", audioSource)
            peerConnection?.addTrack(audioTrack, listOf("stream0"))
            micEnabled = true
            // Update notification so it's visually clear on-device audio is streaming,
            // in addition to the OS-level mic indicator that appears automatically.
            (getSystemService(NotificationManager::class.java))
                .notify(NOTIF_ID, buildNotification("Screen + mic sharing active"))
        } else {
            audioTrack?.let { peerConnection?.let { pc -> /* remove track: renegotiate if needed */ } }
            micEnabled = false
            (getSystemService(NotificationManager::class.java))
                .notify(NOTIF_ID, buildNotification("Screen sharing active"))
        }
    }

    private fun createAndSendOffer() {
        val constraints = MediaConstraints()
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                peerConnection?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onSetSuccess() {}
                    override fun onCreateFailure(p0: String?) {}
                    override fun onSetFailure(p0: String?) {}
                }, desc)
                signaling.sendOffer(desc.description, desc.type.canonicalForm())
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    // ---- SignalingClient.Listener ----

    override fun onConnected() {
        startPeerConnection()
    }

    override fun onDisconnected() {
        // Optionally attempt reconnect with backoff
    }

    override fun onWebrtcAnswer(sdp: String, type: String) {
        val desc = SessionDescription(SessionDescription.Type.fromCanonicalForm(type), sdp)
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, desc)
    }

    override fun onWebrtcIce(candidate: String, sdpMid: String?, sdpMLineIndex: Int?) {
        peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex ?: 0, candidate))
    }

    override fun onFileListRequest(path: String) {
        FileServerService.handleListRequest(applicationContext, signaling, path)
    }

    override fun onFileDownloadRequest(path: String) {
        FileServerService.handleDownloadRequest(applicationContext, signaling, path)
    }

    override fun onToggleMic() = toggleMic()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        videoCapturer?.stopCapture()
        peerConnection?.close()
        signaling.close()
        mediaProjection?.stop()
        super.onDestroy()
    }
}
