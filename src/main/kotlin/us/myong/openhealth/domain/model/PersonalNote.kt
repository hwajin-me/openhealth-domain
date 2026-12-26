package us.myong.openhealth.domain.model

import java.time.Instant

public typealias PersonalNoteId = Id<PersonalNote>

public data class NoteContent(
    public val text: String,
    public val title: String? = null,
    public val category: Code? = null,
) {
    init {
        require(text.isNotBlank() && (title == null || title.isNotBlank()))
    }
}

/** A private journal entry is distinct from a signed clinical progress note. */
public class PersonalNote(
    id: PersonalNoteId = PersonalNoteId(),
    profile: PersonalProfile,
    content: NoteContent,
    createdAt: Instant,
) : AggregateRoot<PersonalNote>(id) {
    public val memberId: MemberId = profile.memberId
    public val createdAt: Instant = createdAt
    public var changedAt: Instant = createdAt
        private set
    public var content: NoteContent = content
        private set
    public var version: Long = 1
        private set
    public var document: DocumentReferenceId? = null
        private set
    public var summary: AIAnalysisArtifactId? = null
        private set
    public val revision: RecordVersion get() = RecordVersion(reference(), version)

    init {
        check(profile.active)
    }

    public fun revise(
        profile: PersonalProfile,
        replacement: NoteContent,
        at: Instant,
    ) {
        profile.requireMember(memberId)
        advance(at)
        content = replacement
    }

    public fun attach(
        profile: PersonalProfile,
        reference: DocumentReference,
        at: Instant,
    ) {
        profile.requireMember(memberId)
        require(reference.patientId == profile.subject().patientId && reference.status == DocumentStatus.CURRENT)
        require(reference.created?.isAfter(at) != true)
        advance(at)
        document = reference.id
    }

    public fun linkSummary(
        profile: PersonalProfile,
        artifact: AIAnalysisArtifact,
    ) {
        profile.requireMember(memberId)
        require(artifact.patientId == profile.subject().patientId && artifact.createdAt >= changedAt)
        require(artifact.evidence.any { it.source == revision })
        check(summary == null || summary == artifact.id)
        summary = artifact.id
    }

    private fun advance(at: Instant) {
        require(at >= changedAt)
        version = Math.incrementExact(version)
        changedAt = at
        summary = null
    }
}
