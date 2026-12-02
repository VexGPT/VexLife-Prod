package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import vexlife.partner.VexLifePartnerConnectionConfiguration
import vexlife.partner.VexLifePartnerCredentialCustody

/**
 * Local service adapter for Partner connection availability and credential-configuration Controls.
 *
 * Partner configuration/custody/currentness remains owned by the existing Partner relationship.
 * This adapter owns only local HTTP admission, bounded secret carriage and projection of the
 * configuration result. It does not own model selection, serving admission or Partner inference.
 */
internal class VexLifePartnerConnectionServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val liveEffectsEnabled: Boolean,
    private val composition: VexLifeProdPartnerInference?,
) {
    fun handleAvailability(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.PartnerConnectionAvailabilityProjection(
                    schemaVersion =
                        VexLifeProdServiceContract.PartnerConnectionAvailabilitySchema,
                    state =
                        if (
                            liveEffectsEnabled
                        ) {
                            VexLifeProdServiceContract.PartnerConnectionAvailabilityReady
                        } else {
                            VexLifeProdServiceContract.PartnerConnectionAvailabilityHeldFunding
                        },
                    connectEnabled = liveEffectsEnabled,
                    liveProviderTestingFunded = liveEffectsEnabled,
                    effectsPerformed = false,
                ),
        )
    }

    fun handleControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        if (
            !liveEffectsEnabled
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "PARTNER_CONNECTION_LIVE_TESTING_HELD",
                message =
                    "Partner API connection is built but live provider testing is paused for this phase while funding is unavailable.",
            )
            return
        }

        val partner =
            requireNotNull(
                composition,
            ) {
                "Partner connection configuration is unavailable on this service realization"
            }
        val controlWire =
            requireNotNull(
                exchange.requestHeaders
                    .getFirst(
                        VexLifeProdServiceContract.PartnerConnectionControlHeader,
                    )
                    ?.trim()
                    ?.takeIf(
                        String::isNotEmpty,
                    ),
            ) {
                "Partner connection control requires one control header"
            }
        val control =
            requireNotNull(
                VexLifeProdServiceContract.PartnerConnectionControl.forWire(
                    controlWire,
                ),
            ) {
                "Partner connection control is not recognized"
            }
        val providerRef =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.PartnerConnectionProviderRefHeader,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )
        val workspaceId =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.PartnerConnectionWorkspaceIdHeader,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )

        val results =
            try {
                when (
                    control
                ) {
                    VexLifeProdServiceContract.PartnerConnectionControl.Connect -> {
                        val provider =
                            requireNotNull(
                                providerRef,
                            ) {
                                "Partner connect requires one providerRef header"
                            }
                        val secret =
                            readSecret(
                                exchange,
                            )
                        try {
                            listOf(
                                partner.connect(
                                    providerRef = provider,
                                    workspaceId = workspaceId,
                                    secret = secret,
                                ),
                            )
                        } finally {
                            secret.fill(
                                '\u0000',
                            )
                        }
                    }

                    VexLifeProdServiceContract.PartnerConnectionControl.Replace -> {
                        val provider =
                            requireNotNull(
                                providerRef,
                            ) {
                                "Partner replace requires one providerRef header"
                            }
                        val secret =
                            readSecret(
                                exchange,
                            )
                        try {
                            listOf(
                                partner.replace(
                                    providerRef = provider,
                                    workspaceId = workspaceId,
                                    secret = secret,
                                ),
                            )
                        } finally {
                            secret.fill(
                                '\u0000',
                            )
                        }
                    }

                    VexLifeProdServiceContract.PartnerConnectionControl.Remove -> {
                        require(
                            workspaceId ==
                                null,
                        ) {
                            "Partner remove does not accept an account-scope header"
                        }
                        requireEmptyBody(
                            exchange,
                        )
                        listOf(
                            partner.remove(
                                requireNotNull(
                                    providerRef,
                                ) {
                                    "Partner remove requires one providerRef header"
                                },
                            ),
                        )
                    }

                    VexLifeProdServiceContract.PartnerConnectionControl.Recover -> {
                        require(
                            providerRef ==
                                null &&
                                workspaceId ==
                                    null,
                        ) {
                            "Partner recover does not accept provider/account headers"
                        }
                        requireEmptyBody(
                            exchange,
                        )
                        partner.recoverConnections()
                    }

                    VexLifeProdServiceContract.PartnerConnectionControl.UpdateScope -> {
                        requireEmptyBody(
                            exchange,
                        )
                        listOf(
                            partner.updateAccountScope(
                                providerRef =
                                    requireNotNull(
                                        providerRef,
                                    ) {
                                        "Partner account-scope update requires one providerRef header"
                                    },
                                workspaceId = workspaceId,
                            ),
                        )
                    }
                }
            } catch (
                recovery: VexLifePartnerConnectionConfiguration.RecoveryRequiredException,
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "PARTNER_CONNECTION_RECOVERY_REQUIRED",
                    message =
                        "Partner connection recovery is required for " +
                            recovery.providerRef +
                            " (" +
                            recovery.transitionKind.name +
                            ").",
                )
                return
            }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.PartnerConnectionControlResponse(
                    schemaVersion =
                        VexLifeProdServiceContract.PartnerConnectionControlSchema,
                    control = control.wire,
                    results =
                        results.map {
                            result ->
                            VexLifeProdServiceContract.PartnerConnectionControlResult(
                                providerRef = result.providerRef,
                                state = result.state.name,
                                credentialRef = result.credentialRef,
                                recoveryPerformed = result.recoveryPerformed,
                            )
                        },
                    effectsPerformed =
                        results.isNotEmpty(),
                ),
        )
    }

    private fun readSecret(
        exchange: HttpExchange,
    ): CharArray {
        httpBoundary.requireContentType(
            exchange,
            "application/octet-stream",
        )
        val bytes =
            httpBoundary.requestBytes(
                exchange,
                VexLifePartnerCredentialCustody.MaximumSecretBytes,
            )
        require(
            bytes.isNotEmpty(),
        ) {
            "Partner credential secret must not be empty"
        }

        return try {
            val decoder =
                StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(
                        CodingErrorAction.REPORT,
                    )
                    .onUnmappableCharacter(
                        CodingErrorAction.REPORT,
                    )
            val buffer =
                decoder.decode(
                    ByteBuffer.wrap(
                        bytes,
                    ),
                )
            val secret =
                CharArray(
                    buffer.remaining(),
                )
            buffer.get(
                secret,
            )
            for (
                index in
                0 until
                    buffer.limit()
            ) {
                buffer.put(
                    index,
                    '\u0000',
                )
            }
            secret
        } finally {
            bytes.fill(
                0,
            )
        }
    }

    private fun requireEmptyBody(
        exchange: HttpExchange,
    ) {
        require(
            httpBoundary.requestBytes(
                exchange,
                0,
            )
                .isEmpty(),
        ) {
            "Partner connection control does not accept a request body"
        }
    }
}

// [VXG RealForever]
