package com.paarth.zeitreise.data

/** Settings key for the best score. */
internal const val BEST_SCORE_KEY = "quiz_best_score"

/** Remembers the best quiz score. */
internal interface QuizStore {
    /** The best score so far, or 0 if no round was played. */
    suspend fun bestScore(): Int

    /** Saves [score] as the new best, unless the saved one is better. */
    suspend fun saveBestScore(score: Int)
}

/** Saves the best score in the [progress] on this device. */
internal class SettingsQuizStore(private val progress: ProgressStore) : QuizStore {

    override suspend fun bestScore(): Int = progress.use { getInt(BEST_SCORE_KEY, defaultValue = 0) }

    override suspend fun saveBestScore(score: Int): Unit = progress.use {
        // A sync may have brought a better score from another device since the round ended.
        if (score > getInt(BEST_SCORE_KEY, defaultValue = 0)) {
            putInt(BEST_SCORE_KEY, score)
            hasUnsyncedChanges = true
        }
    }
}
