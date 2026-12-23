package bg.dnevnitapet.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest

/** The app's short messages ("Тапетът е сменен"), shown over whichever screen is open. */
val LocalMessages = staticCompositionLocalOf<SnackbarHostState> { error("no messages here") }

/** Shows what the app has to say; a newer message takes the place of the older one at once. */
@Composable
fun CollectMessages(vm: MainViewModel, messages: SnackbarHostState) {
    LaunchedEffect(messages) {
        vm.messages.collectLatest { m ->
            val r = messages.showSnackbar(
                m.text,
                actionLabel = m.actionLabel,
                withDismissAction = true,
                // "Отмени" stays 10 s (by default a message with a button would stay until it is tapped).
                duration = if (m.actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
            )
            if (r == SnackbarResult.ActionPerformed) m.action?.invoke()
        }
    }
}

@Composable
fun MessageHost(modifier: Modifier = Modifier) {
    SnackbarHost(LocalMessages.current, modifier) { Snackbar(it, shape = RoundedCornerShape(20.dp)) }
}
