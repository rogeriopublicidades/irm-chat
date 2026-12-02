package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.ws.ConnectionStatus
import com.example.ui.theme.LocalIrcColors

@Composable
fun TuiFieldsetBox(
    title: String,
    modifier: Modifier = Modifier,
    borderColor: Color = LocalIrcColors.current.textPrimary,
    content: @Composable ColumnScope.() -> Unit,
) {
    val irc = LocalIrcColors.current
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .border(1.dp, borderColor, RoundedCornerShape(2.dp))
                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp),
            content = content,
        )
        Text(
            text = " $title ",
            style = MaterialTheme.typography.labelLarge,
            color = irc.textPrimary,
            modifier = Modifier
                .padding(start = 12.dp)
                .offset(y = 1.dp)
                .background(irc.background),
        )
    }
}

@Composable
fun IrcSolidButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalIrcColors.current.onlineSuccess,
    contentColor: Color = LocalIrcColors.current.badgeText,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.4f),
            disabledContentColor = contentColor.copy(alpha = 0.6f),
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
        )
    }
}

@Composable
fun IrcOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = LocalIrcColors.current.nickSelf,
    textColor: Color = LocalIrcColors.current.nickSelf,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = textColor,
            disabledContentColor = textColor.copy(alpha = 0.5f),
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun IrcTerminalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    borderColor: Color = LocalIrcColors.current.border,
) {
    val irc = LocalIrcColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .background(irc.surface, RoundedCornerShape(2.dp))
            .border(1.dp, borderColor, RoundedCornerShape(2.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (!prefix.isNullOrEmpty()) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.bodyLarge,
                color = irc.nickSelf,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = irc.textSecondary,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = irc.textPrimary),
                cursorBrush = SolidColor(irc.nickSelf),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun IrcTopStatusHeader(
    nick: String,
    connectionStatus: ConnectionStatus,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    val statusDot = when (connectionStatus) {
        ConnectionStatus.ONLINE -> "[●]"
        ConnectionStatus.CONNECTING -> "[◐]"
        ConnectionStatus.OFFLINE -> "[○]"
    }
    val statusLabel = when (connectionStatus) {
        ConnectionStatus.ONLINE -> ""
        ConnectionStatus.CONNECTING -> " | CONECTANDO..."
        ConnectionStatus.OFFLINE -> " | OFFLINE"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(irc.topBarBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = "$statusDot IRM-CHAT v1.0 | nick: @$nick$statusLabel",
            style = MaterialTheme.typography.labelLarge,
            color = irc.topBarText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class HomeTab(val label: String, val testTag: String) {
    CONTACTS("[Contatos]", "tab_contacts"),
    INVITE("[Meu Código]", "tab_invite"),
    SETTINGS("[Config]", "tab_settings"),
}

@Composable
fun IrcBottomNavigationBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(irc.background)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 1.dp, color = irc.border)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .background(
                            color = if (isSelected) irc.activeTabBg else irc.surface,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) irc.activeTabBg else irc.nickSelf,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .testTag(tab.testTag)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) irc.activeTabText else irc.nickSelf,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun IrcNavigationRail(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    Row(modifier = modifier) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .width(172.dp)
                .background(irc.surface)
                .padding(12.dp),
        ) {
            Text(
                text = "> MENU IRM",
                style = MaterialTheme.typography.labelLarge,
                color = irc.textSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .background(
                            color = if (isSelected) irc.activeTabBg else irc.background,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) irc.activeTabBg else irc.border,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .testTag(tab.testTag)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) irc.activeTabText else irc.nickSelf,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .background(irc.border),
        )
    }
}
