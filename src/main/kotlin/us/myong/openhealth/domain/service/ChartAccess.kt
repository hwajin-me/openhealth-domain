package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.Consent
import us.myong.openhealth.domain.model.ConsentDecision
import us.myong.openhealth.domain.model.ConsentStatus
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.RecordHistory
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RecordState
import java.time.OffsetDateTime

public enum class ChartAudience { SELF, FAMILY, CARE_TEAM, ANALYSIS }

public data class ChartRead(
    public val patientId: PatientId,
    public val actor: RecordLink<*>,
    public val audience: ChartAudience,
    public val action: Coding,
    public val purpose: Coding,
    public val at: OffsetDateTime,
    public val scope: CodeableConcept,
)

/** Local chart projection policy. The adapter supplies the authenticated actor and records the read. */
public object ChartAccess {
    public fun allows(
        request: ChartRead,
        history: RecordHistory,
        consents: Collection<Consent>,
    ): Boolean {
        if (history.patientId != request.patientId || history.state != RecordState.CURRENT) return false
        if (request.audience == ChartAudience.SELF) {
            return request.actor == RecordLink(Patient::class, request.patientId)
        }
        var permitted = false
        for (consent in consents) {
            if (consent.status != ConsentStatus.ACTIVE || consent.patientId != history.patientId) continue
            if (consent.scope != request.scope || history.category !in consent.categories) continue
            for (rule in consent.provisions) {
                if (rule.actor != request.actor || !rule.action.matches(request.action)) continue
                if (!rule.purpose.matches(request.purpose)) continue
                val window = rule.validity
                if (window != null && (request.at.isBefore(window.start) || !request.at.isBefore(window.end))) continue
                if (rule.records.isNotEmpty() && history.record !in rule.records) continue
                if (rule.decision == ConsentDecision.DENY) return false
                if (!history.sensitive || history.record in rule.records) permitted = true
            }
        }
        return permitted
    }

    private fun Coding.matches(other: Coding): Boolean =
        system == other.system && code == other.code && (version == null || version == other.version)
}
