package com.example.data

import android.content.Context
import com.example.model.DraftSlotEntry
import com.example.model.EmergencyOverrideLog
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Snapshot of locally staged (unsaved) shift assignments and emergency overrides,
 * keyed by dutyDate (YYYY-MM-DD).
 *
 * These entries live strictly on-device until the user explicitly taps Save Shifts
 * (or Supervisor approves a Storemate's draft), ensuring partial shift edits survive
 * app restarts without prematurely appearing in Duties or Dashboard.
 */
data class StagedShiftDraftSnapshot(
  val draftsByDate: Map<String, List<DraftSlotEntry>> = emptyMap(),
  val overridesByDate: Map<String, List<EmergencyOverrideLog>> = emptyMap()
) {
  val isEmpty: Boolean
    get() = draftsByDate.isEmpty() && overridesByDate.isEmpty()
}

interface StagedShiftDraftStorage {
  fun load(): StagedShiftDraftSnapshot
  fun save(snapshot: StagedShiftDraftSnapshot)
}

/**
 * Disk-backed atomic JSON store for locally staged shift drafts.
 * Uses pure-Kotlin JSON serialization so it runs identically on Android and pure-JVM tests.
 */
class FileStagedShiftDraftStorage(
  private val storageFile: File
) : StagedShiftDraftStorage {

  private val ioLock = Any()

  constructor(context: Context, scopeKey: String) : this(
    File(
      context.applicationContext.filesDir,
      "staged_shift_drafts_${sanitizeScopeKey(scopeKey)}.json"
    )
  )

  override fun load(): StagedShiftDraftSnapshot = synchronized(ioLock) {
    if (!storageFile.exists()) return StagedShiftDraftSnapshot()
    return runCatching {
      val raw = storageFile.readText(Charsets.UTF_8)
      StagedShiftDraftCodec.decode(raw)
    }.getOrDefault(StagedShiftDraftSnapshot())
  }

  override fun save(snapshot: StagedShiftDraftSnapshot) {
    synchronized(ioLock) {
      runCatching {
        if (snapshot.isEmpty) {
          if (storageFile.exists()) {
            storageFile.delete()
          }
          return@synchronized
        }
        storageFile.parentFile?.mkdirs()
        val payload = StagedShiftDraftCodec.encode(snapshot).toByteArray(Charsets.UTF_8)
        val tempFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
          fos.write(payload)
          fos.flush()
          runCatching { fos.fd.sync() }
        }
        if (!tempFile.renameTo(storageFile)) {
          FileOutputStream(storageFile).use { fos ->
            fos.write(payload)
            fos.flush()
            runCatching { fos.fd.sync() }
          }
          tempFile.delete()
        }
      }
    }
  }

  companion object {
    fun sanitizeScopeKey(scopeKey: String): String {
      val cleaned = scopeKey.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
      return cleaned.ifBlank { "default" }.take(80)
    }

    fun pruneOlderThan(
      snapshot: StagedShiftDraftSnapshot,
      cutoffDate: LocalDate
    ): StagedShiftDraftSnapshot {
      fun keepDate(dateKey: String): Boolean {
        val parsed = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return false
        return !parsed.isBefore(cutoffDate)
      }
      return StagedShiftDraftSnapshot(
        draftsByDate = snapshot.draftsByDate.filterKeys(::keepDate),
        overridesByDate = snapshot.overridesByDate.filterKeys(::keepDate)
      )
    }
  }
}

/**
 * Dependency-free JSON codec for [StagedShiftDraftSnapshot].
 */
object StagedShiftDraftCodec {

  fun encode(snapshot: StagedShiftDraftSnapshot): String {
    val sb = StringBuilder(512)
    sb.append('{')
    sb.append("\"version\":1,")
    sb.append("\"draftsByDate\":{")
    snapshot.draftsByDate.entries.forEachIndexed { idx, (dateKey, slots) ->
      if (idx > 0) sb.append(',')
      appendJsonString(sb, dateKey)
      sb.append(":[")
      slots.forEachIndexed { slotIdx, slot ->
        if (slotIdx > 0) sb.append(',')
        appendDraftSlot(sb, slot)
      }
      sb.append(']')
    }
    sb.append("},\"overridesByDate\":{")
    snapshot.overridesByDate.entries.forEachIndexed { idx, (dateKey, overrides) ->
      if (idx > 0) sb.append(',')
      appendJsonString(sb, dateKey)
      sb.append(":[")
      overrides.forEachIndexed { ovIdx, log ->
        if (ovIdx > 0) sb.append(',')
        appendOverrideLog(sb, log)
      }
      sb.append(']')
    }
    sb.append("}}")
    return sb.toString()
  }

  fun decode(rawJson: String): StagedShiftDraftSnapshot {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) return StagedShiftDraftSnapshot()
    val root = JsonReader(trimmed).readValue() as? Map<*, *> ?: return StagedShiftDraftSnapshot()

    val draftsMap = LinkedHashMap<String, List<DraftSlotEntry>>()
    val rawDrafts = root["draftsByDate"] as? Map<*, *>
    rawDrafts?.forEach { (k, v) ->
      val dateKey = k as? String ?: return@forEach
      val arr = v as? List<*> ?: return@forEach
      val entries = arr.mapNotNull { item ->
        val obj = item as? Map<*, *> ?: return@mapNotNull null
        DraftSlotEntry(
          slotId = obj.str("slotId"),
          date = obj.str("date"),
          shiftType = obj.str("shiftType"),
          dutyArea = obj.str("dutyArea"),
          roleType = obj.str("roleType"),
          slotIndex = obj.longVal("slotIndex"),
          staffId = obj.str("staffId"),
          staffName = obj.str("staffName"),
          isEmergencyOverride = obj.boolVal("isEmergencyOverride"),
          overrideReason = obj.str("overrideReason")
        )
      }
      draftsMap[dateKey] = entries
    }

    val overridesMap = LinkedHashMap<String, List<EmergencyOverrideLog>>()
    val rawOverrides = root["overridesByDate"] as? Map<*, *>
    rawOverrides?.forEach { (k, v) ->
      val dateKey = k as? String ?: return@forEach
      val arr = v as? List<*> ?: return@forEach
      val logs = arr.mapNotNull { item ->
        val obj = item as? Map<*, *> ?: return@mapNotNull null
        EmergencyOverrideLog(
          id = obj.str("id"),
          userId = obj.str("userId"),
          date = obj.str("date"),
          shiftType = obj.str("shiftType"),
          dutyArea = obj.str("dutyArea"),
          staffId = obj.str("staffId"),
          staffName = obj.str("staffName"),
          conflictSummary = obj.str("conflictSummary"),
          reason = obj.str("reason")
        )
      }
      if (logs.isNotEmpty()) {
        overridesMap[dateKey] = logs
      }
    }

    return StagedShiftDraftSnapshot(
      draftsByDate = draftsMap,
      overridesByDate = overridesMap
    )
  }

  private fun appendDraftSlot(sb: StringBuilder, entry: DraftSlotEntry) {
    sb.append('{')
    appendField(sb, "slotId", entry.slotId, first = true)
    appendField(sb, "date", entry.date)
    appendField(sb, "shiftType", entry.shiftType)
    appendField(sb, "dutyArea", entry.dutyArea)
    appendField(sb, "roleType", entry.roleType)
    sb.append(",\"slotIndex\":").append(entry.slotIndex)
    appendField(sb, "staffId", entry.staffId)
    appendField(sb, "staffName", entry.staffName)
    sb.append(",\"isEmergencyOverride\":").append(entry.isEmergencyOverride)
    appendField(sb, "overrideReason", entry.overrideReason)
    sb.append('}')
  }

  private fun appendOverrideLog(sb: StringBuilder, log: EmergencyOverrideLog) {
    sb.append('{')
    appendField(sb, "id", log.id, first = true)
    appendField(sb, "userId", log.userId)
    appendField(sb, "date", log.date)
    appendField(sb, "shiftType", log.shiftType)
    appendField(sb, "dutyArea", log.dutyArea)
    appendField(sb, "staffId", log.staffId)
    appendField(sb, "staffName", log.staffName)
    appendField(sb, "conflictSummary", log.conflictSummary)
    appendField(sb, "reason", log.reason)
    sb.append('}')
  }

  private fun appendField(sb: StringBuilder, name: String, value: String, first: Boolean = false) {
    if (!first) sb.append(',')
    appendJsonString(sb, name)
    sb.append(':')
    appendJsonString(sb, value)
  }

  private fun appendJsonString(sb: StringBuilder, value: String) {
    sb.append('"')
    for (ch in value) {
      when (ch) {
        '"' -> sb.append("\\\"")
        '\\' -> sb.append("\\\\")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append("\\u%04x".format(ch.code))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    sb.append('"')
  }

  private fun Map<*, *>.str(key: String): String = (this[key] as? String).orEmpty()

  private fun Map<*, *>.longVal(key: String): Long = when (val v = this[key]) {
    is Number -> v.toLong()
    is String -> v.toLongOrNull() ?: 0L
    else -> 0L
  }

  private fun Map<*, *>.boolVal(key: String): Boolean = when (val v = this[key]) {
    is Boolean -> v
    is String -> v.equals("true", ignoreCase = true)
    else -> false
  }

  private class JsonReader(private val src: String) {
    private var pos = 0

    fun readValue(): Any? {
      skipWhitespace()
      if (pos >= src.length) return null
      return when (val ch = src[pos]) {
        '{' -> readObject()
        '[' -> readArray()
        '"' -> readString()
        't', 'f' -> readBoolean()
        'n' -> readNull()
        '-', in '0'..'9' -> readNumber()
        else -> throw IllegalArgumentException("Unexpected JSON token '$ch' at $pos")
      }
    }

    private fun readObject(): Map<String, Any?> {
      pos++ // '{'
      val map = LinkedHashMap<String, Any?>()
      skipWhitespace()
      if (pos < src.length && src[pos] == '}') {
        pos++
        return map
      }
      while (pos < src.length) {
        skipWhitespace()
        val key = readString()
        skipWhitespace()
        expect(':')
        val value = readValue()
        map[key] = value
        skipWhitespace()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          expect('}')
          break
        }
      }
      return map
    }

    private fun readArray(): List<Any?> {
      pos++ // '['
      val list = ArrayList<Any?>()
      skipWhitespace()
      if (pos < src.length && src[pos] == ']') {
        pos++
        return list
      }
      while (pos < src.length) {
        list.add(readValue())
        skipWhitespace()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          expect(']')
          break
        }
      }
      return list
    }

    private fun readString(): String {
      expect('"')
      val sb = StringBuilder()
      while (pos < src.length) {
        val ch = src[pos++]
        if (ch == '"') return sb.toString()
        if (ch == '\\') {
          if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
          when (val esc = src[pos++]) {
            '"' -> sb.append('"')
            '\\' -> sb.append('\\')
            '/' -> sb.append('/')
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              val hex = src.substring(pos, (pos + 4).coerceAtMost(src.length))
              sb.append(hex.toInt(16).toChar())
              pos += 4
            }
            else -> sb.append(esc)
          }
        } else {
          sb.append(ch)
        }
      }
      throw IllegalArgumentException("Unterminated string")
    }

    private fun readBoolean(): Boolean {
      return if (src.startsWith("true", pos)) {
        pos += 4
        true
      } else if (src.startsWith("false", pos)) {
        pos += 5
        false
      } else {
        throw IllegalArgumentException("Invalid boolean at $pos")
      }
    }

    private fun readNull(): Any? {
      if (src.startsWith("null", pos)) {
        pos += 4
        return null
      }
      throw IllegalArgumentException("Invalid null at $pos")
    }

    private fun readNumber(): Number {
      val start = pos
      if (src[pos] == '-') pos++
      while (pos < src.length && src[pos] in '0'..'9') pos++
      var isFloat = false
      if (pos < src.length && src[pos] == '.') {
        isFloat = true
        pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
      }
      if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
        isFloat = true
        pos++
        if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
      }
      val token = src.substring(start, pos)
      return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun skipWhitespace() {
      while (pos < src.length && src[pos] in charArrayOf(' ', '\n', '\r', '\t')) {
        pos++
      }
    }

    private fun expect(expected: Char) {
      if (pos >= src.length || src[pos] != expected) {
        throw IllegalArgumentException("Expected '$expected' at $pos")
      }
      pos++
    }
  }
}
