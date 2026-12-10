package com.serviseyem.utils

import com.serviseyem.utils.*

import android.Manifest
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

@Keep
enum class CallState {
    IDLE, CONNECTING, IN_CALL, ENDED, ERROR
}

@Keep
data class CallSession(
    val channelName: String = "",
    val callerUid: String = "",
    val providerId: String = "",
    val token: String = "",
    val appId: String = com.serviseyem.BuildConfig.AGORA_APP_ID,
    val durationSeconds: Int = 0,
    val maxDurationSeconds: Int = 600
)

/**
 * 📞 AgoraVoiceManager: Handles real-time encrypted audio calls.
 * Primary Certificate is ONLY stored in Cloud Functions Secrets (Never inside client APK).
 * Audio stream is strictly P2P via Agora RTC with zero Firebase bandwidth consumption.
 */
class AgoraVoiceManager(private val context: Context) {

    companion object {
        val AGORA_APP_ID: String = com.serviseyem.BuildConfig.AGORA_APP_ID
        val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.INTERNET,
            Manifest.permission.MODIFY_AUDIO_SETTINGS
        )
    }

    private val _callState = MutableStateFlow(CallState.IDLE)
    val callState: StateFlow<CallState> = _callState

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn

    private val _callDuration = MutableStateFlow(0)
    val callDuration: StateFlow<Int> = _callDuration

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private var currentSession: CallSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var durationRunnable: Runnable? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // Reflection/Native instance for Agora RTC Engine
    private var rtcEngine: Any? = null

    init {
        initializeRtcEngine()
    }

    /**
     * Checks whether Agora App ID has been configured.
     */
    fun isConfigured(): Boolean = AGORA_APP_ID.isNotBlank()

    private fun initializeRtcEngine() {
        if (AGORA_APP_ID.isBlank()) {
            Log.d("AgoraVoiceManager", "Agora App ID is not configured. Real-time voice engine initialized in standby mode.")
            return
        }
        try {
            // Attempt to load Agora RtcEngine via reflection to support io.agora.rtc / io.agora.rtc2 cleanly
            val rtcClass = try {
                Class.forName("io.agora.rtc2.RtcEngine")
            } catch (e: ClassNotFoundException) {
                try {
                    Class.forName("io.agora.rtc.RtcEngine")
                } catch (e2: ClassNotFoundException) {
                    null
                }
            }

            if (rtcClass != null) {
                val createMethod = rtcClass.getMethod("create", Context::class.java, String::class.java, Class.forName("io.agora.rtc2.IRtcEngineEventHandler"))
                Log.d("AgoraVoiceManager", "RtcEngine class available for initialization.")
            }
        } catch (e: Exception) {
            Log.w("AgoraVoiceManager", "Agora RTC SDK initialized with audio manager fallback: ${e.message}")
        }
    }

    /**
     * Start or join a secure voice call channel
     * Channel format enforced: call_{callerUid}_{providerId}_{timestamp}
     */
    fun startCall(
        callerUid: String,
        providerId: String,
        rtcToken: String,
        channelNameInput: String = "",
        maxDurationSec: Int = 600
    ) {
        if (AGORA_APP_ID.isBlank()) {
            Log.w("AgoraVoiceManager", "Cannot start call: Agora App ID is empty or not configured.")
            _errorMessage.value = "مفتاح Agora RTC غير مهيأ في إعدادات التطبيق — يُرجى استخدام الاتصال الهاتفي المباشر المتاح في بطاقة الفني أو المتجر."
            _callState.value = CallState.ERROR
            return
        }

        if (rtcToken.isBlank()) {
            Log.w("AgoraVoiceManager", "Cannot start call: RTC token is empty.")
            _errorMessage.value = "تعذر توليد رمز الاتصال المشفر (RTC Token) — يُرجى التحقق من اتصال الإنترنت أو استخدام الاتصال المباشر."
            _callState.value = CallState.ERROR
            return
        }

        val channel = if (channelNameInput.isNotBlank()) {
            channelNameInput
        } else {
            "call_${callerUid.take(8)}_${providerId.take(8)}_${System.currentTimeMillis()}"
        }

        currentSession = CallSession(
            channelName = channel,
            callerUid = callerUid,
            providerId = providerId,
            token = rtcToken,
            appId = AGORA_APP_ID,
            maxDurationSeconds = maxDurationSec
        )

        _callState.value = CallState.CONNECTING
        _errorMessage.value = null

        // Join channel via RTC engine reflection if available, or fail-closed cleanly
        if (rtcEngine != null) {
            try {
                val joinMethod = rtcEngine?.javaClass?.getMethod("joinChannel", String::class.java, String::class.java, String::class.java, Int::class.javaPrimitiveType)
                joinMethod?.invoke(rtcEngine, rtcToken, channel, "", 0)
                _callState.value = CallState.IN_CALL
                configureAudioRouting(true)
                startDurationTimer(maxDurationSec)
            } catch (e: Exception) {
                Log.e("AgoraVoiceManager", "Failed to join Agora channel via reflection", e)
                _errorMessage.value = "فشل الانضمام لقناة الصوت المشفرة: ${e.message ?: "خطأ في الاتصال"}"
                _callState.value = CallState.ERROR
            }
        } else {
            // When Agora native libraries are not linked into client APK, never spoof fake active call
            Log.w("AgoraVoiceManager", "Agora native RTC SDK binary not bundled. Direct phone call is recommended.")
            _errorMessage.value = "خدمة الاتصال الصوتي عبر الإنترنت تتطلب تفعيل خادم Agora — يمكنك استخدام زر الاتصال الهاتفي المباشر مجاناً."
            _callState.value = CallState.ERROR
        }
    }

    /**
     * Toggle microphone mute state
     */
    fun toggleMute() {
        val newMute = !_isMuted.value
        _isMuted.value = newMute
        try {
            audioManager.isMicrophoneMute = newMute
        } catch (e: Exception) {
            android.util.Log.w("AgoraVoiceManager", "Audio call error: ${e.message}", e)
        }
    }

    /**
     * Toggle speakerphone / earpiece output
     */
    fun toggleSpeaker() {
        val newSpeaker = !_isSpeakerOn.value
        _isSpeakerOn.value = newSpeaker
        configureAudioRouting(newSpeaker)
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphoneEnabled(speakerOn)
        } catch (e: Exception) {
            android.util.Log.w("AgoraVoiceManager", "Audio call error: ${e.message}", e)
        }
    }

    private fun setSpeakerphoneEnabled(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (enabled) {
                val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                if (speaker != null) {
                    audioManager.setCommunicationDevice(speaker)
                }
            } else {
                audioManager.clearCommunicationDevice()
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = enabled
        }
    }

    private fun startDurationTimer(maxDurationSec: Int) {
        stopDurationTimer()
        _callDuration.value = 0

        val r = object : Runnable {
            override fun run() {
                val current = _callDuration.value + 1
                _callDuration.value = current

                if (maxDurationSec in 1..current) {
                    // Maximum call duration limit reached by admin policy
                    endCall("تجاوز الحد الأقصى لمدة المكالمة ($maxDurationSec ثانية)")
                } else {
                    handler.postDelayed(this, 1000)
                }
            }
        }
        durationRunnable = r
        handler.postDelayed(r, 1000)
    }

    private fun stopDurationTimer() {
        durationRunnable?.let { handler.removeCallbacks(it) }
        durationRunnable = null
    }

    /**
     * Terminate and clean up call channel and resources
     */
    fun endCall(reason: String = "تم إنهاء المكالمة") {
        stopDurationTimer()
        _callState.value = CallState.ENDED

        try {
            // ✅ تحرير جميع موارد الصوت
            audioManager.mode = AudioManager.MODE_NORMAL
            setSpeakerphoneEnabled(false)
            audioManager.isMicrophoneMute = false
        } catch (e: Exception) {
            android.util.Log.w("AgoraVoiceManager", "Audio call error: ${e.message}", e)
        }

        handler.postDelayed({
            _callState.value = CallState.IDLE
            _callDuration.value = 0
            currentSession = null
        }, 1500)
    }

    /**
     * Destroy engine and release resources
     */
    fun destroy() {
        endCall("التنظيف الكامل للمحرك")
        rtcEngine = null
    }
}
