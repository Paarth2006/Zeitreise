package com.paarth.zeitreise.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paarth.zeitreise.ai.GeminiKeySource
import com.paarth.zeitreise.ai.GeminiKeyStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Lets the user paste their own Gemini key, so the AI guide works without rebuilding the app. */
internal class GuideKeyViewModel(private val keys: GeminiKeyStore) : ViewModel() {

    /** Which key the guide uses now. */
    val source: StateFlow<GeminiKeySource> = keys.source
        .map(keys::sourceOf)
        .stateIn(viewModelScope, SharingStarted.Eagerly, keys.sourceOf(keys.source.value))

    /** Uses [key] from the next story on. A blank key is ignored. */
    fun save(key: String) {
        if (key.isNotBlank()) keys.save(key)
    }

    /** Forgets the typed key. */
    fun remove() = keys.remove()
}
