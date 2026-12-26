package cn.gdeiassistant.data

import cn.gdeiassistant.network.api.ModerationApi
import cn.gdeiassistant.network.api.ReportRequest
import cn.gdeiassistant.network.safeJsonResultCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Module codes of the moderation queue. */
enum class ReportModule(val code: String) {
    TOPIC("topic"),
    SECRET("secret"),
    EXPRESS("express"),
    MARKETPLACE("marketplace"),
    LOST_FOUND("lostandfound"),
    PHOTOGRAPH("photograph"),
    DELIVERY("delivery"),
    DATING("dating"),

    /** An account; the target is its public id. */
    SOCIAL("social")
}

enum class ReportReason(val code: String) {
    SPAM("spam"),
    ABUSE("abuse"),
    SEXUAL("sexual"),
    FRAUD("fraud"),
    PRIVACY("privacy"),
    OTHER("other")
}

@Singleton
class ReportRepository @Inject constructor(private val moderationApi: ModerationApi) {

    suspend fun report(module: ReportModule, targetId: String, reason: ReportReason, detail: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            safeJsonResultCall {
                moderationApi.report(ReportRequest(module.code, targetId, reason.code, detail.trim()))
            }
        }
}
