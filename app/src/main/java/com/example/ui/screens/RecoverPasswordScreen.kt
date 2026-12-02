package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.IrcOutlinedButton
import com.example.ui.components.IrcSolidButton
import com.example.ui.components.IrcTerminalTextField
import com.example.ui.components.TuiFieldsetBox
import com.example.ui.theme.LocalIrcColors
import com.example.ui.viewmodel.AuthUiState

@Composable
fun RecoverPasswordScreen(
    authState: AuthUiState,
    onRequestCode: (email: String) -> Unit,
    onConfirmReset: (code: String, newPassword: String) -> Unit,
    onBackToStepOne: () -> Unit,
    onBack: () -> Unit,
) {
    val irc = LocalIrcColors.current
    var email by remember { mutableStateOf(authState.recoverEmail) }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(irc.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onBack() }
                    .testTag("recover_back_button"),
            ) {
                Text(
                    text = "[<] RECUPERAR SENHA (ETAPA ${authState.recoverStep}/2)",
                    style = MaterialTheme.typography.titleMedium,
                    color = irc.nickPeer,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (authState.recoverStep == 1) {
                TuiFieldsetBox(title = "ETAPA 1: INFORMAR E-MAIL", borderColor = irc.nickSelf) {
                    Text(
                        text = "E-MAIL CADASTRADO:",
                        style = MaterialTheme.typography.labelMedium,
                        color = irc.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    IrcTerminalTextField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "usuario@dominio.com",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.testTag("recover_email_input"),
                    )

                    if (!authState.error.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "*** ERRO: ${authState.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = irc.error,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    IrcSolidButton(
                        text = if (authState.isLoading) "[ ENVIANDO... ]" else "[ ENVIAR CÓDIGO (15 MIN) ]",
                        enabled = !authState.isLoading,
                        onClick = { onRequestCode(email) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recover_send_code_button"),
                    )
                }
            } else {
                TuiFieldsetBox(title = "ETAPA 2: CÓDIGO E NOVA SENHA", borderColor = irc.onlineSuccess) {
                    Text(
                        text = "*** Código enviado para ${authState.recoverEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.systemMessage,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "CÓDIGO DE 6 DÍGITOS:",
                        style = MaterialTheme.typography.labelMedium,
                        color = irc.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    IrcTerminalTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(6) },
                        placeholder = "A1B2C3",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.testTag("recover_code_input"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "NOVA SENHA:",
                        style = MaterialTheme.typography.labelMedium,
                        color = irc.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    IrcTerminalTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        placeholder = "••••••••",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.testTag("recover_new_password_input"),
                    )

                    if (!authState.error.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "*** ERRO: ${authState.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = irc.error,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    IrcSolidButton(
                        text = if (authState.isLoading) "[ VALIDANDO... ]" else "[ REDEFINIR SENHA ]",
                        enabled = !authState.isLoading,
                        onClick = { onConfirmReset(code, newPassword) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recover_confirm_button"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    IrcOutlinedButton(
                        text = "[ REENVIAR / TROCAR E-MAIL ]",
                        onClick = onBackToStepOne,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recover_retry_email_button"),
                    )
                }
            }
        }
    }
}
