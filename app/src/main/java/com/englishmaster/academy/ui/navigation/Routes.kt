package com.englishmaster.academy.ui.navigation

import android.net.Uri
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.PhraseKind

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LEARN = "learn"
    const val SKILLS = "skills"
    const val PRACTICE = "practice"
    const val MORE = "more"
    const val SEARCH = "search"
    const val FOCUS = "focus"
    const val PICTURES = "pictures"
    fun pictureCategory(category: String) = "pictures/${Uri.encode(category)}"
    fun pictureQuiz(category: String = "mixed") = "picture_quiz?category=${Uri.encode(category)}"

    fun level(code: String) = "level/$code"
    fun lesson(id: String) = "lesson/${Uri.encode(id)}"
    fun track(track: ContentTrack) = "track/${track.name}"
    const val DICTIONARY = "dictionary"
    fun word(id: Long) = "word/$id"
    const val GRAMMAR = "grammar"
    fun grammarTopic(id: String) = "grammar/${Uri.encode(id)}"
    const val READING = "reading"
    fun readingPassage(id: String) = "reading/${Uri.encode(id)}"
    const val LISTENING = "listening"
    fun listeningTrack(id: String) = "listening/${Uri.encode(id)}"
    const val SPEAKING = "speaking"
    fun speakingScenario(id: String) = "speaking/${Uri.encode(id)}"
    const val PRONUNCIATION = "pronunciation"
    fun phrases(kind: PhraseKind = PhraseKind.PHRASAL_VERB) = "phrases?kind=${kind.name}"
    fun writing(taskId: String? = null) = if (taskId == null) "writing" else "writing?taskId=${Uri.encode(taskId)}"
    fun writingEntry(id: Long) = "writing_entry/$id"
    const val TRANSLATOR = "translator"
    const val TUTOR = "tutor"
    fun flashcards(deckId: String? = null) = if (deckId == null) "flashcards" else "flashcards?deckId=${Uri.encode(deckId)}"
    const val DECKS = "decks"
    const val GAMES = "games"
    fun game(type: GameType) = "game/${type.name}"
    const val EXAMS = "exams"
    fun exam(id: String) = "exam/${Uri.encode(id)}"
    fun placement(fromSettings: Boolean = false) = "placement?fromSettings=$fromSettings"
    fun quiz(mode: String = "custom", topic: String? = null) =
        "quiz?mode=$mode" + (topic?.let { "&topic=${Uri.encode(it)}" } ?: "")
    fun notebook(tab: String = "notes") = "notebook?tab=$tab"
    fun note(id: Long) = "note/$id"
    const val STATS = "stats"
    const val ACHIEVEMENTS = "achievements"
    const val SETTINGS = "settings"
    const val PROFILES = "profiles"
    const val BACKUP = "backup"
    const val ABOUT = "about"
}
