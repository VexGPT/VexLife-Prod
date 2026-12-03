package vexlife.companion

/**
 * Stable source-addressable identities for the canonical Direct Personal Companion behavior
 * traversals.
 *
 * Meaning remains owned by [SourcePath]. These enum values own only durable source identity so
 * implementation and tests can point back to the expected human/Vex relationship without copying
 * its prose.
 */
enum class DirectPersonalCompanionTraversal(
    val ref: String,
) {
    CPC_T01("CPC-T01"),
    CPC_T02("CPC-T02"),
    CPC_T03("CPC-T03"),
    CPC_T04("CPC-T04"),
    CPC_T05("CPC-T05"),
    CPC_T06("CPC-T06"),
    CPC_T07("CPC-T07"),
    CPC_T08("CPC-T08"),
    CPC_T09("CPC-T09"),
    CPC_T10("CPC-T10"),
    CPC_T11("CPC-T11"),
    CPC_T12("CPC-T12"),
    CPC_T13("CPC-T13"),
    ;

    val sourceRef: String
        get() =
            SourcePath +
                "#" +
                ref.lowercase()

    companion object {
        const val SourcePath =
            "docs/foundation/DIRECT-PERSONAL-COMPANION.md"
    }
}

/**
 * Source-only link from an implementation/test surface back to one or more canonical behavior
 * traversals.
 *
 * This annotation means "this source participates in these traversals." It does not claim that one
 * annotated site owns the traversal or proves it completely.
 */
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
)
@Retention(
    AnnotationRetention.SOURCE,
)
annotation class DirectPersonalCompanionTraversalRef(
    vararg val value: DirectPersonalCompanionTraversal,
)

// [VXG RealForever]
