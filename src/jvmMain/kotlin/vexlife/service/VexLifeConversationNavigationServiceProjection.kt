package vexlife.service

/**
 * Read-only Product-service projection of the current Conversation navigation relationship.
 *
 * Navigation, title and historical-reach truth remain with their existing owners. The service host
 * carries their typed joined projection only so currentness can remain observable without creating
 * a second semantic owner.
 */
internal class VexLifeConversationNavigationServiceProjection(
    private val host: VexLifeConversationServiceHost,
) {
    fun project():
        VexLifeProdServiceContract.ConversationNavigationProjection =
        host.navigationProjection()
}

// [VXG RealForever]
