package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.data.local.IrcThemeOption

@Immutable
data class IrcPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val nickSelf: Color,
    val nickPeer: Color,
    val selfMessageText: Color,
    val peerMessageNick: Color,
    val peerMessageText: Color,
    val boldSelfMessage: Boolean,
    val boldPeerMessage: Boolean,
    val onlineSuccess: Color,
    val systemMessage: Color,
    val error: Color,
    val topBarBg: Color,
    val topBarText: Color,
    val activeTabBg: Color,
    val activeTabText: Color,
    val badgeText: Color,
)

val TerminalDarkPalette = IrcPalette(
    isDark = true,
    background = Color(0xFF0D1117),
    surface = Color(0xFF161B22),
    border = Color(0xFF30363D),
    textPrimary = Color(0xFFE6EDF3),
    textSecondary = Color(0xFF8B949E),
    nickSelf = Color(0xFF39C5CF),
    nickPeer = Color(0xFFFFA657),
    selfMessageText = Color(0xFFE6EDF3),
    peerMessageNick = Color(0xFFFFA657),
    peerMessageText = Color(0xFFFFA657),
    boldSelfMessage = false,
    boldPeerMessage = false,
    onlineSuccess = Color(0xFF3FB950),
    systemMessage = Color(0xFFA371F7),
    error = Color(0xFFF85149),
    topBarBg = Color(0xFF39C5CF),
    topBarText = Color(0xFF0D1117),
    activeTabBg = Color(0xFF39C5CF),
    activeTabText = Color(0xFF0D1117),
    badgeText = Color(0xFF0D1117),
)

val MircClassicPalette = IrcPalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF0F0F0),
    border = Color(0xFF808080),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF555555),
    nickSelf = Color(0xFF000080),
    nickPeer = Color(0xFF800000),
    selfMessageText = Color(0xFF000000),
    peerMessageNick = Color(0xFF800000),
    peerMessageText = Color(0xFF000000),
    boldSelfMessage = false,
    boldPeerMessage = true,
    onlineSuccess = Color(0xFF008000),
    systemMessage = Color(0xFF800080),
    error = Color(0xFFFF0000),
    topBarBg = Color(0xFF000080),
    topBarText = Color(0xFFFFFFFF),
    activeTabBg = Color(0xFF000080),
    activeTabText = Color(0xFFFFFFFF),
    badgeText = Color(0xFFFFFFFF),
)

val GreenCrtPalette = IrcPalette(
    isDark = true,
    background = Color(0xFF050A05),
    surface = Color(0xFF0A140A),
    border = Color(0xFF1A4D1A),
    textPrimary = Color(0xFF33FF33),
    textSecondary = Color(0xFF1F991F),
    nickSelf = Color(0xFFCCFFCC),
    nickPeer = Color(0xFF00CC00),
    selfMessageText = Color(0xFFB8FFB8),
    peerMessageNick = Color(0xFF00CC00),
    peerMessageText = Color(0xFF33FF33),
    boldSelfMessage = false,
    boldPeerMessage = false,
    onlineSuccess = Color(0xFFCCFFCC),
    systemMessage = Color(0xFF66FF66),
    error = Color(0xFFFF3333),
    topBarBg = Color(0xFF1A4D1A),
    topBarText = Color(0xFFCCFFCC),
    activeTabBg = Color(0xFF33FF33),
    activeTabText = Color(0xFF050A05),
    badgeText = Color(0xFF050A05),
)

fun paletteForTheme(option: IrcThemeOption): IrcPalette = when (option) {
    IrcThemeOption.TERMINAL_DARK -> TerminalDarkPalette
    IrcThemeOption.MIRC_CLASSIC -> MircClassicPalette
    IrcThemeOption.GREEN_CRT -> GreenCrtPalette
}
