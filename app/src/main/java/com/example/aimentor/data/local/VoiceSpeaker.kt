package com.example.aimentor.data.local

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * File: VoiceSpeaker.kt
 * Tầng: Data (Local) — bọc `TextToSpeech` của Android để đọc câu trả lời AI thành giọng nói.
 * Liên quan tới: `AskAiScreen.kt`.
 *
 * Mục đích: Hỗ trợ học sinh nghe lời giải bằng giọng nói tiếng Việt (tự fallback sang ngôn ngữ
 * mặc định của máy nếu máy ảo chưa cài gói giọng nói tiếng Việt) và tự giải phóng tài nguyên
 * khi rời màn hình.
 */
class VoiceSpeaker(context: Context) : TextToSpeech.OnInitListener {

    private val _isSpeaking = MutableStateFlow(false)

    /** Trạng thái đang phát giọng nói để UI đổi nút giữa "Nghe AI đọc" và "Dừng đọc". */
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var isReady = false
    private var pendingText: String? = null
    private val tts = TextToSpeech(context.applicationContext, this)

    /**
     * Khởi tạo bộ tổng hợp giọng nói và chọn tiếng Việt nếu thiết bị hỗ trợ.
     */
    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        // 1. Cấu hình luồng âm thanh chuẩn Media/Speech để hệ thống phát đúng qua loa ngoài/tai nghe
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        // Tăng nhẹ tốc độ đọc (1.02x) để nghe tự nhiên, đỡ bị chậm rề khi đọc bài giải dài
        tts.setSpeechRate(1.02f)

        // 2. Ưu tiên giọng tiếng Việt; nếu máy chưa tải gói vi-VN thì fallback sang ngôn ngữ máy hoặc en-US
        val viResult = tts.setLanguage(Locale.forLanguageTag("vi-VN"))
        if (viResult == TextToSpeech.LANG_MISSING_DATA || viResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            val defaultResult = tts.setLanguage(Locale.getDefault())
            if (defaultResult == TextToSpeech.LANG_MISSING_DATA || defaultResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.US)
            }
        }
        // 3. Lắng nghe trạng thái bắt đầu/kết thúc đọc để UI đổi nút giữa "Nghe AI đọc" và "Dừng đọc"
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
            }
        })
        isReady = true
        pendingText?.let { text ->
            pendingText = null
            speakInternal(text)
        }
    }

    /**
     * Đọc nội dung văn bản thành giọng nói; nếu TTS chưa khởi tạo xong sẽ tự đọc ngay khi sẵn sàng.
     *
     * @param text Nội dung câu trả lời cần đọc (tự làm sạch ký tự markdown đơn giản).
     */
    fun speak(text: String) {
        val cleanText = text
            .replace("**", "")
            .replace("##", "")
            .replace("```", "")
            .trim()
        if (cleanText.isEmpty()) return

        if (!isReady) {
            pendingText = cleanText
            return
        }
        speakInternal(cleanText)
    }

    /**
     * Chia văn bản dài thành từng đoạn nhỏ dưới giới hạn của Android TTS (~4000 ký tự)
     * rồi phát nối tiếp nhau qua kênh `STREAM_MUSIC` với âm lượng tối đa.
     */
    private fun speakInternal(cleanText: String) {
        _isSpeaking.value = true
        // Gắn tham số stream nhạc và âm lượng 1.0f để tránh bị phát quá nhỏ trên một số thiết bị
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtLeast(1000)
        val chunks = cleanText.chunked(maxLen)
        var anyStarted = false
        chunks.forEachIndexed { index, chunk ->
            // Đoạn đầu dùng QUEUE_FLUSH để ngắt câu cũ, các đoạn sau dùng QUEUE_ADD để đọc nối tiếp
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val result = tts.speak(chunk, queueMode, params, "${UUID.randomUUID()}_$index")
            if (result == TextToSpeech.SUCCESS) {
                anyStarted = true
            }
        }
        // Nếu cả quá trình gọi tts.speak bị lỗi thì trả cờ về false để UI không bị kẹt nút "Dừng đọc"
        if (!anyStarted) {
            _isSpeaking.value = false
        }
    }

    /**
     * Dừng phát giọng nói ngay lập tức.
     */
    fun stop() {
        pendingText = null
        if (isReady) {
            tts.stop()
        }
        _isSpeaking.value = false
    }

    /**
     * Giải phóng engine `TextToSpeech` khi Composable bị hủy để tránh rò rỉ bộ nhớ.
     */
    fun shutdown() {
        stop()
        tts.shutdown()
    }
}
