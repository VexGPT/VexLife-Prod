package vexlife.continuity

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class VexLifeFileBackedDenseSemanticBackendThreadAddressingTest {
    @Test
    fun customThreadGenerationSurvivesFileBackedReload() {
        val productHome =
            Files.createTempDirectory(
                "vexlife-prod-file-backed-thread-addressing-",
            )
                .toAbsolutePath()
        val encoder =
            object :
                VexLifeVolatileDenseSemanticBackend.Encoder {
                override val representationBindingRef =
                    "semantic.test.thread-addressing"
                override val dimension =
                    2

                override fun encodeSources(
                    texts: List<String>,
                ): List<FloatArray> =
                    texts.map {
                        floatArrayOf(
                            1f,
                            0f,
                        )
                    }

                override fun encodeQuery(
                    queryTerms: List<String>,
                ): FloatArray =
                    floatArrayOf(
                        1f,
                        0f,
                    )
            }
        val threadRef =
            "thread.self-development.file-backed-preview-a"

        try {
            val first =
                VexLifeFileBackedDenseSemanticBackend(
                    productHome = productHome,
                    encoder = encoder,
                    secretSource = {
                        ByteArray(
                            32,
                        ) {
                            11
                        }
                    },
                )
            val generation =
                VexLifeContinuitySourceLocator.Generation(
                    schemaVersion =
                        VexLifeContinuitySourceLocator.GenerationSchema,
                    threadRef =
                        threadRef,
                    sourceConversationHeadSha256 = null,
                    sourceConversationSequence = null,
                    fingerprintBindingRef =
                        first.fingerprintBindingRef,
                    sourceEventCount = 0,
                    completedTurnCount = 0,
                    canonicalCompletedTurnCount = 0,
                    entries = emptyList(),
                )
            first.replaceWithSemanticSources(
                generation = generation,
                sourceContents = emptyList(),
            )

            val reloaded =
                VexLifeFileBackedDenseSemanticBackend(
                    productHome = productHome,
                    encoder = encoder,
                    secretSource = {
                        ByteArray(
                            32,
                        ) {
                            99
                        }
                    },
                )
            val ready =
                assertIs<VexLifeContinuitySourceLocator.BackendLoad.Ready>(
                    reloaded.load(),
                )
            assertEquals(
                threadRef,
                ready.generation.threadRef,
            )
            assertEquals(
                null,
                ready.generation.sourceConversationHeadSha256,
            )
            assertEquals(
                first.fingerprintBindingRef,
                reloaded.fingerprintBindingRef,
            )
        } finally {
            productHome
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
