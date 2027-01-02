package com.upbhulekh.app.ui

import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.util.UUID

@Stable
class HindiTtsController(
    private val speakAction: (String) -> Unit,
    private val stopAction: () -> Unit,
    val isSpeaking: Boolean,
    val ready: Boolean
) {
    fun speak(text: String) = speakAction(text)
    fun stop() = stopAction()
    fun toggle(text: String) {
        if (isSpeaking) stopAction() else speakAction(text)
    }
}

/**
 * Built-in zero-MB Hindi audio read-aloud helper using Android [TextToSpeech].
 * Initializes `hi-IN`, falls back gracefully if Hindi voice data is missing,
 * and stops/shuts down cleanly on composable disposal.
 */
@Composable
fun rememberHindiTts(): HindiTtsController {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var ready by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var hindiMissingWarned by remember { mutableStateOf(false) }
    var ttsRef by remember { mutableStateOf<TextToSpeech?>(null) }
    var activeUtteranceId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(appContext) {
        val mainHandler = Handler(Looper.getMainLooper())
        var disposed = false
        var engine: TextToSpeech? = null
        engine = TextToSpeech(appContext) { status ->
            mainHandler.post {
                if (disposed) return@post
                if (status == TextToSpeech.SUCCESS) {
                    val active = engine ?: return@post
                    val hiRes = active.setLanguage(Locale("hi", "IN"))
                    if (hiRes == TextToSpeech.LANG_MISSING_DATA || hiRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        active.language = Locale.getDefault()
                        if (!hindiMissingWarned) {
                            hindiMissingWarned = true
                            Toast.makeText(
                                appContext,
                                "हिंदी आवाज़ पैक उपलब्ध नहीं है — डिफ़ॉल्ट आवाज़ उपयोग होगी। (Settings → Speech में हिंदी जोड़ें)",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    active.setSpeechRate(0.95f)
                    active.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post {
                                if (!disposed && utteranceId == activeUtteranceId) speaking = true
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                if (!disposed && utteranceId == activeUtteranceId) speaking = false
                            }
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            mainHandler.post {
                                if (!disposed && (utteranceId == null || utteranceId == activeUtteranceId)) {
                                    speaking = false
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                if (!disposed && (utteranceId == null || utteranceId == activeUtteranceId)) {
                                    speaking = false
                                }
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                if (!disposed && (utteranceId == null || utteranceId == activeUtteranceId)) {
                                    speaking = false
                                }
                            }
                        }
                    })
                    ready = true
                } else {
                    ready = false
                }
            }
        }
        ttsRef = engine
        onDispose {
            disposed = true
            mainHandler.removeCallbacksAndMessages(null)
            speaking = false
            activeUtteranceId = null
            runCatching {
                engine?.stop()
                engine?.shutdown()
            }
            ttsRef = null
        }
    }

    return remember(ready, speaking, ttsRef) {
        HindiTtsController(
            speakAction = { raw ->
                val text = raw.trim()
                val engine = ttsRef
                if (text.isEmpty() || engine == null || !ready) {
                    Toast.makeText(
                        appContext,
                        "आवाज़ इंजन अभी तैयार नहीं है। कृपया थोड़ा रुककर पुनः दबाएं।",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val clean = text
                        .replace("•", ", ")
                        .replace("|", ", ")
                        .replace(Regex("[☀️🌤️☁️🌫️🌦️🌧️❄️⛈️🔊✓→←↗]"), "")
                        .take(3500)
                    val uid = "tts-${UUID.randomUUID()}"
                    activeUtteranceId = uid
                    val res = engine.speak(
                        clean,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        uid
                    )
                    if (res == TextToSpeech.ERROR) {
                        if (activeUtteranceId == uid) activeUtteranceId = null
                        speaking = false
                        Toast.makeText(appContext, "पढ़कर सुनाना संभव नहीं हो सका।", Toast.LENGTH_SHORT).show()
                    } else {
                        speaking = true
                    }
                }
            },
            stopAction = {
                activeUtteranceId = null
                runCatching { ttsRef?.stop() }
                speaking = false
            },
            isSpeaking = speaking,
            ready = ready
        )
    }
}

@Composable
fun SpeakButton(
    text: String,
    tts: HindiTtsController,
    modifier: Modifier = Modifier,
    idleLabel: String = "सुनें",
    speakingLabel: String = "रोकें"
) {
    OutlinedButton(
        onClick = { tts.toggle(text) },
        modifier = modifier.semantics {
            contentDescription = if (tts.isSpeaking) "बोलना रोकें" else "हिंदी में सुनें"
        }
    ) {
        Text(
            if (tts.isSpeaking) "■ $speakingLabel" else "🔊 $idleLabel",
            fontSize = 12.5.sp
        )
    }
}
