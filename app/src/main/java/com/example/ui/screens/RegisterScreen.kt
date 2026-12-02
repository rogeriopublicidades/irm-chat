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
import androidx.compose.foundation.layout.width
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
import com.example.ui.components.IrcSolidButton
import com.example.ui.components.IrcTerminalTextField
import com.example.ui.components.TuiFieldsetBox
import com.example.ui.theme.LocalIrcColors
import com.example.ui.viewmodel.AuthUiState

@Composable
fun RegisterScreen(
    authState: AuthUiState,
    onRegister: (nick: String, email: String, password: String, confirm: String) -> Unit,
    onBack: () -> Unit,
) {
    val irc = LocalIrcColors.current
    var nick by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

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
                    .testTag("register_back_button"),
            ) {
                Text(
                    text = "[<] CRIAR NOVA CONTA",
                    style = MaterialTheme.typography.titleMedium,
                    color = irc.onlineSuccess,
                    fontWeight = FontWeight.Bold,
                )
            }

            TuiFieldsetBox(title = "REGISTRO DE USUÁRIO", borderColor = irc.nickSelf) {
                Text(
                    text = "APELIDO / NICK (ex: carlos_sp):",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IrcTerminalTextField(
                    value = nick,
                    onValueChange = { filtered ->
                        nick = filtered.filter { it.isLetterOrDigit() || it == '_' }.take(20)
                    },
                    placeholder = "carlos_sp",
                    prefix = "@",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.testTag("register_nick_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "E-MAIL:",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IrcTerminalTextField(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "voce@exemplo.com",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.testTag("register_email_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "SENHA (mín. 6 caracteres):",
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
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.testTag("register_password_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "CONFIRMAR SENHA:",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IrcTerminalTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    placeholder = "••••••••",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.testTag("register_confirm_input"),
                )

                if (!authState.error.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "*** ERRO: ${authState.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = irc.error,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                IrcSolidButton(
                    text = if (authState.isLoading) "[ REGISTRANDO... ]" else "[ REGISTRAR E GERAR CÓDIGO ]",
                    enabled = !authState.isLoading,
                    onClick = { onRegister(nick, email, password, confirmPassword) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_submit_button"),
                )
            }

            Text(
                text = "*** Após o cadastro, seu Código de Convite único será gerado automaticamente.",
                style = MaterialTheme.typography.bodySmall,
                color = irc.textSecondary,
            )
        }
    }
}
