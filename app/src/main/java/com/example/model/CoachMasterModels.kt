package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CoachMasterRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val coachNumber: String = "",
  val fullCoachNumber: String = "",
  val coachType: String = CoachRole.TC.name,
  val rakeCategory: String = RakeCategory.EMU_3PHASE_12CAR.name,
  val altNumber: String = "",
  val make: String = "",
  val tcasFitted: Boolean = false,
  val endTag: String = "",
  val lastPohDate: String = "",
  val pohDueDate: String = "",
  val lastIaDate: String = "",
  val lastIcDate: String = "",
  val remarks: String = "",
  val updatedByUid: String = "",
  val updatedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude
  val coachRoleEnum: CoachRole get() = CoachRole.fromRaw(coachType)

  @get:Exclude
  val rakeCategoryEnum: RakeCategory get() = RakeCategory.fromRaw(rakeCategory)

  @get:Exclude
  val displayTitle: String
    get() {
      val shortNum = coachNumber.trim()
      val fullNum = fullCoachNumber.trim()
      return when {
        shortNum.isNotBlank() && fullNum.isNotBlank() && !fullNum.equals(shortNum, ignoreCase = true) ->
          "$shortNum ($fullNum)"
        shortNum.isNotBlank() -> shortNum
        else -> fullNum
      }
    }

  fun toRakeCoach(position: Long, fallbackEndTag: String = ""): RakeCoach = RakeCoach(
    position = position,
    coachNumber = coachNumber.trim().take(24),
    coachType = coachRoleEnum.name,
    altNumber = altNumber.trim().take(24),
    endTag = endTag.trim().ifBlank { fallbackEndTag.trim() }.take(16),
    fullCoachNumber = fullCoachNumber.trim().take(32)
  )
}

data class CoachAttachmentInfo(
  val rakeId: String,
  val rakeName: String,
  val position: Int,
  val category: RakeCategory,
  val effectiveLastIaDate: String = "",
  val effectiveLastIcDate: String = "",
  val effectiveLastPohDate: String = ""
)
