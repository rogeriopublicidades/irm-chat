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
fun LoginScreen(
    authState: AuthUiState,
    currentServerUrl: String,
    onLogin: (String, String) -> Unit,
    onUpdateServerUrl: (String) -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToRecover: () -> Unit,
) {
    val irc = LocalIrcColors.current
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showServerConfig by remember { mutableStateOf(false) }
    var serverInput by remember(currentServerUrl) { mutableStateOf(currentServerUrl) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(irc.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(irc.topBarBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "[●] IRM-CHAT v1.0 | AUTENTICAÇÃO",
                    style = MaterialTheme.typography.labelLarge,
                    color = irc.topBarText,
                )
            }

            Text(
                text = "*** Acesso restrito a usuários autorizados.",
                style = MaterialTheme.typography.bodySmall,
                color = irc.systemMessage,
            )

            TuiFieldsetBox(title = "LOGIN DO TERMINAL", borderColor = irc.nickSelf) {
                Text(
                    text = "E-MAIL OU APELIDO:",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IrcTerminalTextField(
                    value = identifier,
                    onValueChange = { identifier = it },
                    placeholder = "ex: carlos_sp ou email@dominio.com",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.testTag("login_identifier_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "SENHA:",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IrcTerminalTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "••••••••",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onLogin(identifier, password) }
                    ),
                    modifier = Modifier.testTag("login_password_input"),
                )

                if (!authState.error.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "*** ERRO: ${authState.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.error,
                    )
                }

                if (!authState.infoMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "*** ${authState.infoMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.onlineSuccess,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                IrcSolidButton(
                    text = if (authState.isLoading) "[ CONECTANDO... ]" else "[ ENTRAR ]",
                    enabled = !authState.isLoading,
                    onClick = { onLogin(identifier, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_submit_button"),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onNavigateToRegister() }
                        .testTag("login_register_link")
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = "[ Criar nova conta ]",
                        style = MaterialTheme.typography.bodyLarge,
                        color = irc.nickSelf,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onNavigateToRecover() }
                        .testTag("login_recover_link")
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = "[ Esqueci minha senha ]",
                        style = MaterialTheme.typography.bodyLarge,
                        color = irc.nickPeer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = irc.border)

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { showServerConfig = !showServerConfig }
                    .testTag("toggle_server_config_button"),
            ) {
                Text(
                    text = if (showServerConfig) "[-] Ocultar Gateway URL" else "[+] Configurar Gateway (Cloudflare / VPS)",
                    style = MaterialTheme.typography.labelLarge,
                    color = irc.textSecondary,
                )
            }

            if (showServerConfig) {
                TuiFieldsetBox(title = "ENDPOINT DO SERVIDOR", borderColor = irc.border) {
                    IrcTerminalTextField(
                        value = serverInput,
                        onValueChange = { serverInput = it },
                        placeholder = "https://seu-worker.workers.dev",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.testTag("login_server_url_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    IrcOutlinedButton(
                        text = "[ SALVAR ENDPOINT ]",
                        onClick = { onUpdateServerUrl(serverInput) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_save_server_button"),
                    )
                }
            }
        }
    }
}
