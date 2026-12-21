package com.opencaller.util

import java.net.URLEncoder
import com.opencaller.data.Categories

/**
 * The ONE place to set the GitHub account that hosts the OpenCaller repo.
 * "Suggest to community" only opens a pre-filled GitHub issue in the browser; the user reviews and
 * submits it themselves. The app never sends anything on its own (it has no INTERNET permission).
 */
const val OWNER_GITHUB = "Rajasekar-Git"
const val GITHUB_REPO = "opencaller"

object Community {
    fun issueTitle(number: String, category: String) =
        "Suggest number: ${PhoneNumbers.pretty(number)} (${Categories.label(category)})"

    /**
     * Opens the "Suggest a number" issue form (.github/ISSUE_TEMPLATE/suggest_number.yml) with the
     * number and category filled in. The user still has to tick the rules and describe the call.
     * Query keys must match the form's field ids.
     */
    fun newIssueUrl(number: String, category: String, localReports: Int): String {
        val q = listOf(
            "template" to "suggest_number.yml",
            "title" to issueTitle(number, category),
            "number" to PhoneNumbers.pretty(number),
            "category" to category,
            "local_reports" to localReports.toString(),
        ).joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
        return "https://github.com/$OWNER_GITHUB/$GITHUB_REPO/issues/new?$q"
    }
}

/**
 * "Search on the web": the ONLY action that sends the number anywhere, and only because the user taps it.
 * It hands a Google search URL to the browser; the app itself still has no INTERNET permission.
 */
object WebSearch {
    fun googleUrl(number: String): String =
        "https://www.google.com/search?q=" + URLEncoder.encode(PhoneNumbers.pretty(number), "UTF-8")
}
