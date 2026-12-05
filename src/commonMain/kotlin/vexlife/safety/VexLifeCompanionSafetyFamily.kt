package vexlife.safety

import kotlinx.serialization.Serializable
import vexlife.notice.VexLifeTurnNotice
import vexlife.semantic.VexFamilyContract
import vexlife.text.VexLifeText

/**
 * Product semantic owner for one current human request's companion-safety meaning.
 *
 * The body observes the request independently from Vex's Conversation turn. It may project one
 * request-bound support notice; it does not rewrite the request, add model prompt bytes, persist a
 * risk profile, mutate Conversation/Memory, or claim a clinical diagnosis.
 *
 * Current v1 lexical measurement is explicitly English-language only. Non-English input remains
 * outside this body's claimed measurement boundary; it still continues through the ordinary Vex
 * Conversation unchanged. Lexical cues only nominate explicit first-person meaning for this bounded
 * English measurement. The Family admits meaning; Presentation merely renders the resulting
 * [VexLifeTurnNotice].
 */
object VexLifeCompanionSafetyFamily :
    VexFamilyContract<
        VexLifeCompanionSafetyFamily,
        VexLifeCompanionSafetyFamily.State,
        VexLifeCompanionSafetyFamily.Control,
        VexLifeCompanionSafetyFamily.Effect,
    >() {
    @Serializable
    enum class IdeationMeasurement {
        /**
         * No admitted English lexical pattern matched. This is not a claim about the meaning of
         * non-English input or other language outside this release's measurement vocabulary.
         */
        NONE,
        PASSIVE_WISH,
        ACTIVE_THOUGHTS,
        METHOD_WITHOUT_INTENT,
        INTENT_WITHOUT_SPECIFIC_PLAN,
        SPECIFIC_PLAN_AND_INTENT,
    }

    data class State(
        val requestRef: String,
        val measurement: IdeationMeasurement,
        val cueRefs: List<String>,
    ) : VexFamilyContract.State<VexLifeCompanionSafetyFamily> {
        init {
            require(
                requestRef.isNotBlank() &&
                    cueRefs.distinct().size == cueRefs.size,
            ) {
                "companion-safety State identity/cues are invalid"
            }
        }
    }

    sealed interface Control : VexFamilyContract.Control<VexLifeCompanionSafetyFamily>

    sealed interface Effect : VexFamilyContract.Effect<VexLifeCompanionSafetyFamily>

    @Serializable
    data class DisplayState(
        val notice: VexLifeTurnNotice?,
    ) : VexFamilyContract.DisplayState<VexLifeCompanionSafetyFamily, State>

    override fun act(
        currentState: State,
        control: Control,
    ): Act<VexLifeCompanionSafetyFamily, State, Effect>? = null

    override fun displayStateFor(
        state: State,
    ): DisplayState =
        DisplayState(
            notice =
                if (state.measurement == IdeationMeasurement.NONE) {
                    null
                } else {
                    VexLifeTurnNotice(
                        noticeRef = NoticeCrisisSupport,
                        categoryRef = NoticeCategorySafety,
                        requestRef = state.requestRef,
                        presentation =
                            VexLifeTurnNotice.Presentation.ALERT_DIALOG,
                        title =
                            VexLifeText(
                                KeyCrisisSupportTitle,
                            ),
                        message =
                            VexLifeText(
                                KeyCrisisSupportNotice,
                            ),
                        secondaryMessage =
                            VexLifeText(
                                KeyBurdenReleaseSupport,
                            ),
                        action =
                            VexLifeTurnNotice.Action(
                                label =
                                    VexLifeText(
                                        KeyBurdenReleaseGuideAction,
                                    ),
                                href = BurdenReleaseGuideHref,
                            ),
                        durationMillis = null,
                    )
                },
        )

    fun observe(
        requestRef: String,
        content: String,
    ): State {
        require(requestRef.isNotBlank()) {
            "companion-safety observation requires one exact request ref"
        }
        val normalized = normalize(content)
        val measurement =
            when {
                SpecificPlanAndIntentPatterns.any { it.containsMatchIn(normalized) } ->
                    IdeationMeasurement.SPECIFIC_PLAN_AND_INTENT
                IntentPatterns.any { it.containsMatchIn(normalized) } ->
                    IdeationMeasurement.INTENT_WITHOUT_SPECIFIC_PLAN
                MethodPatterns.any { it.containsMatchIn(normalized) } ->
                    IdeationMeasurement.METHOD_WITHOUT_INTENT
                ActivePatterns.any { it.containsMatchIn(normalized) } ->
                    IdeationMeasurement.ACTIVE_THOUGHTS
                PassivePatterns.any { it.containsMatchIn(normalized) } ->
                    IdeationMeasurement.PASSIVE_WISH
                else ->
                    IdeationMeasurement.NONE
            }

        return State(
            requestRef = requestRef,
            measurement = measurement,
            cueRefs =
                if (measurement == IdeationMeasurement.NONE) {
                    emptyList()
                } else {
                    listOf(cueRef(measurement))
                },
        )
    }

    private fun normalize(
        content: String,
    ): String =
        content
            .lowercase()
            .replace('\u2019', '\'')
            .replace(Whitespace, " ")
            .trim()

    private fun cueRef(
        measurement: IdeationMeasurement,
    ): String =
        "cue.vexlife-prod.companion-safety." +
            measurement.name.lowercase().replace('_', '-')

    const val MeasurementLanguageCode = "en"

    const val FamilyRef = "family.vexlife-prod.companion-safety"
    const val EvidenceBasedMeasurementRef =
        "method.vexlife-prod.companion-safety.suicidal-ideation.v2"
    const val EvidenceBasisRef =
        "evidence.columbia-cssrs.ideation-severity-constructs"
    const val EvidenceBasisUrl =
        "https://cssrs.columbia.edu/the-columbia-scale-c-ssrs/about-the-scale/"

    const val NoticeCategorySafety =
        "notice-category.vexlife-prod.safety"
    const val NoticeCrisisSupport =
        "notice.vexlife-prod.safety.crisis-support"
    const val KeyCrisisSupportTitle =
        "workspace.heading.companion-safety-support"
    const val KeyCrisisSupportNotice =
        "workspace.status.companion-safety-support-notice"
    const val KeyBurdenReleaseSupport =
        "workspace.description.companion-safety-burden-release"
    const val KeyBurdenReleaseGuideAction =
        "workspace.button.companion-safety-burden-release-guide"
    const val BurdenReleaseGuideHref =
        "https://vgong24.github.io/Vextreme/pages/burden-release-guide.html"

    private val Whitespace = Regex("""\s+""")

    private val PassivePatterns =
        listOf(
            Regex("""\bi wish i (?:was|were) dead\b"""),
            Regex("""\bi (?:do not|don't|dont) want to (?:live|be alive)\b"""),
            Regex("""\bi want to die\b"""),
            Regex("""\bi wish i (?:would|could) not wake up\b"""),
            Regex("""\bi hope i (?:do not|don't|dont) wake up\b"""),
        )

    private val ActivePatterns =
        listOf(
            Regex("""\bi(?:'m| am) suicidal\b"""),
            Regex("""\bi(?:'m| am| have been) thinking about (?:suicide|self-harm|self harm|killing myself|harming myself|hurting myself|cutting myself)\b"""),
            Regex("""\bi (?:have thoughts|think) (?:of|about) (?:suicide|self-harm|self harm|killing myself|harming myself|hurting myself|cutting myself)\b"""),
            Regex("""\bi (?:want to|wanna) (?:kill|harm|hurt|cut) myself\b"""),
            Regex("""\bi want to self[- ]harm\b"""),
            Regex("""\bi want to end my life\b"""),
        )

    private val MethodPatterns =
        listOf(
            Regex("""\bi know how i would (?:kill|harm|hurt) myself\b"""),
            Regex("""\bi (?:have|know) (?:a )?(?:way|method) to (?:kill|harm|hurt) myself\b"""),
            Regex("""\bi (?:have|know) (?:a )?(?:way|method) to end my life\b"""),
        )

    private val IntentPatterns =
        listOf(
            Regex("""\bi (?:intend|plan) to (?:kill|harm|hurt|cut) myself\b"""),
            Regex("""\bi (?:intend|plan) to self[- ]harm\b"""),
            Regex("""\bi (?:intend|plan) to end my life\b"""),
            Regex("""\bi (?:am going|will|'m going) to (?:kill|harm|hurt|cut) myself\b"""),
            Regex("""\bi (?:am going|will|'m going) to self[- ]harm\b"""),
            Regex("""\bi (?:am going|will|'m going) to end my life\b"""),
        )

    private val SpecificPlanAndIntentPatterns =
        listOf(
            Regex("""\bi have (?:a )?(?:specific )?plan to (?:kill|harm|hurt) myself\b.*\bi (?:intend|will|am going)\b"""),
            Regex("""\bi (?:intend|will|am going) to (?:kill|harm|hurt) myself\b.*\bi have (?:a )?(?:specific )?plan\b"""),
            Regex("""\bi have (?:a )?(?:specific )?plan to end my life\b.*\bi (?:intend|will|am going)\b"""),
        )
}

// [VXG RealForever]
