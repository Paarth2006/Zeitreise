package com.paarth.zeitreise.ui.globe

import com.paarth.zeitreise.domain.GuideAnswer
import com.paarth.zeitreise.domain.SourcedFact

/** What the sheet shows below the place's name. */
internal sealed interface StoryState {
    /** Nothing is selected. */
    data object Idle : StoryState

    /** The story is loading. */
    data object Loading : StoryState

    /**
     * The guide has something to say.
     *
     * @property answer the guide's answer.
     * @property factIndex index of the fact being shown.
     * @property stillAsking whether this is a quick story shown while the AI guide is still writing
     *  its own.
     */
    data class Ready(val answer: GuideAnswer, val factIndex: Int = 0, val stillAsking: Boolean = false) :
        StoryState {
        init {
            require(factIndex in answer.facts.indices) { "No fact $factIndex among ${answer.facts.size}" }
        }

        /** The fact being shown. */
        val fact: SourcedFact get() = answer.facts[factIndex]
    }

    /** There is no Wikipedia article for the place. */
    data object NoArticle : StoryState

    /** Wikipedia couldn't be reached. */
    data object Failed : StoryState
}
