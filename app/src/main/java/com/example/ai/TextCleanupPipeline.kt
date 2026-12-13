package com.example.ai

import com.example.model.DictationMode
import com.example.model.DictionaryTerm
import com.example.model.Snippet
import com.example.model.SpeechEngine
import com.example.model.UserConfig

data class ProcessedDictation(
    val outputText: String,
    val shouldPressEnter: Boolean,
    val isCommandMode: Boolean,
    val replacedSelection: Boolean,
    val wordCount: Long,
    val rawWordCount: Long,
)

class TextCleanupPipeline(
    private val geminiAiService: GeminiAiService,
    private val groqApiService: GroqApiService,
) {

    fun countWords(text: String): Long =
        WORD_REGEX.findAll(text.trim()).count().toLong()

    fun isCommandMode(raw: String, wakeName: String): Boolean =
        buildWakeRegex(wakeName).containsMatchIn(raw)

    suspend fun process(
        rawTranscript: String,
        config: UserConfig,
        groqApiKey: String,
        dictionary: List<DictionaryTerm>,
        snippets: List<Snippet>,
        selectedTextProvider: suspend () -> String,
        onStatusStage: (isCommand: Boolean) -> Unit,
    ): ProcessedDictation {
        val raw = rawTranscript.trim()
        val rawWords = countWords(raw)
        val wakeRegex = buildWakeRegex(config.wakeName)
        val engine = config.resolvedEngine()
        val mode = config.resolvedMode()

        if (wakeRegex.containsMatchIn(raw)) {
            onStatusStage(true)
            val instruction = raw.replace(wakeRegex, "").trim()
            val selectedText = selectedTextProvider().trim()
            val prompt = if (selectedText.isNotEmpty()) {
                "You are a writing assistant inside a dictation app. Apply this spoken instruction to the selected text and return ONLY the rewritten text, nothing else.\n" +
                    "Instruction: $instruction\nSelected text:\n\"\"\"$selectedText\"\"\""
            } else {
                "You are a writing assistant inside a dictation app. Do what this spoken instruction asks and return ONLY the text to insert at the cursor, nothing else (no preamble, no quotes).\n" +
                    "Instruction: $instruction"
            }

            val rewritten = runAiPrompt(
                prompt = prompt,
                bigModel = true,
                engine = engine,
                groqApiKey = groqApiKey,
            )
            val finalOut = rewritten.trim()
            return ProcessedDictation(
                outputText = finalOut,
                shouldPressEnter = false,
                isCommandMode = true,
                replacedSelection = selectedText.isNotEmpty(),
                wordCount = countWords(finalOut),
                rawWordCount = rawWords,
            )
        }

        val (cmdText, shouldPressEnter) = extractVoiceCommands(raw)
        var text = applyDictionary(cmdText, dictionary)
        text = applySnippets(text, snippets)

        var trailingNewlines = ""
        text = TRAILING_TOKEN_REGEX.replace(text) { match ->
            trailingNewlines = if (match.value.contains("NP")) "\n\n" else "\n"
            ""
        }.trim()

        val processed = if (
            mode == DictationMode.RAW ||
            !config.aiClean ||
            (mode == DictationMode.CLEAN && countWords(text) < 7 && !NEED_AI_REGEX.containsMatchIn(text))
        ) {
            if (mode == DictationMode.RAW) text else basicCleanup(text)
        } else {
            onStatusStage(false)
            val styleInstr = if (mode == DictationMode.CUSTOM) {
                config.customInstructions.ifBlank { DictationMode.CLEAN.prompt }
            } else {
                mode.prompt
            }
            val terms = dictionary.mapNotNull { it.writeAs.takeIf { w -> w.isNotBlank() } }
                .joinToString(", ")
                .ifEmpty { "(none)" }
            val prompt = "$styleInstr\n" +
                "Spell these terms exactly: $terms.\n" +
                "Keep any URLs or snippet text exactly as written. $SMART_INSTRUCTIONS\n" +
                "Return ONLY the final text with no preamble, quotes or explanation.\n" +
                "Dictated text:\n\"\"\"$text\"\"\""

            val aiResult = runCatching {
                runAiPrompt(
                    prompt = prompt,
                    bigModel = (mode == DictationMode.EMAIL || mode == DictationMode.CUSTOM),
                    engine = engine,
                    groqApiKey = groqApiKey,
                )
            }.getOrNull()

            val cleaned = aiResult?.takeIf { it.isNotBlank() } ?: basicCleanup(text)
            applyDictionary(cleaned, dictionary)
        }

        val finalOutput = resolveTokens(processed) + trailingNewlines
        return ProcessedDictation(
            outputText = finalOutput,
            shouldPressEnter = shouldPressEnter,
            isCommandMode = false,
            replacedSelection = false,
            wordCount = countWords(finalOutput),
            rawWordCount = rawWords,
        )
    }

    private suspend fun runAiPrompt(
        prompt: String,
        bigModel: Boolean,
        engine: SpeechEngine,
        groqApiKey: String,
    ): String {
        if (engine == SpeechEngine.GROQ && groqApiService.isKeyLikelyValid(groqApiKey)) {
            return runCatching {
                groqApiService.chatCompletion(groqApiKey, prompt, bigModel)
            }.getOrElse {
                // Fall back seamlessly to Firebase AI Logic if Groq chat fails transiently
                geminiAiService.generateText(prompt)
            }
        }
        return geminiAiService.generateText(prompt)
    }

    fun applyDictionary(input: String, dictionary: List<DictionaryTerm>): String {
        var out = input
        for (term in dictionary) {
            val from = term.heardAs.trim()
            if (from.isEmpty()) continue
            val regex = Regex("\\b" + Regex.escape(from) + "\\b", RegexOption.IGNORE_CASE)
            out = regex.replace(out, Regex.escapeReplacement(term.writeAs))
        }
        return out
    }

    fun applySnippets(input: String, snippets: List<Snippet>): String {
        var out = input
        for (snip in snippets) {
            val trig = snip.trigger.trim()
            if (trig.isEmpty()) continue
            val regex = Regex("\\b" + Regex.escape(trig) + "\\b[.!]?", RegexOption.IGNORE_CASE)
            out = regex.replace(out, Regex.escapeReplacement(snip.expansionText))
        }
        return out
    }

    fun basicCleanup(input: String): String {
        var s = FILLER_REGEX.replace(input, "")
        s = SPACE_BEFORE_PUNCT_REGEX.replace(s, "$1")
        s = MULTI_SPACE_REGEX.replace(s, " ").trim()
        if (s.isEmpty()) return s
        s = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        if (!TERMINAL_PUNCT_REGEX.containsMatchIn(s)) {
            s += "."
        }
        return s
    }

    private fun extractVoiceCommands(input: String): Pair<String, Boolean> {
        var pressEnter = false
        var s = PRESS_ENTER_REGEX.replace(input) {
            pressEnter = true
            ""
        }
        s = NEW_PARAGRAPH_REGEX.replace(s, " [[NP]] ")
        s = NEW_LINE_REGEX.replace(s, " [[NL]] ")
        return s.trim() to pressEnter
    }

    private fun resolveTokens(input: String): String {
        var s = TOKEN_NP_REGEX.replace(input, "\n\n")
        s = TOKEN_NL_REGEX.replace(s, "\n")
        s = NEWLINE_LOWERCASE_REGEX.replace(s) { match ->
            match.groupValues[1] + match.groupValues[2].uppercase()
        }
        return s.trim()
    }

    private fun buildWakeRegex(wakeName: String): Regex {
        val cleanWake = wakeName.replace(Regex("[^\\w]"), "").ifEmpty { "Whispr" }
        // Speech engines often hear "Whispr" as "whisper", so accept both (and the old "Voxa" default).
        val names = listOf(cleanWake, "Whispr", "Whisper", "Voxa").distinct().joinToString("|")
        return Regex("^\\s*(hey|ok|okay)[,]?\\s+($names)[,.!]?\\s*", RegexOption.IGNORE_CASE)
    }

    companion object {
        private const val SMART_INSTRUCTIONS =
            "Also: if the speaker corrects themselves (\"actually\", \"I mean\", \"no wait\", \"scratch that\"), keep only the corrected version. " +
                "If they list things with number or sequence words (\"one … two …\", \"first … second …\"), format them as a numbered list with one item per line. " +
                "Keep the tokens [[NL]] and [[NP]] exactly as written."

        private val WORD_REGEX = Regex("\\S+")
        private val FILLER_REGEX = Regex("\\b(um+|uh+|erm|uhm|you know|i mean|sort of|kind of)\\b[,.]?\\s*", RegexOption.IGNORE_CASE)
        private val NEED_AI_REGEX = Regex("\\b(actually|i mean|no wait|scratch that|rather)\\b|\\b(one|first)\\b.*\\b(two|second)\\b", RegexOption.IGNORE_CASE)
        private val SPACE_BEFORE_PUNCT_REGEX = Regex("\\s+([,.!?])")
        private val MULTI_SPACE_REGEX = Regex("\\s{2,}")
        private val TERMINAL_PUNCT_REGEX = Regex("[.!?]$")
        private val PRESS_ENTER_REGEX = Regex("[\\s,.]*\\b(press|hit)\\s+enter\\b[\\s.!]*$", RegexOption.IGNORE_CASE)
        private val NEW_PARAGRAPH_REGEX = Regex("[\\s,.]*\\bnew\\s+paragraph\\b[\\s,.]*", RegexOption.IGNORE_CASE)
        private val NEW_LINE_REGEX = Regex("[\\s,.]*\\b(new\\s+line|next\\s+line)\\b[\\s,.]*", RegexOption.IGNORE_CASE)
        private val TRAILING_TOKEN_REGEX = Regex("(\\[\\[N[PL]\\]\\]\\s*)+$")
        private val TOKEN_NP_REGEX = Regex("\\s*\\[\\[NP\\]\\]\\s*")
        private val TOKEN_NL_REGEX = Regex("\\s*\\[\\[NL\\]\\]\\s*")
        private val NEWLINE_LOWERCASE_REGEX = Regex("(\\n)([a-z])")
    }
}
