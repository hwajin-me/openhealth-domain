package us.myong.openhealth.domain.model

import java.time.Duration
import java.time.OffsetDateTime

public typealias FastingSessionId = Id<FastingSession>

public class FastingSession(
    id: FastingSessionId = FastingSessionId(),
    profile: PersonalProfile,
    public val start: OffsetDateTime,
    public val target: Duration? = null,
    public val notes: String? = null,
) : AggregateRoot<FastingSession>(id) {
    public val subject: PersonalSubject = profile.subject()
    public var window: TimeWindow? = null
        private set
    public val targetReached: Boolean?
        get() = target?.let { goal -> window?.let { it.duration >= goal } }

    init {
        require(target == null || (!target.isNegative && !target.isZero))
        require(notes == null || notes.isNotBlank())
    }

    public fun finish(
        profile: PersonalProfile,
        end: OffsetDateTime,
    ) {
        profile.requireOwner(subject)
        check(window == null)
        window = TimeWindow(start, end)
    }
}
