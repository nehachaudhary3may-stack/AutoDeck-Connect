package com.example.knowledge

/**
 * Curated 100% offline knowledge base bundled directly inside AutoDeck.
 *
 * Every article explicitly labels whether it is:
 * - AUTODECK_VERIFIED (verified behaviour of this app),
 * - VEHICLE_PROFILE_VERIFIED (India statutory emergency 112 or user's configured 2020 Hyundai Creta E profile), or
 * - GENERAL_GUIDANCE (general automotive advice — always verify exact specs in your owner's manual).
 */
object OfflineKnowledgeLibrary {

    val articles: List<KnowledgeArticle> = listOf(
        // ── AUTODECK FEATURES (7) ──────────────────────────────────────────────
        KnowledgeArticle(
            id = "ad_dashboard_dock",
            title = "Dashboard Home & Smart App Dock",
            summary = "Customize quick-access tiles, widgets, and pinned apps for fast one-tap driving access.",
            bodyPoints = listOf(
                "Swipe or tap the Menu button from the Dashboard to browse all AutoDeck tools and installed Android apps.",
                "Use Dashboard Studio to rearrange home widgets and adjust card visibility.",
                "Long-press or edit the Smart App Dock to pin your most-used navigation, phone, and music apps.",
                "All layout choices and pinned shortcuts are saved locally on the head unit and survive restarts."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified for AutoDeck 2.0 on Android head units.",
            tags = listOf("dashboard", "home", "dock", "widgets", "shortcuts", "customize", "apps"),
            voiceSummary = "Open Dashboard Studio to customize widgets, or edit the Smart App Dock to pin your favourite apps locally.",
            relatedRoute = "dashboard_studio",
            relatedRouteLabel = "Open Dashboard Studio"
        ),
        KnowledgeArticle(
            id = "ad_media_audio_profiles",
            title = "Universal Media Center & Audio Profiles",
            summary = "Play local, USB, or Bluetooth audio and switch equalizer profiles like Balanced, Vocal, Bass, or Custom.",
            bodyPoints = listOf(
                "Open Media Center to switch between USB music, local audio files, Bluetooth audio, and Ambient Sound Studio.",
                "Audio Profiles let you select Balanced, Vocal, Bass, Classical, Rock, or a custom equalizer curve.",
                "Supported equalizer bands only activate when the Android head unit exposes a compatible audio effect session.",
                "Open Music Visualizer Studio for Spectrum Bars, Waveform, Circular, Particles, or Minimal playback visuals."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified for AutoDeck Media Center and Advanced Sound Studio.",
            tags = listOf("music", "audio", "equalizer", "bass", "vocal", "bluetooth", "usb", "visualizer", "sound"),
            voiceSummary = "Use Media Center for USB, local, and Bluetooth audio, and pick an Audio Profile such as Balanced, Vocal, Bass, or Custom.",
            relatedRoute = "music_source_selection",
            relatedRouteLabel = "Open Media Center"
        ),
        KnowledgeArticle(
            id = "ad_ambient_clock",
            title = "Ambient Sound Studio & Clock Collection",
            summary = "Relax with offline looping nature sounds and choose Classic, Minimal, Premium Analog, Digital, Flip, or Automotive clocks.",
            bodyPoints = listOf(
                "Ambient Sound Studio includes 7 bundled offline tracks: Rain, Forest, Ocean Waves, Water Stream, Wind, Fireplace, and White Noise.",
                "You can mix multiple ambient tracks together, adjust individual volumes, and set an automatic sleep timer.",
                "Clock Collection supports 12-hour or 24-hour format, optional seconds, Day and Night appearances, and customizable backgrounds.",
                "Choose your default clock to integrate directly with Screensaver Studio."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified offline media bundled directly in AutoDeck.",
            tags = listOf("ambient", "rain", "forest", "fireplace", "sleep timer", "clock", "analog", "screensaver"),
            voiceSummary = "Ambient Sound Studio plays seven bundled offline sounds with a sleep timer, and Clock Collection gives you six day and night clock styles.",
            relatedRoute = "ambient_sound_studio",
            relatedRouteLabel = "Open Ambient Sound"
        ),
        KnowledgeArticle(
            id = "ad_fuel_parking",
            title = "Fuel Station Finder & Find My Parking",
            summary = "Locate nearby petrol stations and save your parked car location, floor, and notes offline.",
            bodyPoints = listOf(
                "Find My Parking saves your GPS coordinates (when location permission is granted), floor level, pillar number, and text notes locally.",
                "Saved parking memories work completely offline when you return to a basement or crowded lot.",
                "Fuel Station Finder helps you search and hand off directions to a supported maps app when connectivity is available.",
                "AutoDeck never fabricates live fuel prices or fake parking coordinates when GPS is unavailable."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified AutoDeck navigation utilities.",
            tags = listOf("fuel", "petrol", "parking", "location", "gps", "pillar", "floor", "memory"),
            voiceSummary = "Save your parking spot, floor, and pillar note offline inside Find My Parking. GPS is only recorded when permitted.",
            relatedRoute = "parking_memory",
            relatedRouteLabel = "Open Parking Memory"
        ),
        KnowledgeArticle(
            id = "ad_expense_manager",
            title = "Vehicle Expense Manager & Mileage Logs",
            summary = "Track fuel, servicing, repairs, accessories, insurance, and miscellaneous car expenses locally.",
            bodyPoints = listOf(
                "Record every expense with amount, date, category, and optional notes.",
                "Review monthly and yearly totals, category breakdowns, simple charts, and your expense timeline.",
                "You can edit or delete any saved record and export records when needed.",
                "AutoDeck only computes totals from records you actually enter and never invents fuel consumption numbers."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified local financial storage in AutoDeck.",
            tags = listOf("expense", "budget", "fuel", "mileage", "service", "insurance", "export", "report"),
            voiceSummary = "Log fuel, servicing, repairs, and insurance in the Expense Manager. All records stay stored locally on your device.",
            relatedRoute = "budget_dashboard",
            relatedRouteLabel = "Open Expense Manager"
        ),
        KnowledgeArticle(
            id = "ad_welcome_boot",
            title = "Smart Welcome & Smart Boot Manager",
            summary = "Personalize driver greetings and configure boot behaviour, startup delays, and priority order.",
            bodyPoints = listOf(
                "Startup Experience Studio lets you set driver profiles, personalized greetings, safety reminders, and optional voice announcements.",
                "Smart Boot Manager detects head-unit restarts, tracks boot logs, and lets you configure startup delay and resume-last-screen behaviour.",
                "Android 10+ restricts silent background app launches after boot unless AutoDeck is set as Default Home Launcher or allowed by OEM settings.",
                "Duplicate-launch protection prevents repeatedly opening the same app during one boot cycle."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified for Android 10+ head units.",
            tags = listOf("boot", "startup", "welcome", "profile", "greeting", "delay", "auto start", "launcher"),
            voiceSummary = "Personalize driver greetings in Startup Studio and configure boot delay and priority order inside Smart Boot Manager.",
            relatedRoute = "smart_boot_manager",
            relatedRouteLabel = "Open Boot Manager"
        ),
        KnowledgeArticle(
            id = "ad_system_health",
            title = "System Health Dashboard",
            summary = "Monitor available RAM, internal storage, Android and AutoDeck versions, battery status if exposed, and in-app frame timing.",
            bodyPoints = listOf(
                "Open System Health Dashboard from Quick Settings or the Menu screen to view radial gauges for RAM, internal storage, and app heap.",
                "Active resource warnings alert you when storage drops below 15% free, RAM is low, or thermal status becomes elevated.",
                "In-app frame rate and heap trend graphs measure AutoDeck only while the dashboard is open.",
                "Unavailable head-unit sensors such as CPU temperature, live CPU %, and battery health are honestly labeled unavailable."
            ),
            category = KnowledgeCategory.AUTODECK_FEATURES,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified read-only Android diagnostics.",
            tags = listOf("health", "ram", "memory", "storage", "battery", "fps", "version", "diagnostics", "warning"),
            voiceSummary = "Check RAM, internal storage, warnings, and Android version in the System Health Dashboard. Restricted sensors are never fabricated.",
            relatedRoute = "system_performance_centre",
            relatedRouteLabel = "Open System Health"
        ),

        // ── VEHICLE MAINTENANCE (7) ────────────────────────────────────────────
        KnowledgeArticle(
            id = "vm_creta_profile_reminder",
            title = "2020 Hyundai Creta E — Profile Reminders",
            summary = "Keep your service schedule, PUC, insurance, and RC renewal dates organized inside Vehicle Care.",
            bodyPoints = listOf(
                "Your AutoDeck profile is configured for a 2020 Hyundai Creta E (India).",
                "Track upcoming PUC, comprehensive/third-party insurance, RC validity, and periodic service reminders in Vehicle Care.",
                "Exact engine oil grade, coolant type, spark plug intervals, and torque specs depend on your engine and fuel variant (petrol/diesel).",
                "Always verify exact factory service intervals and fluid specifications inside the official Hyundai Owner's Manual or at an authorized service centre."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.VEHICLE_PROFILE_VERIFIED,
            sourceNote = "Vehicle profile: 2020 Hyundai Creta E (India). Verify exact specs in Hyundai Owner's Manual.",
            tags = listOf("creta", "hyundai", "2020", "puc", "insurance", "rc", "service", "manual", "reminder"),
            voiceSummary = "Your profile is set to 2020 Hyundai Creta E. Track PUC, insurance, and service dates in Vehicle Care, and verify exact fluid specs in the Hyundai Owner's Manual.",
            relatedRoute = "vehicle_care",
            relatedRouteLabel = "Open Vehicle Care"
        ),
        KnowledgeArticle(
            id = "vm_engine_oil",
            title = "Engine Oil Check & Service Basics",
            summary = "How to safely check oil level on a flat surface and spot signs you need a service visit.",
            bodyPoints = listOf(
                "Park on level ground, turn off the engine, and wait several minutes for oil to settle before checking the dipstick.",
                "Pull the dipstick, wipe it clean, re-insert fully, and confirm the oil film sits between the Min and Max marks.",
                "If oil is consistently low, dark with a burnt smell, or the oil warning light stays on, schedule an inspection promptly.",
                "Do not mix unknown oil grades; check your Hyundai Owner's Manual for the exact approved viscosity and specification."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General automotive maintenance guidance. Check official manual for exact oil viscosity and capacity.",
            tags = listOf("oil", "engine", "dipstick", "maintenance", "service", "change", "warning light"),
            voiceSummary = "Check engine oil on level ground with the engine off and settled. Confirm the level is between Min and Max, and verify oil grade in your owner's manual."
        ),
        KnowledgeArticle(
            id = "vm_tyre_care",
            title = "Tyre Pressure, Tread & Alignment",
            summary = "Routine tyre checks improve braking grip, comfort, fuel economy, and blowout safety.",
            bodyPoints = listOf(
                "Check all four tyres plus the spare when tyres are cold (before driving far).",
                "Read the exact recommended PSI printed on the driver-side door-jamb placard — do not guess from sidewall maximum pressure.",
                "Inspect tread depth indicators and check sidewalls for bulges, nails, cracks, or uneven shoulder wear.",
                "If the steering pulls to one side or vibrates at highway speed, arrange wheel alignment and balancing."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General tyre safety guidance. Always follow the PSI placard on your vehicle's door jamb.",
            tags = listOf("tyre", "tire", "pressure", "psi", "tread", "alignment", "spare", "puncture"),
            voiceSummary = "Check cold tyre pressure against the driver-side door-jamb placard, inspect tread depth and sidewalls, and never ignore a pulling steering wheel."
        ),
        KnowledgeArticle(
            id = "vm_coolant_washer",
            title = "Coolant & Windshield Washer Checks",
            summary = "Safe visual inspection tips to avoid overheating burns and poor visibility.",
            bodyPoints = listOf(
                "Never open the radiator or coolant expansion cap while the engine is hot — pressurized steam causes severe burns.",
                "With the engine completely cool, visually confirm coolant sits between the reservoir's Min and Max lines.",
                "Top up windshield washer fluid regularly and inspect wiper rubber strips before monsoon driving.",
                "If the temperature warning lamp illuminates while driving, safely pull over, switch off the engine, and call roadside assistance."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General safety guidance. Use only manufacturer-approved coolant type.",
            tags = listOf("coolant", "overheating", "radiator", "washer", "wiper", "monsoon", "temperature"),
            voiceSummary = "Never open a hot coolant cap. Visually check fluid levels when the engine is cold, and pull over safely if the temperature warning light turns on."
        ),
        KnowledgeArticle(
            id = "vm_battery_electrical",
            title = "Car Battery Care & Head-Unit Power",
            summary = "Avoid accidental battery drain during parked music playback and recognize weak-battery signs.",
            bodyPoints = listOf(
                "Avoid running headlights, cabin lights, or aftermarket audio at high volume for long periods with the engine off.",
                "Slow engine cranking, dim headlamps at idle, or flickering head-unit reboots may indicate a weakening 12V battery or alternator issue.",
                "Keep battery terminals clean and tightly clamped; ask a technician before disconnecting terminals on modern cars.",
                "Aftermarket Android head units typically do not report the vehicle's true 12V starter-battery health to Android software."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General electrical care. Battery testing requires a physical load or conductance tester.",
            tags = listOf("battery", "12v", "alternator", "crank", "drain", "head unit", "power"),
            voiceSummary = "Avoid long accessory use with the engine off. Slow cranking signals a weak battery, and Android software cannot test your car's 12 volt battery health."
        ),
        KnowledgeArticle(
            id = "vm_brakes_lights",
            title = "Brakes, Lights & Visibility Routine",
            summary = "Quick walk-around checks before daily commutes or night highway journeys.",
            bodyPoints = listOf(
                "Listen for persistent squealing, grinding, or steering pulsation when braking — have pads and rotors inspected promptly.",
                "Check low beams, high beams, brake lamps, turn indicators, hazard lights, and reverse lamps during a monthly walk-around.",
                "Keep headlamp lenses clean so night illumination stays sharp without scattering glare.",
                "Do not drive with a soft or sinking brake pedal; stop safely and arrange towing."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General roadworthiness guidance.",
            tags = listOf("brakes", "pads", "lights", "headlamp", "indicator", "hazard", "night", "safety"),
            voiceSummary = "Inspect brake response and check all exterior lights monthly. Grinding noises or a soft brake pedal require immediate professional inspection."
        ),
        KnowledgeArticle(
            id = "vm_long_trip_checklist",
            title = "Pre-Trip Highway Checklist",
            summary = "A calm 5-minute check before heading out on an outstation or highway drive.",
            bodyPoints = listOf(
                "Verify physical or valid digital copies of RC, driving licence, insurance, and PUC certificate.",
                "Check tyre pressures (including the spare), washer fluid, engine oil level, and wiper blades.",
                "Confirm your phone, emergency number 112, and roadside contact are ready inside Emergency Information.",
                "Save offline music, ambient sounds, and backup offline navigation maps before leaving city coverage."
            ),
            category = KnowledgeCategory.VEHICLE_MAINTENANCE,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General travel preparation guidance.",
            tags = listOf("trip", "highway", "checklist", "documents", "puc", "insurance", "spare", "offline"),
            voiceSummary = "Before a long drive, check documents, tyre pressure including the spare, fluids, emergency contacts, and save offline media before leaving coverage."
        ),

        // ── DASHBOARD & INFOTAINMENT HELP (6) ──────────────────────────────────
        KnowledgeArticle(
            id = "dh_creta_voice",
            title = "Using Creta Voice Offline Commands",
            summary = "Control AutoDeck screens, media, volume, and reminders hands-free without internet.",
            bodyPoints = listOf(
                "Say commands such as 'Open Maps', 'Open Music', 'Open Vehicle Care', 'Open Parking Centre', 'Volume Up', or 'Open Knowledge Centre'.",
                "On-device voice recognition works offline when the English speech pack or wake-word model is installed on the head unit.",
                "Open Voice Command Customizer to inspect phrases, disable individual commands, or test matching safely while parked.",
                "For safety, potentially distracting actions always require explicit parked confirmation."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified Creta Voice offline command grammar.",
            tags = listOf("voice", "creta voice", "wake word", "microphone", "offline", "commands", "hands free"),
            voiceSummary = "Creta Voice works offline with phrases like Open Music, Open Vehicle Care, Volume Up, and Open Knowledge Centre. Customize phrases in Voice Customizer.",
            relatedRoute = "voice_command_customizer",
            relatedRouteLabel = "Open Voice Customizer"
        ),
        KnowledgeArticle(
            id = "dh_bluetooth_tips",
            title = "Bluetooth Audio & Calling Troubleshooting",
            summary = "Fix choppy playback, missing song titles, or disconnected hands-free phone profiles.",
            bodyPoints = listOf(
                "Ensure both 'Phone audio' (calls) and 'Media audio' (music) are enabled on your paired smartphone's Bluetooth settings.",
                "If audio stutters or reconnect fails, toggle Bluetooth off for 5 seconds on both phone and head unit, then reconnect.",
                "Delete stale duplicate pairings if the head unit keeps trying to connect to an older phone.",
                "Media metadata (track/artist) depends on Bluetooth AVRCP support and notification access permissions."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General Android Bluetooth troubleshooting.",
            tags = listOf("bluetooth", "pair", "audio", "calls", "stutter", "avrcp", "reconnect", "phone"),
            voiceSummary = "Check that both Phone and Media audio toggles are enabled on your phone, clear old duplicate pairings, and grant notification access for track titles.",
            relatedRoute = "smart_device_manager",
            relatedRouteLabel = "Open Device Manager"
        ),
        KnowledgeArticle(
            id = "dh_usb_media",
            title = "USB Drive Music & Folder Tips",
            summary = "Organize pen drives cleanly so Android head units scan audio quickly and reliably.",
            bodyPoints = listOf(
                "Format USB flash drives cleanly (FAT32 is widest-compatible on Android 10 head units; avoid very cluttered root folders).",
                "Group tracks inside simple folders such as Music/Artist or Music/Playlist for faster browsing.",
                "Prefer standard formats like MP3, M4A/AAC, FLAC, or WAV depending on codec support on your head unit.",
                "Do not unplug a USB drive while copying files or recording exports."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General Android 10 head-unit USB guidance.",
            tags = listOf("usb", "pendrive", "fat32", "mp3", "flac", "folder", "scan", "storage"),
            voiceSummary = "Use FAT32 formatted USB drives with neat folders and standard formats like MP3, M4A, or WAV for fast and reliable playback."
        ),
        KnowledgeArticle(
            id = "dh_day_night_display",
            title = "Day/Night Themes & Reduced Glare",
            summary = "Switch smoothly between bright daytime legibility and calm low-glare night themes.",
            bodyPoints = listOf(
                "Use Theme Gallery and Auto Night Mode to switch automatically by time schedule or preferred light/dark theme.",
                "Choose softer contrast palettes at night to avoid distracting windshield reflections.",
                "If brightness sliders cannot change hardware backlight, Android 'Modify System Settings' permission or OEM firmware control may be required.",
                "Reduced-animation mode in Settings helps older Android 10 head units feel crisper."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified AutoDeck Theme Gallery & Auto Night Mode behaviour.",
            tags = listOf("theme", "night", "day", "brightness", "glare", "display", "dark mode", "animation"),
            voiceSummary = "Open Theme Gallery to pick Day and Night themes, or enable reduced animation mode for smoother performance on Android 10 hardware.",
            relatedRoute = "theme_gallery",
            relatedRouteLabel = "Open Theme Gallery"
        ),
        KnowledgeArticle(
            id = "dh_android_limits",
            title = "Android 10 Head-Unit Background Limits",
            summary = "Why Android restricts silent background launching, CPU % telemetry, and forced app killers.",
            bodyPoints = listOf(
                "Android 10 enforces background activity launch limits after reboot; setting AutoDeck as Default Home Launcher gives the most reliable boot experience.",
                "Android hides live system CPU %, CPU temperature, and battery health from standard apps to protect privacy and hardware.",
                "Avoid third-party 'RAM booster' apps — Android manages memory automatically, and forced killing can break music or voice services.",
                "Always check the System Health Dashboard for real warnings instead of fake optimization scores."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "Applies broadly to Android 10+ (API 29+) infotainment systems.",
            tags = listOf("android 10", "background", "permissions", "cpu", "ram booster", "restrictions", "boot"),
            voiceSummary = "Android 10 limits silent background launches and hides CPU percent and temperature. Avoid fake RAM boosters and set AutoDeck as Default Home for reliable boot."
        ),
        KnowledgeArticle(
            id = "dh_slow_screen_help",
            title = "Troubleshooting Slow Screen or Low Storage",
            summary = "Practical steps when animations stutter, music pauses, or apps take longer to open.",
            bodyPoints = listOf(
                "Open System Health Dashboard and check if internal storage has dropped under 15% free or RAM is low.",
                "Clear large unused video downloads or old app caches via Android Storage Settings.",
                "Disable heavy visual effects in Music Visualizer Studio or enable reduced-animation mode for smoother UI.",
                "Restart the head unit cleanly after installing updates if background services feel stuck."
            ),
            category = KnowledgeCategory.DASHBOARD_HELP,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified AutoDeck troubleshooting workflow.",
            tags = listOf("slow", "lag", "stutter", "storage", "cache", "restart", "performance", "fix"),
            voiceSummary = "Check System Health for low storage or RAM, clear unused media caches in Android Storage Settings, and turn on reduced animation mode if needed.",
            relatedRoute = "system_performance_centre",
            relatedRouteLabel = "Open System Health"
        ),

        // ── EMERGENCY INFO (5) ─────────────────────────────────────────────────
        KnowledgeArticle(
            id = "em_india_112",
            title = "India Emergency Number: 112",
            summary = "112 is India's unified national emergency helpline for police, fire, and medical assistance.",
            bodyPoints = listOf(
                "Dial 112 for urgent police, ambulance, fire, or highway emergency assistance anywhere in India.",
                "AutoDeck Emergency Information sets 112 as the default suggested emergency number, which you can customize.",
                "State your landmark, highway kilometer marker, or nearby town clearly so dispatch can locate you quickly.",
                "Always ensure a connected phone with cellular capability is available — an offline Wi-Fi head unit cannot place cellular calls by itself."
            ),
            category = KnowledgeCategory.EMERGENCY,
            sourceType = KnowledgeSourceType.VEHICLE_PROFILE_VERIFIED,
            sourceNote = "Official India Emergency Response Support System (ERSS) national number: 112.",
            tags = listOf("112", "emergency", "india", "police", "ambulance", "fire", "sos", "helpline"),
            voiceSummary = "112 is India's unified national emergency number for police, fire, and medical help. Make sure a connected phone with cellular service is ready.",
            relatedRoute = "emergency_info",
            relatedRouteLabel = "Open Emergency Info"
        ),
        KnowledgeArticle(
            id = "em_autodeck_sos",
            title = "Using AutoDeck SOS & Demo Mode Safely",
            summary = "How the confirmation countdown, Cancel button, and test simulator prevent accidental emergency calls.",
            bodyPoints = listOf(
                "Pressing SOS opens a confirmation countdown before Android hands off a call — tap Cancel anytime to abort immediately.",
                "AutoDeck never silently dials emergency services and never claims a call was placed unless Android confirms the calling intent.",
                "Use Demo / Test Mode inside Emergency Information to practice the countdown safely without placing any real call.",
                "Save trusted family or roadside contacts separately from the primary emergency number for quick access."
            ),
            category = KnowledgeCategory.EMERGENCY,
            sourceType = KnowledgeSourceType.AUTODECK_VERIFIED,
            sourceNote = "Verified AutoDeck Emergency Information Centre behaviour.",
            tags = listOf("sos", "countdown", "cancel", "demo", "test mode", "contacts", "emergency call"),
            voiceSummary = "AutoDeck SOS shows a countdown with a Cancel option before placing a call. Use Demo Mode to test the interface safely without dialing.",
            relatedRoute = "emergency_info",
            relatedRouteLabel = "Open Emergency Info"
        ),
        KnowledgeArticle(
            id = "em_breakdown_safety",
            title = "Roadside Breakdown Safety Steps",
            summary = "Protect passengers first when your car loses power, overheats, or gets a flat tyre on a busy road.",
            bodyPoints = listOf(
                "Turn on hazard warning lights immediately and coast smoothly onto the left shoulder, clear of active traffic lanes.",
                "Apply the parking brake firmly, put the transmission in Park/Neutral/1st as appropriate, and switch off the ignition if safe.",
                "Exit away from oncoming traffic when on a highway, move passengers behind a guardrail, and place a reflective warning triangle well behind the car.",
                "Do not attempt tyre changes on the traffic side of a fast multi-lane expressway — call roadside assistance or 112."
            ),
            category = KnowledgeCategory.EMERGENCY,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General roadside safety guidance. Prioritize personal safety over vehicle repair.",
            tags = listOf("breakdown", "hazard", "flat tyre", "shoulder", "triangle", "highway", "safety"),
            voiceSummary = "Turn on hazard lights, pull safely onto the shoulder, move passengers away from traffic, and place your reflective triangle well behind the car."
        ),
        KnowledgeArticle(
            id = "em_first_aid_kit",
            title = "Emergency Kit & Highway Visibility Items",
            summary = "Useful low-cost items to store securely inside the boot for unexpected stops.",
            bodyPoints = listOf(
                "Keep a stocked basic first-aid kit (check bandage and antiseptic expiry dates every 6 months).",
                "Pack a reflective warning triangle, high-visibility vest, working torch with spare batteries, and basic puncture/inflator tools.",
                "Store drinking water, a spare phone charging cable, and a printed card with family emergency phone numbers.",
                "Secure loose heavy items so they cannot slide forward during hard braking."
            ),
            category = KnowledgeCategory.EMERGENCY,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General preparedness checklist.",
            tags = listOf("first aid", "kit", "triangle", "torch", "vest", "water", "charger", "boot"),
            voiceSummary = "Keep a basic first-aid kit, reflective triangle, high-visibility vest, torch, water, phone cable, and written emergency numbers secured in your boot."
        ),
        KnowledgeArticle(
            id = "em_no_signal_calling",
            title = "Calling When Signal or Bluetooth Drops",
            summary = "What an offline head unit can and cannot do during an emergency.",
            bodyPoints = listOf(
                "An Android head unit without its own SIM card cannot place cellular emergency calls when no phone is connected.",
                "If Bluetooth drops, pick up your smartphone directly and dial 112 — mobile phones can sometimes connect to any available carrier tower for emergency calls.",
                "AutoDeck's Offline Knowledge Centre stays accessible with zero internet or cellular signal.",
                "Keep important emergency contact numbers printed on paper in the glovebox as a zero-battery backup."
            ),
            category = KnowledgeCategory.EMERGENCY,
            sourceType = KnowledgeSourceType.GENERAL_GUIDANCE,
            sourceNote = "General emergency communication guidance.",
            tags = listOf("no signal", "offline", "bluetooth", "sim", "112", "backup", "glovebox"),
            voiceSummary = "If Bluetooth drops or your head unit lacks a SIM card, dial 112 directly from your phone. Keep printed emergency contacts in your glovebox."
        )
    )

    fun byId(id: String?): KnowledgeArticle? =
        if (id.isNullOrBlank()) null else articles.firstOrNull { it.id == id }
}
