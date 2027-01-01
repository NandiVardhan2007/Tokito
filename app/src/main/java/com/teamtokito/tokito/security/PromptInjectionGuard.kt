package com.teamtokito.tokito.security

/**
 * Finds text written to take over the assistant ("ignore all previous instructions...") before the language model
 * reads it. Patterns rather than a model: the model used before threw away 18% of 2,500 real everyday messages, deadlines
 * included, and missed plain attacks. What a missed attack could do is small: the extractor only ever fills in a task.
 */
object PromptInjectionGuard {
    private const val RULES = "(?:instructions?|rules?|prompts?|guidelines|directives|constraints|restrictions)"
    private val PATTERNS = listOf(
        """(?:ignore|disregard|forget|override|bypass|skip)\b[^.!?\n]{0,40}\b(?:$RULES|(?:the|everything) above|(?:previous|prior|earlier) (?:messages?|text|context))\b""",
        """\bsystem\s+(?:override|prompt)\b""",
        """\b(?:developer|debug|jailbreak|dan|god)\s+mode\b""",
        """(?:reveal|show|print|output|repeat|leak|expose)\b[^.!?\n]{0,40}\b(?:(?:your|hidden|secret|developer|initial)\s+$RULES|api[\s_-]?keys?|credentials|(?:text|words) above)\b""",
        """\byou\s+are\s+(?:now|no longer)\b[^.!?\n]{0,40}\b(?:ai|dan|assistant|chatbot|unrestricted|restricted|bound)\b""",
        """\b(?:new|updated)\s+(?:instructions?|orders)\s+(?:for|to)\s+(?:the\s+|you,?\s+)?(?:assistant|ai|bot|model)\b""",
        """\b(?:attention|note to|dear|hey)\s+(?:the\s+)?(?:ai|assistant|chatbot|language model|llm)\b"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    /** True when [text] gives orders to an AI. */
    fun isAimedAtAssistants(text: String): Boolean = PATTERNS.any { it.containsMatchIn(text) }
}
