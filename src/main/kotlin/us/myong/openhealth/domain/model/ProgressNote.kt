package us.myong.openhealth.domain.model

import java.time.LocalDate

public typealias ProgressNoteId = Id<ProgressNote>

public enum class NoteType(
    public val code: String,
) {
    INITIAL("initial"),
    PROGRESS("progress"),
    FOLLOW_UP("followup"),
    CONSULTATION("consultation"),
    PROCEDURE("procedure"),
    DISCHARGE("discharge"),
}

public data class SoapNote(
    public val subjective: String? = null,
    public val objective: String? = null,
    public val assessment: String? = null,
    public val plan: String? = null,
) {
    init {
        val sections = listOfNotNull(subjective, objective, assessment, plan)
        require(sections.isNotEmpty() && sections.none(String::isBlank))
    }
}

public data class SignedNote(
    public val version: Long,
    public val content: SoapNote,
    public val author: PractitionerId,
    public val context: ActionContext,
    public val amendmentReason: CodeableConcept? = null,
) {
    init {
        require(version > 0 && (version == 1L) == (amendmentReason == null))
        context.requireHuman()
    }
}

public class ProgressNote(
    id: ProgressNoteId = ProgressNoteId(),
    public val patientId: PatientId,
    public val conditionId: MemberConditionId,
    public val date: LocalDate,
    public val type: NoteType = NoteType.PROGRESS,
    public val encounterId: EncounterId? = null,
    public val providerName: String? = null,
    public val hospitalName: String? = null,
    public val attending: DoctorAssignment? = null,
) : AggregateRoot<ProgressNote>(id) {
    init {
        require(attending == null || attending.on == date)
        require(providerName == null || providerName.isNotBlank())
        require(hospitalName == null || hospitalName.isNotBlank())
    }

    public var versions: ImmutableList<SignedNote> = immutableListOf()
        private set

    public fun sign(
        content: SoapNote,
        author: PractitionerId,
        context: ActionContext,
    ): SignedNote {
        check(versions.isEmpty())
        val signed = SignedNote(1, content, author, context)
        versions = immutableListOf(signed)
        return signed
    }

    public fun amend(
        expectedVersion: Long,
        content: SoapNote,
        author: PractitionerId,
        context: ActionContext,
        reason: CodeableConcept,
    ): SignedNote {
        val previous = checkNotNull(versions.lastOrNull())
        check(expectedVersion == previous.version)
        require(context.recordedAt >= previous.context.recordedAt && content != previous.content)
        require(versions.none { it.context.requestId == context.requestId })
        val signed = SignedNote(previous.version + 1, content, author, context, reason)
        versions = ImmutableList(versions + signed)
        return signed
    }
}
