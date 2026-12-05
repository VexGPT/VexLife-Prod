package vexlife.model.heretic

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import vexlife.capability.VexLifeCapabilityRequest
import vexlife.contract.VexContractJson

/**
 * Provider/model wire normalization for the held Qwen 4B text-control representation.
 *
 * The semantic request language remains [VexLifeCapabilityRequest]. This adapter accepts only exact
 * provider-emitted representations observed in lived Qwen 4B evidence and converts them into the
 * same canonical request text used by every Bridge path.
 *
 * WIRE REPRESENTATION != CANONICAL REQUEST MEANING
 * WIRE NORMALIZATION != CAPABILITY ADMISSION
 * WIRE NORMALIZATION != EFFECT AUTHORITY
 */
internal object HereticTextControlCapabilityWire {
    /**
     * Exact per-stage output bound under which the Qwen 4B text-control relationship was lived
     * qualified. Ordinary first-answer capacity is not reduced by this value; it is reused only for
     * same-turn continuation after VexLife has already returned one real capability result.
     */
    const val QualifiedContinuationOutputTokenCeiling =
        2_048

    enum class Adaptation {
        NONE,
        QWEN4B_SIBLING_VERSION_V1,
        QWEN4B_WHOLE_REPLY_REQUEST_OBJECT_V1,
    }

    data class Normalized(
        val canonicalControl: String,
        val adaptation: Adaptation,
    )

    fun normalize(
        profile: HereticCompanionRepresentation.Profile,
        content: String,
    ): Normalized {
        if (
            profile.profileRef !=
                HereticCompanionRepresentation.Profiles.Qwen4B.profileRef
        ) {
            return Normalized(
                canonicalControl = content,
                adaptation = Adaptation.NONE,
            )
        }

        val wrapper =
            exactWholeObject(
                content,
            )
                ?: return Normalized(
                    canonicalControl = content,
                    adaptation = Adaptation.NONE,
                )
        val siblingVersionKeys =
            setOf(
                "VEXLIFE_CAPABILITY_REQUEST",
                "capability",
                "action",
                "arguments",
            )
        val wholeReplyRequestKeys =
            setOf(
                "capability",
                "action",
                "arguments",
            )
        val adaptation =
            when (wrapper.keys) {
                siblingVersionKeys -> {
                    val marker =
                        (wrapper["VEXLIFE_CAPABILITY_REQUEST"] as? JsonPrimitive)
                            ?.takeIf(
                                JsonPrimitive::isString,
                            )
                            ?.contentOrNull
                    if (
                        marker !=
                            "v1"
                    ) {
                        return Normalized(
                            canonicalControl = content,
                            adaptation = Adaptation.NONE,
                        )
                    }
                    Adaptation.QWEN4B_SIBLING_VERSION_V1
                }

                wholeReplyRequestKeys ->
                    Adaptation.QWEN4B_WHOLE_REPLY_REQUEST_OBJECT_V1

                else ->
                    return Normalized(
                        canonicalControl = content,
                        adaptation = Adaptation.NONE,
                    )
            }

        val capability =
            (wrapper["capability"] as? JsonPrimitive)
                ?.takeIf(
                    JsonPrimitive::isString,
                )
                ?.contentOrNull
                ?.takeIf(String::isNotBlank)
                ?: return Normalized(
                    canonicalControl = content,
                    adaptation = Adaptation.NONE,
                )
        val action =
            (wrapper["action"] as? JsonPrimitive)
                ?.takeIf(
                    JsonPrimitive::isString,
                )
                ?.contentOrNull
                ?.takeIf(String::isNotBlank)
                ?: return Normalized(
                    canonicalControl = content,
                    adaptation = Adaptation.NONE,
                )
        val arguments =
            wrapper["arguments"] as? JsonObject
                ?: return Normalized(
                    canonicalControl = content,
                    adaptation = Adaptation.NONE,
                )

        val request =
            JsonObject(
                linkedMapOf(
                    "capability" to
                        JsonPrimitive(
                            capability,
                        ),
                    "action" to
                        JsonPrimitive(
                            action,
                        ),
                    "arguments" to arguments,
                ),
            )

        return Normalized(
            canonicalControl =
                VexLifeCapabilityRequest.RequestHeader +
                    "\n" +
                    VexContractJson.canonicalEncodeElement(
                        request,
                    ),
            adaptation =
                adaptation,
        )
    }

    private fun exactWholeObject(
        content: String,
    ): JsonObject? {
        val body =
            content
                .trim()
                .removePrefix(
                    "```json",
                )
                .removePrefix(
                    "```",
                )
                .trim()
                .removeSuffix(
                    "```",
                )
                .trim()
        if (
            !body.startsWith(
                "{",
            ) ||
            !body.endsWith(
                "}",
            )
        ) {
            return null
        }
        return runCatching {
                VexContractJson.Strict
                    .parseToJsonElement(
                        body,
                    )
            }
            .getOrNull() as? JsonObject
    }
}

// [VXG RealForever]
