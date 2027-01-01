package com.teamtokito.tokito.services

object NotificationFilter {

    private val keywords = listOf(
        // English
        "submit", "due", "fee", "meeting", "class", "deadline", "tomorrow", "today", "tonight", "reminder", "remind", "asap", "schedule",
        "appointment", "interview", "exam", "assignment", "invoice", "bill", "renew", "expire", "expires", "don't forget", "pick up", "last date",
        // Hindi (transliterated)
        "kal", "aaj", "parso", "bhej", "bhejna", "jama", "karna", "kab", "kar do", "kar dena", "kar lena", "baje", "tak", "raat", "shaam", "subah",
        "yaad", "bhoolna", "lana", "le aana", "somvar", "mangalvar", "budhvar", "guruvar", "shukravar", "shanivar", "ravivar",
        // Telugu (transliterated)
        "repu", "ivala", "eeroju", "roju", "cheppu", "kattu", "kattali", "unda", "undi", "lopu", "ratri", "sayantram", "udayam", "gantalaki", "gantala",
        "marchipoku", "marchipovaddu", "cheyyali", "pampali", "tevali", "konali", "teesukura",
        "somavaram", "mangalavaram", "budhavaram", "guruvaram", "sukravaram", "sanivaram", "adivaram"
    )

    // In their own scripts. \b does not work there (vowel signs are not letters), so a word starts where no letter or sign stands before it.
    // Hindi day words must also end there ("कल" is inside "कला"); most others may go on, because both languages add endings.
    private val nativeRegex = Regex(
        "(?<![\\p{L}\\p{M}])(?:(?:कल|आज|परसों|तक|बजे|सुबह|शाम|रात|दोपहर)(?![\\p{L}\\p{M}])|" +
            "मीटिंग|बिल|फीस|जमा|भर[नद]|भेज|याद|भूल|परीक्षा|अंतिम|आखिरी|सोमवार|मंगलवार|बुधवार|गुरुवार|शुक्रवार|शनिवार|रविवार|" +
            "రేప|ఈ రోజు|ఈరోజు|ఇవాళ|ఉదయం|సాయంత్రం|రాత్రి|గంటల|లోపు|తేదీ|మీటింగ్|బిల్లు|ఫీజు|కట్ట|పంపా|పంపిం|తీసుకుర|మర్చిపో|గుర్తు|పరీక్ష|" +
            "సోమవారం|మంగళవారం|బుధవారం|గురువారం|శుక్రవారం|శనివారం|ఆదివారం)"
    )

    private val timeRegex = Regex("""\b(1[0-2]|0?[1-9])(:[0-5][0-9])?\s*(am|pm|a\.m\.|p\.m\.)\b|\b([01]?[0-9]|2[0-3]):[0-5][0-9]\b""", RegexOption.IGNORE_CASE)
    private val dateRegex = Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{1,2}\b|\b\d{1,2}(st|nd|rd|th)?\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\b|\b\d{1,2}/\d{1,2}(/\d{2,4})?\b|\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""", RegexOption.IGNORE_CASE)

    // Precompiled whole-word regex: substring matching caused massive over-triggering
    // ("unda" matched "Sunday"/"under", "kal" matched "kalyan", "due" matched "residue"),
    // sending far more than the intended ~10% of messages to the LLM and wasting battery.
    private val keywordRegex = Regex(
        "\\b(" + keywords.joinToString("|") { Regex.escape(it) } + ")\\b",
        RegexOption.IGNORE_CASE
    )

    fun shouldProcess(text: String): Boolean {
        if (text.isBlank()) return false
        
        val lowerText = text.lowercase()
        if (keywordRegex.containsMatchIn(lowerText)) {
            return true
        }
        if (timeRegex.containsMatchIn(lowerText) || dateRegex.containsMatchIn(lowerText) || nativeRegex.containsMatchIn(text)) {
            return true
        }

        return false
    }
}
