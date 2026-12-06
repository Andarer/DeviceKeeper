package com.andarer.devicekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andarer.devicekeeper.ui.theme.DeviceKeeperTheme

/**
 * DeviceKeeper — personal device, repair and parts manager.
 * Author: Andarer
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

private data class AppDestination(
    val title: String,
    val icon: ImageVector
)

private val destinations = listOf(
    AppDestination("Главная", Icons.Filled.Home),
    AppDestination("Устройства", Icons.Filled.Devices),
    AppDestination("Ремонты", Icons.Filled.Build),
    AppDestination("Корзина", Icons.Filled.ShoppingCart),
    AppDestination("О приложении", Icons.Filled.Info)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceKeeperApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher),
                        contentDescription = "DeviceKeeper",
                        modifier = Modifier.padding(start = 8.dp).size(36.dp)
                    )
                },
                title = {
                    Column {
                        Text("DeviceKeeper", fontWeight = FontWeight.Bold)
                        Text(
                            "Техника под контролем",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, destination ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.title
                            )
                        },
                        label = { Text(destination.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> DashboardScreen(Modifier.padding(innerPadding))
            1 -> PlaceholderScreen(
                "Устройства",
                "Здесь появится каталог твоей техники.",
                Icons.Filled.Devices,
                Modifier.padding(innerPadding)
            )
            2 -> PlaceholderScreen(
                "Ремонты",
                "Здесь будут неисправности, диагностика и история работ.",
                Icons.Filled.Build,
                Modifier.padding(innerPadding)
            )
            3 -> PlaceholderScreen(
                "Корзина",
                "Здесь соберём запчасти и покупки у разных продавцов.",
                Icons.Filled.ShoppingCart,
                Modifier.padding(innerPadding)
            )
            4 -> AboutScreen(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Добро пожаловать!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Управляй устройствами, ремонтами и закупками в одном месте.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Устройства", "0", Icons.Filled.Devices, Modifier.weight(1f))
            SummaryCard("Ремонты", "0", Icons.Filled.Build, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Запчасти", "0", Icons.Filled.Inventory2, Modifier.weight(1f))
            SummaryCard("В корзине", "0", Icons.Filled.ShoppingCart, Modifier.weight(1f))
        }
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    "С чего начнём?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text("Добавь первое устройство. Затем укажи его неисправности и необходимые запчасти.")
            }
        }
        Text(
            "DeviceKeeper 0.1.0 · Автор: Andarer",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Text(
            "Раздел будет реализован в следующих версиях.",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun AboutScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "О приложении",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text("DeviceKeeper", style = MaterialTheme.typography.titleLarge)
        Text("Личный менеджер устройств, ремонтов, запчастей и закупок.")
        Spacer(Modifier.height(8.dp))
        Text(
            "Автор и владелец проекта",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("Andarer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Copyright © 2026 Andarer")
        Text(
            "Исходный код и документация: github.com/Andarer/DeviceKeeper",
            style = MaterialTheme.typography.bodySmall
        )
        Text("Версия 0.1.0", style = MaterialTheme.typography.labelMedium)
    }
}
