package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.MessageEntity
import com.example.ui.components.IrcOutlinedButton
import com.example.ui.components.IrcSolidButton
import com.example.ui.components.IrcTerminalTextField
import com.example.ui.theme.LocalIrcColors
import com.example.ui.theme.LocalIrcShowSeconds
import com.example.ui.util.TimeFormatters
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    contact: ContactEntity?,
    peerFallbackNick: String,
    myNick: String,
    messages: List<MessageEntity>,
    isPeerTyping: Boolean,
    inputText: String,
    statusBanner: String?,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMarkRead: () -> Unit,
    onClearScreen: () -> Unit,
    onExportEncryptedBackup: suspend (String) -> Result<String>,
    onRemoveContact: () -> Unit,
    onBlockContact: () -> Unit,
    onBack: () -> Unit,
) {
    val irc = LocalIrcColors.current
    val showSeconds = LocalIrcShowSeconds.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showMenu by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val jsonContent = pendingBackupJson
        pendingBackupJson = null
        if (uri != null && jsonContent != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                localFeedback = "*** Backup criptografado salvo com sucesso."
            }.onFailure {
                localFeedback = "*** Falha ao gravar arquivo: ${it.localizedMessage}"
            }
        }
    }

    val latestMsgId = messages.lastOrNull()?.msgId
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    LaunchedEffect(messages.size, latestMsgId) {
        onMarkRead()
        if (messages.isNotEmpty() || isPeerTyping) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(isPeerTyping, imeBottomPx, inputText.isNotEmpty()) {
        if ((isPeerTyping || imeBottomPx > 0 || inputText.isNotEmpty()) && listState.firstVisibleItemIndex <= 4) {
            listState.animateScrollToItem(0)
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                onMarkRead()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val peerNick = contact?.nick ?: peerFallbackNick
    val isOnline = contact?.online == true
    val statusText = if (isOnline) "online" else TimeFormatters.formatLastSeen(contact?.lastSeen ?: 0L)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(irc.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Top Header Box (Image 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, irc.textPrimary, RoundedCornerShape(2.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable { onBack() }
                        .testTag("chat_back_button"),
                ) {
                    Text(
                        text = "[<]",
                        style = MaterialTheme.typography.titleMedium,
                        color = irc.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = irc.textPrimary, fontWeight = FontWeight.Bold)) {
                            append("@$peerNick [")
                        }
                        withStyle(
                            SpanStyle(
                                color = if (isOnline) irc.onlineSuccess else irc.textSecondary,
                                fontWeight = FontWeight.Bold,
                            )
                        ) {
                            append(if (isOnline) "● $statusText" else "○ $statusText")
                        }
                        withStyle(SpanStyle(color = irc.textPrimary, fontWeight = FontWeight.Bold)) {
                            append("]")
                        }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Box {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { showMenu = true }
                            .testTag("chat_menu_button"),
                    ) {
                        Text(
                            text = "[⋮]",
                            style = MaterialTheme.typography.titleMedium,
                            color = irc.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier
                            .background(irc.surface)
                            .border(1.dp, irc.border),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Limpar tela (/clear)",
                                    color = irc.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onClearScreen()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Exportar backup criptografado",
                                    color = irc.nickSelf,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                showMenu = false
                                showBackupDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Remover contato",
                                    color = irc.nickPeer,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onRemoveContact()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Bloquear contato",
                                    color = irc.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onBlockContact()
                            },
                        )
                    }
                }
            }

            // Topic Bar
            Text(
                text = "Chat privado 1-a-1 • Histórico salvo e criptografado no aparelho",
                style = MaterialTheme.typography.bodySmall,
                color = irc.textSecondary,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
            )
            HorizontalDivider(thickness = 1.dp, color = irc.border)

            if (!statusBanner.isNullOrBlank() || !localFeedback.isNullOrBlank()) {
                Text(
                    text = statusBanner ?: localFeedback.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = irc.systemMessage,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            // Reversed LazyColumn for IRC terminal stream
            val reversedMessages = remember(messages) { messages.asReversed() }

            LazyColumn(
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (isPeerTyping) {
                    item(key = "typing_indicator") {
                        val nowSec = System.currentTimeMillis() / 1000L
                        val ts = TimeFormatters.formatMessageTimestamp(nowSec, showSeconds)
                        Text(
                            text = "[$ts] * $peerNick está digitando...",
                            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                            color = irc.systemMessage,
                        )
                    }
                }

                items(reversedMessages, key = { it.msgId }) { msg ->
                    IrcMessageLogLine(
                        message = msg,
                        myNick = myNick,
                        peerNick = peerNick,
                        showSeconds = showSeconds,
                    )
                }

                item(key = "local_history_header") {
                    Text(
                        text = "*** Histórico salvo localmente no dispositivo (SQLCipher AES-256)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = irc.textSecondary,
                    )
                }
            }

            // Bottom Input Row (Image 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                IrcTerminalTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = "Digite uma mensagem...",
                    prefix = "<voce>",
                    borderColor = irc.textPrimary,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                        .background(irc.surface, RoundedCornerShape(2.dp))
                        .border(1.dp, irc.textPrimary, RoundedCornerShape(2.dp))
                        .clickable { onSend() }
                        .testTag("chat_send_button")
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.titleMedium,
                        color = irc.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = irc.surface,
            titleContentColor = irc.textPrimary,
            textContentColor = irc.textPrimary,
            shape = RoundedCornerShape(2.dp),
            title = {
                Text(
                    text = "EXPORTAR CONVERSA CRIPTOGRAFADA",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Defina uma senha para proteger o arquivo JSON AES-256:",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.textSecondary,
                    )
                    IrcTerminalTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        placeholder = "Senha (mín. 4 caracteres)",
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                IrcSolidButton(
                    text = "[ EXPORTAR ]",
                    onClick = {
                        val pwd = backupPassword
                        showBackupDialog = false
                        backupPassword = ""
                        scope.launch {
                            onExportEncryptedBackup(pwd)
                                .onSuccess { encrypted ->
                                    pendingBackupJson = encrypted
                                    saveFileLauncher.launch("irm_chat_${peerNick}.irmbak.json")
                                }
                                .onFailure { err ->
                                    localFeedback = "*** Erro ao gerar backup: ${err.message}"
                                }
                        }
                    },
                )
            },
            dismissButton = {
                IrcOutlinedButton(
                    text = "[ CANCELAR ]",
                    onClick = { showBackupDialog = false },
                )
            },
        )
    }
}

@Composable
private fun IrcMessageLogLine(
    message: MessageEntity,
    myNick: String,
    peerNick: String,
    showSeconds: Boolean,
) {
    val irc = LocalIrcColors.current
    val ts = TimeFormatters.formatMessageTimestamp(message.sentAt, showSeconds)

    if (message.kind == "system") {
        Text(
            text = "[$ts] *** ${message.text}",
            style = MaterialTheme.typography.bodyLarge,
            color = irc.systemMessage,
        )
        return
    }

    val tickSymbol = when {
        !message.isOutgoing -> ""
        message.status == "pending_local" -> " ◷"
        message.status == "sent_server" -> " ✓"
        message.status == "delivered" -> " ✓✓"
        message.status == "read" -> " ✓✓"
        else -> ""
    }
    val tickColor = when {
        message.status == "read" -> irc.nickSelf
        message.status == "delivered" -> irc.onlineSuccess
        else -> irc.textSecondary
    }

    if (message.kind == "action") {
        val actor = if (message.isOutgoing) myNick else peerNick
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = irc.textSecondary)) { append("[$ts] ") }
                withStyle(SpanStyle(color = irc.systemMessage, fontStyle = FontStyle.Italic)) {
                    append("* $actor ${message.text}")
                }
                if (tickSymbol.isNotEmpty()) {
                    withStyle(SpanStyle(color = tickColor, fontWeight = FontWeight.Bold)) {
                        append(tickSymbol)
                    }
                }
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }

    val displayNick = if (message.isOutgoing) "voce" else peerNick
    val nickColor = if (message.isOutgoing) irc.nickSelf else irc.peerMessageNick
    val bodyColor = if (message.isOutgoing) irc.selfMessageText else irc.peerMessageText
    val isBoldLine = (message.isOutgoing && irc.boldSelfMessage) || (!message.isOutgoing && irc.boldPeerMessage)
    val bodyWeight = if (isBoldLine) FontWeight.Bold else FontWeight.Normal
    val nickWeight = when {
        irc.boldPeerMessage && message.isOutgoing -> FontWeight.Normal
        else -> FontWeight.Bold
    }

    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = irc.textSecondary, fontWeight = bodyWeight)) {
                append("[$ts] ")
            }
            withStyle(SpanStyle(color = nickColor, fontWeight = nickWeight)) {
                append("<$displayNick> ")
            }
            withStyle(SpanStyle(color = bodyColor, fontWeight = bodyWeight)) {
                append(message.text)
            }
            if (tickSymbol.isNotEmpty()) {
                withStyle(SpanStyle(color = tickColor, fontWeight = FontWeight.Bold)) {
                    append(tickSymbol)
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}
