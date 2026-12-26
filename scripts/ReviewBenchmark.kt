import us.myong.openhealth.domain.model.AIAnalysisJob
import us.myong.openhealth.domain.model.AIAnalysisJobId
import us.myong.openhealth.domain.model.AIInputReference
import us.myong.openhealth.domain.model.AIModel
import us.myong.openhealth.domain.model.AIProgress
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.DicomUid
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.ImagingFrame
import us.myong.openhealth.domain.model.ImagingInstance
import us.myong.openhealth.domain.model.ImagingModality
import us.myong.openhealth.domain.model.ImagingSeries
import us.myong.openhealth.domain.model.ImagingStudy
import us.myong.openhealth.domain.model.ImagingStudyId
import us.myong.openhealth.domain.model.ImagingStudyStatus
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.model.ImportBatch
import us.myong.openhealth.domain.model.ImportBatchId
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.SourceRecordKey
import us.myong.openhealth.domain.model.immutableListOf
import java.time.Instant
import kotlin.system.measureNanoTime

// Synthetic, standalone comparison. No wall-clock assertions in the unit suite.
private val patient = PatientId("synthetic")
private val studyId = ImagingStudyId("synthetic")
private val provider = Namespace("urn:example:test")
private val sop = Coding(Code("1.2.840.10008.5.1.4.1.1.2"))
private val instances = (1..10_000).map { ImagingInstance(DicomUid("1.2.1.$it"), sop, frames = 2) }
private val seriesId = DicomUid("1.2.1")
private val frames = (1..2_000).map { ImagingFrame(studyId, seriesId, instances[(it * 37) % 10_000].uid, 2) }
private val keys = (1..2_000).map { SourceRecordKey(provider, Observation::class, it.toString(), patient) }

private fun imaging(): Int {
    val group = ImagingSeries(seriesId, ImagingModality.CT.coding(), ImmutableList(instances))
    val study =
        ImagingStudy(
            studyId,
            patient,
            ImagingStudyStatus.AVAILABLE,
            DicomUid("1.2"),
            series = immutableListOf(group),
        )
    return frames.count(study::contains)
}

private fun imports(): Int {
    val batch = ImportBatch(ImportBatchId("trial"), provider, Identifier("synthetic"))
    var sum = 0
    for (key in keys) {
        batch.classify(key, "same")
        sum += batch.counts().total + batch.counts(Observation::class).created
    }
    return sum
}

private fun progressEvents(): Int {
    val job =
        AIAnalysisJob(
            AIAnalysisJobId("benchmark"), patient, Code("timeline"), AIModel(Code("local"), "test"),
            AIInputReference(patient, provider, Code("example")), Instant.EPOCH,
        )
    job.claim(Instant.EPOCH)
    val attempt = job.request().attempt
    val phase = Code("analysis")
    for (step in 1..4096) {
        job.reportProgress(attempt, AIProgress(phase, step, 4096, Instant.EPOCH))
    }
    val snapshot = job.pendingEvents
    job.acknowledge(snapshot)
    check(job.pendingEvents.isEmpty())
    return snapshot.size
}

private fun measure(name: String, expected: Int, run: () -> Int) {
    repeat(3) { check(run() == expected) }
    val times = List(7) { measureNanoTime { check(run() == expected) } / 1e6 }.sorted()
    println("$name result=$expected ms median=${times[3]} range=${times.first()}..${times.last()}")
}

fun main() {
    measure("frame", 2_000, ::imaging)
    measure("counts", 4_002_000, ::imports)
    measure("events", 4_097, ::progressEvents)
}
