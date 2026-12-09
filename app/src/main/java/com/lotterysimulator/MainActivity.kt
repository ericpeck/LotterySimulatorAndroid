package com.lotterysimulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.lotterysimulator.ui.SimulatorApp
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.LotterySimulatorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LotterySimulatorTheme {
                Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Background) { innerPadding ->
                    SimulatorApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
