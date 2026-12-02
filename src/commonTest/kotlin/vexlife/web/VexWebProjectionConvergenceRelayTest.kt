package vexlife.web

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VexWebProjectionConvergenceRelayTest {
    @Test
    fun runtimeOwnsCurrentnessTransitionWithoutOwningProductProjectionOrHistory() {
        val javascript =
            VexWebProjectionConvergenceRelay
                .runtimeJavascript()

        assertTrue(
            javascript.contains(
                "const createProjectionConvergenceRelay =",
            ) &&
                javascript.contains(
                    "current: () => snapshot()",
                ) &&
                javascript.contains(
                    "acceptCurrent",
                ) &&
                javascript.contains(
                    "observe",
                ),
        )
        for (
            transition in
            listOf(
                "OBSERVED_INITIAL",
                "OBSERVED_UNCHANGED",
                "OBSERVED_CHANGED",
                "INITIAL_OBSERVATION_UNAVAILABLE",
                "BECAME_UNAVAILABLE",
                "STILL_UNAVAILABLE",
                "RECOVERED_INITIAL",
                "RECOVERED_UNCHANGED",
                "RECOVERED_CHANGED",
            )
        ) {
            assertTrue(
                javascript.contains(
                    "'$transition'",
                ),
                "missing Product-projection convergence transition: $transition",
            )
        }
        assertTrue(
            javascript.contains(
                "meaningChanged",
            ) &&
                javascript.contains(
                    "recovered",
                ) &&
                javascript.contains(
                    "observedIdentity",
                ) &&
                javascript.contains(
                    "observedDimensions",
                ) &&
                javascript.contains(
                    "changedDimensions",
                ),
            "Relay output must expose relationship currentness and bounded changed dimensions rather than forcing consumers to re-derive them",
        )
        assertTrue(
            javascript.contains(
                "dimensionsOfCurrentProjection = () => ({})",
            ) &&
                javascript.contains(
                    "const normalizedDimensions = () =>",
                ) &&
                javascript.contains(
                    "changedDimensions: Object.freeze(changedDimensions)",
                ),
            "named identity dimensions must be generic Relay metadata rather than consumer-local comparison folklore",
        )
        assertTrue(
            javascript.contains(
                "current.state === 'UNOBSERVED'",
            ) &&
                javascript.contains(
                    "'INITIAL_OBSERVATION_UNAVAILABLE'",
                ) &&
                javascript.contains(
                    "prior.observedIdentity == null",
                ) &&
                javascript.contains(
                    "'RECOVERED_INITIAL'",
                ) &&
                javascript.contains(
                    "current.transition === 'RECOVERED_INITIAL'",
                ),
            "initial observation failure/recovery must not pretend a prior Product identity existed or hide that recovery from consumers",
        )
        assertFalse(
            javascript.contains(
                "projection:",
            ),
            "Relay must not retain the authoritative Product projection as a second truth store",
        )
        assertFalse(
            javascript.contains(
                "history",
            ) ||
                javascript.contains(
                    "ledger",
                ) ||
                javascript.contains(
                    "events:",
                ),
            "Projection convergence is current relationship truth, not an event/history owner",
        )
    }
}

// [VXG RealForever]
