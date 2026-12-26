package us.myong.openhealth.domain.port

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.MemberId
import us.myong.openhealth.domain.model.NoteContent
import us.myong.openhealth.domain.model.PersonalNote
import us.myong.openhealth.domain.model.PersonalNoteId
import us.myong.openhealth.domain.model.PersonalProfile
import us.myong.openhealth.domain.model.ProfileDetails
import us.myong.openhealth.domain.model.immutableListOf
import java.time.Instant

class PagingTest :
    FunSpec({
        test("legacy repositories filter by member before slicing and preserve versions and source order") {
            val owner = PersonalProfile(details = ProfileDetails("owner"))
            val other = PersonalProfile(details = ProfileDetails("other"))
            val notes =
                listOf(owner, other, owner).mapIndexed { index, profile ->
                    val note =
                        PersonalNote(
                            profile = profile,
                            content = NoteContent("sample $index"),
                            createdAt = Instant.EPOCH,
                        )
                    Versioned(note, index.toLong())
                }
            val repository =
                object : PersonalNoteRepository {
                    override fun forMember(memberId: MemberId) = notes.filter { it.aggregate.memberId == memberId }

                    override fun find(id: PersonalNoteId) = notes.find { it.aggregate.id == id }

                    override fun insert(aggregate: PersonalNote): Nothing = error("unexpected insert")

                    override fun update(snapshot: Versioned<PersonalNote>): Nothing = error("unexpected update")
                }
            val last = repository.forMember(owner.memberId, PageRequest(2, 1))
            last.totalItems shouldBe 2L
            last.items.single() shouldBe notes.last()
            repository.forMember(other.memberId, PageRequest(2, 1)).items.isEmpty() shouldBe true
        }

        test("invalid page positions, sizes and contradictory counts are rejected") {
            for (invalid in listOf(0, -1, Int.MIN_VALUE)) {
                shouldThrow<IllegalArgumentException> { PageRequest(invalid, 1) }
                shouldThrow<IllegalArgumentException> { PageRequest(1, invalid) }
            }
            val second = PageRequest(2, 1)
            shouldThrow<IllegalArgumentException> { PageResult(second, immutableListOf<Int>(), -1) }
            shouldThrow<IllegalArgumentException> { PageResult(second, immutableListOf(3), 1) }
            shouldThrow<IllegalArgumentException> { PageResult(second, immutableListOf(3, 4), 3) }
        }

        test("a filtered count cannot hide missing rows on the first, middle or final page") {
            val empty = immutableListOf<Int>()
            shouldThrow<IllegalArgumentException> { PageResult(PageRequest(1, 2), empty, 1) }
            shouldThrow<IllegalArgumentException> { PageResult(PageRequest(2, 2), immutableListOf(3), 5) }
            shouldThrow<IllegalArgumentException> { PageResult(PageRequest(3, 2), empty, 5) }
            PageResult(PageRequest(3, 2), empty, 4).hasNext shouldBe false
        }

        test("a page is a defensive snapshot and mapping keeps its position and filtered count") {
            val source = mutableListOf(1, 2, 3, 4, 5)
            val page = source.page(PageRequest(2, 2))
            source.clear()
            page.items shouldBe listOf(3, 4)
            page.totalPages shouldBe 3L
            page.hasNext shouldBe true
            page.hasPrevious shouldBe true
            page.map { it.toString() } shouldBe PageResult(page.request, immutableListOf("3", "4"), 5)
        }

        test("all ordered pages reconstruct the snapshot once including exact and partial ends") {
            for (count in 0..25) {
                val source = List(count) { it }
                for (size in 1..10) {
                    val pages = (count + size - 1) / size
                    val results = (1..pages + 1).map { source.page(PageRequest(it, size)) }
                    results.flatMap { it.items } shouldBe source
                    results.last().items.isEmpty() shouldBe true
                    results.forEach {
                        it.totalPages shouldBe pages.toLong()
                        it.hasNext shouldBe (it.request.number < pages)
                        it.hasPrevious shouldBe (it.request.number > 1 && pages > 0)
                    }
                }
            }
        }

        test("large offsets and counts do not wrap, clamp or allocate skipped rows") {
            val far = PageRequest(Int.MAX_VALUE, Int.MAX_VALUE)
            far.offset shouldBe (Int.MAX_VALUE - 1L) * Int.MAX_VALUE
            listOf(1).page(far) shouldBe PageResult(far, immutableListOf<Int>(), 1)
            PageResult(PageRequest(1, 2), immutableListOf(1, 2), Long.MAX_VALUE).totalPages shouldBe
                Long.MAX_VALUE / 2 + 1
        }
    })
