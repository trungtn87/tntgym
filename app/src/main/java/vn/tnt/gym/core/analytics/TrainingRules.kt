package vn.tnt.gym.core.analytics

import vn.tnt.gym.core.model.*

object TrainingRules {
    data class Config(val step: Double, val minRir: Double = 1.0, val lowSessions: Int = 2, val plateauSessions: Int = 4)
    data class Suggestion(val action: String, val reason: String, val load: Double? = null)
    data class Observation(val sets: List<WorkoutSet>, val goodTechnique: Boolean?, val pain: Boolean?, val fatigue: Boolean?)

    fun progression(target: Prescription, recent: List<Observation>, config: Config): Suggestion? {
        require(config.step.isFinite() && config.step > 0 && config.lowSessions > 1 && config.plateauSessions > 1)
        val last = recent.firstOrNull() ?: return null
        if (last.pain == true) return Suggestion("Xem lại bài tập", "Buổi gần nhất có ghi nhận đau hoặc khó chịu.")
        fun comparable(observation: Observation) = observation.sets.filter { it.completed && it.kind == SetKind.WORK }
        val work = comparable(last)
        val load = work.firstOrNull()?.load ?: return null
        if (work.size != target.count || work.any { it.load != load || it.perHand != target.perHand }) return null
        val low = recent.take(config.lowSessions)
        if (low.size == config.lowSessions && low.all { observation ->
                val sets = comparable(observation)
                sets.size == target.count && sets.all { it.load == load && it.perHand == target.perHand } &&
                    sets.any { (it.reps ?: Int.MAX_VALUE) < target.minReps }
            }) {
            return Suggestion("Cân nhắc giảm tải", "Có set dưới mức rep tối thiểu trong ${low.size} buổi tương đương.",
                (load - config.step).coerceAtLeast(0.0))
        }
        if (last.goodTechnique == true && last.pain == false && last.fatigue == false &&
            work.all { (it.reps ?: 0) >= target.maxReps && (it.rir ?: -1.0) >= config.minRir }) {
            return Suggestion("Cân nhắc tăng tạ", "${work.size} set đạt rep tối đa và RIR yêu cầu.", load + config.step)
        }
        val plateau = recent.take(config.plateauSessions)
        if (plateau.size == config.plateauSessions && plateau.all { observation ->
                comparable(observation).map { Triple(it.load, it.reps, it.perHand) } == work.map { Triple(it.load, it.reps, it.perHand) }
            }) return Suggestion("Theo dõi chững tiến độ", "Tải và số rep lặp lại trong ${plateau.size} buổi tương đương.", load)
        return Suggestion("Giữ mức tạ", "Chưa đủ điều kiện tăng mức tạ.", load)
    }
}
