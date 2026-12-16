package pl.adrianboron.licznikkalorii

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import pl.adrianboron.licznikkalorii.ui.LicznikKaloriiApp
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LicznikKaloriiTheme {
                LicznikKaloriiApp()
            }
        }
    }
}
