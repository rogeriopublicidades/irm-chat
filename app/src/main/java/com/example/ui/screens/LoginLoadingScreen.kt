package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIrcColors
import kotlinx.coroutines.delay

private val BRAILLE_SPINNER_FRAMES = listOf(
    "⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏",
)

private enum class LogTone {
    SYSTEM,
    SUCCESS,
    ACCENT,
    WELCOME,
}

private data class LoginLogLine(
    val text: String,
    val tone: LogTone,
)

@Composable
fun LoginLoadingScreen(
    nick: String,
    onFinished: () -> Unit,
) {
    val irc = LocalIrcColors.current
    val cleanNick = nick.trim().ifBlank { "usuario" }

    val allSteps = remember(cleanNick) {
        listOf(
            LoginLogLine("> buscando usuário", LogTone.SYSTEM),
            LoginLogLine("> reconhecendo nome", LogTone.SYSTEM),
            LoginLogLine("> nome: correto", LogTone.SUCCESS),
            LoginLogLine("> reconhecendo senha", LogTone.SYSTEM),
            LoginLogLine("> senha: correta", LogTone.SUCCESS),
            LoginLogLine("> usuário reconhecido", LogTone.SUCCESS),
            LoginLogLine("> testando conexão de usuário", LogTone.SYSTEM),
            LoginLogLine("> acesso concedido", LogTone.ACCENT),
            LoginLogLine("> Bem-vindo ao IRM-Chat @$cleanNick", LogTone.WELCOME),
        )
    }

    var visibleCount by remember { mutableIntStateOf(1) }
    var spinnerIndex by remember { mutableIntStateOf(0) }
    var isCompleted by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        // Aguarda conclusão da animação pós-login
    }

    LaunchedEffect(Unit) {
        while (!isCompleted) {
            delay(80L)
            spinnerIndex = (spinnerIndex + 1) % BRAILLE_SPINNER_FRAMES.size
        }
    }

    LaunchedEffect(allSteps) {
        for (count in 1..allSteps.size) {
            visibleCount = count
            val stepDelay = when (count) {
                allSteps.size -> 750L
                allSteps.size - 1 -> 340L
                else -> 250L
            }
            delay(stepDelay)
        }
        isCompleted = true
        delay(220L)
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(irc.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .background(irc.surface)
                .border(1.dp, irc.nickSelf)
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "IRM-CHAT v1.0 // SESSÃO DO USUÁRIO",
                    style = MaterialTheme.typography.titleMedium,
                    color = irc.nickSelf,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCompleted) "[✓]" else "[${BRAILLE_SPINNER_FRAMES[spinnerIndex]}]",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCompleted) irc.onlineSuccess else irc.nickSelf,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val visibleLines = allSteps.take(visibleCount)
            visibleLines.forEachIndexed { index, entry ->
                val isLastActive = index == visibleLines.lastIndex && !isCompleted
                val spinnerSuffix = if (isLastActive) "  ${BRAILLE_SPINNER_FRAMES[spinnerIndex]}" else ""

                if (entry.tone == LogTone.WELCOME) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = irc.onlineSuccess, fontWeight = FontWeight.Bold)) {
                                append("> Bem-vindo ao ")
                            }
                            withStyle(SpanStyle(color = irc.nickSelf, fontWeight = FontWeight.Bold)) {
                                append("IRM-Chat ")
                            }
                            withStyle(SpanStyle(color = irc.nickPeer, fontWeight = FontWeight.Bold)) {
                                append("@$cleanNick")
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    val lineColor: Color = when (entry.tone) {
                        LogTone.SYSTEM -> irc.systemMessage
                        LogTone.SUCCESS -> irc.onlineSuccess
                        LogTone.ACCENT -> irc.onlineSuccess
                        LogTone.WELCOME -> irc.nickSelf
                    }
                    Text(
                        text = "${entry.text}$spinnerSuffix",
                        style = MaterialTheme.typography.bodyMedium,
                        color = lineColor,
                        fontWeight = if (entry.tone == LogTone.ACCENT) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }

            Text(
                text = "_",
                style = MaterialTheme.typography.bodyLarge,
                color = irc.nickSelf,
            )
        }
    }
}
