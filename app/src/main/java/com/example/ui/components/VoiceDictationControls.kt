package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import java.util.Locale

/**
 * Pure text formatting helper for merging spoken dictation into defect remark fields.
 */
object VoiceTranscriptFormatter {
  fun mergeTranscript(
    existingText: String,
    spokenText: String,
    maxLength: Int = 600
  ): String {
    val cleanSpoken = spokenText.trim().replace(Regex("\\s+"), " ")
    if (cleanSpoken.isEmpty()) return existingText.take(maxLength)

    val trimmedRightExisting = existingText.trimEnd()
    val shouldCapitalize = trimmedRightExisting.isEmpty() ||
      trimmedRightExisting.last() in charArrayOf('.', '!', '?', '\n')
    val formattedSpoken = if (shouldCapitalize) {
      cleanSpoken.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
      }
    } else {
      cleanSpoken
    }

    val combined = if (trimmedRightExisting.isEmpty()) {
      formattedSpoken
    } else if (existingText.lastOrNull()?.isWhitespace() == true) {
      existingText + formattedSpoken
    } else {
      "$trimmedRightExisting $formattedSpoken"
    }

    return combined.take(maxLength)
  }
}

@Stable
class VoiceDictationController internal constructor(
  private val startAction: (String) -> Unit,
  private val stopAction: () -> Unit,
  isListeningProvider: () -> Boolean,
  partialTranscriptProvider: () -> String,
  soundLevelProvider: () -> Float
) {
  private val _isListening = isListeningProvider
  private val _partialTranscript = partialTranscriptProvider
  private val _soundLevel = soundLevelProvider

  val isListening: Boolean get() = _isListening()
  val partialTranscript: String get() = _partialTranscript()
  val soundLevel: Float get() = _soundLevel()

  fun toggle(prompt: String) {
    if (isListening) {
      stopAction()
    } else {
      startAction(prompt)
    }
  }

  fun stop() {
    stopAction()
  }
}

/**
 * Remembers an on-device Android speech-to-text controller supporting inline hands-free
 * [SpeechRecognizer] (with live partial results) and an automatic [RecognizerIntent] fallback.
 */
@Composable
fun rememberVoiceDictationController(
  onFinalTranscript: (String) -> Unit,
  onStatusMessage: (String) -> Unit
): VoiceDictationController {
  val context = LocalContext.current
  val currentOnFinal by rememberUpdatedState(onFinalTranscript)
  val currentOnMessage by rememberUpdatedState(onStatusMessage)

  var isListening by remember { mutableStateOf(false) }
  var partialTranscript by remember { mutableStateOf("") }
  var soundLevel by remember { mutableFloatStateOf(0f) }
  var pendingPrompt by remember { mutableStateOf<String?>(null) }

  val recognizerHolder = remember { arrayOfNulls<SpeechRecognizer>(1) }

  val permissionDeniedText = stringResource(R.string.defect_voice_permission_denied)
  val unavailableText = stringResource(R.string.defect_voice_unavailable)
  val noSpeechText = stringResource(R.string.defect_voice_no_speech)
  val genericErrorText = stringResource(R.string.defect_voice_error_generic)

  fun buildRecognizerIntent(prompt: String): Intent {
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(
        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
      )
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
      // Give field inspectors a generous pause window while inspecting a coach
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
    }
  }

  val fallbackLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    isListening = false
    partialTranscript = ""
    soundLevel = 0f
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()
      if (spoken.isNotBlank()) {
        currentOnFinal(spoken)
      } else {
        currentOnMessage(noSpeechText)
      }
    }
  }

  fun releaseRecognizer() {
    recognizerHolder[0]?.let { sr ->
      runCatching { sr.stopListening() }
      runCatching { sr.cancel() }
      runCatching { sr.destroy() }
    }
    recognizerHolder[0] = null
  }

  fun stopListeningInternal() {
    if (isListening) {
      recognizerHolder[0]?.let { sr ->
        runCatching { sr.stopListening() }
      }
      isListening = false
      partialTranscript = ""
      soundLevel = 0f
    }
  }

  fun launchIntentFallback(prompt: String) {
    val intent = buildRecognizerIntent(prompt)
    val canResolve = intent.resolveActivity(context.packageManager) != null
    if (!canResolve) {
      isListening = false
      partialTranscript = ""
      soundLevel = 0f
      currentOnMessage(unavailableText)
      return
    }
    runCatching {
      isListening = true
      fallbackLauncher.launch(intent)
    }.onFailure {
      isListening = false
      partialTranscript = ""
      soundLevel = 0f
      currentOnMessage(unavailableText)
    }
  }

  fun startInlineSpeechRecognizer(prompt: String) {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      launchIntentFallback(prompt)
      return
    }

    releaseRecognizer()
    val recognizer = runCatching {
      SpeechRecognizer.createSpeechRecognizer(context)
    }.getOrNull()

    if (recognizer == null) {
      launchIntentFallback(prompt)
      return
    }

    recognizerHolder[0] = recognizer
    recognizer.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        isListening = true
      }

      override fun onBeginningOfSpeech() {
        isListening = true
      }

      override fun onRmsChanged(rmsdB: Float) {
        // Normalize typical speech RMS range (-2 dB .. 10 dB) into 0f..1f
        soundLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
      }

      override fun onBufferReceived(buffer: ByteArray?) = Unit

      override fun onEndOfSpeech() {
        soundLevel = 0f
      }

      override fun onError(error: Int) {
        val bufferedPartial = partialTranscript.trim()
        isListening = false
        partialTranscript = ""
        soundLevel = 0f
        releaseRecognizer()

        // If we already captured partial words before a timeout, preserve them rather than discarding
        if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
          bufferedPartial.isNotBlank()
        ) {
          currentOnFinal(bufferedPartial)
          return
        }

        when (error) {
          SpeechRecognizer.ERROR_NO_MATCH,
          SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> currentOnMessage(noSpeechText)
          SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> currentOnMessage(permissionDeniedText)
          SpeechRecognizer.ERROR_CLIENT,
          SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> launchIntentFallback(prompt)
          else -> currentOnMessage(genericErrorText)
        }
      }

      override fun onResults(results: Bundle?) {
        val spoken = results
          ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          ?.firstOrNull()
          ?.trim()
          .orEmpty()
        isListening = false
        partialTranscript = ""
        soundLevel = 0f
        releaseRecognizer()

        if (spoken.isNotBlank()) {
          currentOnFinal(spoken)
        } else {
          currentOnMessage(noSpeechText)
        }
      }

      override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults
          ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          ?.firstOrNull()
          ?.trim()
          .orEmpty()
        if (partial.isNotBlank()) {
          partialTranscript = partial
        }
      }

      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })

    partialTranscript = ""
    soundLevel = 0f
    isListening = true
    runCatching {
      recognizer.startListening(buildRecognizerIntent(prompt))
    }.onFailure {
      releaseRecognizer()
      launchIntentFallback(prompt)
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    val prompt = pendingPrompt
    pendingPrompt = null
    if (granted && prompt != null) {
      startInlineSpeechRecognizer(prompt)
    } else if (!granted) {
      currentOnMessage(permissionDeniedText)
    }
  }

  fun startDictation(prompt: String) {
    val hasMicPermission = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    if (hasMicPermission) {
      startInlineSpeechRecognizer(prompt)
    } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
      pendingPrompt = prompt
      permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    } else {
      // Fallback system speech activity manages its own audio capture
      launchIntentFallback(prompt)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      releaseRecognizer()
    }
  }

  return remember {
    VoiceDictationController(
      startAction = { prompt -> startDictation(prompt) },
      stopAction = { stopListeningInternal() },
      isListeningProvider = { isListening },
      partialTranscriptProvider = { partialTranscript },
      soundLevelProvider = { soundLevel }
    )
  }
}

/**
 * High-contrast hands-free voice-to-text toggle button (48dp touch target) for defect logging.
 */
@Composable
fun VoiceRemarkToggleButton(
  isListening: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val cdText = stringResource(
    if (isListening) R.string.defect_voice_stop_cd else R.string.defect_voice_record_cd
  )
  if (isListening) {
    Button(
      onClick = onClick,
      enabled = enabled,
      shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = SignalCrimson,
        contentColor = Color.White
      ),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
      modifier = modifier
        .heightIn(min = 48.dp)
        .semantics { contentDescription = cdText }
    ) {
      Icon(
        imageVector = Icons.Filled.Stop,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.defect_voice_stop_button),
        fontWeight = FontWeight.Bold,
        maxLines = 1
      )
    }
  } else {
    OutlinedButton(
      onClick = onClick,
      enabled = enabled,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.3.dp, RailwayCobalt),
      colors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        contentColor = RailwayCobalt
      ),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
      modifier = modifier
        .heightIn(min = 48.dp)
        .semantics { contentDescription = cdText }
    ) {
      Icon(
        imageVector = Icons.Filled.Mic,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.defect_voice_record_button),
        fontWeight = FontWeight.Bold,
        maxLines = 1
      )
    }
  }
}

/**
 * Live hands-free listening status bar with pulsing mic indicator and real-time partial text.
 */
@Composable
fun VoiceListeningBanner(
  isListening: Boolean,
  partialTranscript: String,
  soundLevel: Float,
  onStopClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  AnimatedVisibility(visible = isListening, modifier = modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by infiniteTransition.animateFloat(
      initialValue = 0.94f,
      targetValue = 1.12f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "mic_pulse_scale"
    )
    val dynamicScale = (pulseScale + soundLevel * 0.16f).coerceIn(0.94f, 1.28f)

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = SignalCrimsonContainer.copy(alpha = 0.85f),
      border = BorderStroke(1.2.dp, SignalCrimson),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("defect_voice_listening_banner")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(34.dp)
            .scale(dynamicScale)
            .background(SignalCrimson, CircleShape)
        ) {
          Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = stringResource(R.string.defect_voice_listening_status),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = SignalCrimsonOnContainer
          )
          if (partialTranscript.isNotBlank()) {
            Text(
              text = stringResource(R.string.defect_voice_hearing_prefix, partialTranscript),
              style = MaterialTheme.typography.bodySmall,
              color = SignalCrimsonOnContainer,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Surface(
          onClick = onStopClick,
          shape = RoundedCornerShape(10.dp),
          color = SignalCrimson,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("defect_voice_banner_stop_btn")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
          ) {
            Text(
              text = stringResource(R.string.defect_voice_stop_button),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
        }
      }
    }
  }
}
