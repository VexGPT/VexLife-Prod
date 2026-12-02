package vexlife.web

/**
 * Browser-side Product-projection Convergence Relay runtime.
 *
 * This is one concrete VexArchitecture Relay realization for VexWeb currentness:
 *
 * authoritative Product projection identity
 * + prior accepted observation currentness
 * -> one relationship state / transition
 *
 * The Relay deliberately does not retain the Product projection itself. Product remains the source
 * of truth in the feature-owned browser state. The Relay retains only relationship metadata needed
 * to answer whether Product truth was observed, changed, became unavailable, or recovered.
 *
 * It is not an event ledger and does not own effect retry policy. Feature code may use the emitted
 * relationship transition to decide whether a bounded Control retry or projection refresh is lawful.
 */
internal object VexWebProjectionConvergenceRelay {
    fun runtimeJavascript(): String =
        """
        const createProjectionConvergenceRelay = (
          relayRef,
          identityOfCurrentProjection
        ) => {
          if (!relayRef) throw new Error('projection convergence relayRef is required');
          if (typeof identityOfCurrentProjection !== 'function') {
            throw new Error('projection convergence identity function is required');
          }

          let current = Object.freeze({
            relayRef: String(relayRef),
            state: 'UNOBSERVED',
            transition: 'INITIAL',
            observedIdentity: null,
            sourceRef: null
          });

          const snapshot = (error = null) => {
            const meaningChanged =
              current.transition === 'OBSERVED_CHANGED' ||
              current.transition === 'RECOVERED_CHANGED';
            const recovered =
              current.transition === 'RECOVERED_UNCHANGED' ||
              current.transition === 'RECOVERED_CHANGED';
            return Object.freeze({
              ...current,
              meaningChanged,
              recovered,
              error
            });
          };

          const acceptCurrent = (sourceRef) => {
            const nextIdentity =
              identityOfCurrentProjection();
            if (nextIdentity == null) {
              throw new Error(
                String(relayRef) + ' cannot accept current Product truth without identity'
              );
            }

            const prior = current;
            const changed =
              prior.observedIdentity != null &&
              prior.observedIdentity !== String(nextIdentity);
            const transition =
              prior.state === 'UNOBSERVED'
                ? 'OBSERVED_INITIAL'
                : prior.state === 'UNAVAILABLE'
                  ? (changed ? 'RECOVERED_CHANGED' : 'RECOVERED_UNCHANGED')
                  : (changed ? 'OBSERVED_CHANGED' : 'OBSERVED_UNCHANGED');

            current = Object.freeze({
              relayRef: String(relayRef),
              state: 'CURRENT',
              transition,
              observedIdentity: String(nextIdentity),
              sourceRef: String(sourceRef ?? 'UNKNOWN')
            });
            return snapshot();
          };

          const markUnavailable = (sourceRef, error) => {
            const transition =
              current.state === 'UNAVAILABLE'
                ? 'STILL_UNAVAILABLE'
                : 'BECAME_UNAVAILABLE';
            current = Object.freeze({
              relayRef: String(relayRef),
              state: 'UNAVAILABLE',
              transition,
              observedIdentity: current.observedIdentity,
              sourceRef: String(sourceRef ?? 'UNKNOWN')
            });
            return snapshot(error);
          };

          const observe = async (sourceRef, loadProjection) => {
            if (typeof loadProjection !== 'function') {
              throw new Error(
                String(relayRef) + ' observation requires a Product projection loader'
              );
            }
            try {
              await loadProjection();
              return acceptCurrent(sourceRef);
            } catch (error) {
              return markUnavailable(sourceRef, error);
            }
          };

          return Object.freeze({
            current: () => snapshot(),
            acceptCurrent,
            observe
          });
        };
        """.trimIndent()
}

// [VXG RealForever]
