package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BoardStyle
import com.example.model.CoinStyle
import com.example.model.JiggyAppTheme
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.ThemeModePreference
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.isThemeDark

@Composable
fun AppearanceDialog(
    selectedTheme: JiggyAppTheme,
    selectedThemeMode: ThemeModePreference,
    selectedBoardStyle: BoardStyle,
    selectedCoinStyle: CoinStyle,
    isPremiumSubscribed: Boolean = false,
    onOpenPremium: () -> Unit = {},
    onSelectTheme: (JiggyAppTheme) -> Unit,
    onSelectThemeMode: (ThemeModePreference) -> Unit,
    onSelectBoardStyle: (BoardStyle) -> Unit,
    onSelectCoinStyle: (CoinStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val effectiveDark = isThemeDark(selectedThemeMode)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.88f)
                .testTag("appearance_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Themes, Boards & Coins",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "Changes apply live to your table",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("appearance_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close appearance settings",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                // Scrollable customization sections
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Premium 7-Day Free Trial Promo Banner (if not yet subscribed)
                    if (!isPremiumSubscribed) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF2B1C09),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenPremium() }
                                .testTag("appearance_premium_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD54F),
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unlock All 3D Packs • 7-Day Free Trial",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFFE599)
                                    )
                                    Text(
                                        text = "Trident Bull Rider, Shiva Linga Warrior, Super Guardians, Turbo Mecha Cars & 3D Boards",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFEBDAC0),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 1. Light / Dark / Auto Mode
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(title = "Brightness Mode", subtitle = "Switch Light, Dark, or System Auto")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModePreference.entries.forEach { mode ->
                                val selected = mode == selectedThemeMode
                                val icon = when (mode) {
                                    ThemeModePreference.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    ThemeModePreference.LIGHT -> Icons.Rounded.LightMode
                                    ThemeModePreference.DARK -> Icons.Rounded.DarkMode
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectThemeMode(mode) }
                                        .testTag("theme_mode_${mode.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // 2. 3 Color Themes
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(title = "Color Theme", subtitle = "3 signature palettes in Dark & Light")
                        JiggyAppTheme.entries.forEach { theme ->
                            val selected = theme == selectedTheme
                            val previewScheme = colorSchemeFor(theme, effectiveDark)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectTheme(theme) }
                                    .testTag("app_theme_${theme.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Mini theme swatch triad
                                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                        SwatchDot(previewScheme.background)
                                        SwatchDot(previewScheme.primary)
                                        SwatchDot(previewScheme.secondary)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = theme.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = theme.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected theme",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // 3. 3D Board Style
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(title = "3D Board Craft", subtitle = "Choose your sculpted 5×5 tabletop")
                        BoardStyle.entries.forEach { board ->
                            val selected = board == selectedBoardStyle
                            val locked = board.isPremium && !isPremiumSubscribed
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (board.isPremium) {
                                        Color(0xFFD6A43A).copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (locked) onOpenPremium() else onSelectBoardStyle(board)
                                    }
                                    .testTag("board_style_${board.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    MiniBoardPreview(boardStyle = board)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = board.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (board.isPremium) {
                                                ProBadgeChip(unlocked = isPremiumSubscribed)
                                            }
                                        }
                                        Text(
                                            text = board.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected board",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else if (locked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Premium board locked",
                                            tint = Color(0xFFD6A43A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // 4. 3D Coin / Piece Style
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(title = "3D Pawns & Coin Packs", subtitle = "Pick your animated 3D figurine pack")
                        CoinStyle.entries.forEach { coin ->
                            val selected = coin == selectedCoinStyle
                            val locked = coin.isPremium && !isPremiumSubscribed
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (coin.isPremium) {
                                        Color(0xFFD6A43A).copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (locked) {
                                            onOpenPremium()
                                        } else {
                                            onSelectCoinStyle(coin)
                                        }
                                    }
                                    .testTag("coin_style_${coin.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PieceTokenCanvas(
                                            owner = PlayerId.ONE,
                                            type = PieceType.PAWN,
                                            coinStyle = coin,
                                            modifier = Modifier.size(31.dp)
                                        )
                                        PieceTokenCanvas(
                                            owner = PlayerId.TWO,
                                            type = PieceType.PAWN,
                                            coinStyle = coin,
                                            modifier = Modifier.size(31.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = coin.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (coin.isPremium) {
                                                ProBadgeChip(unlocked = isPremiumSubscribed)
                                            }
                                        }
                                        Text(
                                            text = coin.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected coin style",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else if (locked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Premium coin pack locked",
                                            tint = Color(0xFFD6A43A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Done button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("appearance_done_button")
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(color, CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
    )
}

@Composable
private fun ProBadgeChip(unlocked: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (unlocked) Color(0xFF1B5E20).copy(alpha = 0.22f) else Color(0xFFFFD54F).copy(alpha = 0.25f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (unlocked) Color(0xFF4CAF50) else Color(0xFFD6A43A)
        )
    ) {
        Text(
            text = if (unlocked) "PRO ✓" else "PRO",
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (unlocked) Color(0xFF2E7D32) else Color(0xFFB37B00)
        )
    }
}

@Composable
private fun MiniBoardPreview(boardStyle: BoardStyle) {
    val frameColors = when (boardStyle) {
        BoardStyle.CARVED_TEAK_IVORY -> listOf(Color(0xFF8C5130), Color(0xFF4B2614))
        BoardStyle.GREEN_MARBLE_BRASS -> listOf(Color(0xFFC59B43), Color(0xFF6B4C11))
        BoardStyle.OBSIDIAN_GOLD -> listOf(Color(0xFF2D3548), Color(0xFF121620))
        BoardStyle.SACRED_WATERFALL_TEMPLE -> listOf(Color(0xFFC58A3A), Color(0xFF563210))
        BoardStyle.COSMIC_HERO_ARENA -> listOf(Color(0xFF283E62), Color(0xFF0C172B))
        BoardStyle.TURBO_MECHA_SPEEDWAY -> listOf(Color(0xFF39414E), Color(0xFF12151B))
    }
    val tileA = when (boardStyle) {
        BoardStyle.CARVED_TEAK_IVORY -> Color(0xFFFDF9F0)
        BoardStyle.GREEN_MARBLE_BRASS -> Color(0xFFF4FAF6)
        BoardStyle.OBSIDIAN_GOLD -> Color(0xFF202736)
        BoardStyle.SACRED_WATERFALL_TEMPLE -> Color(0xFFF5E6C8)
        BoardStyle.COSMIC_HERO_ARENA -> Color(0xFF192B47)
        BoardStyle.TURBO_MECHA_SPEEDWAY -> Color(0xFF262B35)
    }
    val tileB = when (boardStyle) {
        BoardStyle.CARVED_TEAK_IVORY -> Color(0xFFF5ECE0)
        BoardStyle.GREEN_MARBLE_BRASS -> Color(0xFFDCEEE2)
        BoardStyle.OBSIDIAN_GOLD -> Color(0xFF171C28)
        BoardStyle.SACRED_WATERFALL_TEMPLE -> Color(0xFFE6CFA9)
        BoardStyle.COSMIC_HERO_ARENA -> Color(0xFF122038)
        BoardStyle.TURBO_MECHA_SPEEDWAY -> Color(0xFF1D2129)
    }
    val crossColor = when (boardStyle) {
        BoardStyle.CARVED_TEAK_IVORY -> Color(0xFFD35400)
        BoardStyle.GREEN_MARBLE_BRASS -> Color(0xFF0E6B4F)
        BoardStyle.OBSIDIAN_GOLD -> Color(0xFFE0B24F)
        BoardStyle.SACRED_WATERFALL_TEMPLE -> Color(0xFF00796B)
        BoardStyle.COSMIC_HERO_ARENA -> Color(0xFF00E5FF)
        BoardStyle.TURBO_MECHA_SPEEDWAY -> Color(0xFFFF8F00)
    }

    Box(
        modifier = Modifier
            .size(46.dp)
            .background(Brush.linearGradient(frameColors), RoundedCornerShape(8.dp))
            .padding(5.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp))) {
            val w = size.width / 2f
            val h = size.height / 2f
            drawRect(tileA, Offset(0f, 0f), Size(w, h))
            drawRect(tileB, Offset(w, 0f), Size(w, h))
            drawRect(tileB, Offset(0f, h), Size(w, h))
            drawRect(tileA, Offset(w, h), Size(w, h))
            drawLine(crossColor, Offset(4f, 4f), Offset(w - 4f, h - 4f), strokeWidth = 2.5f)
            drawLine(crossColor, Offset(w - 4f, 4f), Offset(4f, h - 4f), strokeWidth = 2.5f)
            drawLine(crossColor.copy(alpha = 0.65f), Offset(w, 0f), Offset(w, size.height), strokeWidth = 1.6f)
            drawLine(crossColor.copy(alpha = 0.65f), Offset(0f, h), Offset(size.width, h), strokeWidth = 1.6f)
        }
    }
}
