package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.entity.ContactEntity
import com.example.push.IrcBackgroundService
import com.example.ui.components.IrcOutlinedButton
import com.example.ui.theme.LocalIrcColors
import com.example.ui.util.TimeFormatters

@Composable
fun ContactsScreen(
    approvedContacts: List<ContactEntity>,
    pendingRequests: List<ContactEntity>,
    onOpenChat: (ContactEntity) -> Unit,
    onAcceptRequest: (ContactEntity) -> Unit,
    onRejectRequest: (ContactEntity) -> Unit,
    onOpenInviteTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    val context = LocalContext.current

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        if (granted) {
            IrcBackgroundService.start(context)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .background(irc.background),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
            item(key = "notif_banner") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(irc.surface)
                        .border(1.dp, irc.systemMessage, RoundedCornerShape(2.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = "*** Ativar avisos em segundo plano?",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.systemMessage,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IrcOutlinedButton(
                        text = "[PERMITIR]",
                        borderColor = irc.systemMessage,
                        textColor = irc.systemMessage,
                        onClick = {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        modifier = Modifier.testTag("grant_notifications_button"),
                    )
                }
            }
        }

        item(key = "approved_header") {
            Text(
                text = "> CONTATOS AUTORIZADOS (${approvedContacts.size})",
                style = MaterialTheme.typography.labelLarge,
                color = irc.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )
        }

        if (approvedContacts.isEmpty()) {
            item(key = "empty_contacts") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(irc.surface)
                        .border(1.dp, irc.border, RoundedCornerShape(2.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = "*** Nenhum contato autorizado ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = irc.textSecondary,
                    )
                    Text(
                        text = "Compartilhe seu código de convite ou insira o código de um conhecido para iniciar um chat privado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.textSecondary,
                    )
                    IrcOutlinedButton(
                        text = "[ IR PARA MEU CÓDIGO ]",
                        onClick = onOpenInviteTab,
                        modifier = Modifier.testTag("empty_go_invite_button"),
                    )
                }
            }
        } else {
            items(approvedContacts, key = { it.userId }) { contact ->
                ApprovedContactRow(
                    contact = contact,
                    onClick = { onOpenChat(contact) },
                )
            }
        }

        item(key = "pending_header") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "> SOLICITAÇÕES PENDENTES (${pendingRequests.size})",
                style = MaterialTheme.typography.labelLarge,
                color = irc.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        if (pendingRequests.isEmpty()) {
            item(key = "empty_pending") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(irc.surface)
                        .border(1.dp, irc.border, RoundedCornerShape(2.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = "*** Sem solicitações pendentes no momento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.textSecondary,
                    )
                }
            }
        } else {
            items(pendingRequests, key = { it.relationshipId }) { request ->
                PendingRequestRow(
                    contact = request,
                    onAccept = { onAcceptRequest(request) },
                    onReject = { onRejectRequest(request) },
                )
            }
        }
    }
}

@Composable
private fun ApprovedContactRow(
    contact: ContactEntity,
    onClick: () -> Unit,
) {
    val irc = LocalIrcColors.current
    val hasUnread = contact.unreadCount > 0
    val dotAlpha = if (hasUnread) {
        val transition = rememberInfiniteTransition(label = "unread_dot_blink_${contact.userId}")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "unread_dot_alpha_${contact.userId}",
        )
        animated
    } else {
        1f
    }
    val dotColor = when {
        contact.online -> irc.onlineSuccess.copy(alpha = dotAlpha)
        hasUnread -> irc.onlineSuccess.copy(alpha = dotAlpha)
        else -> irc.textSecondary
    }
    val timeText = when {
        contact.lastMessageAt > 0L -> TimeFormatters.formatContactListTime(contact.lastMessageAt)
        contact.lastSeen > 0L -> TimeFormatters.formatContactListTime(contact.lastSeen)
        else -> ""
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .background(irc.surface, RoundedCornerShape(2.dp))
            .border(
                width = 1.dp,
                color = if (hasUnread) irc.onlineSuccess else if (contact.online) irc.nickSelf else irc.border,
                shape = RoundedCornerShape(2.dp),
            )
            .clickable { onClick() }
            .testTag("contact_card_${contact.nick}")
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (contact.online || hasUnread) "[●]" else "[○]",
                style = MaterialTheme.typography.bodyLarge,
                color = dotColor,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = if (contact.online) irc.textPrimary else irc.textSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    ) {
                        append("@${contact.nick}")
                    }
                    withStyle(
                        SpanStyle(
                            color = if (contact.online) irc.onlineSuccess else irc.textSecondary,
                            fontWeight = if (contact.online) FontWeight.Bold else FontWeight.Normal,
                        )
                    ) {
                        append(if (contact.online) " - online" else " - offline")
                    }
                },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (timeText.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = irc.textSecondary,
                )
            }
            if (contact.unreadCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .background(irc.onlineSuccess, RoundedCornerShape(2.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "(${contact.unreadCount})",
                        style = MaterialTheme.typography.labelMedium,
                        color = irc.badgeText,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (contact.lastMessagePreview.isNotBlank()) {
            Text(
                text = contact.lastMessagePreview,
                style = MaterialTheme.typography.bodySmall,
                color = irc.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 34.dp),
            )
        }
    }
}

@Composable
private fun PendingRequestRow(
    contact: ContactEntity,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val irc = LocalIrcColors.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(irc.surface, RoundedCornerShape(2.dp))
            .border(1.dp, irc.nickSelf, RoundedCornerShape(2.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "[?] @${contact.nick}",
                style = MaterialTheme.typography.bodyLarge,
                color = irc.nickPeer,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(2.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = irc.onlineSuccess,
                    contentColor = irc.badgeText,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("accept_contact_${contact.nick}"),
            ) {
                Text(
                    text = "[ACEITAR]",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(
                onClick = onReject,
                shape = RoundedCornerShape(2.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = irc.error,
                    contentColor = irc.badgeText,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("reject_contact_${contact.nick}"),
            ) {
                Text(
                    text = "[RECUSAR]",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
