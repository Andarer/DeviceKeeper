package com.andarer.devicekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andarer.devicekeeper.ui.theme.DeviceKeeperTheme

/**
 * DeviceKeeper — personal device, repair and parts manager.
 * Author: Andarer (Артур Гиренко)
 * Copyright (c) 2026 Andarer.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DeviceKeeperTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DeviceKeeperApp()
                }
            }
        }
    }
}

private data class AppDestination(val title: String, val symbol: String)

private val destinations = listOf(
    AppDestination("Главная", "⌂"),
    AppDestination("Устройства", "▣"),
    AppDestination("Ремонты", "🔧"),
    AppDestination("Корзина", "🛒"),
    AppDestination("О приложении", "ⓘ")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceKeeperApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("DeviceKeeper", fontWeight = FontWeight.Bold)
                    Text("Техника под контролем", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            })
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, destination ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(destination.symbol) },
                        label = { Text(destination.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> DashboardScreen(Modifier.padding(innerPadding))
            1 -> PlaceholderScreen("Устройства", "Здесь появится каталог твоей техники.")
            2 -> PlaceholderScreen("Ремонты", "Здесь будут неисправности, диагностика и история работ.")
            3 -> PlaceholderScreen("Корзина", "Здесь соберём запчасти и покупки у разных продавцов.")
            4 -> AboutScreen()
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Добро пожаловать!", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text("Управляй устройствами, ремонтами и закупками в одном месте.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Устройства", "0", Modifier.weight(1f))
            SummaryCard("Ремонты", "0", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Запчасти", "0", Modifier.weight(1f))
            SummaryCard("В корзине", "0", Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )) {
            Column(Modifier.padding(18.dp)) {
                Text("С чего начнём?", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Добавь первое устройство. Затем укажи его неисправности и необходимые запчасти.")
            }
        }
        Text("DeviceKeeper 0.1.0 · Автор: Andarer",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Text("Раздел будет реализован в следующих версиях.",
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AboutScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("О приложении", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text("DeviceKeeper", style = MaterialTheme.typography.titleLarge)
        Text("Личный менеджер устройств, ремонтов, запчастей и закупок.")
        Spacer(Modifier.height(8.dp))
        Text("Автор и владелец проекта", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Andarer", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Text("Артур Гиренко")
        Text("Copyright © 2026 Andarer")
        Text("Исходный код и документация: github.com/Andarer/DeviceKeeper",
            style = MaterialTheme.typography.bodySmall)
        Text("Версия 0.1.0", style = MaterialTheme.typography.labelMedium)
    }
}
