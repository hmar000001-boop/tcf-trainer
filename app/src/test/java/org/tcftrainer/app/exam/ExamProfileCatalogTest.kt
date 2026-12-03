package org.tcftrainer.app.exam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tcftrainer.app.content.ExerciseCatalog

class ExamProfileCatalogTest {
    @Test
    fun `only the two agreed profiles are registered`() {
        assertEquals(setOf("tcf-canada", "tcf-tout-public"), ExamProfileCatalog.all.map { it.id }.toSet())
        assertEquals(2, ExamProfileCatalog.all.size)
    }

    @Test
    fun `TCF Canada has four compulsory sections and 167 minutes`() {
        val profile = ExamProfileCatalog.findById("tcf-canada")
        assertNotNull(profile)
        requireNotNull(profile)
        assertEquals(4, profile.sections.size)
        assertTrue(profile.sections.all { it.mode == SectionMode.REQUIRED })
        assertEquals(167, profile.requiredDurationMinutes)
        assertEquals(0, profile.optionalDurationMinutes)
        assertEquals(39, profile.sections.first { it.skill == ExamSkill.LISTENING }.questionCount)
        assertEquals(39, profile.sections.first { it.skill == ExamSkill.READING }.questionCount)
    }

    @Test
    fun `TCF tout public has three compulsory and two optional sections`() {
        val profile = ExamProfileCatalog.findById("tcf-tout-public")
        assertNotNull(profile)
        requireNotNull(profile)
        assertEquals(5, profile.sections.size)
        assertEquals(3, profile.sections.count { it.mode == SectionMode.REQUIRED })
        assertEquals(2, profile.sections.count { it.mode == SectionMode.OPTIONAL })
        assertEquals(85, profile.requiredDurationMinutes)
        assertEquals(72, profile.optionalDurationMinutes)
        assertEquals(18, profile.sections.first { it.skill == ExamSkill.LANGUAGE_STRUCTURES }.questionCount)
    }


    @Test
    fun `section timings and task preparation values match the published profile contract`() {
        val canada = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))
        val canadaWriting = canada.sections.first { it.skill == ExamSkill.WRITING }
        val canadaSpeaking = canada.sections.first { it.skill == ExamSkill.SPEAKING }
        assertEquals(60, canadaWriting.durationMinutes)
        assertEquals(3, canadaWriting.taskCount)
        assertEquals(12, canadaSpeaking.durationMinutes)
        assertEquals(3, canadaSpeaking.taskCount)
        assertEquals(2, canadaSpeaking.preparationMinutes)

        val toutPublic = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        val toutPublicWriting = toutPublic.sections.first { it.skill == ExamSkill.WRITING }
        val toutPublicSpeaking = toutPublic.sections.first { it.skill == ExamSkill.SPEAKING }
        assertEquals(60, toutPublicWriting.durationMinutes)
        assertEquals(SectionMode.OPTIONAL, toutPublicWriting.mode)
        assertEquals(12, toutPublicSpeaking.durationMinutes)
        assertEquals(SectionMode.OPTIONAL, toutPublicSpeaking.mode)
        assertEquals(2, toutPublicSpeaking.preparationMinutes)
    }

    @Test
    fun `profile lookup is case-sensitive and unknown profiles are not silently substituted`() {
        assertNull(ExamProfileCatalog.findById("TCF-CANADA"))
        assertNull(ExamProfileCatalog.findById("tcf-quebec"))
    }


    @Test
    fun `TCF Canada grammar is supplementary practice rather than an exam section`() {
        val canada = requireNotNull(ExamProfileCatalog.findById("tcf-canada"))

        assertEquals(setOf(ExamSkill.LANGUAGE_STRUCTURES), canada.supplementaryPracticeSkills)
        assertTrue(canada.sections.none { it.skill == ExamSkill.LANGUAGE_STRUCTURES })
        assertTrue(ExerciseCatalog.forProfile(canada).any { it.skill == ExamSkill.LANGUAGE_STRUCTURES })

        val toutPublic = requireNotNull(ExamProfileCatalog.findById("tcf-tout-public"))
        assertTrue(toutPublic.supplementaryPracticeSkills.isEmpty())
    }

    @Test
    fun `each profile exposes an HTTPS official source`() {
        assertTrue(ExamProfileCatalog.all.all { it.sourceUrl.startsWith("https://") })
        assertTrue(ExamProfileCatalog.all.all { it.verifiedOn == "2026-12-02" })
    }
}
