package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ZhurekApp
import com.example.ui.ZhurekViewModel
import com.example.ui.ZhurekViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ZhurekApplication
        setContent {
            val viewModel: ZhurekViewModel = viewModel(
                factory = ZhurekViewModelFactory(app.repository, app.voiceController)
            )
            ZhurekApp(viewModel = viewModel)
        }
    }
}
