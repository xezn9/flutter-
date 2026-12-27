package com.example.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GlasmioTheme {
                var tab by remember { mutableStateOf("home") }
                var count by remember { mutableIntStateOf(0) }
                var menu by remember { mutableStateOf(false) }
                val compact = remember { mutableFloatStateOf(0f) }
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) },
                    overlayContent = {
                        GlasmioButton({ count++ }, Modifier.align(Alignment.Center)) { Text("اضغط ($count)") }
                        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)) {
                            GlasmioMenu(
                                expanded = menu,
                                onExpandedChange = { menu = it },
                                itemCount = 2,
                                anchor = { open -> GlasmioButton(open) { Text("•••") } },
                            ) { backdrop, close ->
                                GlasmioMenuItem("تعديل", close, systemName = "square.and.pencil", backdrop = backdrop)
                                GlasmioMenuItem("حذف", close, destructive = true, systemName = "trash", backdrop = backdrop)
                            }
                        }
                        GlasmioNavigationBar(
                            items = listOf(
                                GlasmioTabItem("home", "الرئيسية", SfSymbol.House),
                                GlasmioTabItem("music", "الموسيقى", SfSymbol.MusicHouse),
                            ),
                            selectedKey = tab,
                            onSelected = { tab = it },
                            onExpand = {},
                            compactProgress = compact,
                            compactSize = 48.dp,
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                .padding(start = 21.dp, end = 21.dp, bottom = 24.dp).fillMaxWidth(),
                        )
                    },
                )
            }
        }
    }
}
