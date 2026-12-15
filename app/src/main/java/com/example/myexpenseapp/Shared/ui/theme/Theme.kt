package com.example.myexpenseapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.example.myexpenseapp.R
import com.example.myexpenseapp.ui.components.LocalMooOnAtlas
import com.example.myexpenseapp.ui.components.LocalMooOnDialogAtlas
import com.example.myexpenseapp.ui.components.LocalMooOnBackdrop
import com.example.myexpenseapp.ui.components.LocalMooOnWalletAtlas
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle

// Moo On: a friendly pocket ledger, cream paper, rounded ink and a wallet mascot.
// Craft workflow informed by unslop by Damir Sokolovsky (@heydamir), CC BY 4.0.
// https://github.com/heydamir/unslop
// The themed artwork, waves and metallic finishes follow the user's supplied references.
internal val LightColorScheme=mooOnPalette(AppearanceStyle.CREAM).scheme()
internal val DarkColorScheme=mooOnPalette(AppearanceStyle.COCOA).scheme()

/** Apply the selected app theme and colours. */
@Composable
fun MyExpenseAppTheme(
    darkTheme: Boolean=isSystemInDarkTheme(),
    dynamicColor: Boolean=false,
    appearance: AppearanceStyle?=null,
    content: @Composable ()->Unit
) {
    val palette=mooOnPalette(appearance ?: AppSettings.appearanceStyle(darkTheme))
    val atlas=LocalMooOnAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_mascots)
    val walletAtlas=LocalMooOnWalletAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_wallet_mascots_v2)
    val backdrop=LocalMooOnBackdrop.current ?: ImageBitmap.imageResource(R.drawable.moo_on_ambient_background)
    val dialogAtlas=LocalMooOnDialogAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_dialog_mascots)
    LedgerSystemBars(palette.style.dark)
    CompositionLocalProvider(LocalMooOnPalette provides palette,LocalMooOnAtlas provides atlas,
        LocalMooOnWalletAtlas provides walletAtlas,LocalMooOnBackdrop provides backdrop,
        LocalMooOnDialogAtlas provides dialogAtlas) {
        MaterialTheme(colorScheme=palette.scheme(),typography=Typography,shapes=Shapes) {
            // MaterialTheme does not set the default foreground for bare/transparent page roots.
            CompositionLocalProvider(LocalContentColor provides palette.ink,content=content)
        }
    }
}
