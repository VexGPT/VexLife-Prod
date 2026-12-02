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
 * to answer whether Product truth was observed, changed, became unavailable, or recovered. Concrete
 * consumers may also declare bounded named identity dimensions (for example a selected coordinate)
 * so whole-projection meaning change is not confused with one consumer-relevant relationship change.
 *
 * It is not an event ledger and does not own effect retry policy. Feature code may use the emitted
 * relationship transition to decide whether a bounded Control retry or projection refresh is lawful.
 */
internal object VexWebProjectionConvergenceRelay {
    fun runtimeJavascript(): String =
        """
        const createProjectionConvergenceRelay = (
          relayRef,
          identityOfCurrentProjection,
          dimensionsOfCurrentProjection = () => ({})
        ) => {
          if (!relayRef) throw new Error('projection convergence relayRef is required');
          if (typeof identityOfCurrentProjection !== 'function') {
            throw new Error('projection convergence identity function is required');
          }
          if (typeof dimensionsOfCurrentProjection !== 'function') {
            throw new Error('projection convergence dimensions function is required');
          }

          const normalizedDimensions = () => {
            const dimensions =
              dimensionsOfCurrentProjection() ?? {};
            return Object.freeze(
              Object.fromEntries(
                Object.entries(dimensions)
                  .map(([dimensionRef, identity]) => [
                    String(dimensionRef),
                    identity == null ? null : String(identity)
                  ])
              )
            );
          };

          let current = Object.freeze({
            relayRef: String(relayRef),
            state: 'UNOBSERVED',
            transition: 'INITIAL',
            observedIdentity: null,
            observedDimensions: Object.freeze({}),
            changedDimensions: Object.freeze([]),
            sourceRef: null
          });

          const snapshot = (error = null) => {
            const meaningChanged =
              current.transition === 'OBSERVED_CHANGED' ||
              current.transition === 'RECOVERED_CHANGED';
            const recovered =
              current.transition === 'RECOVERED_INITIAL' ||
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
            const nextDimensions =
              normalizedDimensions();
            const changedDimensions =
              prior.observedIdentity == null
                ? []
                : Array.from(
                    new Set([
                      ...Object.keys(prior.observedDimensions ?? {}),
                      ...Object.keys(nextDimensions)
                    ])
                  )
                    .filter(
                      (dimensionRef) =>
                        (prior.observedDimensions ?? {})[dimensionRef] !==
                        nextDimensions[dimensionRef]
                    )
                    .sort();
            const changed =
              prior.observedIdentity != null &&
              prior.observedIdentity !== String(nextIdentity);
            const transition =
              prior.state === 'UNOBSERVED'
                ? 'OBSERVED_INITIAL'
                : prior.state === 'UNAVAILABLE'
                  ? (
                      prior.observedIdentity == null
                        ? 'RECOVERED_INITIAL'
                        : (changed ? 'RECOVERED_CHANGED' : 'RECOVERED_UNCHANGED')
                    )
                  : (changed ? 'OBSERVED_CHANGED' : 'OBSERVED_UNCHANGED');

            current = Object.freeze({
              relayRef: String(relayRef),
              state: 'CURRENT',
              transition,
              observedIdentity: String(nextIdentity),
              observedDimensions: nextDimensions,
              changedDimensions: Object.freeze(changedDimensions),
              sourceRef: String(sourceRef ?? 'UNKNOWN')
            });
            return snapshot();
          };

          const markUnavailable = (sourceRef, error) => {
            const transition =
              current.state === 'UNAVAILABLE'
                ? 'STILL_UNAVAILABLE'
                : current.state === 'UNOBSERVED'
                  ? 'INITIAL_OBSERVATION_UNAVAILABLE'
                  : 'BECAME_UNAVAILABLE';
            current = Object.freeze({
              relayRef: String(relayRef),
              state: 'UNAVAILABLE',
              transition,
              observedIdentity: current.observedIdentity,
              observedDimensions: current.observedDimensions,
              changedDimensions: Object.freeze([]),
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
