package io.github.harshaggarwal18.stackup.ui.settings

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import io.github.harshaggarwal18.stackup.R
import io.github.harshaggarwal18.stackup.data.prefs.AppIcon
import io.github.harshaggarwal18.stackup.data.prefs.AppIcons
import io.github.harshaggarwal18.stackup.data.prefs.IconChoice
import io.github.harshaggarwal18.stackup.ui.common.StackField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.BuildConfig
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.SwitchRow
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit, onOpenBackup: () -> Unit = {}, onOpenSteps: () -> Unit = {}, onOpenPlan: () -> Unit = {},
    onOpenFeatures: () -> Unit = {}, onRedoSetup: () -> Unit = {},
) {
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Settings",
            tint = c.tealL,
            navigation = { StackIconButton(StackIcons.Back, "Back", onBack) },
            bubble = { Bubble("Works offline. Your data stays on this phone.", it) },
            mascot = Mascot.CoachPointingGear,
        )
        ScreenBody(withMascot = true) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Group("You") {
                    var name by rememberSaveable { mutableStateOf(settings.userName) }
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your name", style = StackUpTheme.type.bodyStrong, color = c.ink)
                        StackField(name, { v -> name = v.take(40); onChange { it.copy(userName = name.trim()) } }, Modifier.fillMaxWidth(), hint = "Optional, used to greet you", label = "Your name")
                        Text("Training days", style = StackUpTheme.type.bodyStrong, color = c.ink)
                        io.github.harshaggarwal18.stackup.ui.setup.WeekdayChips(settings.trainDays, { d -> onChange { it.copy(trainDays = d) } })
                        Muted(if (settings.trainDays.isEmpty()) "Pick days to get a weekly goal on Today." else io.github.harshaggarwal18.stackup.ui.setup.daysText(settings.trainDays) + ". Today shows your goal and rest days.")
                    }
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    LinkRow("Get starter routines", "Answer two questions, get ready-made routines", onRedoSetup)
                }
                Group("Units") {
                    SegRow("Weight", MassUnit.entries, settings.massUnit, { it.symbol }) { u -> onChange { it.copy(massUnit = u) } }
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    SegRow("Body size", LengthUnit.entries, settings.lengthUnit, { it.symbol }) { u -> onChange { it.copy(lengthUnit = u) } }
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    SegRow("Distance", listOf(DistanceUnit.KM, DistanceUnit.MI), settings.distanceUnit, { it.symbol }) { u -> onChange { it.copy(distanceUnit = u) } }
                }
                Group("Rest timer") {
                    SegRow("Default rest", listOf(60, 90, 120, 180), settings.defaultRestS, { io.github.harshaggarwal18.stackup.ui.common.Fmt.duration(it * 1000L) }) { v -> onChange { it.copy(defaultRestS = v) } }
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    SwitchRow("Vibrate when rest ends", settings.restVibrate, { v -> onChange { it.copy(restVibrate = v) } })
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    SwitchRow("Sound when rest ends", settings.restSound, { v -> onChange { it.copy(restSound = v) } }, "While the app is open. In the background, Android shows a notification if you allowed it; battery saver can delay it a little.")
                }
                Group("Your data") {
                    LinkRow("Backup, restore & export", "File, CSV or your Google Drive", onOpenBackup)
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    LinkRow("Import a workout plan", "Excel template, CSV or an AI reply", onOpenPlan)
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    LinkRow("Steps (Health Connect)", "Read-only daily steps", onOpenSteps)
                }
                Group("Look") {
                    SegRow("Theme", ThemeMode.entries, settings.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) { t -> onChange { it.copy(theme = t) } }
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    SwitchRow("Show coach pictures", settings.showMascots, { v -> onChange { it.copy(showMascots = v) } }, "Characters in headers and empty screens")
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    AppIconPicker()
                }
                Group("Help") {
                    LinkRow("All features & how to use them", "One line for each thing StackUp can do", onOpenFeatures)
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    LinkRow("Show tips again", if (settings.seenTips.isEmpty()) "All tips are showing" else "Bring back the coach's one-time tips", { onChange { it.copy(seenTips = emptySet(), startHidden = false) } })
                }
                Group("Privacy") {
                    Muted(
                        "Everything stays on this phone: no account, no ads, no analytics. The internet is used only if you back up to Google Drive. " +
                            "Steps are read from Health Connect only with your permission and only while StackUp is open. Progress photos never leave the app unless you put them in a backup file.",
                        Modifier.padding(14.dp),
                    )
                }
                Muted(
                    "StackUp ${BuildConfig.VERSION_NAME}. Apache License 2.0. Font: Barlow, SIL Open Font License 1.1. Exercise pictures and characters made for StackUp. Estimated 1-rep max uses the Epley formula.",
                    Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(4.dp))
    SectionLabel(title, Modifier.padding(start = 4.dp).semantics { heading() })
    StackCard(Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun <T> SegRow(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = StackUpTheme.type.bodyStrong, color = StackUpTheme.colors.ink, modifier = Modifier.weight(1f))
        Segmented(options, selected, text, onSelect)
    }
}

@Composable
private fun LinkRow(title: String, note: String, onClick: () -> Unit) {
    io.github.harshaggarwal18.stackup.ui.common.ClickRow(onClick, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), label = "Open $title") {
        Column(Modifier.weight(1f)) {
            Text(title, style = StackUpTheme.type.bodyStrong, color = StackUpTheme.colors.ink)
            Muted(note)
        }
        androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = StackUpTheme.colors.ink2)
    }
}

private val iconBg = androidx.compose.ui.graphics.Color(0xFFFFF6E9)

private fun AppIcon.foreground(): Int = when (this) {
    AppIcon.BUDDY -> R.mipmap.ic_launcher_foreground_img
    AppIcon.FLEX -> R.mipmap.ic_launcher_fg_flex
    AppIcon.COACH -> R.mipmap.ic_launcher_fg_coach
    AppIcon.THUMBS -> R.mipmap.ic_launcher_fg_thumbs
}

/** Home-screen icon: four characters, with or without the cream background. */
@Composable
private fun AppIconPicker() {
    val c = StackUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by remember { mutableStateOf<IconChoice?>(null) }
    LaunchedEffect(Unit) { choice = withContext(Dispatchers.IO) { AppIcons.current(context.applicationContext) } }
    val now = choice ?: return
    fun pick(next: IconChoice) {
        choice = next
        scope.launch(Dispatchers.IO) { AppIcons.apply(context.applicationContext, next) }
    }
    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("App icon", style = StackUpTheme.type.bodyStrong, color = c.ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.entries.forEach { icon ->
                val on = icon == now.icon
                Column(
                    Modifier.weight(1f).selectable(on, role = Role.RadioButton, onClick = { pick(now.copy(icon = icon)) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape)
                            .background(if (now.background) iconBg else androidx.compose.ui.graphics.Color.Transparent)
                            .border(if (on) 3.dp else 1.5.dp, if (on) c.selected else c.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.Image(painterResource(icon.foreground()), null, Modifier.requiredSize(104.dp))
                    }
                    Text(icon.title, style = StackUpTheme.type.small, color = if (on) c.ink else c.ink2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    SwitchRow("Icon background", now.background, { v -> pick(now.copy(background = v)) }, "Off shows just the character. Your home screen can take a few seconds to update; if the icon disappears, add it again from the app list.")
}
