package us.myong.openhealth.domain.model

import java.time.Instant

public typealias SubscriptionId = Id<Subscription>

public enum class SubscriptionStatus { REQUESTED, ACTIVE, ERROR, OFF }

public enum class SubscriptionChannel { REST_HOOK, WEBSOCKET, EMAIL, SMS, MESSAGE }

public class Subscription(
    id: SubscriptionId = SubscriptionId(),
    public val status: SubscriptionStatus,
    public val reason: String,
    public val criteria: String,
    public val channel: SubscriptionChannel,
    public val endpoint: Namespace? = null,
    public val end: Instant? = null,
    public val payloadType: Code? = null,
) : AggregateRoot<Subscription>(id) {
    init {
        require(reason.isNotBlank())
        require(criteria.isNotBlank())
    }
}
