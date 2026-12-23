package vexlife.release

/**
 * Resolves the locally known source SHA back to one intentionally published release identity.
 *
 * This is deliberately fail-closed: source alone can identify a release only when publication truth
 * has exactly one channel identity for that source. If Preview and Stable were both cut from the same
 * source, local application-version metadata is required before update comparison may continue.
 */
object VexLifeInstalledReleaseIdentity {
    enum class UnknownReason {
        SourceNotPublished,
        AmbiguousPublicationIdentity,
        DistributionIdentityUnresolved,
    }

    /** Local distribution evidence, independent of provider publication truth. */
    sealed interface Distribution {
        data object LegacySourceOnly : Distribution
        data object Held : Distribution
        data class Published(val identity: VexLifeReleaseIdentity.Value) : Distribution
    }

    sealed interface State {
        data class Identified(
            val identity: VexLifeReleaseIdentity.Value,
        ) : State

        data class Unknown(
            val reason: UnknownReason,
        ) : State
    }

    fun resolve(
        sourceSha: VexLifeReleaseIdentity.SourceSha,
        snapshot: VexLifePublishedReleaseObservation.Snapshot,
        distribution: Distribution = Distribution.LegacySourceOnly,
    ): State {
        when (distribution) {
            Distribution.Held -> return State.Unknown(UnknownReason.DistributionIdentityUnresolved)
            is Distribution.Published -> {
                if (distribution.identity.sourceSha != sourceSha ||
                    snapshot.releases.none { it.identity == distribution.identity }) {
                    return State.Unknown(UnknownReason.DistributionIdentityUnresolved)
                }
                return State.Identified(distribution.identity)
            }
            Distribution.LegacySourceOnly -> Unit
        }
        val matches =
            snapshot.releases
                .map(
                    VexLifeReleaseIdentity.Published::identity,
                )
                .filter {
                    it.sourceSha ==
                        sourceSha
                }
                .distinct()

        return when (matches.size) {
            0 ->
                State.Unknown(
                    UnknownReason.SourceNotPublished,
                )

            1 ->
                State.Identified(
                    matches.single(),
                )

            else ->
                State.Unknown(
                    UnknownReason.AmbiguousPublicationIdentity,
                )
        }
    }
}

// [VXG RealForever]
