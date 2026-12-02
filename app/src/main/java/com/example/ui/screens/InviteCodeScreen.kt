package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ui.components.IrcOutlinedButton
import com.example.ui.components.IrcSolidButton
import com.example.ui.components.IrcTerminalTextField
import com.example.ui.components.TuiFieldsetBox
import com.example.ui.theme.LocalIrcColors
import com.example.ui.viewmodel.InviteUiState

@Composable
fun InviteCodeScreen(
    inviteState: InviteUiState,
    onRegenerateCode: () -> Unit,
    onSendInviteRequest: (String) -> Unit,
    onBackToContacts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    val context = LocalContext.current
    var friendCode by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(irc.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { onBackToContacts() }
                .testTag("invite_back_button"),
        ) {
            Text(
                text = "[<] ADICIONAR CONTATO CONHECIDO",
                style = MaterialTheme.typography.titleMedium,
                color = irc.onlineSuccess,
                fontWeight = FontWeight.Bold,
            )
        }

        TuiFieldsetBox(title = "SEU CÓDIGO DE CONVITE", borderColor = irc.textPrimary) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = inviteState.myCode,
                    style = MaterialTheme.typography.titleLarge,
                    color = irc.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(10.dp))
                IrcOutlinedButton(
                    text = if (copiedNotice) "[COPIADO]" else "[COPIAR]",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("IRM Invite Code", inviteState.myCode))
                        copiedNotice = true
                    },
                    modifier = Modifier.testTag("copy_invite_code_button"),
                )
            }
        }

        IrcOutlinedButton(
            text = if (inviteState.isLoading) "[ GERANDO... ]" else "[ GERAR NOVO CÓDIGO ]",
            enabled = !inviteState.isLoading,
            onClick = {
                copiedNotice = false
                onRegenerateCode()
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .testTag("regenerate_invite_code_button"),
        )

        HorizontalDivider(thickness = 1.dp, color = irc.border)

        TuiFieldsetBox(title = "INSERIR CÓDIGO DE UM CONHECIDO", borderColor = irc.textPrimary) {
            IrcTerminalTextField(
                value = friendCode,
                onValueChange = { friendCode = it.uppercase() },
                placeholder = "IRM-0000-XXXX",
                borderColor = irc.textPrimary,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        onSendInviteRequest(friendCode)
                    }
                ),
                modifier = Modifier.testTag("friend_invite_code_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            IrcSolidButton(
                text = "[ ENVIAR SOLICITAÇÃO ]",
                enabled = !inviteState.isLoading,
                onClick = { onSendInviteRequest(friendCode) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("send_invite_request_button"),
            )
        }

        if (!inviteState.statusMessage.isNullOrBlank()) {
            Text(
                text = inviteState.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = if (inviteState.isError) irc.error else irc.onlineSuccess,
            )
        }

        Text(
            text = "*** O contato só poderá enviar mensagens após aceitar sua solicitação.",
            style = MaterialTheme.typography.bodyMedium,
            color = irc.textPrimary,
        )
    }
}
