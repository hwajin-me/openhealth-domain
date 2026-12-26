package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CareTest :
    FunSpec({

        val patient = PatientId("one")
        val code = CodeableConcept(text = "Example")
        val first = ClinicalTime.On(ClinicalDate(2025, 2))
        val next = ClinicalTime.On(ClinicalDate(2025, 3))

        test("encounter completion is atomic, time ordered and terminal") {
            val visit = Encounter(EncounterId("e"), patient, Coding(Code("TEST")))
            shouldThrow<IllegalStateException> { visit.finish(next) }
            visit.start(next)
            shouldThrow<IllegalArgumentException> { visit.finish(first) }
            visit.status shouldBe EncounterStatus.IN_PROGRESS
            visit.period?.end shouldBe null
            visit.finish(next) shouldBe EncounterFinished(visit.id, patient, next)
            visit.status shouldBe EncounterStatus.FINISHED
            shouldThrow<IllegalStateException> { visit.cancel() }
            shouldThrow<IllegalStateException> { visit.start(next) }
        }

        test("cancellation before arrival is terminal and active visits need a reason") {
            val planned = Encounter(EncounterId("planned"), patient, Coding(Code("TEST")))
            planned.cancel()
            planned.status shouldBe EncounterStatus.CANCELLED
            shouldThrow<IllegalStateException> { planned.arrive() }
            val active = Encounter(EncounterId("started"), patient, planned.classification)
            active.start(first)
            shouldThrow<IllegalStateException> { active.cancel() }
            active.cancel(code)
            active.status shouldBe EncounterStatus.CANCELLED
            active.cancellationReason shouldBe code
        }

        test("resolution cannot precede onset or coexist with active disease") {
            val condition = Condition(ConditionId("c"), patient, code, ConditionStatus.ACTIVE, onset = next)
            shouldThrow<IllegalArgumentException> { condition.resolve(first) }
            condition.status shouldBe ConditionStatus.ACTIVE
            condition.resolve(next)
            condition.status shouldBe ConditionStatus.RESOLVED
            condition.abatement shouldBe next
            shouldThrow<IllegalArgumentException> {
                Condition(condition.id, patient, code, ConditionStatus.RESOLVED, onset = next, abatement = first)
            }
            shouldThrow<IllegalArgumentException> {
                Condition(condition.id, patient, code, ConditionStatus.ACTIVE, abatement = next)
            }
            shouldThrow<IllegalArgumentException> {
                Condition(condition.id, patient, code, ConditionStatus.ACTIVE, ConditionVerification.ENTERED_IN_ERROR)
            }
        }

        test("allergy reactions require a manifestation and a valid record") {
            val id = AllergyIntoleranceId("a")
            val reaction = Reaction(immutableListOf(code), severity = ReactionSeverity.MILD)
            val allergy = AllergyIntolerance(id, patient, code, AllergyStatus.ACTIVE)
            allergy.recordReaction(reaction)
            allergy.reactions.single() shouldBe reaction
            shouldThrow<IllegalArgumentException> { Reaction(immutableListOf()) }
            shouldThrow<IllegalArgumentException> { AllergyIntolerance(id, patient, code, null) }
            val error = AllergyIntolerance(id, patient, code, null, AllergyVerification.ENTERED_IN_ERROR)
            shouldThrow<IllegalStateException> { error.recordReaction(reaction) }
        }

        test("a plan keeps only same-patient goal IDs and cannot change once completed") {
            val plan = CarePlan(CarePlanId("cp"), patient, RequestStatus.ACTIVE, CarePlanIntent.PLAN)
            val goal = Goal(GoalId("g"), patient, code, GoalStatus.ACTIVE)
            plan.include(goal)
            plan.include(goal)
            plan.goalIds.single() shouldBe goal.id
            shouldThrow<IllegalArgumentException> {
                plan.include(Goal(GoalId("g2"), PatientId("other"), code, GoalStatus.ACTIVE))
            }
            goal.complete(code)
            goal.status shouldBe GoalStatus.COMPLETED
            plan.schedule(PlannedActivity.Instruction(code))
            plan.complete()
            shouldThrow<IllegalStateException> { plan.schedule(PlannedActivity.Instruction(code)) }
            shouldThrow<IllegalArgumentException> {
                val target = GoalTarget(code, TargetValue.Flag(true), due = first.date)
                Goal(goal.id, patient, code, GoalStatus.PLANNED, immutableListOf(target), start = next.date)
            }
        }

        test("unperformed procedures, family history and insurance retain their own constraints") {
            shouldThrow<IllegalArgumentException> {
                Procedure(ProcedureId("p"), patient, code, ProcedureStatus.NOT_DONE, outcome = code)
            }
            shouldThrow<IllegalArgumentException> {
                FamilyMemberHistory(
                    FamilyMemberHistoryId("f"),
                    patient,
                    code,
                    FamilyHistoryStatus.PARTIAL,
                    vitalStatus = VitalStatus.Alive,
                    conditions = immutableListOf(RelativeCondition(code, contributedToDeath = true)),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Coverage(CoverageId("c"), patient, CoverageStatus.ACTIVE, immutableListOf())
            }
        }
    })
