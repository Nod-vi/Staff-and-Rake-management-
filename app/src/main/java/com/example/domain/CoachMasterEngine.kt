package com.example.domain

import com.example.model.CoachAttachmentInfo
import com.example.model.CoachMasterRecord
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.RakeLastMaintenanceDates
import com.example.model.RakeScheduleEngine
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure domain logic for Coach Master:
 * - Uniqueness & deduplication (compares fullCoachNumber when short coachNumber collides,
 *   e.g. 26B / 401026B vs 26B / 104626B, or 61B / 038161 vs 61B / 028161)
 * - Seeding all coaches from existing rake formations without duplication
 * - Resolving attached vs detached/spare status and effective maintenance dates
 * - Filtering available detached coaches of matching RakeCategory for formation dropdowns
 */
object CoachMasterEngine {

  private val FULL_COACH_REMARK_REGEX = Regex(
    """([0-9A-Za-z]{2,12})\s+full\s+coach\s+no\.?\s*([0-9A-Za-z]{4,20})(?:\s*\(([^)]+)\))?""",
    RegexOption.IGNORE_CASE
  )

  private val NON_ALNUM_REGEX = Regex("[^A-Z0-9]")

  fun normalizeToken(raw: String?): String =
    raw.orEmpty().trim().uppercase().replace(NON_ALNUM_REGEX, "")

  fun deterministicIdFor(
    category: RakeCategory,
    coachNumber: String,
    fullCoachNumber: String,
    altNumber: String = ""
  ): String {
    val catToken = category.name.lowercase().replace("_", "")
    val fullToken = normalizeToken(fullCoachNumber).lowercase()
    val shortToken = normalizeToken(coachNumber).lowercase()
    val altToken = normalizeToken(altNumber).lowercase()
    val key = when {
      fullToken.isNotBlank() && fullToken != shortToken -> "${shortToken}_${fullToken}"
      altToken.isNotBlank() -> "${shortToken}_${altToken}"
      else -> shortToken
    }.ifBlank { "unknown" }
    return "cm_${catToken}_$key".take(120)
  }

  /**
   * Parses known full coach numbers from rake remarks such as:
   * - "61B full coach no. 038161 (13B)"
   * - "61B full coach no. 028161 (4B)"
   */
  fun extractFullNumbersFromRemarks(remarks: String): Map<String, String> {
    if (remarks.isBlank()) return emptyMap()
    val map = linkedMapOf<String, String>()
    FULL_COACH_REMARK_REGEX.findAll(remarks).forEach { match ->
      val shortNum = normalizeToken(match.groupValues[1])
      val fullNum = match.groupValues[2].trim().uppercase()
      val altNum = normalizeToken(match.groupValues.getOrNull(3))
      if (shortNum.isNotBlank() && fullNum.isNotBlank()) {
        if (altNum.isNotBlank()) {
          map["$shortNum|$altNum"] = fullNum
        }
        map.putIfAbsent(shortNum, fullNum)
      }
    }
    return map
  }

  /**
   * Two coaches collide (are duplicates) when:
   * 1) Both have non-blank fullCoachNumber and they are equal, OR
   * 2) Both have the same short coachNumber AND:
   *    - Neither has a distinct fullCoachNumber to tell them apart (both blank, or one blank), OR
   *    - Both have equal fullCoachNumber.
   * Two coaches with the SAME short coachNumber (e.g. "26B") and DIFFERENT non-blank
   * fullCoachNumbers (e.g. "401026B" vs "104626B") are explicitly NOT duplicates.
   */
  fun areSameCoach(
    firstNumber: String,
    firstFull: String,
    secondNumber: String,
    secondFull: String
  ): Boolean {
    val n1 = normalizeToken(firstNumber)
    val n2 = normalizeToken(secondNumber)
    val f1 = normalizeToken(firstFull)
    val f2 = normalizeToken(secondFull)

    if (f1.isNotBlank() && f2.isNotBlank()) {
      return f1 == f2
    }
    if (f1.isNotBlank() && n2.isNotBlank() && f1 == n2) {
      return true
    }
    if (f2.isNotBlank() && n1.isNotBlank() && f2 == n1) {
      return true
    }
    if (n1.isNotBlank() && n1 == n2) {
      return true
    }
    return false
  }

  fun findDuplicate(
    candidate: CoachMasterRecord,
    existingCoaches: List<CoachMasterRecord>,
    ignoreId: String = ""
  ): CoachMasterRecord? {
    val candNum = normalizeToken(candidate.coachNumber)
    val candFull = normalizeToken(candidate.fullCoachNumber)
    if (candNum.isBlank() && candFull.isBlank()) return null

    return existingCoaches.firstOrNull { existing ->
      if (ignoreId.isNotBlank() && existing.id == ignoreId) return@firstOrNull false
      areSameCoach(
        firstNumber = candidate.coachNumber,
        firstFull = candidate.fullCoachNumber,
        secondNumber = existing.coachNumber,
        secondFull = existing.fullCoachNumber
      )
    }
  }

  fun matchesRakeCoach(master: CoachMasterRecord, rakeCoach: RakeCoach): Boolean {
    val mf = normalizeToken(master.fullCoachNumber)
    val rf = normalizeToken(rakeCoach.fullCoachNumber)
    if (mf.isNotBlank() && rf.isNotBlank()) {
      return mf == rf
    }
    val mn = normalizeToken(master.coachNumber)
    val rn = normalizeToken(rakeCoach.coachNumber)
    if (mn.isBlank() || mn != rn) return false
    val ma = normalizeToken(master.altNumber)
    val ra = normalizeToken(rakeCoach.altNumber)
    if (ma.isNotBlank() && ra.isNotBlank()) {
      return ma == ra
    }
    return true
  }

  /**
   * Builds a de-duplicated list of CoachMasterRecord entries from [rakes] that are not
   * yet present in [existingCoaches].
   */
  fun extractMissingCoachesFromRakes(
    rakes: List<RakeFormation>,
    existingCoaches: List<CoachMasterRecord>,
    maintenanceByRakeKey: Map<String, RakeLastMaintenanceDates> = emptyMap(),
    userId: String = "ppio_main"
  ): List<CoachMasterRecord> {
    val tracked = existingCoaches.toMutableList()
    val created = mutableListOf<CoachMasterRecord>()

    rakes.forEach { rake ->
      val rakeKey = rake.id.ifBlank { rake.rakeName }
      val maint = maintenanceByRakeKey[rakeKey] ?: RakeLastMaintenanceDates(
        lastIaDate = RakeScheduleEngine.normalizeIsoDate(rake.lastIaDate),
        lastIcDate = RakeScheduleEngine.normalizeIsoDate(rake.lastIcDate),
        lastPohDate = RakeScheduleEngine.normalizeIsoDate(rake.lastPohDate)
      )
      val remarkFullNumbers = extractFullNumbersFromRemarks(rake.remarks)
      val effIa = RakeScheduleEngine.maxIsoDate(rake.lastIaDate, maint.lastIaDate)
      val effIc = RakeScheduleEngine.maxIsoDate(rake.lastIcDate, maint.lastIcDate)
      val effPoh = RakeScheduleEngine.maxIsoDate(rake.lastPohDate, maint.lastPohDate)

      rake.sortedCoaches.forEach { coach ->
        val cleanNum = coach.coachNumber.trim().take(24)
        if (cleanNum.isBlank()) return@forEach

        val shortNorm = normalizeToken(cleanNum)
        val altNorm = normalizeToken(coach.altNumber)
        val inferredFull = coach.fullCoachNumber.trim().ifBlank {
          remarkFullNumbers["$shortNorm|$altNorm"]
            ?: remarkFullNumbers[shortNorm]
            ?: if (shortNorm.length >= 6 && coach.altNumber.isNotBlank()) cleanNum else ""
        }.take(32)

        val candidate = CoachMasterRecord(
          id = deterministicIdFor(
            category = rake.categoryEnum,
            coachNumber = cleanNum,
            fullCoachNumber = inferredFull,
            altNumber = coach.altNumber
          ),
          userId = userId,
          coachNumber = cleanNum,
          fullCoachNumber = inferredFull,
          coachType = coach.coachRoleEnum.name,
          rakeCategory = rake.categoryEnum.name,
          altNumber = coach.altNumber.trim().take(24),
          make = rake.make.trim().take(30),
          tcasFitted = rake.tcasFitted && coach.coachRoleEnum.isDrivingCab,
          endTag = coach.endTag.trim().take(16),
          lastPohDate = effPoh,
          pohDueDate = "",
          lastIaDate = effIa,
          lastIcDate = effIc,
          remarks = ""
        )

        val dup = findDuplicate(candidate, tracked)
        if (dup == null) {
          // Ensure unique deterministic ID even if somehow colliding
          val existingIds = tracked.map { it.id }.toSet()
          var finalId = candidate.id
          var suffix = 2
          while (finalId in existingIds) {
            finalId = "${candidate.id.take(115)}_$suffix"
            suffix++
          }
          val uniqueRecord = candidate.copy(id = finalId)
          tracked.add(uniqueRecord)
          created.add(uniqueRecord)
        }
      }
    }
    return created
  }

  /**
   * Computes which rake formation each Coach Master record is currently running in.
   * Any coach ID absent from the returned map is considered DETACHED / SPARE.
   */
  fun buildAttachmentMap(
    coachMaster: List<CoachMasterRecord>,
    rakes: List<RakeFormation>,
    maintenanceByRakeKey: Map<String, RakeLastMaintenanceDates> = emptyMap()
  ): Map<String, CoachAttachmentInfo> {
    if (coachMaster.isEmpty() || rakes.isEmpty()) return emptyMap()
    val result = linkedMapOf<String, CoachAttachmentInfo>()
    val byShort = coachMaster.groupBy { normalizeToken(it.coachNumber) }
    val byFull = coachMaster
      .filter { normalizeToken(it.fullCoachNumber).isNotBlank() }
      .associateBy { normalizeToken(it.fullCoachNumber) }

    rakes.forEach { rake ->
      val rakeKey = rake.id.ifBlank { rake.rakeName }
      val maint = maintenanceByRakeKey[rakeKey] ?: RakeLastMaintenanceDates()
      val effIa = RakeScheduleEngine.maxIsoDate(rake.lastIaDate, maint.lastIaDate)
      val effIc = RakeScheduleEngine.maxIsoDate(rake.lastIcDate, maint.lastIcDate)
      val effPoh = RakeScheduleEngine.maxIsoDate(rake.lastPohDate, maint.lastPohDate)
      val remarkFullNumbers = extractFullNumbersFromRemarks(rake.remarks)

      rake.sortedCoaches.forEach { rc ->
        val rcShort = normalizeToken(rc.coachNumber)
        val rcAlt = normalizeToken(rc.altNumber)
        val rcFull = normalizeToken(
          rc.fullCoachNumber.ifBlank {
            remarkFullNumbers["$rcShort|$rcAlt"] ?: remarkFullNumbers[rcShort].orEmpty()
          }
        )

        val matchedMaster = when {
          rcFull.isNotBlank() && byFull.containsKey(rcFull) -> byFull[rcFull]
          else -> {
            val candidates = byShort[rcShort].orEmpty().filter { it.id !in result }
            candidates.firstOrNull { master ->
              val ma = normalizeToken(master.altNumber)
              val rcA = normalizeToken(rc.altNumber)
              ma.isNotBlank() && rcA.isNotBlank() && ma == rcA
            } ?: candidates.firstOrNull { it.rakeCategoryEnum == rake.categoryEnum }
              ?: candidates.firstOrNull()
          }
        }

        if (matchedMaster != null && matchedMaster.id !in result) {
          result[matchedMaster.id] = CoachAttachmentInfo(
            rakeId = rake.id,
            rakeName = rake.rakeName,
            position = rc.position.toInt(),
            category = rake.categoryEnum,
            effectiveLastIaDate = effIa,
            effectiveLastIcDate = effIc,
            effectiveLastPohDate = effPoh
          )
        }
      }
    }
    return result
  }

  /**
   * Returns coaches from Coach Master eligible for a formation slot dropdown:
   * - Strictly same [category] as the formation being created/edited
   * - Excludes coaches already running in any OTHER formation
   * - Excludes coaches already selected in another slot of the current dialog
   * - Always keeps the slot's own current coach selectable
   * - Sorts matching [slotRole] first, then natural coach number order
   */
  fun availableCoachesForSlot(
    coachMaster: List<CoachMasterRecord>,
    allRakes: List<RakeFormation>,
    category: RakeCategory,
    slotRole: com.example.model.CoachRole,
    editingRakeId: String,
    currentSlotCoach: RakeCoach,
    otherSlotsInDialog: List<RakeCoach>,
    maintenanceByRakeKey: Map<String, RakeLastMaintenanceDates> = emptyMap()
  ): List<CoachMasterRecord> {
    val otherRakes = if (editingRakeId.isNotBlank()) {
      allRakes.filterNot { it.id == editingRakeId }
    } else {
      allRakes
    }
    val attachedInOtherRakes = buildAttachmentMap(coachMaster, otherRakes, maintenanceByRakeKey).keys

    return coachMaster
      .filter { master ->
        val isCurrentSlotMatch = (currentSlotCoach.coachNumber.isNotBlank() || currentSlotCoach.fullCoachNumber.isNotBlank()) &&
          matchesRakeCoach(master, currentSlotCoach)
        if (isCurrentSlotMatch) return@filter true
        if (master.rakeCategoryEnum != category) return@filter false
        if (master.id in attachedInOtherRakes) return@filter false
        val usedInOtherSlot = otherSlotsInDialog.any { other ->
          (other.coachNumber.isNotBlank() || other.fullCoachNumber.isNotBlank()) &&
            matchesRakeCoach(master, other)
        }
        !usedInOtherSlot
      }
      .sortedWith(
        compareBy<CoachMasterRecord>(
          { if (it.coachRoleEnum == slotRole) 0 else 1 },
          { naturalSortKey(it.coachNumber) },
          { it.fullCoachNumber.uppercase() }
        )
      )
  }

  fun naturalSortKey(raw: String): String {
    val trimmed = raw.trim().uppercase()
    val digits = trimmed.takeWhile { it.isDigit() }
    val rest = trimmed.drop(digits.length)
    return if (digits.isNotEmpty()) {
      digits.padStart(10, '0') + rest
    } else {
      "9999999999$trimmed"
    }
  }

  fun matchesQuery(
    coach: CoachMasterRecord,
    attachment: CoachAttachmentInfo?,
    rawQuery: String
  ): Boolean {
    val q = rawQuery.trim()
    if (q.isBlank()) return true
    if (coach.coachNumber.contains(q, ignoreCase = true)) return true
    if (coach.fullCoachNumber.contains(q, ignoreCase = true)) return true
    if (coach.altNumber.contains(q, ignoreCase = true)) return true
    if (coach.coachRoleEnum.code.contains(q, ignoreCase = true)) return true
    if (coach.rakeCategoryEnum.label.contains(q, ignoreCase = true)) return true
    if (coach.make.contains(q, ignoreCase = true)) return true
    if (coach.remarks.contains(q, ignoreCase = true)) return true
    if (coach.endTag.contains(q, ignoreCase = true)) return true
    if (attachment != null && attachment.rakeName.contains(q, ignoreCase = true)) return true
    if (attachment == null && (q.equals("spare", ignoreCase = true) || q.equals("detached", ignoreCase = true))) return true
    if (q.equals("TCAS", ignoreCase = true) && coach.tcasFitted) return true
    return false
  }

  enum class PohDueStatus { NONE, OK, DUE_SOON, OVERDUE }

  fun pohDueStatus(pohDueDateIso: String, today: LocalDate = LocalDate.now()): PohDueStatus {
    val norm = RakeScheduleEngine.normalizeIsoDate(pohDueDateIso)
    if (norm.isBlank()) return PohDueStatus.NONE
    val dueDate = runCatching { LocalDate.parse(norm) }.getOrNull() ?: return PohDueStatus.NONE
    val daysUntil = ChronoUnit.DAYS.between(today, dueDate)
    return when {
      daysUntil < 0 -> PohDueStatus.OVERDUE
      daysUntil <= 30 -> PohDueStatus.DUE_SOON
      else -> PohDueStatus.OK
    }
  }
}
