package com.paarth.zeitreise.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.paarth.zeitreise.ai.GeminiKeySource
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.GlassButton
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.guide_key_built_in
import zeitreise.shared.generated.resources.guide_key_get
import zeitreise.shared.generated.resources.guide_key_heading
import zeitreise.shared.generated.resources.guide_key_hint
import zeitreise.shared.generated.resources.guide_key_none
import zeitreise.shared.generated.resources.guide_key_privacy
import zeitreise.shared.generated.resources.guide_key_remove
import zeitreise.shared.generated.resources.guide_key_save
import zeitreise.shared.generated.resources.guide_key_typed

/** Where to get a free Gemini key. */
private const val GET_KEY_URL = "https://aistudio.google.com/apikey"

/**
 * What the user can do with their Gemini key.
 *
 * @property save uses the typed key from now on.
 * @property remove forgets the typed key.
 */
internal data class GuideKeyActions(val save: (String) -> Unit = {}, val remove: () -> Unit = {})

/** The actions of [this] view model. */
internal fun GuideKeyViewModel.actions(): GuideKeyActions = GuideKeyActions(save = ::save, remove = ::remove)

/**
 * Which Gemini key the AI guide uses, and a field to paste one, so anyone can try the guide
 * without rebuilding the app, even on the website.
 *
 * @param source which key is in use.
 * @param actions what the field and buttons do.
 * @param modifier applied to the root element.
 */
@Composable
internal fun GuideKeySection(source: GeminiKeySource, actions: GuideKeyActions, modifier: Modifier = Modifier) {
    // Kept here, so each keystroke lands at once, and cleared once the key is saved.
    var typed by rememberSaveable { mutableStateOf("") }
    val save = {
        actions.save(typed)
        typed = ""
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
        modifier = modifier.insetBox(MaterialTheme.colorScheme.onSurface),
    ) {
        Text(
            text = stringResource(Res.string.guide_key_heading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        SecondaryText(
            when (source) {
                GeminiKeySource.None -> stringResource(Res.string.guide_key_none)
                GeminiKeySource.BuiltIn -> stringResource(Res.string.guide_key_built_in)
                is GeminiKeySource.Typed -> stringResource(Res.string.guide_key_typed, source.ending)
            },
        )
        CapsuleField(
            value = typed,
            onValueChange = { typed = it },
            hint = Res.string.guide_key_hint,
            keyboardType = KeyboardType.Password,
            onDone = save,
        )
        if (typed.isNotBlank()) WideButton(label = Res.string.guide_key_save, busy = false, onClick = save)
        if (source is GeminiKeySource.Typed) {
            GlassButton(onClick = actions.remove, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.guide_key_remove), style = MaterialTheme.typography.titleSmall)
            }
        }
        GetKeyLink()
        SecondaryText(stringResource(Res.string.guide_key_privacy))
    }
}

/** Opens Google AI Studio, where a free key takes a minute to create. */
@Composable
private fun GetKeyLink() {
    val uriHandler = LocalUriHandler.current
    Text(
        text = stringResource(Res.string.guide_key_get),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(role = Role.Button) { uriHandler.openUri(GET_KEY_URL) },
    )
}

@Preview
@Composable
private fun GuideKeySectionPreview() {
    ZeitreiseTheme {
        GuideKeySection(source = GeminiKeySource.Typed(ending = "x9Qz"), actions = GuideKeyActions())
    }
}
