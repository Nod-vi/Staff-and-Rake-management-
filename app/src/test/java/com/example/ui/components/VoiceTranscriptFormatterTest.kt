package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceTranscriptFormatterTest {

  @Test
  fun mergeTranscript_emptyExisting_capitalizesFirstCharacter() {
    val result = VoiceTranscriptFormatter.mergeTranscript(
      existingText = "",
      spokenText = "  door closing sensor faulty in coach 4  "
    )
    assertEquals("Door closing sensor faulty in coach 4", result)
  }

  @Test
  fun mergeTranscript_appendsWithSingleSpace() {
    val result = VoiceTranscriptFormatter.mergeTranscript(
      existingText = "Brake binding observed",
      spokenText = "on trailing bogie"
    )
    assertEquals("Brake binding observed on trailing bogie", result)
  }

  @Test
  fun mergeTranscript_afterSentencePunctuation_capitalizesNextPhrase() {
    val result = VoiceTranscriptFormatter.mergeTranscript(
      existingText = "AC unit tripped.",
      spokenText = "check MCB panel"
    )
    assertEquals("AC unit tripped. Check MCB panel", result)
  }

  @Test
  fun mergeTranscript_respectsMaxLength() {
    val result = VoiceTranscriptFormatter.mergeTranscript(
      existingText = "1234567890",
      spokenText = "abcdef",
      maxLength = 14
    )
    assertEquals("1234567890 abc", result)
  }

  @Test
  fun mergeTranscript_blankSpoken_preservesExisting() {
    val result = VoiceTranscriptFormatter.mergeTranscript(
      existingText = "Wiper blade damaged",
      spokenText = "   "
    )
    assertEquals("Wiper blade damaged", result)
  }
}
