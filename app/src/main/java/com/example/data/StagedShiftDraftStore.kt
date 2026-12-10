package com.example.data

import android.content.Context
import com.example.model.DraftSlotEntry
import com.example.model.EmergencyOverrideLog
import com.example.model.MaintenanceRoad
import com.example.model.RakeCategory
import com.example.model.RoadScheduleEntry
import com.example.model.ScheduleGranularity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Locally staged (unsent / unsaved) daily rake schedule for a single date (YYYY-MM-DD).
 * Persisted on-device so Storemate (Edit with Approval) and Supervisors never lose in-progress
 * Road 1/2/3/Ext assignments when switching tabs or reopening the app before submitting.
 */
data class StagedRakeScheduleDraft(
  val scheduleDate: String = "",
  val roads: Map<String, RoadScheduleEntry> = emptyMap(),
  val remarks: String = ""
) {
  val assignedRoadCount: Int
    get() = MaintenanceRoad.entries.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  val assignedPrimaryRoadCount: Int
    get() = MaintenanceRoad.primaryRoads.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  val hasExtensionRoad: Boolean
    get() = roads[MaintenanceRoad.ROAD_4.name]?.rakeId?.isNotBlank() == true

  val roadCountSummary: String
    get() = if (hasExtensionRoad) "$assignedPrimaryRoadCount/3+Ext" else "$assignedPrimaryRoadCount/3"
}

/**
 * Snapshot of locally staged (unsaved) shift assignments, emergency overrides, and rake schedules,
 * keyed by date (YYYY-MM-DD).
 *
 * These entries live strictly on-device until the user explicitly taps Save or Send for Approval,
 * ensuring partial edits survive tab switches and app restarts.
 */
data class StagedShiftDraftSnapshot(
  val draftsByDate: Map<String, List<DraftSlotEntry>> = emptyMap(),
  val overridesByDate: Map<String, List<EmergencyOverrideLog>> = emptyMap(),
  val rakeSchedulesByDate: Map<String, StagedRakeScheduleDraft> = emptyMap()
) {
  val isEmpty: Boolean
    get() = draftsByDate.isEmpty() && overridesByDate.isEmpty() && rakeSchedulesByDate.isEmpty()
}

interface StagedShiftDraftStorage {
  fun load(): StagedShiftDraftSnapshot
  fun save(snapshot: StagedShiftDraftSnapshot)
}

/**
 * Disk-backed atomic JSON store for locally staged shift & rake schedule drafts.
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
        overridesByDate = snapshot.overridesByDate.filterKeys(::keepDate),
        rakeSchedulesByDate = snapshot.rakeSchedulesByDate.filterKeys(::keepDate)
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
    sb.append("\"version\":2,")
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
    sb.append("},\"rakeSchedulesByDate\":{")
    snapshot.rakeSchedulesByDate.entries.forEachIndexed { idx, (dateKey, draft) ->
      if (idx > 0) sb.append(',')
      appendJsonString(sb, dateKey)
      sb.append(':')
      appendRakeScheduleDraft(sb, draft)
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

    val rakeSchedulesMap = LinkedHashMap<String, StagedRakeScheduleDraft>()
    val rawRakeSchedules = root["rakeSchedulesByDate"] as? Map<*, *>
    rawRakeSchedules?.forEach { (k, v) ->
      val dateKey = k as? String ?: return@forEach
      val obj = v as? Map<*, *> ?: return@forEach
      val roadsObj = obj["roads"] as? Map<*, *>
      val parsedRoads = LinkedHashMap<String, RoadScheduleEntry>()
      roadsObj?.forEach { (rk, rv) ->
        val roadKey = (rk as? String)?.trim().orEmpty()
        val rObj = rv as? Map<*, *> ?: return@forEach
        if (roadKey.isBlank()) return@forEach
        val resolvedRoad = MaintenanceRoad.fromKey(roadKey)
        val canonicalKey = resolvedRoad?.name ?: roadKey
        parsedRoads[canonicalKey] = RoadScheduleEntry(
          road = canonicalKey,
          rakeId = rObj.str("rakeId"),
          rakeName = rObj.str("rakeName"),
          rakeCategory = rObj.str("rakeCategory").ifBlank { RakeCategory.EMU_3PHASE_12CAR.name },
          coachCount = rObj.longVal("coachCount"),
          granularity = rObj.str("granularity").ifBlank { ScheduleGranularity.BASIC_UNIT_WISE.name },
          itemSchedules = rObj.strMap("itemSchedules"),
          itemLabels = rObj.strMap("itemLabels"),
          remarks = rObj.str("remarks"),
          startEnd = rObj.str("startEnd"),
          finishEnd = rObj.str("finishEnd"),
          extensionOf = rObj.str("extensionOf")
        )
      }
      rakeSchedulesMap[dateKey] = StagedRakeScheduleDraft(
        scheduleDate = obj.str("scheduleDate").ifBlank { dateKey },
        roads = parsedRoads,
        remarks = obj.str("remarks")
      )
    }

    return StagedShiftDraftSnapshot(
      draftsByDate = draftsMap,
      overridesByDate = overridesMap,
      rakeSchedulesByDate = rakeSchedulesMap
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

  private fun appendRakeScheduleDraft(sb: StringBuilder, draft: StagedRakeScheduleDraft) {
    sb.append('{')
    appendField(sb, "scheduleDate", draft.scheduleDate, first = true)
    appendField(sb, "remarks", draft.remarks)
    sb.append(",\"roads\":{")
    draft.roads.entries.forEachIndexed { idx, (roadKey, entry) ->
      if (idx > 0) sb.append(',')
      appendJsonString(sb, roadKey)
      sb.append(':')
      appendRoadEntry(sb, entry)
    }
    sb.append("}}")
  }

  private fun appendRoadEntry(sb: StringBuilder, entry: RoadScheduleEntry) {
    sb.append('{')
    appendField(sb, "road", entry.road, first = true)
    appendField(sb, "rakeId", entry.rakeId)
    appendField(sb, "rakeName", entry.rakeName)
    appendField(sb, "rakeCategory", entry.rakeCategory)
    sb.append(",\"coachCount\":").append(entry.coachCount)
    appendField(sb, "granularity", entry.granularity)
    appendField(sb, "remarks", entry.remarks)
    appendField(sb, "startEnd", entry.startEnd)
    appendField(sb, "finishEnd", entry.finishEnd)
    appendField(sb, "extensionOf", entry.extensionOf)
    sb.append(",\"itemSchedules\":")
    appendStringMap(sb, entry.itemSchedules)
    sb.append(",\"itemLabels\":")
    appendStringMap(sb, entry.itemLabels)
    sb.append('}')
  }

  private fun appendStringMap(sb: StringBuilder, map: Map<String, String>) {
    sb.append('{')
    map.entries.forEachIndexed { idx, (k, v) ->
      if (idx > 0) sb.append(',')
      appendJsonString(sb, k)
      sb.append(':')
      appendJsonString(sb, v)
    }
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

  private fun Map<*, *>.strMap(key: String): Map<String, String> {
    val raw = this[key] as? Map<*, *> ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    raw.forEach { (k, v) ->
      val ks = k as? String ?: return@forEach
      val vs = v as? String ?: v?.toString().orEmpty()
      out[ks] = vs
    }
    return out
  }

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
