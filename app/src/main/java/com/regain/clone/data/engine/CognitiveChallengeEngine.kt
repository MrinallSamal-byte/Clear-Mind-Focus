package com.regain.clone.data.engine

import com.regain.clone.data.model.CognitiveChallengeMode
import kotlin.random.Random

data class CognitivePrompt(
    val mode: CognitiveChallengeMode,
    val promptText: String,
    val expectedAnswer: String,
    val hint: String,
)

object CognitiveChallengeEngine {
    private val codeAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val vowPhrases = listOf(
        "My attention is worth guarding",
        "I choose deep work over scrolling",
        "Future me thanks me for stopping",
        "One calm breath before I decide",
    )

    fun generate(mode: CognitiveChallengeMode, rng: Random = Random.Default): CognitivePrompt? {
        return when (mode) {
            CognitiveChallengeMode.OFF -> null
            CognitiveChallengeMode.MATH -> {
                val a = rng.nextInt(11, 29)
                val b = rng.nextInt(4, 13)
                val c = rng.nextInt(12, 48)
                val add = rng.nextBoolean()
                val ans = if (add) a * b + c else a * b - c
                val op = if (add) "+" else "-"
                CognitivePrompt(
                    mode = mode,
                    promptText = "Solve: ($a × $b) $op $c = ?",
                    expectedAnswer = ans.toString(),
                    hint = "Enter the number",
                )
            }
            CognitiveChallengeMode.TYPING -> {
                if (rng.nextBoolean()) {
                    val phrase = vowPhrases[rng.nextInt(vowPhrases.size)]
                    CognitivePrompt(
                        mode = mode,
                        promptText = phrase,
                        expectedAnswer = phrase,
                        hint = "Type the exact phrase above",
                    )
                } else {
                    val token = buildString {
                        repeat(12) { append(codeAlphabet[rng.nextInt(codeAlphabet.length)]) }
                    }.chunked(4).joinToString("-")
                    CognitivePrompt(
                        mode = mode,
                        promptText = token,
                        expectedAnswer = token,
                        hint = "Type the code exactly (incl. dashes)",
                    )
                }
            }
        }
    }

    fun verify(prompt: CognitivePrompt, userInput: String): Boolean {
        return when (prompt.mode) {
            CognitiveChallengeMode.OFF -> true
            CognitiveChallengeMode.MATH -> userInput.trim() == prompt.expectedAnswer.trim()
            CognitiveChallengeMode.TYPING -> userInput.trim().equals(prompt.expectedAnswer.trim(), ignoreCase = false)
        }
    }
}
