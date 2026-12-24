package bg.dnevnitapet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import java.time.LocalTime

/** The name the app calls the user by. Pure logic, unit-tested. */
object PersonName {
    const val MAX = 20

    /** While typing: letters (any alphabet), spaces, hyphens and apostrophes; not longer than [MAX]. */
    fun typing(raw: String): String =
        raw.filter { it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '’' || Character.getType(it) == Character.NON_SPACING_MARK.toInt() }.take(MAX)

    /** What is kept: without extra spaces, each part with a capital ("анна-мария" → "Анна-Мария"). */
    fun clean(raw: String): String {
        val name = typing(raw).trim { !it.isLetter() }.replace(Regex(" +"), " ")
        return buildString {
            name.forEachIndexed { i, c -> append(if (i == 0 || name[i - 1] == ' ' || name[i - 1] == '-') c.titlecaseChar() else c) }
        }
    }
}

/**
 * "Как се казваш?" – asked once: at the first start after the language, and of everyone who already
 * uses the app at the first start of the version that brought it. The logo of the start lands here.
 */
@Composable
fun NameScreen(logoVisible: Boolean, onLogoPlaced: (Rect) -> Unit, onDone: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(
        Modifier.fillMaxSize()
            // Touches must not reach the screen below.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        LogoHaze()
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            // With the keyboard open the space goes to the question.
            AnimatedVisibility(!typing) {
                Image(
                    painterResource(R.mipmap.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(112.dp)
                        .onGloballyPositioned { onLogoPlaced(it.boundsInRoot()) }
                        .graphicsLayer { alpha = if (logoVisible) 1f else 0f }
                        .clip(CircleShape),
                )
            }
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 12.dp,
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            ) {
                Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Как се казваш?"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        tr("Само първото име, за да те поздравявам."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
                    )
                    NameForm(text, { text = it }, onDone = { onDone(text) })
                    Button(
                        onClick = { onDone(text) },
                        enabled = PersonName.clean(text).isNotEmpty(),
                        modifier = Modifier.padding(top = 18.dp).fillMaxWidth().height(52.dp),
                    ) { Text(tr("Готово"), style = MaterialTheme.typography.titleSmall) }
                    TextButton(onClick = { onDone("") }, modifier = Modifier.padding(top = 2.dp)) { Text(tr("Пропусни")) }
                }
            }
        }
    }
}

/** The field, and under it how the greeting will sound with this very name. */
@Composable
internal fun ColumnScope.NameForm(text: String, onText: (String) -> Unit, onDone: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val name = PersonName.clean(text)
    OutlinedTextField(
        value = text,
        onValueChange = { onText(PersonName.typing(it)) },
        placeholder = {
            Text(tr("Твоето име"), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
        singleLine = true,
        shape = RoundedCornerShape(22.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.outline,
            focusedPlaceholderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            keyboard?.hide()
            if (name.isNotEmpty()) onDone()
        }),
        modifier = Modifier.fillMaxWidth(),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Така ще те поздравявам:"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Greeting.named(Greeting.phrase(LocalTime.now().hour), name) + "!",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
    Text(
        tr("Напиши го така, както искаш да те наричам.\nОстава само в твоя телефон."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally),
    )
}
