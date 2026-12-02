package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIrcColors
import com.example.ui.viewmodel.AuthDestination
import com.example.ui.viewmodel.BootState

@Composable
fun BootSplashScreen(
    bootState: BootState,
    onNavigateToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
) {
    val irc = LocalIrcColors.current

    LaunchedEffect(bootState.destination) {
        when (bootState.destination) {
            AuthDestination.Login -> onNavigateToLogin()
            AuthDestination.Home -> onNavigateToHome()
            AuthDestination.Pending -> Unit
        }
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
            Text(
                text = "IRM-CHAT v1.0 // MENSAGEIRO PRIVADO",
                style = MaterialTheme.typography.titleMedium,
                color = irc.nickSelf,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            bootState.logs.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.contains("OK") || line.contains("Autenticado")) {
                        irc.onlineSuccess
                    } else if (line.contains("Erro")) {
                        irc.error
                    } else {
                        irc.systemMessage
                    },
                )
            }
            Text(
                text = "_",
                style = MaterialTheme.typography.bodyLarge,
                color = irc.nickSelf,
            )
        }
    }
}
