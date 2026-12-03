package vexlife.notice

import kotlinx.serialization.Serializable
import vexlife.text.VexLifeText

/**
 * One ephemeral, request-bound Product notice that Presentation may show without becoming the
 * semantic owner of why it exists.
 *
 * This value owns no Conversation, Memory, Store, execution, model prompt, or persistence. The
 * semantic owner that forms a notice supplies its category and message; Presentation decides only
 * how to render it.
 */
@Serializable
data class VexLifeTurnNotice(
    val noticeRef: String,
    val categoryRef: String,
    val requestRef: String,
    val message: VexLifeText,
    val durationMillis: Int,
) {
    init {
        require(
            StableRef.matches(noticeRef) &&
                StableRef.matches(categoryRef) &&
                requestRef.isNotBlank() &&
                durationMillis in 1_000..60_000,
        ) {
            "turn notice identity/duration is invalid"
        }
    }

    companion object {
        private val StableRef = Regex("[A-Za-z0-9][A-Za-z0-9._:-]*")
    }
}

// [VXG RealForever]
