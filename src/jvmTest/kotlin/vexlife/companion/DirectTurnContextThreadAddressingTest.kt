package vexlife.companion

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.contract.VexContractJson
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class DirectTurnContextThreadAddressingTest {
    @Test
    fun canonicalContextIsReadOnlyThroughItsExactThreadAddress() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-turn-context-thread-addressing-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadRef =
            "thread.self-development.context-preview-a"
        val channelRef =
            "channel.self-development.companion.context-preview-a"
        val turnRef =
            "turn.vexlife.browser-companion.context-preview-a"
        val evidenceRef =
            "evidence.vexlife-prod.turn-runtime." +
                "a".repeat(
                    32,
                )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "context-thread-device",
                lineageSuffix = "context-thread-lineage",
            )
            val conversation =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )

            conversation.withWriterLease(
                instanceRef =
                    "instance.vexlife.context-thread-addressing.preview-a",
            ) {
                val request =
                    beginRequest(
                        turnRef = turnRef,
                        requestMessageRef =
                            "message.context-thread-addressing.human.preview-a",
                        content =
                            "Keep this completed-turn Context in preview thread A.",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T17:00:00Z",
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.context-thread-addressing.vex.preview-a",
                        content =
                            "Context custody remains bound to preview thread A.",
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.context-thread-addressing.preview-a",
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.context-thread-addressing.preview-a",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T17:00:01Z",
                            ),
                    )
                val formed =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = request,
                        response = response,
                        formedAt =
                            Instant.parse(
                                "2026-11-29T17:00:02Z",
                            ),
                    )

                val contextPath =
                    productHome.resolve(
                        formed.relativePath,
                    )
                val observed =
                    VexContractJson.Strict
                        .parseToJsonElement(
                            Files.readString(
                                contextPath,
                            ),
                        )
                        .jsonObject
                val core =
                    JsonObject(
                        observed
                            .filterKeys {
                                it !=
                                    "serializedContextSha256"
                            }
                            .toMutableMap()
                            .also {
                                it[
                                    "contextSourceRefs"
                                ] =
                                    JsonArray(
                                        listOf(
                                            evidenceRef,
                                            request.eventRef,
                                            response.eventRef,
                                        )
                                            .map(
                                                ::JsonPrimitive,
                                            ),
                                    )
                            },
                    )
                val contextSha256 =
                    sha256(
                        VexContractJson.canonicalEncodeElement(
                            core,
                        ),
                    )
                val rebound =
                    JsonObject(
                        core
                            .toMutableMap()
                            .also {
                                it[
                                    "serializedContextSha256"
                                ] =
                                    JsonPrimitive(
                                        contextSha256,
                                    )
                            },
                    )
                Files.writeString(
                    contextPath,
                    VexContractJson.canonicalEncodeElement(
                        rebound,
                    ),
                )

                val evidenceDirectory =
                    productHome.resolve(
                        "runtime/vexlife-prod/turn-evidence",
                    )
                Files.createDirectories(
                    evidenceDirectory,
                )
                Files.writeString(
                    evidenceDirectory.resolve(
                        "$turnRef.json",
                    ),
                    """
                    {
                      "schemaVersion": "${DirectTurnContextStore.RuntimeEvidenceSchema}",
                      "turnRef": "$turnRef",
                      "evidenceRef": "$evidenceRef",
                      "promptContext": {
                        "schemaVersion": "${DirectPromptContext.ReceiptSchemaV8}"
                      }
                    }
                    """.trimIndent(),
                )

                val matching =
                    assertNotNull(
                        DirectTurnContextStore(
                            productHome = productHome,
                            threadRef = threadRef,
                        )
                            .inspectPromptReceiptCompatibility(
                                turnRef,
                            ),
                    )
                assertEquals(
                    DirectTurnContextStore.RuntimeEvidenceSchema,
                    matching.runtimeEvidenceSchema,
                )
                assertEquals(
                    DirectPromptContext.ReceiptSchemaV8,
                    matching.promptReceiptSchema,
                )
                assertTrue(
                    matching.readableByCurrentSource,
                )

                assertNull(
                    DirectTurnContextStore(
                        productHome,
                    )
                        .inspectPromptReceiptCompatibility(
                            turnRef,
                        ),
                    "the legacy default thread must not discover another thread's Context",
                )
                assertNull(
                    DirectTurnContextStore(
                        productHome = productHome,
                        threadRef =
                            "thread.self-development.context-preview-b",
                    )
                        .inspectPromptReceiptCompatibility(
                            turnRef,
                        ),
                    "a sibling thread must not discover thread A's Context",
                )

                assertTrue(
                    Files.isRegularFile(
                        productHome.resolve(
                            "context/companion-lineage.vexlife.context-thread-lineage/$threadRef/$turnRef.json",
                        ),
                    ),
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    StandardCharsets.UTF_8,
                ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }
}

// [VXG RealForever]
