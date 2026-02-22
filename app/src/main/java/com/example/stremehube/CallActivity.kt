package com.example.stremehube

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.SurfaceView
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.stremehube.databinding.ActivityCallBinding
import io.agora.rtc2.*
import io.agora.rtc2.video.VideoCanvas

class CallActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCallBinding
    private val appId = "f32804554f3c46cfa7a1efd863aadd4b"
    private var channelName = ""
    private var agoraEngine: RtcEngine? = null
    private var isMuted = false
    private var isVideoCall = true

    private val mRtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onUserJoined(uid: Int, elapsed: Int) {
            runOnUiThread { 
                Toast.makeText(this@CallActivity, "Remote user joined: $uid", Toast.LENGTH_SHORT).show()
                setupRemoteVideo(uid) 
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            runOnUiThread { 
                Toast.makeText(this@CallActivity, "User went offline", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            runOnUiThread {
                Toast.makeText(this@CallActivity, "Joined Channel: $channel", Toast.LENGTH_SHORT).show()
            }
        }

        override fun onError(err: Int) {
            runOnUiThread {
                Toast.makeText(this@CallActivity, "Agora Error: $err", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        channelName = intent.getStringExtra("CHANNEL_NAME") ?: "test_channel"
        isVideoCall = intent.getBooleanExtra("IS_VIDEO_CALL", true)

        if (checkSelfPermission()) {
            setupAgoraEngine()
            joinChannel()
        } else {
            ActivityCompat.requestPermissions(this, REQUESTED_PERMISSIONS, PERMISSION_REQ_ID)
        }

        setupUI()
    }

    private fun setupUI() {
        binding.btnEndCall.setOnClickListener {
            leaveChannel()
            finish()
        }

        binding.btnMute.setOnClickListener {
            isMuted = !isMuted
            agoraEngine?.muteLocalAudioStream(isMuted)
            binding.btnMute.setImageResource(if (isMuted) android.R.drawable.ic_lock_silent_mode_off else android.R.drawable.ic_lock_silent_mode)
        }

        binding.btnSwitchCamera.setOnClickListener {
            agoraEngine?.switchCamera()
        }
        
        if (!isVideoCall) {
            binding.localVideoViewContainer.visibility = View.GONE
            binding.remoteVideoViewContainer.visibility = View.GONE
            binding.btnSwitchCamera.visibility = View.GONE
        }
    }

    private fun setupAgoraEngine() {
        try {
            val config = RtcEngineConfig()
            config.mContext = baseContext
            config.mAppId = appId
            config.mEventHandler = mRtcEventHandler
            agoraEngine = RtcEngine.create(config)
            
            if (isVideoCall) {
                agoraEngine?.enableVideo()
                setupLocalVideo()
            } else {
                agoraEngine?.disableVideo()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Agora Init Failed: ${e.message}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    private fun setupLocalVideo() {
        val surfaceView = SurfaceView(baseContext)
        binding.localVideoViewContainer.removeAllViews()
        binding.localVideoViewContainer.addView(surfaceView)
        agoraEngine?.setupLocalVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, 0))
    }

    private fun setupRemoteVideo(uid: Int) {
        if (!isVideoCall) return
        val surfaceView = SurfaceView(baseContext)
        surfaceView.setZOrderMediaOverlay(true)
        binding.remoteVideoViewContainer.removeAllViews()
        binding.remoteVideoViewContainer.addView(surfaceView)
        agoraEngine?.setupRemoteVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, uid))
    }

    private fun joinChannel() {
        val options = ChannelMediaOptions()
        options.channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
        options.clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
        // Pass null for token if App ID only mode is enabled in Agora Console
        val res = agoraEngine?.joinChannel(null, channelName, 0, options)
        if (res != 0) {
            Toast.makeText(this, "Join Channel Error: $res", Toast.LENGTH_SHORT).show()
        }
    }

    private fun leaveChannel() {
        agoraEngine?.leaveChannel()
        agoraEngine = null
        RtcEngine.destroy()
    }

    override fun onDestroy() {
        super.onDestroy()
        leaveChannel()
    }

    private fun checkSelfPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, REQUESTED_PERMISSIONS[0]) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, REQUESTED_PERMISSIONS[1]) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQ_ID) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                setupAgoraEngine()
                joinChannel()
            } else {
                Toast.makeText(this, "Permissions not granted", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    companion object {
        private const val PERMISSION_REQ_ID = 22
        private val REQUESTED_PERMISSIONS = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA
        )
    }
}
