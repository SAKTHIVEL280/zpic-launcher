package com.zpic.launcher.data

import java.net.URLEncoder

/**
 * Bug reports and feature requests, free for good: each opens a new issue on Zpic's GitHub in the browser, with the
 * form's details filled in. Zpic sends nothing itself, so there's no server to pay for or keep running, and the person
 * sees every word before they choose to post it.
 */
object Feedback {
    enum class Kind(val template: String, val label: String) { Bug("bug_report.yml", "bug"), Feature("feature_request.yml", "enhancement") }

    /** What a report needs to know about the phone it came from. Nothing that identifies the person. */
    data class Device(val app: String, val android: String, val sdk: Int, val maker: String, val model: String) {
        val summary get() = "$maker $model, Android $android (API $sdk)"
        /** As text to paste anywhere, for someone who'd rather not use GitHub. */
        val text get() = "Zpic $app\n$summary"
    }

    const val ISSUES_PAGE = "https://github.com/${Updates.REPO}/issues"

    /** The page that starts a new [kind] with the device's details already in its form. */
    fun url(kind: Kind, d: Device): String {
        fun e(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        val fields = buildList {
            add("template" to kind.template)
            add("labels" to kind.label)
            add("version" to d.app)
            if (kind == Kind.Bug) add("device" to d.summary)
        }
        return "$ISSUES_PAGE/new?" + fields.joinToString("&") { (k, v) -> "$k=${e(v)}" }
    }
}
