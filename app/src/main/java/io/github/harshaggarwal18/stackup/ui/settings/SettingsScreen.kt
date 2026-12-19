package io.github.harshaggarwal18.stackup.ui.settings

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
fun SettingsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit, onOpenBackup: () -> Unit = {}, onOpenSteps: () -> Unit = {}, onOpenPlan: () -> Unit = {}) {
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
                Group("Units", c.teal) {
                    SegRow("Weight", MassUnit.entries, settings.massUnit, { it.symbol }) { u -> onChange { it.copy(massUnit = u) } }
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    SegRow("Body size", LengthUnit.entries, settings.lengthUnit, { it.symbol }) { u -> onChange { it.copy(lengthUnit = u) } }
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    SegRow("Distance", listOf(DistanceUnit.KM, DistanceUnit.MI), settings.distanceUnit, { it.symbol }) { u -> onChange { it.copy(distanceUnit = u) } }
                }
                Group("Rest timer", c.coral) {
                    SegRow("Default rest", listOf(60, 90, 120, 180), settings.defaultRestS, { io.github.harshaggarwal18.stackup.ui.common.Fmt.duration(it * 1000L) }) { v -> onChange { it.copy(defaultRestS = v) } }
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    SwitchRow("Vibrate when rest ends", settings.restVibrate, { v -> onChange { it.copy(restVibrate = v) } })
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    SwitchRow("Sound when rest ends", settings.restSound, { v -> onChange { it.copy(restSound = v) } }, "While the app is open. In the background, Android shows a notification if you allowed it; battery saver can delay it a little.")
                }
                Group("Your data", c.sprout) {
                    LinkRow("Backup, restore & export", "File, CSV or your Google Drive", onOpenBackup)
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    LinkRow("Import a workout plan", "Excel template, CSV or an AI reply", onOpenPlan)
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    LinkRow("Steps (Health Connect)", "Read-only daily steps", onOpenSteps)
                }
                Group("Look", c.gold) {
                    SegRow("Theme", ThemeMode.entries, settings.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) { t -> onChange { it.copy(theme = t) } }
                    HorizontalDivider(color = c.soft, thickness = 2.dp)
                    SwitchRow("Show coach pictures", settings.showMascots, { v -> onChange { it.copy(showMascots = v) } }, "Characters in headers and empty screens")
                }
                Group("Privacy", c.coral) {
                    Muted(
                        "Everything stays on this phone: no account, no ads, no analytics. The internet is used only if you back up to Google Drive. " +
                            "Steps are read from Health Connect only with your permission and only while StackUp is open. Progress photos never leave the app unless you put them in a backup file.",
                        Modifier.padding(14.dp),
                    )
                }
                Muted(
                    "StackUp ${BuildConfig.VERSION_NAME}. Apache License 2.0. Fonts: Fredoka and Nunito, SIL Open Font License 1.1. Exercise pictures and characters made for StackUp. Estimated 1-rep max uses the Epley formula.",
                    Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, tagColor: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    Spacer(Modifier.height(4.dp))
    Tag(title.uppercase(), color = tagColor, modifier = Modifier.padding(start = 4.dp))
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
