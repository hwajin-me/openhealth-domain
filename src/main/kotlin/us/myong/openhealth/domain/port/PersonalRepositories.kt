package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.ActivitySample
import us.myong.openhealth.domain.model.DailyCheckIn
import us.myong.openhealth.domain.model.Family
import us.myong.openhealth.domain.model.FastingSession
import us.myong.openhealth.domain.model.HydrationPlan
import us.myong.openhealth.domain.model.ImportBatch
import us.myong.openhealth.domain.model.MemberId
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.PersonalCollection
import us.myong.openhealth.domain.model.PersonalCollectionEnded
import us.myong.openhealth.domain.model.PersonalConnection
import us.myong.openhealth.domain.model.PersonalMetric
import us.myong.openhealth.domain.model.PersonalNote
import us.myong.openhealth.domain.model.PersonalProfile
import us.myong.openhealth.domain.model.PersonalProvider
import us.myong.openhealth.domain.model.PersonalSubject
import java.time.LocalDate

public interface ActivitySampleRepository : AggregateRepository<ActivitySample> {
    public fun on(
        patientId: PatientId,
        date: LocalDate,
    ): List<Versioned<ActivitySample>>

    public fun on(
        patientId: PatientId,
        date: LocalDate,
        request: PageRequest,
    ): PageResult<Versioned<ActivitySample>> = on(patientId, date).page(request)
}

/** Enforce unique non-null patient links across profiles, including inactive members. */
public interface PersonalProfileRepository : AggregateRepository<PersonalProfile> {
    public fun forPatient(patientId: PatientId): Versioned<PersonalProfile>?
}

public interface FamilyRepository : AggregateRepository<Family> {
    public fun forMember(memberId: MemberId): Versioned<Family>?
}

/** Store one connection per patient and provider, and one outcome per collection sequence. */
public interface PersonalConnectionRepository : AggregateRepository<PersonalConnection> {
    public fun forProvider(
        subject: PersonalSubject,
        provider: PersonalProvider,
    ): Versioned<PersonalConnection>?

    public fun history(
        subject: PersonalSubject,
        provider: PersonalProvider,
        afterSequence: Long,
        limit: Int,
    ): List<PersonalCollectionEnded>
}

/** Adapters look up access material separately. The batch must belong to this exact request. */
public fun interface PersonalCollector {
    public fun collect(request: PersonalCollection): ImportBatch
}

/** Updating an existing member/day must use its current version. */
public interface DailyCheckInRepository : AggregateRepository<DailyCheckIn> {
    public fun on(
        memberId: MemberId,
        date: LocalDate,
    ): Versioned<DailyCheckIn>?
}

public interface PersonalNoteRepository : AggregateRepository<PersonalNote> {
    public fun forMember(memberId: MemberId): List<Versioned<PersonalNote>>

    public fun forMember(
        memberId: MemberId,
        request: PageRequest,
    ): PageResult<Versioned<PersonalNote>> = forMember(memberId).page(request)
}

public interface PersonalMetricRepository : AggregateRepository<PersonalMetric> {
    public fun forSubject(subject: PersonalSubject): List<Versioned<PersonalMetric>>

    public fun forSubject(
        subject: PersonalSubject,
        request: PageRequest,
    ): PageResult<Versioned<PersonalMetric>> = forSubject(subject).page(request)
}

public interface HydrationPlanRepository : AggregateRepository<HydrationPlan> {
    public fun forSubject(subject: PersonalSubject): Versioned<HydrationPlan>?
}

/** Enforce one open fasting interval per subject across concurrent inserts. */
public interface FastingSessionRepository : AggregateRepository<FastingSession> {
    public fun openFor(subject: PersonalSubject): Versioned<FastingSession>?
}
