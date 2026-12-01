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
    val graph = LocalGraph
