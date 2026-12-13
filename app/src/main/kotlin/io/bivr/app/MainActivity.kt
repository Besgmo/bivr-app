package io.bivr.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import io.bivr.app.cards.ContentPrefetcher
import io.bivr.core.ui.tokens.BivrTheme
import javax.inject.Inject

// AppCompatActivity (vs ComponentActivity) so AndroidX per-app locales
// (AppCompatDelegate.setApplicationLocales) apply on every API level. The
// Material3 theme already descends from Theme.AppCompat, so this is safe.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var contentPrefetcher: ContentPrefetcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Download content in the background as early as possible — covers cold
        // start and the activity recreate after an interface-language change — so
        // the catalogue is ready before the user reaches a game.
        contentPrefetcher.prefetch()
        enableEdgeToEdge()
        setContent {
            BivrTheme {
                MainScreen()
            }
        }
    }
}
