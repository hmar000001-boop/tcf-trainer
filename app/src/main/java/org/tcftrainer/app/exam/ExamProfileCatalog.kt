package org.tcftrainer.app.exam

/** Single registry of profiles shipped by this application. */
object ExamProfileCatalog {
    val all: List<ExamProfile> = listOf(
        TcfCanadaProfile.profile,
        TcfToutPublicProfile.profile,
    )

    fun findById(id: String): ExamProfile? = all.firstOrNull { it.id == id }
}
