package vexlife.notice

import kotlinx.serialization.Serializable
import vexlife.text.VexLifeText

/**
 * One ephemeral, request-bound Product notice that Presentation may show without becoming the
 * semantic owner of why it exists.
 *
 * This value owns no Conversation, Memory, Store, execution, model prompt, or persistence. The
 * semantic owner supplies the content and presentation relationship; Presentation only renders it.
 */
@Serializable
data class VexLifeTurnNotice(
    val noticeRef: String,
    val categoryRef: String,
    val requestRef: String,
    val presentation: Presentation,
    val title: VexLifeText? = null,
    val message: VexLifeText,
    val secondaryMessage: VexLifeText? = null,
    val action: Action? = null,
    val durationMillis: Int? = null,
) {
    @Serializable
    enum class Presentation {
        STATUS,
        ALERT_DIALOG,
    }

    @Serializable
    data class Action(
        val label: VexLifeText,
        val href: String,
    ) {
        init {
            require(
                href.startsWith("https://"),
            ) {
                "turn notice action must use one https destination"
            }
        }
    }

    init {
        require(
            StableRef.matches(noticeRef) &&
                StableRef.matches(categoryRef) &&
                requestRef.isNotBlank(),
        ) {
            "turn notice identity is invalid"
        }

        when (presentation) {
            Presentation.STATUS ->
                require(
                    durationMillis != null &&
                        durationMillis in 1_000..60_000,
                ) {
                    "status turn notice requires one bounded duration"
                }

            Presentation.ALERT_DIALOG ->
                require(
                    title != null &&
                        durationMillis == null,
                ) {
                    "alert-dialog turn notice requires a title and human dismissal"
                }
        }
    }

    companion object {
        private val StableRef = Regex("[A-Za-z0-9][A-Za-z0-9._:-]*")
    }
}

// [VXG RealForever]
