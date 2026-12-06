package com.nannan.plans

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nannan.plans.ui.MyPlansApp
import com.nannan.plans.ui.theme.MyPlansTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyPlansTheme {
                MyPlansApp()
            }
        }
    }
}
