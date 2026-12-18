package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.BuildCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCatalog
import com.example.data.PreferredPlayerMode
import com.example.data.UserPreferences
import com.example.ui.SettingsUiState
import com.example.ui.components.SavePocketCard
import com.example.ui.components.SavePocketSwitch
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ButtonColorStyle
import com.example.ui.theme.CardStyle
import com.example.ui.theme.LocalSavePocketColors
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.colorFromHexLong
import com.example.ui.theme.contrastingContentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    settingsState: SettingsUiState,
    savedFileCount: Int,
    savedStorageLabel: String,
    bottomContentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onToggleWifiAutoUpdate: (Boolean) -> Unit,
    onOpenFolderDialog: () -> Unit,
    onDismissFolderDialog: () -> Unit,
    onSelectFolder: (String, String?) -> Unit,
    onFixOrUpdateEngine: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit = {},
    onSelectCustomAccentHex: (Long) -> Unit = {},
    onSelectCustomBackgroundHex: (Long) -> Unit = {},
    onSelectButtonColorStyle: (ButtonColorStyle) -> Unit = {},
    onSelectCustomButtonHex: (Long) -> Unit = {},
    onSelectCardStyle: (CardStyle) -> Unit = {},
    onSelectPreferredPlayerMode: (PreferredPlayerMode) -> Unit = {},
    onOpenResetDialog: () -> Unit = {},
    onDismissResetDialog: () -> Unit = {},
    onConfirmResetAllSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val docName = runCatching {
                DocumentFile.fromTreeUri(context, uri)?.name?.takeIf { it.isNotBlank() }
            }.getOrNull()
            val lastSeg = uri.lastPathSegment.orEmpty()
            val readable = when {
                lastSeg.contains("primary:") -> {
                    lastSeg.substringAfter("primary:").trim('/').ifBlank { docName ?: "Internal Storage" }
                }
                !docName.isNullOrBlank() -> docName
                lastSeg.isNotBlank() -> lastSeg.substringAfterLast(':').trim('/').ifBlank { lastSeg }
                else -> "Custom Folder"
            }
            onSelectFolder(readable, uri.toString())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .nestedScroll(nestedScrollConnection)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 24.dp, bottom = bottomContentPadding.calculateBottomPadding() + 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // 1. Appearance / Theme Card
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.settings_theme_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeModePill(
                            label = stringResource(R.string.settings_theme_dark),
                            icon = Icons.Outlined.DarkMode,
                            selected = preferences.themeMode == ThemeMode.DARK,
                            onClick = { onSelectThemeMode(ThemeMode.DARK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_pill_dark")
                        )
                        ThemeModePill(
                            label = stringResource(R.string.settings_theme_light),
                            icon = Icons.Outlined.LightMode,
                            selected = preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_pill_light")
                        )
                        ThemeModePill(
                            label = stringResource(R.string.settings_theme_auto),
                            icon = Icons.Outlined.BrightnessAuto,
                            selected = preferences.themeMode == ThemeMode.AUTO,
                            onClick = { onSelectThemeMode(ThemeMode.AUTO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_pill_auto")
                        )
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_accent_color),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val isLightPreview = preferences.themeMode == ThemeMode.LIGHT
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AccentPalette.entries.forEach { palette ->
                                val swatchColor = when {
                                    palette == AccentPalette.CUSTOM -> colorFromHexLong(
                                        preferences.customAccentHex,
                                        palette.swatchDark
                                    )
                                    isLightPreview -> palette.swatchLight
                                    else -> palette.swatchDark
                                }
                                AccentColorSwatch(
                                    color = swatchColor,
                                    checkTint = contrastingContentColor(swatchColor),
                                    label = palette.displayName,
                                    selected = preferences.accentPalette == palette,
                                    onClick = { onSelectAccentPalette(palette) },
                                    testTagName = when (palette) {
                                        AccentPalette.ROYAL_BLUE -> "accent_swatch_blue"
                                        AccentPalette.AMBER_GOLD -> "accent_swatch_amber"
                                        AccentPalette.CYAN_SKY -> "accent_swatch_cyan"
                                        else -> "accent_swatch_${palette.name.lowercase()}"
                                    },
                                    isCustomBadge = palette == AccentPalette.CUSTOM
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = preferences.accentPalette == AccentPalette.CUSTOM,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            CustomHuePickerRow(
                                label = "Custom Accent Hue",
                                currentColorHex = preferences.customAccentHex,
                                onColorChanged = onSelectCustomAccentHex,
                                testTagPrefix = "custom_accent"
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_button_color_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val isLightPreview = preferences.themeMode == ThemeMode.LIGHT
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ButtonColorStyle.entries.forEach { btnStyle ->
                                val selected = preferences.buttonColorStyle == btnStyle
                                val swatchColor = when (btnStyle) {
                                    ButtonColorStyle.MATCH_ACCENT -> MaterialTheme.colorScheme.primary
                                    ButtonColorStyle.CUSTOM -> colorFromHexLong(
                                        preferences.customButtonHex,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    else -> if (isLightPreview) btnStyle.swatchLight else btnStyle.swatchDark
                                }
                                Surface(
                                    onClick = { onSelectButtonColorStyle(btnStyle) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        swatchColor
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        contrastingContentColor(swatchColor)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 42.dp)
                                        .testTag("btn_color_${btnStyle.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline,
                                                    CircleShape
                                                )
                                        )
                                        Text(
                                            text = btnStyle.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = preferences.buttonColorStyle == ButtonColorStyle.CUSTOM,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            CustomHuePickerRow(
                                label = "Custom Button Hue",
                                currentColorHex = preferences.customButtonHex,
                                onColorChanged = onSelectCustomButtonHex,
                                testTagPrefix = "custom_button"
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_bg_style_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackgroundStyle.entries.forEach { style ->
                                val selected = preferences.backgroundStyle == style
                                val styleLabel = when (style) {
                                    BackgroundStyle.DEFAULT -> stringResource(R.string.settings_bg_default)
                                    BackgroundStyle.AMOLED_BLACK -> stringResource(R.string.settings_bg_amoled)
                                    BackgroundStyle.MIDNIGHT_SLATE -> stringResource(R.string.settings_bg_slate)
                                    BackgroundStyle.WARM_ESPRESSO -> stringResource(R.string.settings_bg_espresso)
                                    BackgroundStyle.FOREST_DUSK -> stringResource(R.string.settings_bg_forest)
                                    BackgroundStyle.DEEP_OCEAN -> stringResource(R.string.settings_bg_ocean)
                                    BackgroundStyle.PLUM_NOIR -> stringResource(R.string.settings_bg_plum)
                                    BackgroundStyle.CHARCOAL -> stringResource(R.string.settings_bg_charcoal)
                                    BackgroundStyle.CUSTOM -> stringResource(R.string.settings_bg_custom)
                                }
                                val previewSwatch = when {
                                    style == BackgroundStyle.CUSTOM -> colorFromHexLong(
                                        preferences.customBackgroundHex,
                                        style.darkPreview
                                    )
                                    preferences.themeMode == ThemeMode.LIGHT -> style.lightPreview
                                    else -> style.darkPreview
                                }
                                Surface(
                                    onClick = { onSelectBackgroundStyle(style) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("bg_style_${style.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(previewSwatch)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline,
                                                    CircleShape
                                                )
                                        )
                                        Text(
                                            text = styleLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = preferences.backgroundStyle == BackgroundStyle.CUSTOM,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            CustomHuePickerRow(
                                label = "Custom Background Tint",
                                currentColorHex = preferences.customBackgroundHex,
                                onColorChanged = onSelectCustomBackgroundHex,
                                testTagPrefix = "custom_bg"
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_card_style_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CardStyle.entries.forEach { cardStyle ->
                                val selected = preferences.cardStyle == cardStyle
                                Surface(
                                    onClick = { onSelectCardStyle(cardStyle) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 42.dp)
                                        .testTag("card_style_${cardStyle.name.lowercase()}")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cardStyle.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Download Preferences Card
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_download_prefs),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_best_network_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = LocalSavePocketColors.current.successContainer,
                                contentColor = LocalSavePocketColors.current.onSuccessContainer,
                                modifier = Modifier.testTag("best_network_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Wifi,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_best_network_value),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_best_network_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.settings_player_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_player_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModePill(
                                label = stringResource(R.string.settings_player_internal),
                                icon = Icons.Outlined.PlayCircle,
                                selected = preferences.preferredPlayerMode == PreferredPlayerMode.INTERNAL,
                                onClick = { onSelectPreferredPlayerMode(PreferredPlayerMode.INTERNAL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_mode_internal")
                            )
                            ThemeModePill(
                                label = stringResource(R.string.settings_player_external),
                                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                selected = preferences.preferredPlayerMode == PreferredPlayerMode.EXTERNAL,
                                onClick = { onSelectPreferredPlayerMode(PreferredPlayerMode.EXTERNAL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_mode_external")
                            )
                        }
                    }
                }
            }

            // 3. Download Folder Card + Plain-English Storage Usage
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_folder_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_folder_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = preferences.downloadFolder,
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("download_folder_path")
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_folder_storage_used,
                                    savedStorageLabel,
                                    savedFileCount
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenFolderDialog,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("change_folder_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_change_folder),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // 4. Download Engine Card
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_engine_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_engine_updated,
                                    preferences.engineLastUpdated
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_engine_up_to_date),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Switch) {
                                onToggleWifiAutoUpdate(!preferences.wifiAutoUpdate)
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_wifi_auto_update),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_wifi_auto_update_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SavePocketSwitch(
                            checked = preferences.wifiAutoUpdate,
                            onCheckedChange = onToggleWifiAutoUpdate,
                            contentDesc = stringResource(R.string.settings_wifi_auto_update),
                            modifier = Modifier.testTag("switch_wifi_auto_update")
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val extColors = LocalSavePocketColors.current
                        Button(
                            onClick = onFixOrUpdateEngine,
                            enabled = !settingsState.isCheckingEngine,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extColors.buttonContainer,
                                contentColor = extColors.onButtonContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("fix_engine_button")
                        ) {
                            if (settingsState.isCheckingEngine) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = extColors.onButtonContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_engine_checking),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.BuildCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_fix_engine),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        val engineMsg = settingsState.engineStatusMessage
                        AnimatedVisibility(
                            visible = !engineMsg.isNullOrBlank(),
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Text(
                                text = engineMsg.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (settingsState.engineUpdateIsError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    LocalSavePocketColors.current.success
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("engine_ready_status")
                            )
                        }
                    }
                }
            }

            // 5. App Version Row
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.settings_app_version),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_app_version_number,
                                    settingsState.appVersionName
                                ),
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = onCheckAppUpdate,
                            enabled = !settingsState.isCheckingAppUpdate,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("check_app_update_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (settingsState.isCheckingAppUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.settings_check_app_update),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    val appMsg = settingsState.appUpdateMessage
                    AnimatedVisibility(
                        visible = !appMsg.isNullOrBlank(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Text(
                            text = appMsg.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settingsState.appUpdateIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                LocalSavePocketColors.current.success
                            }
                        )
                    }
                }
            }

            // 6. Reset All Settings Card
            SavePocketCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.settings_reset_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_reset_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = onOpenResetDialog,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("reset_all_settings_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_reset_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = settingsState.showResetSuccessMessage,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Text(
                            text = stringResource(R.string.settings_reset_done),
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalSavePocketColors.current.success,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_success_message")
                        )
                    }
                }
            }
        }
    }

    if (settingsState.showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissResetDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmResetAllSettings,
                    modifier = Modifier.testTag("confirm_reset_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.settings_reset_confirm_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissResetDialog) {
                    Text(text = stringResource(R.string.close))
                }
            }
        )
    }

    if (settingsState.showFolderDialog) {
        AlertDialog(
            onDismissRequest = onDismissFolderDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.settings_folder_dialog_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MediaCatalog.presetFolders.forEach { folder ->
                        val isPresetSelected = preferences.downloadFolder == folder &&
                            preferences.downloadFolderUri.isNullOrBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectFolder(folder, null) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isPresetSelected,
                                onClick = { onSelectFolder(folder, null) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = folder,
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        onClick = {
                            onDismissFolderDialog()
                            folderPickerLauncher.launch(null)
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_folder_browse_device),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissFolderDialog) {
                    Text(text = stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun ThemeModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "themePillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "themePillText"
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AccentColorSwatch(
    color: Color,
    checkTint: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    isCustomBadge: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = label }
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            when {
                selected -> {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                isCustomBadge -> {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomHuePickerRow(
    label: String,
    currentColorHex: Long,
    onColorChanged: (Long) -> Unit,
    testTagPrefix: String
) {
    val initialHsv = remember(currentColorHex) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(currentColorHex.toInt(), hsv)
        hsv
    }
    var hue by remember(currentColorHex) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(currentColorHex) { mutableFloatStateOf(initialHsv[1].coerceIn(0.35f, 1f)) }
    val previewColor = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0.25f, 1f), 0.92f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red
                        )
                    )
                )
        )

        Slider(
            value = hue,
            onValueChange = { nextHue ->
                hue = nextHue
                val updated = Color.hsv(nextHue.coerceIn(0f, 360f), sat, 0.92f)
                onColorChanged(updated.toArgb().toLong() and 0xFFFFFFFFL)
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
                thumbColor = previewColor,
                activeTrackColor = previewColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_hue_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Richness",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = sat,
                onValueChange = { nextSat ->
                    sat = nextSat
                    val updated = Color.hsv(hue.coerceIn(0f, 360f), nextSat.coerceIn(0.2f, 1f), 0.92f)
                    onColorChanged(updated.toArgb().toLong() and 0xFFFFFFFFL)
                },
                valueRange = 0.25f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = previewColor,
                    activeTrackColor = previewColor
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
                    .testTag("${testTagPrefix}_sat_slider")
            )
        }
    }
}
