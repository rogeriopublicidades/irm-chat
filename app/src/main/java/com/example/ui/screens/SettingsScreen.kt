package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.IrcFontScale
import com.example.data.local.IrcThemeOption
import com.example.data.local.IrcUiSettings
import com.example.data.local.RetroSoundPreset
import com.example.ui.components.IrcOutlinedButton
import com.example.ui.components.IrcSolidButton
import com.example.ui.components.IrcTerminalTextField
import com.example.ui.components.TuiFieldsetBox
import com.example.ui.theme.LocalIrcColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiSettings: IrcUiSettings,
    serverUrl: String,
    feedbackMessage: String?,
    onSelectTheme: (IrcThemeOption) -> Unit,
    onSelectFontScale: (IrcFontScale) -> Unit,
    onToggleShowSeconds: (Boolean) -> Unit,
    onToggleSoundEnabled: (Boolean) -> Unit,
    onSelectSoundPreset: (RetroSoundPreset) -> Unit,
    onPreviewSoundPreset: (RetroSoundPreset) -> Unit,
    onUpdateServerUrl: (String) -> Unit,
    onExportAllBackup: suspend (String) -> Result<String>,
    onImportAllBackup: (encryptedJson: String, password: String) -> Unit,
    onNotifyFeedback: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val irc = LocalIrcColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var serverInput by remember(serverUrl) { mutableStateOf(serverUrl) }
    var dialogMode by remember { mutableStateOf<String?>(null) } // "export" | "import"
    var backupPassword by remember { mutableStateOf("") }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val jsonContent = pendingExportJson
        pendingExportJson = null
        if (uri != null && jsonContent != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotifyFeedback("*** Backup completo exportado com sucesso.")
            }.onFailure {
                onNotifyFeedback("*** Erro ao salvar backup: ${it.localizedMessage}")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                pendingImportJson = content
                dialogMode = "import"
            } else {
                onNotifyFeedback("*** Arquivo de backup vazio ou ilegível.")
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(irc.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = "> CONFIGURAÇÕES DO TERMINAL",
            style = MaterialTheme.typography.titleMedium,
            color = irc.nickSelf,
            fontWeight = FontWeight.Bold,
        )

        if (!feedbackMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(irc.surface)
                    .border(1.dp, irc.systemMessage, RoundedCornerShape(2.dp))
                    .padding(10.dp),
            ) {
                Text(
                    text = feedbackMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = irc.systemMessage,
                )
            }
        }

        // Theme Selector
        TuiFieldsetBox(title = "TEMA VISUAL", borderColor = irc.border) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IrcThemeOption.entries.forEach { option ->
                    val selected = option == uiSettings.theme
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .background(
                                if (selected) irc.activeTabBg else irc.surface,
                                RoundedCornerShape(2.dp),
                            )
                            .border(
                                1.dp,
                                if (selected) irc.activeTabBg else irc.border,
                                RoundedCornerShape(2.dp),
                            )
                            .clickable { onSelectTheme(option) }
                            .testTag("theme_option_${option.name}")
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = if (selected) "[●] ${option.displayName}" else "[○] ${option.displayName}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) irc.activeTabText else irc.textPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        // Typography & Timestamp
        TuiFieldsetBox(title = "TIPOGRAFIA E LOG", borderColor = irc.border) {
            Text(
                text = "TAMANHO DA FONTE MONOESPAÇADA:",
                style = MaterialTheme.typography.labelMedium,
                color = irc.textSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IrcFontScale.entries.forEach { scale ->
                    val selected = scale == uiSettings.fontScale
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .background(
                                if (selected) irc.activeTabBg else irc.surface,
                                RoundedCornerShape(2.dp),
                            )
                            .border(
                                1.dp,
                                if (selected) irc.activeTabBg else irc.border,
                                RoundedCornerShape(2.dp),
                            )
                            .clickable { onSelectFontScale(scale) }
                            .testTag("font_scale_${scale.name}")
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = scale.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) irc.activeTabText else irc.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Exibir segundos [HH:MM:SS]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = irc.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = uiSettings.showSeconds,
                    onCheckedChange = onToggleShowSeconds,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = irc.badgeText,
                        checkedTrackColor = irc.onlineSuccess,
                        uncheckedThumbColor = irc.textSecondary,
                        uncheckedTrackColor = irc.surface,
                    ),
                    modifier = Modifier.testTag("toggle_seconds_switch"),
                )
            }
        }

        // Retro Sound Alerts
        TuiFieldsetBox(title = "ALERTAS SONOROS RETRÔ", borderColor = irc.border) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Emitir sons ao receber/enviar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = irc.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = uiSettings.soundEnabled,
                    onCheckedChange = onToggleSoundEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = irc.badgeText,
                        checkedTrackColor = irc.onlineSuccess,
                        uncheckedThumbColor = irc.textSecondary,
                        uncheckedTrackColor = irc.surface,
                    ),
                    modifier = Modifier.testTag("toggle_sound_switch"),
                )
            }

            if (uiSettings.soundEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "TIMBRE DO ALERTA:",
                    style = MaterialTheme.typography.labelMedium,
                    color = irc.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetroSoundPreset.entries.forEach { preset ->
                        val selected = preset == uiSettings.soundPreset
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .background(
                                    if (selected) irc.activeTabBg else irc.surface,
                                    RoundedCornerShape(2.dp),
                                )
                                .border(
                                    1.dp,
                                    if (selected) irc.activeTabBg else irc.border,
                                    RoundedCornerShape(2.dp),
                                )
                                .clickable { onSelectSoundPreset(preset) }
                                .testTag("sound_preset_${preset.name}")
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (selected) "[●] ${preset.displayName}" else "[○] ${preset.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) irc.activeTabText else irc.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "[▶]",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) irc.activeTabText else irc.nickSelf,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onPreviewSoundPreset(preset) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("preview_sound_${preset.name}"),
                            )
                        }
                    }
                }
            }
        }

        // Encrypted Backup
        TuiFieldsetBox(title = "BACKUP LOCAL CRIPTOGRAFADO", borderColor = irc.border) {
            Text(
                text = "Exporte ou restaure seu histórico em JSON protegido por senha (AES-256-GCM).",
                style = MaterialTheme.typography.bodySmall,
                color = irc.textSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IrcOutlinedButton(
                    text = "[ EXPORTAR ]",
                    onClick = { dialogMode = "export" },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_export_backup_button"),
                )
                IrcOutlinedButton(
                    text = "[ IMPORTAR ]",
                    borderColor = irc.onlineSuccess,
                    textColor = irc.onlineSuccess,
                    onClick = { importFileLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_import_backup_button"),
                )
            }
        }

        // Server Portability Config
        TuiFieldsetBox(title = "GATEWAY SERVIDOR (CLOUDFLARE / VPS)", borderColor = irc.border) {
            IrcTerminalTextField(
                value = serverInput,
                onValueChange = { serverInput = it },
                placeholder = "https://irm-chat-edge.irm-chat.workers.dev",
                modifier = Modifier.testTag("settings_server_url_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            IrcOutlinedButton(
                text = "[ ATUALIZAR URL DO SERVIDOR ]",
                onClick = { onUpdateServerUrl(serverInput) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_save_server_button"),
            )
        }

        IrcSolidButton(
            text = "[ SAIR / DESCONECTAR ]",
            containerColor = irc.error,
            contentColor = irc.badgeText,
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_logout_button"),
        )
    }

    if (dialogMode != null) {
        val isExport = dialogMode == "export"
        AlertDialog(
            onDismissRequest = {
                dialogMode = null
                backupPassword = ""
            },
            containerColor = irc.surface,
            titleContentColor = irc.textPrimary,
            textContentColor = irc.textPrimary,
            shape = RoundedCornerShape(2.dp),
            title = {
                Text(
                    text = if (isExport) "SENHA DO BACKUP" else "DESCRIPTOGRAFAR BACKUP",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isExport) {
                            "Digite a senha que protegerá o arquivo JSON:"
                        } else {
                            "Digite a senha usada na exportação do arquivo:"
                        },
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
                    text = if (isExport) "[ CONTINUAR ]" else "[ RESTAURAR ]",
                    onClick = {
                        val pwd = backupPassword
                        dialogMode = null
                        backupPassword = ""
                        if (isExport) {
                            scope.launch {
                                onExportAllBackup(pwd)
                                    .onSuccess { encrypted ->
                                        pendingExportJson = encrypted
                                        exportFileLauncher.launch("irm_chat_backup.irmbak.json")
                                    }
                                    .onFailure { err ->
                                        onNotifyFeedback("*** Erro: ${err.message}")
                                    }
                            }
                        } else {
                            val rawJson = pendingImportJson
                            pendingImportJson = null
                            if (rawJson != null) {
                                onImportAllBackup(rawJson, pwd)
                            }
                        }
                    },
                )
            },
            dismissButton = {
                IrcOutlinedButton(
                    text = "[ CANCELAR ]",
                    onClick = {
                        dialogMode = null
                        backupPassword = ""
                    },
                )
            },
        )
    }
}
