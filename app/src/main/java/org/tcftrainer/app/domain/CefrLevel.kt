package org.tcftrainer.app.domain

/** CEFR levels are used for learning guidance only, never as an official TCF score conversion. */
enum class CefrLevel(val rank: Int, val label: String, val description: String) {
    A1(1, "A1", "Débutant"),
    A2(2, "A2", "Élémentaire"),
    B1(3, "B1", "Intermédiaire"),
    B2(4, "B2", "Avancé"),
    C1(5, "C1", "Autonome"),
    C2(6, "C2", "Maîtrise");

    companion object {
        fun fromRank(rank: Int): CefrLevel = entries.firstOrNull { it.rank == rank } ?: A1
        fun fromName(name: String?): CefrLevel = entries.firstOrNull { it.name == name } ?: A1
    }
}

enum class EstimateConfidence(val label: String) {
    LOW("À confirmer"),
    SELF_REPORTED("Autoévaluation"),
    MODERATE("Estimation indicative"),
}

data class SkillEstimate(
    val level: CefrLevel,
    val scorePercent: Int?,
    val confidence: EstimateConfidence,
) {
    init {
        require(scorePercent == null || scorePercent in 0..100)
    }
}
