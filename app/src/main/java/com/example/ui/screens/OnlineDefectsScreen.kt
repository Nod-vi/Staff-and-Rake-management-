package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.CoachRole
import com.example.model.DefectSeverity
import com.example.model.DefectStatus
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.ResolvedRoleAccess
import com.example.model.StaffMember
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer

private enum class DefectStatusFilter(val label: String) {
  OPEN("Open"),
  RESOLVED("Resolved"),
  ALL("All")
}

private enum class DefectScopeFilter(val label: String) {
  ALL_RAKES("All Rakes"),
  SELECTED_RAKE("Selected Rake"),
  SELECTED_COACH("Selected Coach")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineDefectsScreen(
  rakes: List<RakeFormation>,
  defects: List<OnlineDefectRecord>,
  roleAccess: ResolvedRoleAccess,
  linkedStaff: StaffMember?,
  currentActorUid: String,
  isBusy: Boolean,
  onLogDefect: (RakeFormation, RakeCoach, String, DefectSeverity) -> Unit,
  onResolveOrReopenDefect: (OnlineDefectRecord, Boolean, String) -> Unit,
  onDeleteDefect: (OnlineDefectRecord) -> Unit,
  onNotifyMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val canLogDefects = remember(roleAccess, linkedStaff) {
    OnlineDefectEngine.canLogOnlineDefects(roleAccess, linkedStaff)
  }
  val isStationDutyAccessOnly = remember(roleAccess, linkedStaff) {
    !roleAccess.canLogDefects && linkedStaff?.stationDuty == true
  }
  val canDeleteDefects = roleAccess.canManageDefects

  var selectedRakeId by rememberSaveable { mutableStateOf("") }
  var selectedCoachPosition by rememberSaveable { mutableStateOf<Long?>(null) }
  var defectDescription by rememberSaveable { mutableStateOf("") }
  var selectedSeverityName by rememberSaveable { mutableStateOf(DefectSeverity.MINOR.name) }
  val selectedSeverity = DefectSeverity.fromRaw(selectedSeverityName)

  var showRakePickerDialog by remember { mutableStateOf(false) }
  var statusFilterName by rememberSaveable { mutableStateOf(DefectStatusFilter.OPEN.name) }
  val statusFilter = DefectStatusFilter.entries.firstOrNull { it.name == statusFilterName } ?: DefectStatusFilter.OPEN
  var scopeFilterName by rememberSaveable { mutableStateOf(DefectScopeFilter.ALL_RAKES.name) }
  val requestedScope = DefectScopeFilter.entries.firstOrNull { it.name == scopeFilterName } ?: DefectScopeFilter.ALL_RAKES
  var activeCategoryFilterName by rememberSaveable { mutableStateOf<String?>(null) }
  val activeCategoryFilter = activeCategoryFilterName?.let { name ->
    RakeCategory.entries.firstOrNull { it.name == name }
  }

  var resolvingDefect by remember { mutableStateOf<OnlineDefectRecord?>(null) }
  var resolutionNotesInput by remember { mutableStateOf("") }
  var deletingDefect by remember { mutableStateOf<OnlineDefectRecord?>(null) }

  val sortedRakes = remember(rakes) {
    rakes.sortedWith(compareBy<RakeFormation>({ it.sortOrder }, { it.rakeName.uppercase() }))
  }
  val rakeCategoryById = remember(rakes) {
    rakes.associate { it.id.trim() to it.categoryEnum }
  }
  val selectedRake = remember(sortedRakes, selectedRakeId) {
    sortedRakes.firstOrNull { it.id == selectedRakeId }
  }
  val selectedRakeCoaches = remember(selectedRake) {
    selectedRake?.sortedCoaches.orEmpty()
  }
  val selectedCoach = remember(selectedRakeCoaches, selectedCoachPosition) {
    selectedCoachPosition?.let { pos -> selectedRakeCoaches.firstOrNull { it.position == pos } }
  }

  val openCountsByCoach = remember(defects, selectedRake) {
    selectedRake?.let { OnlineDefectEngine.openDefectCountsByCoach(defects, it.id) } ?: emptyMap()
  }

  val effectiveScope = when {
    requestedScope == DefectScopeFilter.SELECTED_COACH && selectedCoach != null && selectedRake != null -> DefectScopeFilter.SELECTED_COACH
    requestedScope == DefectScopeFilter.SELECTED_RAKE && selectedRake != null -> DefectScopeFilter.SELECTED_RAKE
    requestedScope == DefectScopeFilter.SELECTED_COACH && selectedRake != null -> DefectScopeFilter.SELECTED_RAKE
    else -> DefectScopeFilter.ALL_RAKES
  }

  val openTotal = remember(defects) { defects.count { it.isOpen } }
  val resolvedTotal = remember(defects) { defects.count { !it.isOpen } }

  val filteredDefects = remember(
    defects,
    statusFilter,
    effectiveScope,
    selectedRake,
    selectedCoach,
    activeCategoryFilter,
    rakeCategoryById
  ) {
    defects.filter { defect ->
      val statusMatches = when (statusFilter) {
        DefectStatusFilter.OPEN -> defect.isOpen
        DefectStatusFilter.RESOLVED -> !defect.isOpen
        DefectStatusFilter.ALL -> true
      }
      val scopeMatches = when (effectiveScope) {
        DefectScopeFilter.ALL_RAKES -> true
        DefectScopeFilter.SELECTED_RAKE -> selectedRake != null && defect.rakeId == selectedRake.id
        DefectScopeFilter.SELECTED_COACH -> selectedRake != null && selectedCoach != null &&
          defect.rakeId == selectedRake.id &&
          defect.coachNumber.equals(selectedCoach.coachNumber, ignoreCase = true)
      }
      val categoryMatches = activeCategoryFilter == null ||
        OnlineDefectEngine.resolveRakeCategory(defect, rakeCategoryById) == activeCategoryFilter
      statusMatches && scopeMatches && categoryMatches
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 880.dp)
        .testTag("online_defects_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // 1. Hero Header Card
      item(key = "defects_header") {
        GlassTile(
          shape = RoundedCornerShape(24.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          tintColor = SignalCrimson.copy(alpha = 0.05f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              GlassIconOrb(
                shape = RoundedCornerShape(16.dp),
                tintColor = SignalCrimson.copy(alpha = 0.14f),
                modifier = Modifier.size(46.dp)
              ) {
                Icon(
                  imageVector = Icons.Filled.Build,
                  contentDescription = null,
                  tint = SignalCrimson,
                  modifier = Modifier.size(24.dp)
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.defect_screen_title),
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = stringResource(R.string.defect_screen_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              OutlinedButton(
                onClick = {
                  val header = buildString {
                    append("PPIO ONLINE DEFECTS")
                    if (activeCategoryFilter != null) {
                      append(" · ${activeCategoryFilter.label}")
                    }
                    if (effectiveScope == DefectScopeFilter.SELECTED_RAKE && selectedRake != null) {
                      append(" · ${selectedRake.rakeName}")
                    } else if (effectiveScope == DefectScopeFilter.SELECTED_COACH && selectedRake != null && selectedCoach != null) {
                      append(" · ${selectedRake.rakeName} · Coach ${selectedCoach.coachNumber}")
                    }
                  }
                  val shareBody = OnlineDefectEngine.formatShareText(filteredDefects, header)
                  val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, header)
                    putExtra(Intent.EXTRA_TEXT, shareBody)
                  }
                  runCatching {
                    context.startActivity(Intent.createChooser(shareIntent, "Share Online Defects"))
                  }.onFailure {
                    onNotifyMessage("No sharing app available on this device.")
                  }
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_share_button")
              ) {
                Icon(
                  imageVector = Icons.Filled.Share,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.defect_share_button), maxLines = 1)
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              GlassPillBadge(
                text = "$openTotal OPEN",
                tintColor = if (openTotal > 0) SignalCrimsonContainer.copy(alpha = 0.85f) else GlassSurfaceSoft,
                textColor = if (openTotal > 0) SignalCrimsonOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                borderColor = if (openTotal > 0) SignalCrimson else MaterialTheme.colorScheme.outlineVariant
              )
              GlassPillBadge(
                text = "$resolvedTotal RESOLVED",
                tintColor = SignalEmeraldContainer.copy(alpha = 0.80f),
                textColor = SignalEmeraldOnContainer,
                borderColor = SignalEmerald
              )
              when {
                roleAccess.canLogDefects -> GlassPillBadge(
                  text = "LOG ACCESS",
                  tintColor = SignalEmeraldContainer.copy(alpha = 0.80f),
                  textColor = SignalEmeraldOnContainer,
                  borderColor = SignalEmerald
                )
                isStationDutyAccessOnly -> GlassPillBadge(
                  text = "STATION DUTY ACCESS",
                  tintColor = DepotTealContainer.copy(alpha = 0.82f),
                  textColor = DepotTealOnContainer,
                  borderColor = DepotTeal
                )
                else -> GlassPillBadge(
                  text = "VIEW ONLY",
                  tintColor = GlassSurfaceSoft,
                  textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  borderColor = MaterialTheme.colorScheme.outlineVariant
                )
              }
            }
          }
        }
      }

      // 1b. Defect Frequency by Rake Type Analytics Dashboard
      item(key = "defect_analytics_dashboard") {
        DefectAnalyticsDashboardCard(
          defects = defects,
          rakes = sortedRakes,
          activeCategoryFilter = activeCategoryFilter,
          onToggleCategoryFilter = { category ->
            activeCategoryFilterName = category?.name
            if (category != null) {
              scopeFilterName = DefectScopeFilter.ALL_RAKES.name
            }
          },
          onSelectHotspot = { hotspot ->
            val matchedRake = sortedRakes.firstOrNull { it.id == hotspot.rakeId }
              ?: sortedRakes.firstOrNull { it.rakeName.equals(hotspot.rakeName, ignoreCase = true) }
            if (matchedRake != null) {
              selectedRakeId = matchedRake.id
              val matchedCoach = matchedRake.sortedCoaches.firstOrNull {
                it.coachNumber.equals(hotspot.coachNumber, ignoreCase = true)
              }
              selectedCoachPosition = matchedCoach?.position
              scopeFilterName = if (matchedCoach != null) {
                DefectScopeFilter.SELECTED_COACH.name
              } else {
                DefectScopeFilter.SELECTED_RAKE.name
              }
              activeCategoryFilterName = null
              statusFilterName = DefectStatusFilter.ALL.name
              onNotifyMessage("Focused recurrent hotspot: ${matchedRake.rakeName} · Coach ${hotspot.coachNumber}")
            } else {
              activeCategoryFilterName = hotspot.rakeCategory.name
              statusFilterName = DefectStatusFilter.ALL.name
            }
          }
        )
      }

      // 2. Step 1 — Rake Dropdown Selector
      item(key = "defect_rake_selector") {
        GlassTile(
          shape = RoundedCornerShape(22.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          tintColor = RailwayCobalt.copy(alpha = 0.04f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = stringResource(R.string.defect_step1_select_rake),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RailwayCobalt
              )
              if (selectedRake != null) {
                TextButton(
                  onClick = {
                    selectedRakeId = ""
                    selectedCoachPosition = null
                    defectDescription = ""
                  },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("defect_clear_rake_btn")
                ) {
                  Text("Clear")
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = GlassSurfaceBright,
              border = BorderStroke(
                width = if (selectedRake != null) 1.5.dp else 1.dp,
                color = if (selectedRake != null) RailwayCobalt else MaterialTheme.colorScheme.outline
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { showRakePickerDialog = true }
                .testTag("defect_rake_dropdown")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(
                  imageVector = Icons.Filled.Train,
                  contentDescription = null,
                  tint = if (selectedRake != null) RailwayCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  if (selectedRake != null) {
                    Text(
                      text = selectedRake.rakeName,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = "${selectedRake.categoryEnum.label} · ${selectedRake.carCount}-Car" +
                        if (selectedRake.make.isNotBlank()) " · ${selectedRake.make}" else "",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  } else {
                    Text(
                      text = stringResource(R.string.defect_select_rake_placeholder),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
                val rakeOpenCount = selectedRake?.let {
                  OnlineDefectEngine.openDefectCountForRake(defects, it.id)
                } ?: 0
                if (rakeOpenCount > 0) {
                  GlassPillBadge(
                    text = "$rakeOpenCount OPEN",
                    tintColor = SignalCrimsonContainer.copy(alpha = 0.88f),
                    textColor = SignalCrimsonOnContainer,
                    borderColor = SignalCrimson
                  )
                }
                Icon(
                  imageVector = Icons.Filled.ArrowDropDown,
                  contentDescription = "Select rake dropdown",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      // 3. Step 2 — Full Rake Formation (similar to Rake Manager) + Tap Coach to Select & Log Defect
      if (selectedRake != null) {
        item(key = "defect_rake_formation_${selectedRake.id}") {
          val (catTint, catInk, catBorder) = defectCategoryBadgeStyle(selectedRake.categoryEnum)
          GlassTile(
            shape = RoundedCornerShape(22.dp),
            topColor = GlassSurfaceBright,
            bottomColor = GlassSurfaceMid,
            tintColor = catBorder.copy(alpha = 0.05f),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("defect_rake_formation_card")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              // Header Title + Metadata Pills (matching Rake Manager)
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = selectedRake.rakeName,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  GlassPillBadge(
                    text = selectedRake.categoryEnum.label.uppercase(),
                    tintColor = catTint,
                    textColor = catInk,
                    borderColor = catBorder
                  )
                  GlassPillBadge(
                    text = if (selectedRake.categoryEnum == RakeCategory.VANDE_BHARAT && selectedRake.carCount == 2) {
                      "2 CABS"
                    } else {
                      "${selectedRake.carCount}-CAR"
                    },
                    tintColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outline
                  )
                  if (selectedRake.make.isNotBlank()) {
                    GlassPillBadge(
                      text = selectedRake.make.uppercase(),
                      tintColor = DepotTealContainer.copy(alpha = 0.78f),
                      textColor = DepotTealOnContainer,
                      borderColor = DepotTeal
                    )
                  }
                  if (selectedRake.tcasFitted) {
                    GlassPillBadge(
                      text = "TCAS ✓",
                      tintColor = SignalEmeraldContainer.copy(alpha = 0.88f),
                      textColor = SignalEmeraldOnContainer,
                      borderColor = SignalEmerald
                    )
                  }
                  if (selectedRake.directionLabel.isNotBlank()) {
                    GlassPillBadge(
                      text = selectedRake.directionLabel,
                      tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                      textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      borderColor = RailwayCobalt
                    )
                  }
                }
              }

              Text(
                text = stringResource(
                  if (canLogDefects) R.string.defect_step2_select_coach else R.string.defect_step2_view_coach
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = RailwayCobalt
              )

              // Visual Coach Composition Grid (mirrors RakeManagerScreen.kt; every coach is interactive)
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                selectedRakeCoaches.forEach { coach ->
                  val isSelected = selectedCoach?.position == coach.position
                  val coachOpenCount = openCountsByCoach[coach.coachNumber.trim().uppercase()] ?: 0
                  DefectCoachFormationChip(
                    coach = coach,
                    selected = isSelected,
                    openDefectCount = coachOpenCount,
                    onClick = {
                      if (isSelected) {
                        selectedCoachPosition = null
                      } else {
                        selectedCoachPosition = coach.position
                      }
                    }
                  )
                }
              }

              // Step 3 — Selected Coach Defect Logging Box
              AnimatedVisibility(visible = selectedCoach != null) {
                selectedCoach?.let { coach ->
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    // Selected Coach Banner
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                      border = BorderStroke(1.2.dp, RailwayCobalt),
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("defect_selected_coach_banner")
                    ) {
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = "SELECTED COACH · ${coach.coachNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RailwayCobalt
                          )
                          val meta = buildString {
                            append("Pos ${coach.position} · ${coach.coachRoleEnum.code} (${coach.coachRoleEnum.label})")
                            if (coach.endTag.isNotBlank()) append(" · ${coach.endTag}")
                            if (coach.altNumber.isNotBlank()) append(" · Alt ${coach.altNumber}")
                          }
                          Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                          )
                        }
                        IconButton(
                          onClick = {
                            selectedCoachPosition = null
                            defectDescription = ""
                          },
                          modifier = Modifier
                            .size(48.dp)
                            .testTag("defect_clear_coach_btn")
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.defect_clear_coach_cd),
                            tint = RailwayCobalt
                          )
                        }
                      }
                    }

                    if (canLogDefects) {
                      // Severity Selector
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(
                          text = "Severity:",
                          style = MaterialTheme.typography.labelMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        DefectSeverity.entries.forEach { sev ->
                          val isSevSelected = selectedSeverity == sev
                          val (sevTint, sevInk, sevBorder) = severityBadgeStyle(sev)
                          FilterChip(
                            selected = isSevSelected,
                            onClick = { selectedSeverityName = sev.name },
                            label = {
                              Text(
                                text = sev.label,
                                fontWeight = if (isSevSelected) FontWeight.Bold else FontWeight.Medium
                              )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                              selectedContainerColor = sevTint,
                              selectedLabelColor = sevInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                              enabled = true,
                              selected = isSevSelected,
                              selectedBorderColor = sevBorder,
                              selectedBorderWidth = 1.5.dp
                            ),
                            modifier = Modifier
                              .heightIn(min = 48.dp)
                              .testTag("defect_severity_${sev.name}")
                          )
                        }
                      }

                      // Defect Details Text Box
                      OutlinedTextField(
                        value = defectDescription,
                        onValueChange = { if (it.length <= 600) defectDescription = it },
                        label = { Text(stringResource(R.string.defect_description_label)) },
                        placeholder = { Text(stringResource(R.string.defect_description_placeholder)) },
                        supportingText = {
                          Text(
                            text = "${defectDescription.length}/600 · Coach ${coach.coachNumber}",
                            style = MaterialTheme.typography.labelSmall
                          )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                          .fillMaxWidth()
                          .testTag("defect_description_input")
                      )

                      // Submit Button
                      Button(
                        onClick = {
                          val text = defectDescription.trim()
                          if (text.length >= 2) {
                            onLogDefect(selectedRake, coach, text, selectedSeverity)
                            defectDescription = ""
                          }
                        },
                        enabled = !isBusy && defectDescription.trim().length >= 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                          containerColor = RailwayCobalt,
                          contentColor = Color.White
                        ),
                        modifier = Modifier
                          .fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .testTag("defect_submit_button")
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Send,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = "${stringResource(R.string.defect_submit_button)} on Coach ${coach.coachNumber}",
                          fontWeight = FontWeight.Bold
                        )
                      }
                    } else {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafetyAmberContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.5f)),
                        modifier = Modifier
                          .fillMaxWidth()
                          .testTag("defect_readonly_notice")
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = SafetyAmberOnContainer,
                            modifier = Modifier.size(18.dp)
                          )
                          Text(
                            text = "View-only access. Only Station Duty Staff and Shift Incharge or above roles can log online defects.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SafetyAmberOnContainer
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 4. Logged Online Defects Filter Bar
      item(key = "defect_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Logged Online Defects (${filteredDefects.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            DefectStatusFilter.entries.forEach { filter ->
              val isSelected = statusFilter == filter
              FilterChip(
                selected = isSelected,
                onClick = { statusFilterName = filter.name },
                label = {
                  val count = when (filter) {
                    DefectStatusFilter.OPEN -> openTotal
                    DefectStatusFilter.RESOLVED -> resolvedTotal
                    DefectStatusFilter.ALL -> defects.size
                  }
                  Text("${filter.label} ($count)")
                },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_status_filter_${filter.name}")
              )
            }
            if (activeCategoryFilter != null) {
              FilterChip(
                selected = true,
                onClick = { activeCategoryFilterName = null },
                label = { Text("Type: ${activeCategoryFilter.label}") },
                trailingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear rake type filter",
                    modifier = Modifier.size(16.dp)
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = RailwayCobalt.copy(alpha = 0.16f),
                  selectedLabelColor = RailwayCobalt,
                  selectedTrailingIconColor = RailwayCobalt
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = true,
                  selectedBorderColor = RailwayCobalt
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_active_category_filter_chip")
              )
            }
          }

          if (selectedRake != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              FilterChip(
                selected = effectiveScope == DefectScopeFilter.ALL_RAKES,
                onClick = { scopeFilterName = DefectScopeFilter.ALL_RAKES.name },
                label = { Text("All Rakes") },
                modifier = Modifier.heightIn(min = 48.dp)
              )
              FilterChip(
                selected = effectiveScope == DefectScopeFilter.SELECTED_RAKE,
                onClick = { scopeFilterName = DefectScopeFilter.SELECTED_RAKE.name },
                label = { Text(selectedRake.rakeName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
              if (selectedCoach != null) {
                FilterChip(
                  selected = effectiveScope == DefectScopeFilter.SELECTED_COACH,
                  onClick = { scopeFilterName = DefectScopeFilter.SELECTED_COACH.name },
                  label = { Text("Coach ${selectedCoach.coachNumber}") },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }
          }
        }
      }

      // 5. Logged Defects List or Empty State
      if (filteredDefects.isEmpty()) {
        item(key = "defect_empty_state") {
          GlassTile(
            shape = RoundedCornerShape(20.dp),
            topColor = GlassSurfaceBright,
            bottomColor = GlassSurfaceSoft,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = SignalEmerald,
                modifier = Modifier.size(34.dp)
              )
              Text(
                text = "No defects in this view",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = if (canLogDefects) {
                  "Select a rake above and tap any coach in its formation to log an online defect."
                } else {
                  "Logged online defects for depot rakes will appear here in real time."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      } else {
        items(filteredDefects, key = { it.id }) { defect ->
          val canUpdateThis = OnlineDefectEngine.canUpdateDefect(
            defect = defect,
            actorUid = currentActorUid,
            roleAccess = roleAccess,
            linkedStaff = linkedStaff
          )
          OnlineDefectCard(
            defect = defect,
            canUpdate = canUpdateThis,
            canDelete = canDeleteDefects,
            isBusy = isBusy,
            onResolve = {
              resolvingDefect = defect
              resolutionNotesInput = ""
            },
            onReopen = {
              onResolveOrReopenDefect(defect, false, "")
            },
            onDelete = {
              deletingDefect = defect
            }
          )
        }
      }
    }
  }

  // Searchable Rake Picker Dialog
  if (showRakePickerDialog) {
    DefectRakePickerDialog(
      rakes = sortedRakes,
      defects = defects,
      selectedRakeId = selectedRakeId,
      onSelectRake = { rake ->
        selectedRakeId = rake.id
        selectedCoachPosition = null
        defectDescription = ""
        showRakePickerDialog = false
      },
      onDismiss = { showRakePickerDialog = false }
    )
  }

  // Resolve Defect Dialog
  resolvingDefect?.let { target ->
    AlertDialog(
      onDismissRequest = { resolvingDefect = null },
      title = { Text("Resolve Defect · Coach ${target.coachNumber}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "${target.rakeName}: ${target.defectDescription}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedTextField(
            value = resolutionNotesInput,
            onValueChange = { if (it.length <= 400) resolutionNotesInput = it },
            label = { Text("Action Taken / Remarks (Optional)") },
            placeholder = { Text("e.g. Attended at SC, replaced valve / reset relay") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("defect_resolution_notes_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onResolveOrReopenDefect(target, true, resolutionNotesInput.trim())
            resolvingDefect = null
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("defect_confirm_resolve_btn")
        ) {
          Text("Mark Resolved")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { resolvingDefect = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }

  // Delete Defect Confirm Dialog
  deletingDefect?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingDefect = null },
      title = { Text("Delete Online Defect?") },
      text = {
        Text("Remove defect on ${target.rakeName} · Coach ${target.coachNumber} from shared depot logs?")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDefect(target)
            deletingDefect = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson, contentColor = Color.White),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("defect_confirm_delete_btn")
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { deletingDefect = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun DefectCoachFormationChip(
  coach: RakeCoach,
  selected: Boolean,
  openDefectCount: Int,
  onClick: () -> Unit
) {
  val role = coach.coachRoleEnum
  val borderColor = when {
    selected -> RailwayCobalt
    openDefectCount > 0 -> SignalCrimson
    role.isDrivingCab -> RailwayCobalt
    role.isMotorized -> SafetyAmber
    role == CoachRole.EC || role == CoachRole.CC -> DepotTeal
    else -> MaterialTheme.colorScheme.outlineVariant
  }
  val bgColor = when {
    selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
    openDefectCount > 0 -> SignalCrimsonContainer.copy(alpha = 0.42f)
    role.isDrivingCab -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    role.isMotorized -> SafetyAmberContainer.copy(alpha = 0.48f)
    role == CoachRole.EC || role == CoachRole.CC -> DepotTealContainer.copy(alpha = 0.48f)
    else -> GlassSurfaceSoft
  }
  val headerColor = when {
    selected -> RailwayCobalt
    openDefectCount > 0 -> SignalCrimsonOnContainer
    role.isDrivingCab -> RailwayCobalt
    role.isMotorized -> SafetyAmberOnContainer
    role == CoachRole.EC || role == CoachRole.CC -> DepotTealOnContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border = BorderStroke(
      width = when {
        selected -> 2.2.dp
        openDefectCount > 0 || role.isDrivingCab -> 1.5.dp
        else -> 1.dp
      },
      color = borderColor
    ),
    modifier = Modifier
      .widthIn(min = 76.dp)
      .heightIn(min = 52.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .testTag("defect_coach_${coach.coachNumber}")
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (selected) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Selected coach",
            tint = RailwayCobalt,
            modifier = Modifier.size(13.dp)
          )
        }
        Text(
          text = "${coach.position}.${role.code}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = headerColor
        )
        if (coach.endTag.isNotBlank()) {
          Text(
            text = coach.endTag,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = SignalCrimson
          )
        }
      }
      Text(
        text = coach.coachNumber,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
      )
      if (coach.altNumber.isNotBlank()) {
        Text(
          text = "(${coach.altNumber})",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      if (openDefectCount > 0) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = SignalCrimson
        ) {
          Text(
            text = "$openDefectCount DEF",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineDefectCard(
  defect: OnlineDefectRecord,
  canUpdate: Boolean,
  canDelete: Boolean,
  isBusy: Boolean,
  onResolve: () -> Unit,
  onReopen: () -> Unit,
  onDelete: () -> Unit
) {
  val (sevTint, sevInk, sevBorder) = severityBadgeStyle(defect.severityEnum)
  val isOpen = defect.isOpen

  GlassTile(
    shape = RoundedCornerShape(20.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = if (isOpen) sevBorder.copy(alpha = 0.05f) else SignalEmerald.copy(alpha = 0.04f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("defect_card_${defect.id}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        GlassPillBadge(
          text = if (isOpen) "OPEN" else "RESOLVED",
          tintColor = if (isOpen) SignalCrimsonContainer.copy(alpha = 0.85f) else SignalEmeraldContainer.copy(alpha = 0.85f),
          textColor = if (isOpen) SignalCrimsonOnContainer else SignalEmeraldOnContainer,
          borderColor = if (isOpen) SignalCrimson else SignalEmerald
        )
        GlassPillBadge(
          text = defect.severityEnum.label.uppercase(),
          tintColor = sevTint,
          textColor = sevInk,
          borderColor = sevBorder
        )
        GlassPillBadge(
          text = "COACH ${defect.coachNumber}" +
            if (defect.coachPosition > 0L && defect.coachRole.isNotBlank()) " · ${defect.coachPosition}.${defect.coachRole}" else "",
          tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
          textColor = MaterialTheme.colorScheme.onPrimaryContainer,
          borderColor = RailwayCobalt
        )
        if (defect.date.isNotBlank()) {
          GlassPillBadge(
            text = defect.date,
            tintColor = GlassSurfaceSoft,
            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
            borderColor = MaterialTheme.colorScheme.outlineVariant
          )
        }
      }

      Text(
        text = defect.rakeName,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
      )

      Text(
        text = defect.defectDescription,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
      )

      Text(
        text = buildString {
          append("Logged by ")
          append(defect.reportedByName.ifBlank { "Depot Staff" })
          if (defect.reportedByRole.isNotBlank()) append(" (${defect.reportedByRole})")
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (!isOpen && (defect.resolvedByName.isNotBlank() || defect.resolutionNotes.isNotBlank())) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = SignalEmeraldContainer.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "Resolved by ${defect.resolvedByName.ifBlank { "Depot Control" }}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = SignalEmeraldOnContainer
            )
            if (defect.resolutionNotes.isNotBlank()) {
              Text(
                text = defect.resolutionNotes,
                style = MaterialTheme.typography.bodySmall,
                color = SignalEmeraldOnContainer
              )
            }
          }
        }
      }

      if (canUpdate || canDelete) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (canUpdate) {
            if (isOpen) {
              OutlinedButton(
                onClick = onResolve,
                enabled = !isBusy,
                border = BorderStroke(1.dp, SignalEmerald),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalEmeraldOnContainer),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_resolve_btn_${defect.id}")
              ) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.defect_resolve_action))
              }
            } else {
              OutlinedButton(
                onClick = onReopen,
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_reopen_btn_${defect.id}")
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.defect_reopen_action))
              }
            }
          }

          if (canDelete) {
            OutlinedButton(
              onClick = onDelete,
              enabled = !isBusy,
              border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("defect_delete_btn_${defect.id}")
            ) {
              Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.defect_delete_action))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DefectRakePickerDialog(
  rakes: List<RakeFormation>,
  defects: List<OnlineDefectRecord>,
  selectedRakeId: String,
  onSelectRake: (RakeFormation) -> Unit,
  onDismiss: () -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<RakeCategory?>(null) }

  val filteredRakes = remember(rakes, searchQuery, selectedCategory) {
    val q = searchQuery.trim().lowercase()
    rakes.filter { rake ->
      val catMatch = selectedCategory == null || rake.categoryEnum == selectedCategory
      val queryMatch = q.isEmpty() ||
        rake.rakeName.lowercase().contains(q) ||
        rake.make.lowercase().contains(q) ||
        rake.coaches.any { c ->
          c.coachNumber.lowercase().contains(q) || c.altNumber.lowercase().contains(q)
        }
      catMatch && queryMatch
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .widthIn(max = 560.dp)
        .heightIn(max = 620.dp)
        .testTag("defect_rake_picker_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Select Rake",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.defect_close_picker_cd)
            )
          }
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text(stringResource(R.string.defect_search_rake_placeholder)) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("defect_rake_search_input")
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text("All (${rakes.size})") },
            modifier = Modifier.heightIn(min = 48.dp)
          )
          RakeCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.shortLabel) },
              modifier = Modifier.heightIn(min = 48.dp)
            )
          }
        }

        if (filteredRakes.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = "No matching rakes found",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(filteredRakes, key = { it.id }) { rake ->
              val isSelected = rake.id == selectedRakeId
              val openCount = OnlineDefectEngine.openDefectCountForRake(defects, rake.id)
              val (catTint, catInk, catBorder) = defectCategoryBadgeStyle(rake.categoryEnum)

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else GlassSurfaceBright,
                border = BorderStroke(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) RailwayCobalt else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 52.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onSelectRake(rake) }
                  .testTag("defect_rake_option_${rake.id}")
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                      text = rake.rakeName,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      GlassPillBadge(
                        text = rake.categoryEnum.shortLabel,
                        tintColor = catTint,
                        textColor = catInk,
                        borderColor = catBorder
                      )
                      Text(
                        text = "${rake.carCount}-Car" + if (rake.make.isNotBlank()) " · ${rake.make}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                  if (openCount > 0) {
                    GlassPillBadge(
                      text = "$openCount OPEN",
                      tintColor = SignalCrimsonContainer.copy(alpha = 0.85f),
                      textColor = SignalCrimsonOnContainer,
                      borderColor = SignalCrimson
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun severityBadgeStyle(severity: DefectSeverity): Triple<Color, Color, Color> = when (severity) {
  DefectSeverity.MINOR -> Triple(
    DepotTealContainer.copy(alpha = 0.80f),
    DepotTealOnContainer,
    DepotTeal
  )
  DefectSeverity.MAJOR -> Triple(
    SafetyAmberContainer.copy(alpha = 0.85f),
    SafetyAmberOnContainer,
    SafetyAmber
  )
  DefectSeverity.CRITICAL -> Triple(
    SignalCrimsonContainer.copy(alpha = 0.88f),
    SignalCrimsonOnContainer,
    SignalCrimson
  )
}

private fun defectCategoryBadgeStyle(category: RakeCategory): Triple<Color, Color, Color> = when (category) {
  RakeCategory.EMU_3PHASE_12CAR -> Triple(
    RailwayCobalt.copy(alpha = 0.14f),
    RailwayCobalt,
    RailwayCobalt
  )
  RakeCategory.EMU_CONV_9CAR -> Triple(
    DepotTealContainer.copy(alpha = 0.80f),
    DepotTealOnContainer,
    DepotTeal
  )
  RakeCategory.MEMU_3PHASE_12CAR -> Triple(
    SignalEmeraldContainer.copy(alpha = 0.80f),
    SignalEmeraldOnContainer,
    SignalEmerald
  )
  RakeCategory.MEMU_BHEL -> Triple(
    SafetyAmberContainer.copy(alpha = 0.85f),
    SafetyAmberOnContainer,
    SafetyAmber
  )
  RakeCategory.VANDE_BHARAT -> Triple(
    SignalCrimsonContainer.copy(alpha = 0.78f),
    SignalCrimsonOnContainer,
    SignalCrimson
  )
  RakeCategory.SPARE_UNIT -> Triple(
    DepotTeal.copy(alpha = 0.14f),
    DepotTealOnContainer,
    DepotTeal
  )
}
