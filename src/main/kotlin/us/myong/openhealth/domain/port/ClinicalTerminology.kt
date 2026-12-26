package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.Canonical
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.TermValidation

/** Resolve the supplied system and version against the issuing catalog, optionally within a value set. */
public fun interface ClinicalTerminology {
    public fun validate(
        coding: Coding,
        valueSet: Canonical?,
    ): TermValidation
}
