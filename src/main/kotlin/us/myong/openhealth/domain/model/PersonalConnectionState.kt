package us.myong.openhealth.domain.model

import java.time.Instant

/** A persisted collection can continue only with the same owner, registration and attempt. */
public data class PersonalConnectionState(
    public val id: PersonalConnectionId,
    public val subject: PersonalSubject,
    public val provider: PersonalProvider,
    public val grant: ConnectionGrant,
    public val activation: Long,
    public val current: PersonalCollection?,
    public val lastOutcome: PersonalCollectionEnded?,
    public val lastSuccessfulStart: Instant?,
    public val revokedAt: Instant?,
) {
    internal val lastChange: Instant

    init {
        require(activation > 0)
        val previous = lastOutcome?.collection
        for (run in listOfNotNull(current, previous)) {
            require(run.connectionId == id && run.subject == subject && run.provider == provider)
        }
        val lastTransition = maxOf(grant.authorizedAt, lastOutcome?.endedAt ?: grant.authorizedAt)
        val expectedCursor =
            if (lastOutcome?.status == CollectionStatus.COMPLETED) lastOutcome.collection.startedAt else previous?.since
        // A new grant after revocation or profile deactivation may reset the cursor, even at the same instant.
        val canReset = lastOutcome != null && grant.authorizedAt >= lastOutcome.endedAt
        require(lastSuccessfulStart == expectedCursor || (lastSuccessfulStart == null && canReset))
        // A later authorization may have different expiry and scheduling rules from the previous grant.
        if (lastOutcome != null && !canReset) {
            requirePermittedStart(lastOutcome.collection)
            if (lastOutcome.counts != null) {
                require(grant.expiresAt?.let { lastOutcome.endedAt < it } != false)
            }
        }
        if (current != null) {
            require(current.batchId != previous?.batchId)
            require(revokedAt == null && current.startedAt >= lastTransition)
            require(current.sequence - 1 == (previous?.sequence ?: 0L))
            require(current.since == lastSuccessfulStart)
            requirePermittedStart(current)
        }
        require(revokedAt == null || revokedAt >= lastTransition)
        lastChange = revokedAt ?: current?.startedAt ?: lastTransition
    }

    private fun requirePermittedStart(run: PersonalCollection) {
        require(run.startedAt >= grant.authorizedAt)
        require(run.trigger == CollectionTrigger.MANUAL || grant.automatic)
        require(grant.expiresAt?.let { run.startedAt < it } != false)
    }
}
