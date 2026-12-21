package com.opencaller.util

import android.net.Uri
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

    fun issueBody(number: String, category: String, localReports: Int): String = """
        |**Number:** ${PhoneNumbers.pretty(number)}
        |**Suggested category:** ${Categories.label(category)} (`$category`)
        |**Reports on my phone:** $localReports
        |
        |**What happened on the call (no personal details please):**
        |
        |
        |---
        |Before submitting: only suggest numbers you are confident about. A wrong label can hurt a real person.
        |Sent by hand from OpenCaller. The app itself never uploads anything.
    """.trimMargin()

    fun newIssueUrl(number: String, category: String, localReports: Int): String =
        Uri.Builder().scheme("https").authority("github.com")
            .appendPath(OWNER_GITHUB).appendPath(GITHUB_REPO).appendPath("issues").appendPath("new")
            .appendQueryParameter("title", issueTitle(number, category))
            .appendQueryParameter("body", issueBody(number, category, localReports))
            .appendQueryParameter("labels", "number-suggestion")
            .build().toString()
}

/**
 * "Search on the web": the ONLY action that sends the number anywhere, and only because the user taps it.
 * It hands a Google search URL to the browser; the app itself still has no INTERNET permission.
 */
object WebSearch {
    fun googleUrl(number: String): String =
        "https://www.google.com/search?q=" + URLEncoder.encode(PhoneNumbers.pretty(number), "UTF-8")
}
