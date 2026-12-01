package app.tiviate.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import app.tiviate.AppIcons
import app.tiviate.AutoStart
import app.tiviate.BuildConfig
import app.tiviate.data.AppSettings
import app.tiviate.data.BufferPreset
import app.tiviate.data.DisplayMode
import app.tiviate.data.GuideHighlight
import app.tiviate.data.Parental
import app.tiviate.data.UpDownMode
import app.tiviate.data.sync.SyncScheduler
import app.tiviate.ui.FormFactor
import app.tiviate.ui.LocalFormFactor
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.components.ActionButton
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.components.PinDialog
import app.tiviate.ui.components.ToggleRow
import app.tiviate.ui.components.TvTextField
import app.tiviate.ui.player.backgroundWithHole
import app.tiviate.ui.player.focusSoon
import app.tiviate.ui.t
import app.tiviate.ui.tf
import app.tiviate.ui.theme.Tokens
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class Section(val tag: String, val english: String, val icon: ImageVector) {
    GENERAL("section_general", "General", Icons.Rounded.Tune),
    SPORTS("section_sports", "Sports", Icons.Rounded.SportsSoccer),
    APPEARANCE("section_appearance", "Appearance", Icons.Rounded.Palette),
    PLAYER("section_player", "Playback", Icons.Rounded.PlayCircle),
    REMOTE("section_remote", "Remote control", Icons.Rounded.SettingsRemote),
    RECORDING("section_recording", "Recording", Icons.Rounded.FiberManualRecord),
    PARENTAL("section_parental", "Parental control", Icons.Rounded.Lock),
    API_KEYS("section_api_keys", "API keys", Icons.Rounded.Key),
    OTHER("section_other", "Other", Icons.Rounded.MoreHoriz),
    ABOUT("section_about", "About", Icons.Rounded.Info);

    val label: String get() = t(english)
}

@Composable
fun SettingsScreen() {
    val graph = LocalGraph.current
    val playInSettings by remember { graph.settings.screenSettings.map { it.playInSettings } }.collectAsStateWithLifecycle(false)
    val current by graph.player.current.collectAsStateWithLifecycle()
    var videoRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val withVideo = playInSettings && current != null
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().then(if (playInSettings) Modifier.backgroundWithHole(Tokens.Background, { videoRect.takeIf { withVideo } }) else Modifier),
    ) {
        val video: (@Composable (Modifier) -> Unit)? = if (!withVideo) null else { m ->
            app.tiviate.ui.player.VideoSlot(DisplayMode.FIT, 100, m.testTag("settings_video"), onBounds = { videoRect = it })
        }
        if (maxWidth < 600.dp) PhoneSettings() else TwoPaneSettings(video)
    }
}

@Composable
private fun TwoPaneSettings(video: (@Composable (Modifier) -> Unit)? = null) {
    var section by remember { mutableStateOf(Section.GENERAL) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusSoon(first) }

    Row(Modifier.fillMaxSize().padding(horizontal = Tokens.SafeMargin, vertical = 20.dp).testTag("settings_screen"), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(210.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t("Settings"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.Bold), modifier = Modifier.padding(start = 12.dp, bottom = 14.dp))
            SectionList(section, first, Modifier.weight(1f), spacing = 4.dp) { section = it }
            video?.invoke(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) { SectionContent(section) }
    }
}

@Composable
private fun PhoneSettings() {
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Section?>(null) }
    androidx.activity.compose.BackHandler(enabled = open != null) { open = null }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp).testTag("settings_screen"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val s = open
        if (s == null) {
            Text(t("Settings"), style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.Bold), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
            SectionList(null, remember { FocusRequester() }, Modifier.weight(1f), spacing = 10.dp) { open = it }
        } else {
            FocusSurface(onClick = { open = null }, container = Color.Transparent, shape = Tokens.SmallShape, scale = 1f, modifier = Modifier.testTag("settings_back")) {
                Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Back"), tint = Tokens.Text, modifier = Modifier.size(24.dp))
                    Text(s.label, style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.Bold))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { SectionContent(s) }
        }
    }
}

@Composable
private fun SectionList(selectedSection: Section?, first: FocusRequester, modifier: Modifier, spacing: androidx.compose.ui.unit.Dp, onPick: (Section) -> Unit) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(spacing)) {
        Section.entries.forEachIndexed { i, s ->
            val selected = s == selectedSection
            FocusSurface(
                onClick = { onPick(s) },
                modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().testTag(s.tag),
                container = if (selected) Tokens.Selected else Color.Transparent,
                shape = Tokens.SmallShape,
                scale = 1.02f,
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(s.icon, contentDescription = null, tint = if (selected) Tokens.Cyan else Tokens.TextSecondary, modifier = Modifier.size(20.dp))
                    Text(s.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = if (selected) Tokens.Cyan else Tokens.Text, fontSize = Tokens.BodySize, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium))
                }
            }
        }
    }
}

@Composable
private fun SectionContent(section: Section) {
    when (section) {
        Section.GENERAL -> GeneralSection()
        Section.SPORTS -> SportsSection()
        Section.APPEARANCE -> AppearanceSection()
        Section.PLAYER -> PlayerSection()
        Section.REMOTE -> RemoteSection()
        Section.RECORDING -> RecordingSection()
        Section.PARENTAL -> ParentalSection()
        Section.API_KEYS -> ApiKeysSection()
        Section.OTHER -> OtherSection()
        Section.ABOUT -> AboutSection()
    }
}

@Composable
private fun ApiKeysSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var tmdb by remember(settings.tmdbKey) { mutableStateOf(settings.tmdbKey.orEmpty()) }
    var omdb by remember(settings.omdbKey) { mutableStateOf(settings.omdbKey.orEmpty()) }
    var openSubtitles by remember(settings.openSubtitlesKey) { mutableStateOf(settings.openSubtitlesKey.orEmpty()) }
    var results by remember { mutableStateOf>(emptyMap()) }
    var checking by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }
    SectionColumn {
        Heading(t("API keys"))
        Caption(t("Optional. With your own free keys, Movies & Series add IMDb and Rotten Tomatoes ratings, cast, Top 10 today, Because you watched and subtitles from the internet."))
        ActionButton(if (guide) t("Hide the guide") else t("How to get the keys"), { guide = !guide }, tag = "apikeys_guide")
        if (guide) ApiKeysGuide()
        if (LocalFormFactor.current == FormFactor.TV) {
            app.tiviate.ui.components.PhonePanel(app.tiviate.data.PhoneLink.Form.KEYS, { f ->
                fun given(name: String) = f[name]?.trim()?.ifEmpty { null }
                graph.settings.update { it.copy(tmdbKey = given("tmdb") ?: it.tmdbKey, omdbKey = given("omdb") ?: it.omdbKey, openSubtitlesKey = given("opensubtitles") ?: it.openSubtitlesKey) }
                checking = true
                results = app.tiviate.data.MetaRepository.Service.entries.associateWith { graph.meta.check(it) }
                checking = false
            }, Modifier.fillMaxWidth())
        }
        val services = app.tiviate.data.MetaRepository.Service.entries
        listOf(
            Triple("TMDB", t("Descriptions, pictures, cast, Top 10 and recommendations"), tmdb to { v: String -> tmdb = v }),
            Triple("OMDb", t("IMDb and Rotten Tomatoes ratings (with TMDB)"), omdb to { v: String -> omdb = v }),
            Triple("OpenSubtitles", t("Subtitles from the internet in the film player"), openSubtitles to { v: String -> openSubtitles = v }),
        ).forEachIndexed { i, (name, what, field) ->
            val service = services[i]
            TvTextField(name, field.first, field.second, tag = "apikeys_${service.name.lowercase()}", hint = t("Paste or type the key"), password = true)
            Caption(what)
            results[service]?.let { r ->
                val (text, color) = when (r) {
                    app.tiviate.data.MetaRepository.KeyCheck.Works -> t("Key works") to Tokens.Cyan
                    app.tiviate.data.MetaRepository.KeyCheck.Rejected -> t("Key not accepted") to Tokens.Danger
                    app.tiviate.data.MetaRepository.KeyCheck.Missing -> t("No key") to Tokens.TextSecondary
                    is app.tiviate.data.MetaRepository.KeyCheck.Failed -> tf("Couldn't check: %s", r.message) to Tokens.Danger
                }
                Text(text, modifier = Modifier.testTag("apikeys_result_${service.name.lowercase()}"), style = TextStyle(color = color, fontSize = Tokens.CaptionSize, fontWeight = FontWeight.SemiBold))
            }
        }
        ActionButton(if (checking) t("Checking…") else t("Save and check"), {
            if (checking) return@ActionButton
            checking = true
            scope.launch {
                graph.settings.update {
                    it.copy(tmdbKey = tmdb.trim().ifEmpty { null }, omdbKey = omdb.trim().ifEmpty { null }, openSubtitlesKey = openSubtitles.trim().ifEmpty { null })
                }
                results = services.associateWith { graph.meta.check(it) }
                checking = false
            }
        }, primary = true, tag = "apikeys_check")
    }
}

@Composable
private fun ApiKeysGuide() {
    val step = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize)
    Column(Modifier.fillMaxWidth().background(Tokens.Surface, Tokens.SmallShape).padding(18.dp).testTag("apikeys_guide_text"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("TMDB", style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
        Text(t("1. Create a free account on themoviedb.org."), style = step)
        Text(t("2. In your account settings, open API and ask for an API key."), style = step)
        Text("OMDb", style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
        Text(t("1. Open omdbapi.com/apikey.aspx and request a free key."), style = step)
        Text("OpenSubtitles", style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
        Text(t("1. Create a free account on opensubtitles.com and copy your consumer API key."), style = step)
    }
}

@Composable
private fun SectionColumn(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun Caption(text: String) = Text(text, style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.CaptionSize))

@Composable
private fun ValueRow(label: String, value: String, tag: String, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag), shape = Tokens.SmallShape, scale = 1.01f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize))
            Text(value, style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
        }
    }
}

private fun <T> List<T>.after(current: T): T = this[(indexOf(current).coerceAtLeast(0) + 1) % size]

@Composable
private fun GeneralSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var ua by remember(settings.defaultUserAgent) { mutableStateOf(settings.defaultUserAgent.orEmpty()) }
    var pickLanguage by remember { mutableStateOf(false) }
    fun update(transform: (AppSettings) -> AppSettings) = scope.launch { graph.settings.update(transform) }
    if (pickLanguage) {
        app.tiviate.ui.player.ChoiceDialog(
            title = t("Language"),
            choices = listOf(app.tiviate.ui.player.Choice(t("TV's language"), settings.language == null) { pickLanguage = false; update { it.copy(language = null) } }) +
                app.tiviate.ui.I18n.LANGUAGES.map { (tag, name) ->
                    app.tiviate.ui.player.Choice(name, settings.language == tag) { pickLanguage = false; update { it.copy(language = tag) } }
                },
            tag = "language_dialog",
            onDismiss = { pickLanguage = false },
        )
        return
    }
    SectionColumn {
        Heading(t("General"))
        ValueRow(t("Language"), settings.language?.let { tag -> app.tiviate.ui.I18n.LANGUAGES.firstOrNull { it.first == tag }?.second } ?: t("TV's language"), "setting_language") { pickLanguage = true }
        ToggleRow(t("Open last channel fullscreen on start"), settings.startFullscreen, { update { it.copy(startFullscreen = !it.startFullscreen) } }, tag = "setting_start_fullscreen")
        ToggleRow(t("Show the TV guide"), settings.guideScreen, { update { it.copy(guideScreen = !it.guideScreen) } }, tag = "setting_guide_screen")
        ToggleRow(t("Confirm exit with a second Back"), settings.confirmExit, { update { it.copy(confirmExit = !it.confirmExit) } }, tag = "setting_confirm_exit")
        ToggleRow(t("Keep the channel playing in Settings"), settings.playInSettings, { update { it.copy(playInSettings = !it.playInSettings) } }, tag = "setting_play_in_settings")
        val context = androidx.compose.ui.platform.LocalContext.current
        ToggleRow(t("Start Tiviate when the TV turns on"), settings.autoStartOnBoot, {
            val turningOn = !settings.autoStartOnBoot
            update { it.copy(autoStartOnBoot = turningOn) }
            if (turningOn) AutoStart.askPermissionIfNeeded(context)
        }, tag = "setting_autostart")
        TvTextField(t("Default User-Agent (optional)"), ua, { ua = it }, tag = "setting_ua", hint = t("Leave empty to use default"))
        ActionButton(t("Save User-Agent"), { update { it.copy(defaultUserAgent = ua.trim().ifEmpty { null }) } })
    }
}

@Composable
private fun RemoteSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val nav = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    SectionColumn {
        Heading(t("Remote control"))
        ValueRow(
            t("Up / Down while watching"),
            if (settings.upDownMode == UpDownMode.UP_NEXT_DOWN_OPTIONS) t("Up: next channel · Down: options") else t("Up and Down: change channel"),
            "setting_updown",
        ) {
            scope.launch {
                graph.settings.update {
                    it.copy(upDownMode = if (it.upDownMode == UpDownMode.ZAP) UpDownMode.UP_NEXT_DOWN_OPTIONS else UpDownMode.ZAP)
                }
            }
        }
        ToggleRow(t("Swap channel up and down"), settings.invertChannelKeys, {
            scope.launch { graph.settings.update { it.copy(invertChannelKeys = !it.invertChannelKeys) } }
        }, tag = "setting_invert_channel_keys")
        ToggleRow(t("Left / Right change channel"), settings.leftRightZap, {
            scope.launch { graph.settings.update { it.copy(leftRightZap = !it.leftRightZap) } }
        }, tag = "setting_left_right_zap")
        ToggleRow(t("OK opens the channel list"), settings.okOpensChannelList, {
            scope.launch { graph.settings.update { it.copy(okOpensChannelList = !it.okOpensChannelList) } }
        }, tag = "setting_ok_list")
        ToggleRow(t("Left goes back to aired programmes"), settings.leftToArchive, {
            scope.launch { graph.settings.update { it.copy(leftToArchive = !it.leftToArchive) } }
        }, tag = "setting_left_archive")
        ActionButton(t("Option cards (show, hide, order)"), { nav.push(Screen.OptionCards) }, tag = "setting_option_cards")
        ActionButton(t("Remote buttons"), { nav.push(Screen.RemoteButtonSettings) }, tag = "setting_remote_buttons")
    }
}

internal fun offsetLabel(minutes: Int): String {
    if (minutes == 0) return "0 h"
    val sign = if (minutes > 0) "+" else "−"
    val m = kotlin.math.abs(minutes)
    return sign + (m / 60).toString() + " h" + if (m % 60 != 0) " ${m % 60} min" else ""
}

@Composable
private fun RecordingSection() {
    val graph = LocalGraph.current
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    val folders = remember { app.tiviate.data.record.Recordings.folders(context) }
    val current = app.tiviate.data.record.Recordings.folder(context, settings.recordingFolder)
    val index = folders.indexOfFirst { it.path == current.path }.coerceAtLeast(0)
    SectionColumn {
        Heading(t("Recording"))
        ToggleRow(t("Allow recording"), settings.recordingAllowed, { scope.launch { graph.settings.update { it.copy(recordingAllowed = !it.recordingAllowed) } } }, tag = "setting_recording_allowed")
        val free = android.text.format.Formatter.formatShortFileSize(context, app.tiviate.data.record.Recordings.freeBytes(current))
        ValueRow(
            t("Save recordings to"),
            (if (index == 0) t("This device") else t("USB drive or memory card")) + "  ·  " + tf("%s free", free),
            "setting_recording_folder",
        ) {
            if (folders.size > 1) {
                val next = folders[(index + 1) % folders.size]
                scope.launch { graph.settings.update { it.copy(recordingFolder = next.path) } }
            }
        }
        ActionButton(t("Open recordings"), { nav.push(Screen.Recordings) }, tag = "setting_open_recordings")
    }
}

private enum class PinStep { NEW, CONFIRM, CHECK_THEN_NEW, CHECK_THEN_OFF }

@Composable
private fun ParentalSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var step by remember { mutableStateOf<PinStep?>(null) }
    var firstPin by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    SectionColumn {
        Heading(t("Parental control"))
        if (settings.pinHash == null) {
            ActionButton(t("Set a PIN"), { note = null; step = PinStep.NEW }, tag = "setting_pin_set")
        } else {
            Caption(tf("Locked: %1\$d channels, %2\$d groups", settings.lockedChannels.size, settings.lockedGroups.size))
            ToggleRow(t("Lock Settings too"), settings.lockSettings, {
                scope.launch { graph.settings.update { it.copy(lockSettings = !it.lockSettings) } }
            }, tag = "setting_lock_settings")
            ValueRow(
                t("Stay unlocked"),
                when (settings.unlockMinutes) {
                    0 -> t("Until you leave the app")
                    app.tiviate.data.UNLOCK_EVERY_TIME -> t("Ask every time")
                    else -> tf("%d min", settings.unlockMinutes)
                },
                "setting_unlock_minutes",
            ) {
                scope.launch { graph.settings.update { it.copy(unlockMinutes = listOf(0, app.tiviate.data.UNLOCK_EVERY_TIME, 10, 30, 60, 120).after(it.unlockMinutes)) } }
            }
            ToggleRow(t("Pause the PIN after 5 wrong tries"), settings.pinLockout, { scope.launch { graph.settings.update { it.copy(pinLockout = !it.pinLockout) } } }, tag = "setting_pin_lockout")
            ActionButton(t("Change PIN"), { note = null; step = PinStep.CHECK_THEN_NEW }, tag = "setting_pin_change")
            ActionButton(t("Turn off parental control"), { note = null; step = PinStep.CHECK_THEN_OFF }, tag = "setting_pin_off", danger = true)
        }
        note?.let { Caption(it) }
    }
    when (step) {
        PinStep.NEW -> PinDialog(t("Choose a 4-digit PIN"), onPin = { pin -> firstPin = pin; step = PinStep.CONFIRM; true }, onCancel = { step = null })
        PinStep.CONFIRM -> PinDialog(t("Enter the same PIN again"), onPin = { pin ->
            if (pin == firstPin) {
                scope.launch { graph.settings.update { it.copy(pinHash = Parental.hash(pin)) } }
                graph.player.unlock()
                note = t("PIN saved")
            } else {
                note = t("The PINs didn't match. Try again.")
            }
            step = null
            true
        }, onCancel = { step = null })
        PinStep.CHECK_THEN_NEW, PinStep.CHECK_THEN_OFF -> PinDialog(t("Enter the current PIN"), onPin = { pin ->
            Parental.matches(settings, pin).also { ok ->
                if (!ok) return@also
                if (step == PinStep.CHECK_THEN_NEW) {
                    step = PinStep.NEW
                } else {
                    scope.launch { graph.settings.update { it.copy(pinHash = null, lockedChannels = emptySet(), lockedGroups = emptySet(), lockSettings = false) } }
                    note = t("Parental control is off")
                    step = null
                }
            }
        }, onCancel = { step = null })
        null -> Unit
    }
}

@Composable
private fun Heading(text: String) = Text(text, style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.HeadingSize, fontWeight = FontWeight.SemiBold))

@Composable
private fun SportsSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    fun update(transform: (AppSettings) -> AppSettings) = scope.launch { graph.settings.update(transform) }
    val country = remember { java.util.Locale.getDefault().country }
    val follows = app.tiviate.data.SportsScores.followed(settings)
    var shownTeams by remember { mutableStateOf(emptyList<app.tiviate.data.FollowedTeam>()) }
    LaunchedEffect(follows) { shownTeams = (shownTeams + follows).distinct() }
    SectionColumn {
        Heading(t("Sports"))
        ToggleRow(t("Scores and fixtures from the internet"), settings.sportsScores, { update { it.copy(sportsScores = !it.sportsScores) } }, tag = "setting_sports_scores")
        if (settings.sportsScores) {
            Heading(t("Leagues"))
            val picked = app.tiviate.data.SportsScores.leagues(settings, country)
            app.tiviate.core.sports.Leagues.ALL.groupBy { it.group }.forEach { (group, leagues) ->
                Caption(t(group))
                leagues.forEach { l ->
                    ToggleRow(t(l.name), l.id in picked, {
                        update { s -> app.tiviate.data.SportsScores.leagues(s, country).let { now -> s.copy(sportsLeagues = if (l.id in now) now - l.id else now + l.id) } }
                    }, tag = "setting_league_${l.id}")
                }
            }
            Heading(t("Teams you follow"))
            shownTeams.forEach { team ->
                val league = app.tiviate.core.sports.Leagues.byId(team.league)?.name?.let(::t) ?: team.league
                ToggleRow("${team.name} · $league", team in follows, {
                    update { s -> s.copy(sportsTeams = if (team.stored in s.sportsTeams) s.sportsTeams - team.stored else s.sportsTeams + team.stored) }
                }, tag = "setting_team_${team.league}:${team.teamId}")
            }
        }
    }
}

@Composable
private fun PlayerSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    fun update(transform: (AppSettings) -> AppSettings) = scope.launch { graph.settings.update(transform) }
    SectionColumn {
        Heading(t("Playback"))
        FocusSurface(onClick = { update { it.copy(bufferPreset = nextPreset(it.bufferPreset)) } }, modifier = Modifier.fillMaxWidth().testTag("setting_buffer")) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Buffer size"), modifier = Modifier.weight(1f), style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize))
                Text(settings.bufferPreset.label, style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
            }
        }
        ToggleRow(t("Prefer software video decoder"), settings.preferSoftwareDecoder, { update { it.copy(preferSoftwareDecoder = !it.preferSoftwareDecoder) } }, tag = "setting_software")
        ToggleRow(t("Prefer software audio decoder"), settings.preferSoftwareAudio, { update { it.copy(preferSoftwareAudio = !it.preferSoftwareAudio) } }, tag = "setting_software_audio")
        ToggleRow(t("Audio passthrough (Dolby, DTS)"), settings.audioPassthrough, { update { it.copy(audioPassthrough = !it.audioPassthrough) } }, tag = "setting_passthrough")
        ToggleRow(t("Always highest quality"), settings.highestQuality, { update { it.copy(highestQuality = !it.highestQuality) } }, tag = "setting_highest_quality")
        ToggleRow(t("Tunneled playback"), settings.tunneling, { update { it.copy(tunneling = !it.tunneling) } }, tag = "setting_tunneling")
        ToggleRow(t("Match TV refresh rate to video"), settings.matchRefreshRate, { update { it.copy(matchRefreshRate = !it.matchRefreshRate) } }, tag = "setting_afr")
        ToggleRow(t("Prefer surround sound (5.1/7.1) when a channel has it"), settings.preferSurround, { update { it.copy(preferSurround = !it.preferSurround) } }, tag = "setting_surround")
        ValueRow(t("Audio sync"), app.tiviate.ui.player.audioSyncLabel(settings.audioOffsetMs), "setting_audio_sync") {
            update { it.copy(audioOffsetMs = listOf(0, 50, 100, 150, 200, 300, 400, 500, -500, -400, -300, -200, -150, -100, -50).after(it.audioOffsetMs)) }
        }
        ToggleRow(t("Black screen while switching channels"), settings.blackOnSwitch, { update { it.copy(blackOnSwitch = !it.blackOnSwitch) } }, tag = "setting_black")
        ToggleRow(t("Play from another playlist when a channel can't play"), settings.failoverToOtherPlaylists, { update { it.copy(failoverToOtherPlaylists = !it.failoverToOtherPlaylists) } }, tag = "setting_failover")
        ToggleRow(t("Always open channels in another player"), settings.alwaysExternalPlayer, { update { it.copy(alwaysExternalPlayer = !it.alwaysExternalPlayer) } }, tag = "setting_external")
        ToggleRow(t("Picture-in-picture when Home is pressed"), settings.pipOnHome, { update { it.copy(pipOnHome = !it.pipOnHome) } }, tag = "setting_pip_home")
        if (LocalFormFactor.current != FormFactor.TV) {
            val bgContext = androidx.compose.ui.platform.LocalContext.current
            val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
            ToggleRow(t("Keep playing in the background"), settings.backgroundPlayback, {
                val turningOn = !settings.backgroundPlayback
                update { it.copy(backgroundPlayback = !it.backgroundPlayback) }
                if (turningOn && android.os.Build.VERSION.SDK_INT >= 33 &&
                    bgContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }, tag = "setting_background_playback")
        }
        ToggleRow(t("Play the next episode automatically"), settings.autoNextEpisode, { update { it.copy(autoNextEpisode = !it.autoNextEpisode) } }, tag = "setting_auto_next")
        val captionContext = androidx.compose.ui.platform.LocalContext.current
        ActionButton(t("Subtitle style (TV settings)"), {
            runCatching { captionContext.startActivity(android.content.Intent(android.provider.Settings.ACTION_CAPTIONING_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }, tag = "setting_caption_style")
        Heading(t("For all channels"))
        ValueRow(
            t("Audio language"),
            settings.preferredAudioLanguage?.let { java.util.Locale.forLanguageTag(it).displayLanguage.ifBlank { it } } ?: t("Not set"),
            "setting_audio_lang",
        ) { if (settings.preferredAudioLanguage != null) update { it.copy(preferredAudioLanguage = null) } }
        ToggleRow(t("Subtitles on"), settings.subtitlesForAll, { update { it.copy(subtitlesForAll = !it.subtitlesForAll) } }, tag = "setting_subs_all")
        ToggleRow(t("Subtitles on for English channels"), settings.englishSubtitles, { update { it.copy(englishSubtitles = !it.englishSubtitles) } }, tag = "setting_subs_english")
        ValueRow(t("Display mode"), settings.displayMode.label, "setting_display_mode") { update { it.copy(displayMode = DisplayMode.entries.after(it.displayMode)) } }
        ValueRow(t("Zoom"), "${settings.zoomPercent}%", "setting_zoom") { update { it.copy(zoomPercent = listOf(100, 110, 120, 130, 140, 150).after(it.zoomPercent)) } }
    }
}

private fun nextPreset(p: BufferPreset) = BufferPreset.entries[(p.ordinal + 1) % BufferPreset.entries.size]

@Composable
private fun AppIconPicker() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shown = remember { AppIcons.current(context) }
    var picked by remember { mutableStateOf(AppIcons.pending(context) ?: shown) }
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppIcons.all.forEach { c ->
            val selected = c == picked
            FocusSurface(
                onClick = { AppIcons.choose(context, c); picked = c },
                modifier = Modifier.testTag("app_icon_${c.key}")
                    .then(if (selected) Modifier.border(1.5.dp, Tokens.Cyan, Tokens.SmallShape) else Modifier),
                container = if (selected) Tokens.Selected else Tokens.Surface,
                shape = Tokens.SmallShape,
            ) {
                Column(Modifier.width(96.dp).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(painterResource(c.preview), contentDescription = null, modifier = Modifier.size(64.dp))
                    Text(
                        t(c.label), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = if (selected) Tokens.Cyan else Tokens.Text, fontSize = Tokens.CaptionSize, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    fun update(transform: (AppSettings) -> AppSettings) = scope.launch { graph.settings.update(transform) }
    SectionColumn {
        Heading(t("Appearance"))
        ValueRow(t("Accent colour"), settings.accent.label, "setting_accent") { update { it.copy(accent = app.tiviate.data.AccentColor.entries.after(it.accent)) } }
        ValueRow(t("Background"), settings.backgroundTheme.label, "setting_background") { update { it.copy(backgroundTheme = app.tiviate.data.BackgroundTheme.entries.after(it.backgroundTheme)) } }
        ValueRow(t("Font size"), settings.fontSize.label, "setting_font_size") { update { it.copy(fontSize = app.tiviate.data.FontSize.entries.after(it.fontSize)) } }
        ValueRow(t("Panel transparency"), "${settings.panelTransparency} %", "setting_transparency") { update { it.copy(panelTransparency = listOf(0, 20, 40, 60).after(it.panelTransparency)) } }
        ValueRow(t("Logo style"), settings.logoStyle.label, "setting_logo_style") { update { it.copy(logoStyle = app.tiviate.data.LogoStyle.entries.after(it.logoStyle)) } }
        val imageContext = androidx.compose.ui.platform.LocalContext.current
        var cacheCleared by remember { mutableStateOf(false) }
        ActionButton(if (cacheCleared) t("Picture cache cleared") else t("Clear picture cache"), {
            coil3.SingletonImageLoader.get(imageContext).let { it.memoryCache?.clear(); it.diskCache?.clear() }
            cacheCleared = true
        }, tag = "setting_clear_images")
        ToggleRow(t("Two-line channel names"), settings.twoLineNames, { update { it.copy(twoLineNames = !it.twoLineNames) } }, tag = "setting_two_line_names")
        ToggleRow(t("Two-line programme titles in the guide"), settings.twoLineTitles, { update { it.copy(twoLineTitles = !it.twoLineTitles) } }, tag = "setting_two_line_titles")
        ToggleRow(t("Show playlist and group name in the info bar"), settings.showPlaylistAndGroup, { update { it.copy(showPlaylistAndGroup = !it.showPlaylistAndGroup) } }, tag = "setting_show_source")
        ToggleRow(t("Animations"), settings.animations, { update { it.copy(animations = !it.animations) } }, tag = "setting_animations")
        ToggleRow(t("Loading spinner"), settings.loadingSpinner, { update { it.copy(loadingSpinner = !it.loadingSpinner) } }, tag = "setting_loading_spinner")
        ToggleRow(t("Prefer the guide's channel logos"), settings.guideLogosFirst, { update { it.copy(guideLogosFirst = !it.guideLogosFirst) } }, tag = "setting_guide_logos_first")
        Heading(t("App icon"))
        AppIconPicker()
        Heading(t("Clock"))
        ValueRow(t("Clock size"), settings.clockSize.label, "setting_clock_size") { update { it.copy(clockSize = app.tiviate.data.ClockSize.entries.after(it.clockSize)) } }
        ToggleRow(t("Show the date"), settings.clockShowDate, { update { it.copy(clockShowDate = !it.clockShowDate) } }, tag = "setting_clock_date")
        ValueRow(t("Clock on the video"), settings.clockCorner.label, "setting_clock_corner") { update { it.copy(clockCorner = app.tiviate.data.ClockCorner.entries.after(it.clockCorner)) } }
        Heading(t("Groups list"))
        ToggleRow(t("Show \"All channels\""), settings.showAllChannels, { update { it.copy(showAllChannels = !it.showAllChannels) } }, tag = "setting_show_all")
        ToggleRow(t("Show \"Favorites\""), settings.showFavoritesGroup, { update { it.copy(showFavoritesGroup = !it.showFavoritesGroup) } }, tag = "setting_show_favorites")
        ToggleRow(t("Show \"Recent\""), settings.showRecentGroup, { update { it.copy(showRecentGroup = !it.showRecentGroup) } }, tag = "setting_show_recent")
        ToggleRow(t("Show Favorites only"), settings.favoritesOnly, { update { it.copy(favoritesOnly = !it.favoritesOnly) } }, tag = "setting_favorites_only")
        settings.activePlaylistId?.let { pid ->
            val nav = LocalNavigator.current
            ActionButton(t("Manage groups"), { nav.push(Screen.ManageGroups(pid)) }, tag = "setting_manage_groups")
        }
        Heading(t("Screens"))
        ToggleRow(t("TV guide over the full-screen video"), settings.guideOverlay, { update { it.copy(guideOverlay = !it.guideOverlay) } }, tag = "setting_guide_overlay")
        ToggleRow(t("Channel list with a small video window"), settings.listPreview, { update { it.copy(listPreview = !it.listPreview) } }, tag = "setting_list_preview")
        ToggleRow(t("Stay on the channel list after switching"), settings.stayOnList, { update { it.copy(stayOnList = !it.stayOnList) } }, tag = "setting_stay_on_list")
        ToggleRow(t("Favorites first in search"), settings.searchFavoritesFirst, { update { it.copy(searchFavoritesFirst = !it.searchFavoritesFirst) } }, tag = "setting_search_favorites_first")
        ToggleRow(t("Remember recent searches"), settings.searchHistoryOn, {
            update { it.copy(searchHistoryOn = !it.searchHistoryOn, recentSearches = if (it.searchHistoryOn) emptyList() else it.recentSearches) }
        }, tag = "setting_search_history")
        ToggleRow(t("Movies and series in search"), settings.searchLibrary, { update { it.copy(searchLibrary = !it.searchLibrary) } }, tag = "setting_search_library")
        ToggleRow(t("Remember watched programmes"), settings.programmeHistoryOn, {
            update { it.copy(programmeHistoryOn = !it.programmeHistoryOn, programmeHistory = if (it.programmeHistoryOn) emptyList() else it.programmeHistory) }
        }, tag = "setting_programme_history")
        ValueRow(t("Play the channel you stop on in the list"), if (settings.autoplayDelaySec == 0) t("Off") else "after ${settings.autoplayDelaySec} s", "setting_autoplay") {
            update { it.copy(autoplayDelaySec = listOf(0, 1, 2, 3).after(it.autoplayDelaySec)) }
        }
        ToggleRow(t("Show what's on in the channel list"), settings.listShowProgramme, { update { it.copy(listShowProgramme = !it.listShowProgramme) } }, tag = "setting_list_programme")
        ToggleRow(t("Show programme descriptions"), settings.listShowDescription, { update { it.copy(listShowDescription = !it.listShowDescription) } }, tag = "setting_list_description")
        ValueRow(t("Highlight in the TV guide"), settings.guideHighlight.label, "setting_guide_highlight") {
            update { it.copy(guideHighlight = GuideHighlight.entries.after(it.guideHighlight)) }
        }
        ValueRow(
            t("Close the channel list and options after"),
            if (settings.panelTimeoutSec == 0) t("Never") else "${settings.panelTimeoutSec} s",
            "setting_panel_timeout",
        ) { update { it.copy(panelTimeoutSec = listOf(0, 10, 20, 30).after(it.panelTimeoutSec)) } }
        ToggleRow(t("Show channel numbers"), settings.showChannelNumbers, { update { it.copy(showChannelNumbers = !it.showChannelNumbers) } })
        ToggleRow(t("Show clock"), settings.showClock, { update { it.copy(showClock = !it.showClock) } })
        val seconds = settings.bannerTimeoutMs / 1000
        FocusSurface(onClick = { update { it.copy(bannerTimeoutMs = nextBanner(it.bannerTimeoutMs)) } }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(t("Info bar stays for"), modifier = Modifier.weight(1f), style = TextStyle(color = Tokens.Text, fontSize = Tokens.BodySize))
                Text("$seconds s", style = TextStyle(color = Tokens.Cyan, fontSize = Tokens.BodySize, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

private fun nextBanner(ms: Int): Int = listOf(3_000, 4_000, 6_000, 8_000).let { list -> list[(list.indexOf(ms).coerceAtLeast(0) + 1) % list.size] }

@Composable
private fun OtherSection() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var done by remember { mutableStateOf(false) }
    SectionColumn {
        Heading(t("Recent channels"))
        ValueRow(t("Channels to keep"), "${settings.recentCount}", "setting_recent_count") {
            scope.launch { graph.settings.update { it.copy(recentCount = listOf(20, 50, 100).after(it.recentCount)) } }
        }
        ValueRow(t("Add a channel after watching for"), "${settings.recentDelaySec} s", "setting_recent_delay") {
            scope.launch { graph.settings.update { it.copy(recentDelaySec = listOf(3, 5, 10, 30).after(it.recentDelaySec)) } }
        }
        ActionButton(if (done) t("History cleared") else t("Clear history"), {
            settings.activePlaylistId?.let { pid -> scope.launch { graph.playlists.clearHistory(pid); done = true } }
        }, tag = "clear_history")
        ValueRow(t("Update interval"), tf("%d hours", settings.updateIntervalHours), "setting_update_interval") {
            val next = listOf(6, 12, 24).after(settings.updateIntervalHours)
            scope.launch { graph.settings.update { it.copy(updateIntervalHours = next) } }
            graph.appScope.launch(kotlinx.coroutines.Dispatchers.IO) { SyncScheduler.schedulePeriodic(graph.context, next) }
        }
    }
}

@Composable
private fun AboutSection() {
    SectionColumn {
        Heading("NexaPlay ${BuildConfig.VERSION_NAME}")
        Caption(t("Acesso protegido por conta e aprovação."))
        if (BuildConfig.SELF_UPDATE) UpdateRows()
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = rememberCoroutineScope()
        var logNote by remember { mutableStateOf<String?>(null) }
        ActionButton(t("Send logs"), { scope.launch { if (!app.tiviate.data.Logs.share(context)) logNote = t("No app on this device can receive the log.") } }, tag = "about_send_logs")
        Caption(logNote ?: t("Partilha o registo recente da aplicação."))
    }
}

@Composable
private fun UpdateRows() {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionButton(if (checking) t("Updating…") else t("Check for updates"), {
            if (checking) return@ActionButton
            checking = true
            result = null
            scope.launch {
                val latest = app.tiviate.data.update.UpdateChecker.latest(graph.http)
                checking = false
                result = when {
                    latest == null -> t("Couldn't check for updates")
                    app.tiviate.data.update.UpdateChecker.isNewer(latest.version, BuildConfig.VERSION_NAME) -> { app.tiviate.ui.components.UpdatePrompt.release = latest; null }
                    else -> t("You have the latest version")
                }
            }
        }, tag = "about_check_updates", icon = Icons.Rounded.SystemUpdate)
        result?.let { Caption(it) }
    }
    ToggleRow(t("Check for updates automatically"), settings.checkUpdates, { scope.launch { graph.settings.update { it.copy(checkUpdates = !it.checkUpdates) } } }, tag = "setting_check_updates")
}
