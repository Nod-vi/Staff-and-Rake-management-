package com.example.model

/**
 * Single source of truth for the PPIO Roster Executive PowerPoint presentation.
 * Whenever a new feature is implemented in the app, add/update its entry here so that:
 * 1) The in-app presentation viewer always reflects the latest capabilities, and
 * 2) The downloaded/opened `.pptx` file automatically includes the new feature slides/items.
 */
data class PresentationKpi(
  val value: String,
  val label: String,
  val accentHex: String
)

data class PresentationSlideCard(
  val title: String,
  val accentHex: String,
  val bullets: List<Pair<String, String>>
)

data class PresentationStep(
  val title: String,
  val description: String,
  val accentHex: String
)

data class PresentationSlideSpec(
  val number: Int,
  val sectionTag: String,
  val title: String,
  val subtitle: String,
  val isHeroTitleSlide: Boolean = false,
  val heroSummary: String = "",
  val kpis: List<PresentationKpi> = emptyList(),
  val cards: List<PresentationSlideCard> = emptyList(),
  val stepsTitle: String = "",
  val steps: List<PresentationStep> = emptyList(),
  val stepsHighlightTint: Boolean = false
)

object FeaturePresentationCatalog {

  const val FILE_NAME = "PPIO_Roster_Features_Presentation.pptx"
  const val FOOTER_TEXT = "South Central Railway · EMU Car Shed, Moula-Ali (MLY) · Executive Feature Brief"

  private const val NAVY_PRIMARY = "1E3A8A"
  private const val COBALT = "2563EB"
  private const val TEAL = "0D9488"
  private const val EMERALD = "059669"
  private const val AMBER = "D97706"
  private const val CRIMSON = "DC2626"

  fun buildSlides(appVersionLabel: String = ""): List<PresentationSlideSpec> {
    val versionTag = appVersionLabel.trim().takeIf { it.isNotBlank() }?.let { " · v$it" }.orEmpty()
    return listOf(
      PresentationSlideSpec(
        number = 1,
        sectionTag = "SOUTH CENTRAL RAILWAY · EMU CAR SHED, MOULA-ALI (MLY)",
        title = "PPIO Roster",
        subtitle = "Digital Depot Operations, Scheduling & Maintenance Platform$versionTag",
        isHeroTitleSlide = true,
        heroSummary = "An integrated Android & cloud platform connecting Supervisors, SSEs, JEs, Shift Incharges, Storemates, and Technicians for real-time shift rostering, shed pit scheduling, automated Job Card generation, and online defect management.",
        cards = listOf(
          PresentationSlideCard(
            title = "Shift & Duty Control",
            accentHex = COBALT,
            bullets = listOf("" to "4 Daily Shifts · Conflict & Leave Guard · Weekly Roster PDF")
          ),
          PresentationSlideCard(
            title = "Shed & Rake Ops",
            accentHex = TEAL,
            bullets = listOf("" to "Road 1–3 Whiteboard · 5 Fleet Categories · Yard Position")
          ),
          PresentationSlideCard(
            title = "Job Cards & Defects",
            accentHex = EMERALD,
            bullets = listOf("" to "Auto 5–6 Section PDFs · Voice/Photo Defects · Dashboard Sync")
          ),
          PresentationSlideCard(
            title = "Governance & AI",
            accentHex = AMBER,
            bullets = listOf("" to "7 Roles Matrix · Approval Workflows · Gemini AI Assistant")
          )
        )
      ),
      PresentationSlideSpec(
        number = 2,
        sectionTag = "Executive Overview",
        title = "Why PPIO Roster: Modernizing Car Shed Operations",
        subtitle = "Replacing fragmented paper registers and manual messaging with real-time, conflict-free digital depot workflows",
        kpis = listOf(
          PresentationKpi("4 Shifts", "22/06, 06/14, 14/22 & 08/17 across Shed & Stations", COBALT),
          PresentationKpi("5 Fleet Types", "3-Ph EMU, Conv EMU, 3-Ph MEMU, BHEL MEMU & Vande Bharat", TEAL),
          PresentationKpi("7 User Roles", "Admin-governed per-menu access & approval chains", EMERALD),
          PresentationKpi("1-Tap Exports", "PDF & WhatsApp sheets for Rosters, Schedules, Duties & Job Cards", AMBER)
        ),
        cards = listOf(
          PresentationSlideCard(
            title = "Operational Challenges Addressed",
            accentHex = CRIMSON,
            bullets = listOf(
              "Zero Roster Conflicts:" to "Prevents double-booking staff or assigning personnel on approved Leave or Weekly Rest.",
              "Paperless Approval Chain:" to "JE / Storemate drafts require SSE / Supervisor sign-off before live publication.",
              "Standardized Documentation:" to "Eliminates manual re-typing of unit coach numbers on Daily Schedules and Job Cards.",
              "Defect-to-Shed Continuity:" to "Online line defects flow directly from station/rake logging into shed Job Cards.",
              "Past-Record Integrity:" to "Historical Rake Positions and Schedules auto-lock against unauthorized edits."
            )
          ),
          PresentationSlideCard(
            title = "Key Management & Official Benefits",
            accentHex = EMERALD,
            bullets = listOf(
              "Instant Shed Visibility:" to "Live Whiteboard shows Road 1–3 pit occupancy, schedules, directions & open defects.",
              "Workforce Accountability:" to "Tracks Shift Handover notes, SSE Shunting orders, and date-range staff metrics.",
              "Fleet Reliability Analytics:" to "Highlights defect frequency by rake type and identifies repeat-fault coaches.",
              "Role-Based Governance:" to "Admin configures Read-Only, Approval, or Full Control per role in real time.",
              "In-App PPT & Updates:" to "Live Features Presentation export plus signed GitHub Releases APK distribution."
            )
          )
        )
      ),
      PresentationSlideSpec(
        number = 3,
        sectionTag = "Workforce & Shift Planning",
        title = "Daily Shift Scheduling & Weekly Roster Management",
        subtitle = "Structured 4-shift coverage across Shed & Outstation Points with automated conflict detection and approval controls",
        cards = listOf(
          PresentationSlideCard(
            title = "4-Shift Operational Architecture",
            accentHex = COBALT,
            bullets = listOf(
              "Night Shift (22/06):" to "22:00 – 06:00 · Outstation focus at UR Station + Shed slots.",
              "Morning Shift (06/14):" to "06:00 – 14:00 · Primary Shed maintenance + SC Station.",
              "Afternoon Shift (14/22):" to "14:00 – 22:00 · Shed continuity + SC Station.",
              "General Shift (08/17):" to "08:00 – 17:00 · Depot general supervision, Shed & Medchal (MED)."
            )
          ),
          PresentationSlideCard(
            title = "Smart Conflict & Eligibility Guardrails",
            accentHex = AMBER,
            bullets = listOf(
              "Categorized Staff Picker:" to "Separates Available Staff from Conflicted / On-Leave personnel.",
              "Automatic Blockers:" to "Flags Approved Leave, Weekly Rest Day, and same-day double assignments.",
              "Shunter Verification:" to "Dedicated Shunter slot checks staff designation automatically.",
              "Emergency Override Audit:" to "Any exceptional override logs reason & officer accountability."
            )
          ),
          PresentationSlideCard(
            title = "Approval Workflow & Draft Preview",
            accentHex = TEAL,
            bullets = listOf(
              "Draft & Review:" to "JE / Storemate prepare assignments locally and Send for Supervisor Approval.",
              "Preview Before Publish:" to "Approvers inspect full draft roster before locking & publishing live.",
              "Unassigned Staff Prompt:" to "Before Save or Approval, unaccounted staff must be marked Leave or Rest.",
              "Technician Notifications:" to "Local alerts notify technicians of new duty assignments & upcoming shifts."
            )
          ),
          PresentationSlideCard(
            title = "Weekly Calendar, Reference Sheet & Share",
            accentHex = EMERALD,
            bullets = listOf(
              "Sunday-Start Roster Grid:" to "Full Roster & Wide Sheet views with color-coded Rest/Leave & role bands.",
              "Fixed Reference Week Sheet:" to "Sun–Sat master template unaffected by leaves or daily shifts; fill from Daily Shifts & copy to Weekly Calendar.",
              "Formatted PDF & Image Export:" to "Generates print-ready A4 PDF or sharp PNG image with duty & leave/rest tags.",
              "Flexible Share & Download:" to "Choose Share PDF or Share Image on WhatsApp, or save to Device Downloads."
            )
          )
        )
      ),
      PresentationSlideSpec(
        number = 4,
        sectionTag = "Fleet & Yard Visibility",
        title = "Rake Manager, Coach Master & Live Rake Position",
        subtitle = "Unique Coach Master registry, digital twin of EMU, MEMU & Vande Bharat formations, and daily yard positioning",
        cards = listOf(
          PresentationSlideCard(
            title = "Coach Master & Formation Database",
            accentHex = COBALT,
            bullets = listOf(
              "Coach Master Registry:" to "Create, edit & delete unique coaches in Rakes → Coach Master; full fleet pre-loaded with zero duplicates.",
              "Full-Number Deduplication:" to "Distinguishes matching short numbers (e.g. 26B / 401026B vs 26B / 104626B) by comparing full coach numbers.",
              "POH & Detached Tracking:" to "Tracks Last POH & POH Due dates (overdue alerts), and displays Last IA & Last IC dates when detached/spare.",
              "Smart Formation Dropdown:" to "Formation/spare editor lists only unassigned coaches of the matching rake type & auto-fills all coach fields.",
              "5 Fleet Categories + Spare Units:" to "3-Ph EMU, Conv EMU, 3-Ph MEMU, BHEL MEMU & Vande Bharat with Reverse flip, Copy & full search."
            )
          ),
          PresentationSlideCard(
            title = "Morning & Evening Rake Position Board",
            accentHex = TEAL,
            bullets = listOf(
              "Dual Daily Snapshots:" to "Dedicated Morning and Evening position tabs for all EMU and MEMU rakes/links.",
              "Rapid Entry Controls:" to "Searchable rake picker plus 'Copy Morning' and 'Copy Prev Evening' shortcuts.",
              "Link Status & Notes:" to "Supports CANCELLED markers, custom notes, train numbers, TMR & On-Duty Staff header.",
              "Admin KZJ Visibility Toggle:" to "Configurable Admin option to show or hide KZJ rakes (67764, 67765, 17003) in share sheets.",
              "Past-Date Protection & Share:" to "Past-date Rake Positions lock to Admin only; current board exports as Image or Text."
            )
          )
        )
      ),
      PresentationSlideSpec(
        number = 5,
        sectionTag = "Shed Pit Planning",
        title = "Daily Shed Schedule Whiteboard & Approval Flow",
        subtitle = "Visualizing Road 1, Road 2 & Road 3 rake placements, unit-wise schedules, and live defect status at a glance",
        cards = listOf(
          PresentationSlideCard(
            title = "Pit Road Placement & Granular Scheduling",
            accentHex = COBALT,
            bullets = listOf(
              "Standardized Pit Roads:" to "Schedules complete rakes onto Road 1, Road 2, Road 3 & optional Extension Road.",
              "Category-Aware Granularity:" to "Basic-Unit-Wise for 3-Ph EMU, MEMU, BHEL & Vande Bharat; Coach-Wise for Conv EMU.",
              "Full Railway Schedule Codes:" to "Trip, IA, IC, IC2, Brake Schedule, POH, A/POH, Special Attention, Weekly, Monthly, Q & 9M.",
              "Quick Road Swapping:" to "Change Roads dialog moves or swaps rakes while keeping all schedules intact."
            )
          ),
          PresentationSlideCard(
            title = "Dashboard Live Schedule Whiteboard",
            accentHex = EMERALD,
            bullets = listOf(
              "Visual Whiteboard Card:" to "Displays full coach numbers (including middle DMC for MEMU) and color-coded schedules.",
              "Real-Time Defect Badges:" to "Shows active Open Defect count directly on each scheduled rake row.",
              "Approval Governance:" to "JE / Storemate draft schedules for approval; SSE / Supervisor preview and publish.",
              "Tomorrow's Schedules Share:" to "Exports formatted WhatsApp Text or High-Res Image with editable KZJ/SC & pit notes."
            )
          )
        ),
        stepsTitle = "End-to-End Daily Shed Schedule Workflow",
        steps = listOf(
          PresentationStep("1. Pick Date & Road", "Assign rake to Road 1, 2, 3 or Ext with direction.", COBALT),
          PresentationStep("2. Set Schedules", "Tap unit or coach pills (Trip, IA, IC, Weekly, etc.).", TEAL),
          PresentationStep("3. Draft / Approve", "Publish directly (SSE/Admin) or send draft for approval.", AMBER),
          PresentationStep("4. Whiteboard & Logs", "Updates Dashboard board & logs Last IA/IC dates.", EMERALD),
          PresentationStep("5. Export & Job Cards", "Share Tomorrow's Sheet & auto-populate Job Cards.", NAVY_PRIMARY)
        )
      ),
      PresentationSlideSpec(
        number = 6,
        sectionTag = "Automated Paperwork",
        title = "MLY Job Card Preparation & Print-Ready PDF Export",
        subtitle = "Generating authentic South Central Railway / EMU Car Shed / MLY Job Cards directly from scheduled rakes",
        cards = listOf(
          PresentationSlideCard(
            title = "Intelligent Category-Based Section Routing",
            accentHex = COBALT,
            bullets = listOf(
              "3-Ph EMU / 3-Ph MEMU / Spare Unit (6 Cards):" to "ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, BODY & MEDHA.",
              "BHEL MEMU & Conv EMU (5 Cards):" to "Generates first 5 sections automatically (excludes MEDHA).",
              "Vande Bharat (5 Cards):" to "Generates ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY & MEDHA (excludes BODY).",
              "Blank Printed Template Mode:" to "Produces empty 2-per-sheet printed templates anytime no schedule is selected."
            )
          ),
          PresentationSlideCard(
            title = "Authentic SCR Form & Automated Fill",
            accentHex = EMERALD,
            bullets = listOf(
              "Auto Coach Grid & Unit Spans:" to "Populates 16-column coach grid (full middle DMC for MEMU; full DTC for VB/3-Ph) & full schedule names.",
              "Line 1 Schedule Summary:" to "Stacked primary coaches with brace '}' and short prefix (e.g., T/IA/T, W/W/W/M/W).",
              "Dashboard Defect Sync & Edits:" to "Auto-pulls section-tagged defects from Dashboard plus manual repair lines.",
              "A4 Landscape PDF (2 Slips / Page):" to "Exports multi-page PDF with header vertical dividers & uniform repair text sizing."
            )
          )
        ),
        stepsTitle = "Zero Manual Transcribing: Auto-Prepared Section Slips",
        steps = listOf(
          PresentationStep("ELECTRICAL", "All Fleet Categories", COBALT),
          PresentationStep("PNEUMATIC", "All Fleet Categories", COBALT),
          PresentationStep("MECHANICAL", "All Fleet Categories", COBALT),
          PresentationStep("ROTARY", "All Fleet Categories", COBALT),
          PresentationStep("BODY", "EMU & MEMU Only", TEAL),
          PresentationStep("MEDHA", "3-Ph EMU/MEMU & VB", AMBER)
        )
      ),
      PresentationSlideSpec(
        number = 7,
        sectionTag = "Reliability & Maintenance",
        title = "Online Defect Tracking, Analytics & Job Card Bridge",
        subtitle = "Closing the loop between line defect reporting, coach hotspot analytics, and shed maintenance execution",
        cards = listOf(
          PresentationSlideCard(
            title = "Coach-Level Defect Capture",
            accentHex = CRIMSON,
            bullets = listOf(
              "Visual Rake & Coach Selector:" to "Pick any rake and tap exact coach position (DTC, DMC, MC, TC) to log faults.",
              "Hands-Free Voice Dictation:" to "Integrated speech-to-text supports quick defect & resolution remark entry.",
              "Photo Evidence Attachment:" to "Attach Camera or Gallery photos directly to defect logs with fullscreen preview.",
              "Severity & Station Duty Access:" to "Tracks Need Shed Attention / Temp Attended; station-duty staff can log faults."
            )
          ),
          PresentationSlideCard(
            title = "Defect Analytics & Hotspot Detection",
            accentHex = AMBER,
            bullets = listOf(
              "Frequency by Rake Category:" to "Visual bar breakdown across 3-Ph EMU, Conv EMU, MEMU, BHEL & Vande Bharat.",
              "Recurrent Maintenance Hotspots:" to "Automatically flags repeat faults on specific coaches within selected time windows.",
              "Instant Log Filtering:" to "One-tap filter jumps directly to recurring coach defect history.",
              "Shareable Summaries:" to "Export clean defect status summaries via WhatsApp or system share."
            )
          )
        ),
        stepsTitle = "Closed-Loop Dashboard → Section Job Card Workflow",
        steps = listOf(
          PresentationStep("1. Rake on Whiteboard", "Dashboard shows active Open Defects count on the scheduled rake.", COBALT),
          PresentationStep("2. Select Defects", "Tap rake to open Scheduled Rake Defects dialog & pick items.", TEAL),
          PresentationStep("3. Pick Target Section", "Tap 'Added to Job Card' & select exact section (e.g., ELECTRICAL).", AMBER),
          PresentationStep("4. Auto-Adds to Job Card", "Archives as Attended in Shed & populates that section's Job Card PDF.", EMERALD)
        ),
        stepsHighlightTint = true
      ),
      PresentationSlideSpec(
        number = 8,
        sectionTag = "Daily Operations",
        title = "Leave, Relief Permissions, Handover & Tomorrow's Duties",
        subtitle = "Streamlining day-to-day administrative approvals, shift continuity, and duty sheet distribution",
        cards = listOf(
          PresentationSlideCard(
            title = "Leave & Weekly Rest Management",
            accentHex = COBALT,
            bullets = listOf(
              "Digital Leave Applications:" to "Staff submit leave ranges with instant confirmation & SSE forwarding.",
              "Approval & Balance Tracking:" to "Supervisors approve/reject pending requests and manage balances.",
              "Calendar & Vacate Safeguards:" to "Visual leave calendar and alerts if leave overlaps a scheduled shift.",
              "Weekly Rest Administration:" to "Centralized rest-day configuration synced directly into shift rules."
            )
          ),
          PresentationSlideCard(
            title = "Shift Handover, Shunting & On-Duty Selector",
            accentHex = TEAL,
            bullets = listOf(
              "On-Duty Shift Incharge Selector:" to "Displays current JE/SSE Shift Incharge to Technicians with 1-tap phone call.",
              "Digital Shift Handover Log:" to "Outgoing Shift Incharge logs pending works for incoming shift sign-off.",
              "SSE Shunting Instructions:" to "SSEs post shift-specific shunting orders onto Shift Incharge dashboards.",
              "Auto Carry-Forward:" to "Incomplete handover or shunting items carry forward to next shift automatically."
            )
          ),
          PresentationSlideCard(
            title = "Duty Relief Permissions & Contacts",
            accentHex = AMBER,
            bullets = listOf(
              "Structured Permission Log:" to "Records short-duration relief grants with audit timestamps & officer names.",
              "Role-Controlled Deletion:" to "Shift Incharges / JEs grant relief while higher roles manage removal.",
              "Important Depot Contacts:" to "Quick-access directory of critical shed, station, and control numbers."
            )
          ),
          PresentationSlideCard(
            title = "Tomorrow's Duties Sheet & Exports",
            accentHex = EMERALD,
            bullets = listOf(
              "Consolidated Daily Sheet:" to "Compiles Shed & Station assignments, Shift Incharges, Leaves & Rests.",
              "Auto-Fill Date Range:" to "Admin/Supervisors auto-fill recurring shift patterns across future dates.",
              "Instant Share & PDF:" to "1-tap formatted WhatsApp Duty Text or Print-Ready PDF export."
            )
          )
        )
      ),
      PresentationSlideSpec(
        number = 9,
        sectionTag = "Management Intelligence",
        title = "Supervisor Analytics, Staff Directory & AI Assistant",
        subtitle = "Data-driven workforce monitoring, training compliance tracking, and Gemini-powered operational intelligence",
        cards = listOf(
          PresentationSlideCard(
            title = "Supervisor Performance Analytics",
            accentHex = COBALT,
            bullets = listOf(
              "Flexible Reporting Windows:" to "Analyze metrics across This Month, Last 30 Days, or Full Year.",
              "Staff-Level & Depot Views:" to "Inspect individual technician/supervisor workload or depot trends.",
              "Key Operational Metrics:" to "Tracks total duties, shift distribution, Leave days, Permissions & Overrides.",
              "Visual Performance Charts:" to "Clear bar charts support fair duty rotation & fatigue monitoring."
            )
          ),
          PresentationSlideCard(
            title = "Staff Directory & Training Compliance",
            accentHex = TEAL,
            bullets = listOf(
              "Complete Personnel Registry:" to "Designations (SSE, JE, SR.TECH, TECH I–III, SHUNTER, KHP, ACT APPRENTICE) & contacts.",
              "Competency Tags:" to "Tracks Pointsman qualification & Weekly Rest day per employee.",
              "Training Due Alerts:" to "Flags staff approaching or overdue for mandatory refresher training.",
              "One-Tap Communication:" to "Direct call actions across Staff Directory and active duty views."
            )
          ),
          PresentationSlideCard(
            title = "PPIO AI Assistant (Gemini)",
            accentHex = AMBER,
            bullets = listOf(
              "Depot-Context Intelligence:" to "Answers natural-language queries on live shifts, leaves & shed status.",
              "Google Search Grounding:" to "Supports broader technical & railway rule lookups when required.",
              "Multimodal Photo Analysis:" to "Attach whiteboard or defect photos directly in chat for AI analysis.",
              "Role-Controlled Access:" to "Admin governs per-role AI assistant capabilities cleanly."
            )
          )
        )
      ),
      PresentationSlideSpec(
        number = 10,
        sectionTag = "Governance & Security",
        title = "Role-Based Access Control, Security & App Lifecycle",
        subtitle = "Zero-trust Firebase architecture with granular Admin controls built for railway organizational hierarchy",
        cards = listOf(
          PresentationSlideCard(
            title = "7-Tier Role Hierarchy & Admin Roles Manager",
            accentHex = NAVY_PRIMARY,
            bullets = listOf(
              "7 Structured Roles:" to "Admin, Supervisor, SSE, JE, ShiftIncharge, Storemate, and Technician.",
              "Granular 11-Menu Control:" to "Set Dashboard, Shifts, Duties, Leave, Permissions, Rakes, Job Cards, Defects, Staff, Users & AI to Hidden, Read Only, Approval, or Full Control.",
              "Defect-to-Job-Card Toggle:" to "Dedicated per-role control for archiving Dashboard defects into Job Cards.",
              "Dashboard Feature Toggles:" to "Admin can toggle Shift Handover, Shunting Log & Shift Incharge Selector.",
              "Live Enforcement:" to "Both Android UI and Firestore backend security rules enforce access in real time."
            )
          ),
          PresentationSlideCard(
            title = "Data Security & Audit Controls",
            accentHex = CRIMSON,
            bullets = listOf(
              "Firebase Auth & Cloud Sync:" to "Encrypted real-time Firestore sync with strict server-side rules.",
              "Mandatory Password Rotation:" to "Default-password accounts must set a personal password on first sign-in.",
              "Historical Lockouts:" to "Past-date Rake Positions and Daily Schedules lock to Admin-only edits."
            )
          ),
          PresentationSlideCard(
            title = "In-App Presentation & Updates",
            accentHex = EMERALD,
            bullets = listOf(
              "In-App PPT Viewer & Export:" to "Higher officials can view, download & share this live `.pptx` deck anytime inside the app.",
              "Signed APK Updates:" to "Admin distributes new releases via App Updates Manager to all shed devices.",
              "Automated Unit Testing:" to "Tests validate Role Policies, Defect Archiving & Job Card PDF generation."
            )
          )
        )
      )
    )
  }
}
