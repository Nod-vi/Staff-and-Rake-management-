package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.model.ShiftSlotAssignment
import com.example.model.StaffMember
import com.example.share.DefectPhotoCodec
import com.example.ui.components.DefectCardPhotoStrip
import com.example.ui.components.DefectPhotoAttachmentSection
import com.example.ui.components.DefectPhotoViewerDialog
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.VoiceRemarkToggleButton
import com.example.ui.components.VoiceTranscriptFormatter
import com.example.ui.components.rememberVoiceDictationController
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.example.ui.theme.RailwayCobaltContainer
import com.example.ui.theme.RailwayCobaltOnContainer
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeContainer
import com.example.ui.theme.SignalOrangeOnContainer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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
  assignments: List<ShiftSlotAssignment> = emptyList(),
  roleAccess: ResolvedRoleAccess,
  linkedStaff: StaffMember?,
  currentActorUid: String,
  isBusy: Boolean,
  onLogDefect: (RakeFormation, RakeCoach, String, DefectSeverity, List<String>) -> Unit,
  onResolveOrReopenDefect: (OnlineDefectRecord, Boolean, String) -> Unit,
  onDeleteDefect: (OnlineDefectRecord) -> Unit,
  onNotifyMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var currentDateTime by remember { mutableStateOf(LocalDateTime.now()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(30_000L)
      currentDateTime = LocalDateTime.now()
    }
  }
  val isCurrentStationDuty = remember(linkedStaff, assignments, currentDateTime) {
    OnlineDefectEngine.isCurrentlyOnStationDuty(linkedStaff, assignments, currentDateTime)
  }
  val canLogDefects = remember(roleAccess, isCurrentStationDuty) {
    roleAccess.canLogDefects || isCurrentStationDuty
  }
  val isStationDutyAccessOnly = remember(roleAccess, isCurrentStationDuty) {
    !roleAccess.canLogDefects && isCurrentStationDuty
  }
  val canDeleteDefects = roleAccess.canManageDefects

  var selectedRakeId by rememberSaveable { mutableStateOf("") }
  var selectedCoachPosition by rememberSaveable { mutableStateOf<Long?>(null) }
  var defectDescription by rememberSaveable { mutableStateOf("") }
  var selectedAttentionTagName by rememberSaveable { mutableStateOf<String?>(null) }
  val selectedAttentionTag = selectedAttentionTagName?.let { raw ->
    DefectSeverity.entries.firstOrNull { it.name == raw }
  }
  var attachedPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
  var isProcessingPhoto by remember { mutableStateOf(false) }
  var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
  var previewPhotosState by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }

  val cameraDeniedMsg = stringResource(R.string.defect_camera_permission_denied)
  val maxPhotosMsg = stringResource(R.string.defect_photo_max_reached, DefectPhotoCodec.MAX_DEFECT_PHOTOS)
  val photoLoadFailedMsg = stringResource(R.string.defect_photo_load_failed)

  fun attachImageUri(uri: Uri, deleteTempFile: File? = null) {
    if (attachedPhotos.size >= DefectPhotoCodec.MAX_DEFECT_PHOTOS) {
      deleteTempFile?.delete()
      onNotifyMessage(maxPhotosMsg)
      return
    }
    coroutineScope.launch {
      isProcessingPhoto = true
      val encoded = try {
        withContext(Dispatchers.IO) {
          DefectPhotoCodec.encodeUriToBase64Jpeg(context, uri)
        }
      } finally {
        deleteTempFile?.delete()
        isProcessingPhoto = false
      }
      if (encoded != null) {
        if (attachedPhotos.size < DefectPhotoCodec.MAX_DEFECT_PHOTOS) {
          attachedPhotos = attachedPhotos + encoded
        }
      } else {
        onNotifyMessage(photoLoadFailedMsg)
      }
    }
  }

  val galleryPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      attachImageUri(uri)
    }
  }

  val cameraCaptureLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { captured ->
    val path = pendingCameraFilePath
    pendingCameraFilePath = null
    val tempFile = path?.let { File(it) }
    if (captured && tempFile != null && tempFile.exists()) {
      attachImageUri(Uri.fromFile(tempFile), deleteTempFile = tempFile)
    } else {
      tempFile?.delete()
    }
  }

  fun launchCameraCapture() {
    if (attachedPhotos.size >= DefectPhotoCodec.MAX_DEFECT_PHOTOS) {
      onNotifyMessage(maxPhotosMsg)
      return
    }
    runCatching {
      val (uri, file) = DefectPhotoCodec.createCameraCaptureUri(context)
      pendingCameraFilePath = file.absolutePath
      cameraCaptureLauncher.launch(uri)
    }.onFailure {
      pendingCameraFilePath = null
      onNotifyMessage(photoLoadFailedMsg)
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      launchCameraCapture()
    } else {
      onNotifyMessage(cameraDeniedMsg)
    }
  }

  var showRakePickerDialog by remember { mutableStateOf(false) }
  var defectSearchQuery by rememberSaveable { mutableStateOf("") }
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

  val defectVoiceController = rememberVoiceDictationController(
    onFinalTranscript = { spoken ->
      defectDescription = VoiceTranscriptFormatter.mergeTranscript(
        existingText = defectDescription,
        spokenText = spoken,
        maxLength = 600
      )
    },
    onStatusMessage = onNotifyMessage
  )

  val resolutionVoiceController = rememberVoiceDictationController(
    onFinalTranscript = { spoken ->
      resolutionNotesInput = VoiceTranscriptFormatter.mergeTranscript(
        existingText = resolutionNotesInput,
        spokenText = spoken,
        maxLength = 400
      )
    },
    onStatusMessage = onNotifyMessage
  )

  LaunchedEffect(selectedRakeId, selectedCoachPosition) {
    defectVoiceController.stop()
  }

  LaunchedEffect(resolvingDefect?.id) {
    if (resolvingDefect == null) {
      resolutionVoiceController.stop()
    }
  }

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

  // Archived "Attended in Shed" remarks are hidden from the standard Defects menu and only surfaced on search
  val activeMenuDefects = remember(defects) { defects.filter { it.isActiveInDefectsMenu } }
  val archivedShedDefects = remember(defects) { defects.filter { it.isArchivedInShed } }
  val isSearching = defectSearchQuery.trim().isNotBlank()

  val openTotal = remember(activeMenuDefects) { activeMenuDefects.count { it.isOpen } }
  val resolvedTotal = remember(activeMenuDefects) { activeMenuDefects.count { !it.isOpen } }

  val filteredDefects = remember(
    activeMenuDefects,
    statusFilter,
    effectiveScope,
    selectedRake,
    selectedCoach,
    activeCategoryFilter,
    rakeCategoryById,
    defectSearchQuery,
    isSearching
  ) {
    activeMenuDefects.filter { defect ->
      val statusMatches = if (isSearching) {
        true
      } else {
        when (statusFilter) {
          DefectStatusFilter.OPEN -> defect.isOpen
          DefectStatusFilter.RESOLVED -> !defect.isOpen
          DefectStatusFilter.ALL -> true
        }
      }
      val scopeMatches = if (isSearching) {
        true
      } else {
        when (effectiveScope) {
          DefectScopeFilter.ALL_RAKES -> true
          DefectScopeFilter.SELECTED_RAKE -> selectedRake != null && defect.rakeId == selectedRake.id
          DefectScopeFilter.SELECTED_COACH -> selectedRake != null && selectedCoach != null &&
            defect.rakeId == selectedRake.id &&
            defect.coachNumber.equals(selectedCoach.coachNumber, ignoreCase = true)
        }
      }
      val categoryMatches = activeCategoryFilter == null ||
        OnlineDefectEngine.resolveRakeCategory(defect, rakeCategoryById) == activeCategoryFilter
      val queryMatches = !isSearching || OnlineDefectEngine.matchesSearchQuery(defect, defectSearchQuery)
      statusMatches && scopeMatches && categoryMatches && queryMatches
    }
  }

  val searchedAttendedInShedDefects = remember(
    archivedShedDefects,
    defectSearchQuery,
    isSearching,
    activeCategoryFilter,
    rakeCategoryById
  ) {
    if (!isSearching) {
      emptyList()
    } else {
      archivedShedDefects
        .filter { defect ->
          val categoryMatches = activeCategoryFilter == null ||
            OnlineDefectEngine.resolveRakeCategory(defect, rakeCategoryById) == activeCategoryFilter
          categoryMatches && OnlineDefectEngine.matchesSearchQuery(defect, defectSearchQuery)
        }
        .sortedWith(
          compareByDescending<OnlineDefectRecord> { it.attendedScheduleDate }
            .thenByDescending { it.updatedAt?.seconds ?: 0L }
            .thenByDescending { it.date }
        )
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
                  val defectsToShare = if (isSearching) {
                    filteredDefects + searchedAttendedInShedDefects
                  } else {
                    filteredDefects
                  }
                  val shareBody = OnlineDefectEngine.formatShareText(defectsToShare, header)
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
                  text = "CURRENT STATION DUTY",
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
                    selectedAttentionTagName = null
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
                        selectedAttentionTagName = null
                        attachedPhotos = emptyList()
                      } else {
                        selectedCoachPosition = coach.position
                        selectedAttentionTagName = null
                        attachedPhotos = emptyList()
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
                            selectedAttentionTagName = null
                            attachedPhotos = emptyList()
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
                      // Voice-to-Text Header Row for Hands-Free Coach Inspection
                      val voicePrompt = stringResource(R.string.defect_voice_prompt, coach.coachNumber)
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = stringResource(R.string.defect_description_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                          )
                          Text(
                            text = "Type or dictate hands-free while inspecting",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        VoiceRemarkToggleButton(
                          isListening = defectVoiceController.isListening,
                          enabled = !isBusy,
                          onClick = { defectVoiceController.toggle(voicePrompt) },
                          modifier = Modifier.testTag("defect_voice_input_button")
                        )
                      }

                      // Live Listening Banner with Partial Speech Preview
                      VoiceListeningBanner(
                        isListening = defectVoiceController.isListening,
                        partialTranscript = defectVoiceController.partialTranscript,
                        soundLevel = defectVoiceController.soundLevel,
                        onStopClick = { defectVoiceController.stop() }
                      )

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

                      // Required 3-Box Station Action Selector before Saving (Green / Orange / Red)
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                          Text(
                            text = "Select Status Before Saving *",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                          )
                          if (selectedAttentionTag == null) {
                            Text(
                              text = "Required",
                              style = MaterialTheme.typography.labelSmall,
                              fontWeight = FontWeight.Bold,
                              color = SignalCrimson
                            )
                          }
                        }

                        Column(
                          modifier = Modifier.fillMaxWidth(),
                          verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                          DefectSeverity.entries.forEach { tagOption ->
                            val isTagSelected = selectedAttentionTag == tagOption
                            val (tagTint, tagInk, tagBorder) = severityBadgeStyle(tagOption)
                            Surface(
                              shape = RoundedCornerShape(14.dp),
                              color = if (isTagSelected) tagTint else GlassSurfaceSoft,
                              border = BorderStroke(
                                width = if (isTagSelected) 2.dp else 1.2.dp,
                                color = if (isTagSelected) tagBorder else tagBorder.copy(alpha = 0.45f)
                              ),
                              modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedAttentionTagName = tagOption.name }
                                .testTag("defect_status_box_${tagOption.name}")
                            ) {
                              Row(
                                modifier = Modifier
                                  .fillMaxWidth()
                                  .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                              ) {
                                Icon(
                                  imageVector = if (isTagSelected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                  contentDescription = tagOption.label,
                                  tint = tagBorder,
                                  modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                  Text(
                                    text = tagOption.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTagSelected) tagInk else MaterialTheme.colorScheme.onSurface
                                  )
                                  if (tagOption == DefectSeverity.ATTENDED && isTagSelected) {
                                    Text(
                                      text = "Remains open in Today's Schedule until closed or added to Job Card",
                                      style = MaterialTheme.typography.labelSmall,
                                      color = tagInk
                                    )
                                  }
                                }
                              }
                            }
                          }
                        }
                      }

                      // Optional Photo Attachment (Camera or Android Photo Picker Gallery)
                      DefectPhotoAttachmentSection(
                        photos = attachedPhotos,
                        isProcessing = isProcessingPhoto,
                        enabled = !isBusy,
                        onCaptureCamera = {
                          if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            launchCameraCapture()
                          } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                          }
                        },
                        onPickGallery = {
                          if (attachedPhotos.size >= DefectPhotoCodec.MAX_DEFECT_PHOTOS) {
                            onNotifyMessage(maxPhotosMsg)
                          } else {
                            galleryPickerLauncher.launch(
                              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                          }
                        },
                        onRemovePhoto = { idx ->
                          if (idx in attachedPhotos.indices) {
                            attachedPhotos = attachedPhotos.filterIndexed { i, _ -> i != idx }
                          }
                        },
                        onPreviewPhoto = { idx ->
                          previewPhotosState = attachedPhotos to idx
                        }
                      )

                      // Submit Button (requires description + one of the 3 boxes selected)
                      Button(
                        onClick = {
                          defectVoiceController.stop()
                          val text = defectDescription.trim()
                          val chosenTag = selectedAttentionTag
                          if (text.length >= 2 && chosenTag != null) {
                            onLogDefect(selectedRake, coach, text, chosenTag, attachedPhotos)
                            defectDescription = ""
                            selectedAttentionTagName = null
                            attachedPhotos = emptyList()
                          }
                        },
                        enabled = !isBusy && !isProcessingPhoto && defectDescription.trim().length >= 2 && selectedAttentionTag != null,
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

      // 4. Logged Online Defects Search & Filter Bar
      item(key = "defect_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = if (isSearching) {
                "Search Results (${filteredDefects.size + searchedAttendedInShedDefects.size})"
              } else {
                "Logged Online Defects (${filteredDefects.size})"
              },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }

          OutlinedTextField(
            value = defectSearchQuery,
            onValueChange = { if (it.length <= 80) defectSearchQuery = it },
            placeholder = { Text("Search rake remarks, coach no., or schedule date…") },
            leadingIcon = {
              Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
              if (defectSearchQuery.isNotBlank()) {
                IconButton(
                  onClick = { defectSearchQuery = "" },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("defect_search_clear_btn")
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear defect search"
                  )
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("defect_search_input")
          )

          if (!isSearching) {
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
                      DefectStatusFilter.ALL -> activeMenuDefects.size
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
      }

      // 5. Logged Defects List or Empty State
      val noResultsAtAll = filteredDefects.isEmpty() && (!isSearching || searchedAttendedInShedDefects.isEmpty())
      if (noResultsAtAll) {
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
                text = if (isSearching) "No matching rake remarks found" else "No defects in this view",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = if (isSearching) {
                  "No active or Attended in Shed remarks match \"${defectSearchQuery.trim()}\"."
                } else if (canLogDefects) {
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
        if (filteredDefects.isNotEmpty()) {
          if (isSearching) {
            item(key = "defect_search_active_header") {
              Text(
                text = "Active Online Remarks (${filteredDefects.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("defect_search_active_section_header")
              )
            }
          }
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
              },
              onPreviewPhoto = { photoIdx ->
                previewPhotosState = defect.photoBase64List to photoIdx
              }
            )
          }
        }

        // Archived remarks only appear when searching for rake remarks, under "Attended in Shed" with schedule date
        if (isSearching && searchedAttendedInShedDefects.isNotEmpty()) {
          item(key = "defect_attended_in_shed_header") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = DepotTealContainer.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.55f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("defect_attended_in_shed_section_header")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = "Attended in Shed (${searchedAttendedInShedDefects.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.ExtraBold,
                  color = DepotTealOnContainer
                )
                GlassPillBadge(
                  text = "JOB CARD ARCHIVE",
                  tintColor = SignalEmeraldContainer.copy(alpha = 0.85f),
                  textColor = SignalEmeraldOnContainer,
                  borderColor = SignalEmerald
                )
              }
            }
          }

          items(searchedAttendedInShedDefects, key = { "shed_${it.id}" }) { defect ->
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
              onResolve = {},
              onReopen = {
                onResolveOrReopenDefect(defect, false, "")
              },
              onDelete = {
                deletingDefect = defect
              },
              onPreviewPhoto = { photoIdx ->
                previewPhotosState = defect.photoBase64List to photoIdx
              }
            )
          }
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
        selectedAttentionTagName = null
        attachedPhotos = emptyList()
        showRakePickerDialog = false
      },
      onDismiss = { showRakePickerDialog = false }
    )
  }

  // Resolve Defect Dialog
  resolvingDefect?.let { target ->
    val resolutionVoicePrompt = stringResource(R.string.defect_resolution_voice_prompt)
    AlertDialog(
      onDismissRequest = {
        resolutionVoiceController.stop()
        resolvingDefect = null
      },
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
            trailingIcon = {
              IconButton(
                onClick = { resolutionVoiceController.toggle(resolutionVoicePrompt) },
                modifier = Modifier
                  .size(48.dp)
                  .testTag("defect_resolution_voice_button")
              ) {
                Icon(
                  imageVector = if (resolutionVoiceController.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                  contentDescription = stringResource(
                    if (resolutionVoiceController.isListening) R.string.defect_voice_stop_cd else R.string.defect_resolution_voice_cd
                  ),
                  tint = if (resolutionVoiceController.isListening) SignalCrimson else RailwayCobalt
                )
              }
            },
            supportingText = if (resolutionVoiceController.isListening) {
              {
                val live = resolutionVoiceController.partialTranscript
                Text(
                  text = if (live.isNotBlank()) "Listening: $live" else stringResource(R.string.defect_voice_listening_status),
                  color = SignalCrimson,
                  style = MaterialTheme.typography.labelSmall
                )
              }
            } else {
              null
            },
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
            resolutionVoiceController.stop()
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
          onClick = {
            resolutionVoiceController.stop()
            resolvingDefect = null
          },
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

  // Full-Screen Photo Preview Dialog
  previewPhotosState?.let { (photos, idx) ->
    DefectPhotoViewerDialog(
      photos = photos,
      initialIndex = idx,
      onDismiss = { previewPhotosState = null }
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
  onDelete: () -> Unit,
  onPreviewPhoto: (Int) -> Unit
) {
  val (sevTint, sevInk, sevBorder) = severityBadgeStyle(defect.severityEnum)
  val isOpen = defect.isOpen
  val isAttendedInShed = defect.isArchivedInShed
  val formattedScheduleDate = remember(defect.attendedScheduleDate) {
    val raw = defect.attendedScheduleDate.trim()
    if (raw.isBlank()) ""
    else runCatching {
      LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
    }.getOrDefault(raw)
  }

  GlassTile(
    shape = RoundedCornerShape(20.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = when {
      isOpen -> sevBorder.copy(alpha = 0.05f)
      isAttendedInShed -> DepotTeal.copy(alpha = 0.07f)
      else -> SignalEmerald.copy(alpha = 0.04f)
    },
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
          text = when {
            isOpen -> "OPEN"
            isAttendedInShed -> "ATTENDED IN SHED"
            else -> "RESOLVED"
          },
          tintColor = when {
            isOpen -> SignalCrimsonContainer.copy(alpha = 0.85f)
            isAttendedInShed -> DepotTealContainer.copy(alpha = 0.88f)
            else -> SignalEmeraldContainer.copy(alpha = 0.85f)
          },
          textColor = when {
            isOpen -> SignalCrimsonOnContainer
            isAttendedInShed -> DepotTealOnContainer
            else -> SignalEmeraldOnContainer
          },
          borderColor = when {
            isOpen -> SignalCrimson
            isAttendedInShed -> DepotTeal
            else -> SignalEmerald
          }
        )
        if (isAttendedInShed && formattedScheduleDate.isNotBlank()) {
          GlassPillBadge(
            text = "SCHEDULE: $formattedScheduleDate",
            tintColor = SignalEmeraldContainer.copy(alpha = 0.88f),
            textColor = SignalEmeraldOnContainer,
            borderColor = SignalEmerald
          )
        }
        if (isAttendedInShed) {
          defect.attendedJobCardSectionEnum?.let { section ->
            GlassPillBadge(
              text = "JOB CARD: ${section.label}",
              tintColor = RailwayCobaltContainer.copy(alpha = 0.78f),
              textColor = RailwayCobaltOnContainer,
              borderColor = RailwayCobalt
            )
          }
        }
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

      if (defect.photoBase64List.isNotEmpty()) {
        DefectCardPhotoStrip(
          photos = defect.photoBase64List,
          onPreviewPhoto = onPreviewPhoto
        )
      }

      Text(
        text = buildString {
          append("Logged by ")
          append(defect.reportedByName.ifBlank { "Depot Staff" })
          if (defect.reportedByRole.isNotBlank()) append(" (${defect.reportedByRole})")
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (!isOpen && (isAttendedInShed || defect.resolvedByName.isNotBlank() || defect.resolutionNotes.isNotBlank())) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isAttendedInShed) DepotTealContainer.copy(alpha = 0.55f) else SignalEmeraldContainer.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, if (isAttendedInShed) DepotTeal.copy(alpha = 0.50f) else SignalEmerald.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = if (isAttendedInShed) {
                val schedPart = if (formattedScheduleDate.isNotBlank()) " · Schedule Date: $formattedScheduleDate" else ""
                "Attended in Shed$schedPart"
              } else {
                "Resolved by ${defect.resolvedByName.ifBlank { "Depot Control" }}"
              },
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isAttendedInShed) DepotTealOnContainer else SignalEmeraldOnContainer
            )
            if (isAttendedInShed && defect.resolvedByName.isNotBlank()) {
              Text(
                text = "Added to Job Card by ${defect.resolvedByName}",
                style = MaterialTheme.typography.labelSmall,
                color = DepotTealOnContainer
              )
            }
            if (defect.resolutionNotes.isNotBlank()) {
              Text(
                text = defect.resolutionNotes,
                style = MaterialTheme.typography.bodySmall,
                color = if (isAttendedInShed) DepotTealOnContainer else SignalEmeraldOnContainer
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
            itemsIndexed(
              items = filteredRakes,
              key = { index, rake -> "${rake.id.ifBlank { rake.rakeName }}_$index" }
            ) { _, rake ->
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
  DefectSeverity.ATTENDED -> Triple(
    SignalEmeraldContainer.copy(alpha = 0.88f),
    SignalEmeraldOnContainer,
    SignalEmerald
  )
  DefectSeverity.TEMPORARILY_ATTENDED -> Triple(
    SignalOrangeContainer.copy(alpha = 0.90f),
    SignalOrangeOnContainer,
    SignalOrange
  )
  DefectSeverity.NEED_SHED_ATTENTION -> Triple(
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
