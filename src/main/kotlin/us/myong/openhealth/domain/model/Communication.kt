package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias CommunicationId = Id<Communication>

public sealed interface CommunicationContent {
    public data class Text(
        public val value: String,
    ) : CommunicationContent {
        init {
            require(value.isNotBlank())
        }
    }

    public data class Document(
        public val attachment: Attachment,
    ) : CommunicationContent

    public data class Reference(
        public val record: RecordLink<*>,
    ) : CommunicationContent
}

public class Communication(
    id: CommunicationId = CommunicationId(),
    public val status: EventStatus,
    public val patientId: PatientId? = null,
    public val encounterId: EncounterId? = null,
    public val sender: RecordLink<*>? = null,
    public val recipients: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val payload: ImmutableList<CommunicationContent> = immutableListOf(),
    public val sent: OffsetDateTime? = null,
    public val received: OffsetDateTime? = null,
    public val basedOn: ImmutableList<CommunicationRequestId> = immutableListOf(),
    public val priority: RequestPriority? = null,
) : AggregateRoot<Communication>(id) {
    init {
        require(sent == null || received == null || !received.isBefore(sent))
    }
}
