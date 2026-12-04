package com.rafiqalquran.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.Normalizer
import java.util.Locale

private val Green = Color(0xFF176B50)
private val PaleGreen = Color(0xFFEAF5EF)
private val Ink = Color(0xFF20352C)
private val Gold = Color(0xFFC39A45)

class MainActivity : ComponentActivity() {
    private var speechRecognizer: SpeechRecognizer? = null
    private var onSpeechText: ((String) -> Unit)? = null
    private var onSpeechState: ((Boolean, String) -> Unit)? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startListeningInternal()
            else onSpeechState?.invoke(false, "يلزم السماح باستخدام الميكروفون لبدء التسميع.")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Green,
                    secondary = Gold,
                    background = Color(0xFFF8FAF8),
                    surface = Color.White
                )
            ) {
                RafiqScreen(
                    onStart = { textCallback, stateCallback ->
                        onSpeechText = textCallback
                        onSpeechState = stateCallback
                        val granted = ContextCompat.checkSelfPermission(
                            this, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) startListeningInternal()
                        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onStop = { stopListening() }
                )
            }
        }
    }

    private fun startListeningInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onSpeechState?.invoke(false, "خدمة التعرف على الكلام غير متاحة على هذا الجهاز.")
            return
        }
        stopListening()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onSpeechState?.invoke(true, "أستمع إليك الآن…")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onSpeechState?.invoke(false, "انتهى الاستماع. يمكنك بدء محاولة جديدة.")
                }
                override fun onError(error: Int) {
                    onSpeechState?.invoke(false, "تعذر التعرف على الصوت. تحقق من الميكروفون والإنترنت ثم حاول مجددًا.")
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    onSpeechText?.invoke(text)
                    onSpeechState?.invoke(false, if (text.isBlank()) "لم أتمكن من تمييز الكلمات." else "وصلني النص المنطوق.")
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) onSpeechText?.invoke(text)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            try {
                recognizer.startListening(intent)
            } catch (_: Exception) {
                onSpeechState?.invoke(false, "لم أستطع تشغيل الاستماع على هذا الجهاز.")
            }
        }
    }

    private fun stopListening() {
        try { speechRecognizer?.stopListening() } catch (_: Exception) {}
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = null
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
    }
}

@Composable
private fun RafiqScreen(
    onStart: ((String) -> Unit, (Boolean, String) -> Unit) -> Unit,
    onStop: () -> Unit
) {
    val verse = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ الرَّحْمَٰنِ الرَّحِيمِ مَالِكِ يَوْمِ الدِّينِ"
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("اضغط على زر الميكروفون وابدأ القراءة.") }
    var recognized by remember { mutableStateOf("") }
    var comparison by remember { mutableStateOf("ابدأ القراءة لتظهر مقارنة أولية هنا.") }

    fun normalize(s: String): List<String> {
        val cleaned = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
            .replace("ى", "ي")
        return cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    fun compare() {
        if (recognized.isBlank()) return
        val expected = normalize(verse)
        val spoken = normalize(recognized)
        val matched = spoken.count { it in expected }
        comparison = "تم التعرف على ${spoken.size} كلمة تقريبًا، منها $matched كلمات تطابق كلمات الآيات المعروضة. هذه مقارنة تجريبية وليست تصحيحًا قرآنيًا معتمدًا."
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAF8))
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Text("رفيق القرآن", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Green)
        Text("رفيقك في التلاوة والحفظ", color = Color(0xFF6D7C73), fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = PaleGreen),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("سورة الفاتحة", color = Green, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("مقطع تجريبي للتسميع", color = Color(0xFF718078), fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                Text(
                    verse,
                    color = Ink,
                    fontSize = 25.sp,
                    lineHeight = 48.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text("المقطع المعروض للتجربة فقط", color = Color(0xFF718078), fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("التسميع المباشر", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(8.dp))
                Text(status, color = Green, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (listening) {
                            onStop()
                            listening = false
                            status = "تم إيقاف الاستماع."
                        } else {
                            recognized = ""
                            comparison = "جارٍ الاستماع إلى قراءتك…"
                            onStart(
                                { text -> recognized = text; comparison = "تم استلام النص. اضغط «قارن» لعرض مقارنة أولية." },
                                { active, message -> listening = active; status = message }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (listening) Color(0xFF9B493F) else Green),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(if (listening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (listening) "إيقاف الاستماع" else "ابدأ التسميع", fontSize = 17.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("النص الذي تعرّف عليه التطبيق", color = Ink, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(if (recognized.isBlank()) "سيظهر النص هنا بعد القراءة…" else recognized, color = Color(0xFF52645A))
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { compare() }, modifier = Modifier.fillMaxWidth()) {
                    Text("قارن مع المقطع")
                }
                Spacer(Modifier.height(8.dp))
                Text(comparison, color = Green, lineHeight = 23.sp)
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "تنبيه: هذه نسخة أولية. التعرف على الكلام يعتمد على خدمة الهاتف وقد يخطئ في ألفاظ القرآن. لا يعتمد عليها لتصحيح التلاوة أو أحكام التجويد؛ اعرض قراءتك على معلّم متقن.",
            color = Color(0xFF7B6B4E),
            fontSize = 12.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
    }
}
