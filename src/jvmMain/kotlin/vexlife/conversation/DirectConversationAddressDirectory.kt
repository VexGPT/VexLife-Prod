package vexlife.conversation

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Read-only verified directory projection over direct Conversation addresses.
 *
 * This component stores nothing and owns no Conversation truth. It exists so consumers that start
 * from thread identity (Archives, Memory source descent, restart recovery) can recover the exact
 * thread/channel pair without trusting a filesystem directory name or a presentation label.
 *
 * The historical direct Conversation is source-owned by [DirectConversationIdentity] and therefore
 * remains available even when no address.json exists. New addressed conversations are admitted only
 * through hash-validated [DirectConversationStore.AddressRecord] source.
 */
object DirectConversationAddressDirectory {
    data class Binding(
        val threadRef: String,
        val channelRef: String,
        val source: String,
        val formedAt: String?,
    )

    const val SourceLegacyIdentity =
        "LEGACY_DIRECT_IDENTITY"

    const val SourceMaterializedAddress =
        "MATERIALIZED_ADDRESS"

    fun resolve(
        productHome: Path,
        threadRef: String,
    ): Binding? {
        requirePortableRef(
            threadRef,
            "threadRef",
        )
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation address directory requires one current canonical VexLife Home"
            }

        if (
            VexLifeConversationRetirementFrontier.readCurrent(
                productHome = home,
                threadRef = threadRef,
            ) !=
            null
        ) {
            return null
        }

        if (
            threadRef ==
                DirectConversationIdentity.ThreadRef
        ) {
            val materialized =
                DirectConversationStore(
                    productHome = home,
                    threadRef = DirectConversationIdentity.ThreadRef,
                    channelRef = DirectConversationIdentity.ChannelRef,
                )
                    .readMaterializedAddress()

            return Binding(
                threadRef = DirectConversationIdentity.ThreadRef,
                channelRef = DirectConversationIdentity.ChannelRef,
                source =
                    if (
                        materialized ==
                            null
                    ) {
                        SourceLegacyIdentity
                    } else {
                        SourceMaterializedAddress
                    },
                formedAt =
                    materialized
                        ?.formedAt,
            )
        }

        val raw =
            VexDurableContractFile.read<DirectConversationStore.AddressRecord>(
                ownedRoot = home,
                path =
                    VexOwnedPath.resolveInside(
                        home,
                        "conversations/" +
                            current.manifest.currentCompanionLineageRef +
                            "/" +
                            threadRef +
                            "/address.json",
                    ),
            )
                ?: return null

        val verified =
            requireNotNull(
                DirectConversationStore(
                    productHome = home,
                    threadRef = threadRef,
                    channelRef = raw.channelRef,
                )
                    .readMaterializedAddress(),
            ) {
                "materialized Conversation address disappeared during verification"
            }

        return Binding(
            threadRef = verified.threadRef,
            channelRef = verified.channelRef,
            source = SourceMaterializedAddress,
            formedAt = verified.formedAt,
        )
    }

    fun list(
        productHome: Path,
        limit: Int = 1000,
    ): List<Binding> {
        require(
            limit in
                1..1000,
        ) {
            "Conversation address directory limit must be 1..1000"
        }
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation address directory requires one current canonical VexLife Home"
            }
        val root =
            VexOwnedPath.resolveInside(
                home,
                "conversations/" +
                    current.manifest.currentCompanionLineageRef,
            )

        val bindings =
            mutableListOf<Binding>()
        resolve(
            productHome = home,
            threadRef = DirectConversationIdentity.ThreadRef,
        )
            ?.let(
                bindings::add,
            )

        if (
            VexOwnedPath.observeDirectory(
                home,
                root,
            ) !=
            VexOwnedPath.DirectoryState.Missing
        ) {
            Files.list(
                root,
            )
                .use {
                    stream ->
                    stream
                        .filter {
                            candidate ->
                            Files.isDirectory(
                                candidate,
                                LinkOption.NOFOLLOW_LINKS,
                            ) &&
                                !Files.isSymbolicLink(
                                    candidate,
                                )
                        }
                        .map {
                            it.fileName
                                .toString()
                        }
                        .filter {
                            it !=
                                DirectConversationIdentity.ThreadRef
                        }
                        .sorted()
                        .limit(
                            limit.toLong(),
                        )
                        .forEach {
                            thread ->
                            resolve(
                                productHome = home,
                                threadRef = thread,
                            )
                                ?.let(
                                    bindings::add,
                                )
                        }
                }
        }

        return bindings
            .distinctBy(
                Binding::threadRef,
            )
            .sortedBy(
                Binding::threadRef,
            )
            .take(
                limit,
            )
    }

    private fun requirePortableRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[a-z0-9](?:[a-z0-9._-]{0,126}[a-z0-9])?",
                ),
            ),
        ) {
            "$label must be one lowercase portable canonical ref"
        }
    }
}

// [VXG RealForever]
