package com.englishmaster.academy.domain.engine.analytics

import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.StudyPlan

/**
 * Pure, deterministic progression rules for the guided Focus Session runner.
 *
 * Tasks keep the pedagogical order chosen by [StudyPlannerEngine] (retention/SRS first, core lesson,
 * weakness repair, rotated skill, short game). Skipping never mutates the plan; completing a task advances
 * to the next incomplete task after it (wrapping once) and finishes only when every task is complete.
 */
object FocusSessionPlanner {

    data class Progress(
        val totalTasks: Int,
        val completedTasks: Int,
        val targetMinutes: Int,
        val completedMinutes: Int,
        val plannedXp: Int,
        val completedTaskXp: Int,
        val taskFraction: Float,
        val minuteFraction: Float
    ) {
        val allComplete: Boolean get() = totalTasks > 0 && completedTasks >= totalTasks
        val isEmpty: Boolean get() = totalTasks == 0
    }

    fun progressOf(plan: StudyPlan?): Progress {
        if (plan == null) return Progress(0, 0, 0, 0, 0, 0, 0f, 0f)
        return progressOf(plan.tasks, plan.targetMinutes)
    }

    fun progressOf(tasks: List<PlanTask>, targetMinutes: Int = 0): Progress {
        val done = tasks.filter { it.completed }
        val target = targetMinutes.coerceAtLeast(0)
        val doneMinutes = done.sumOf { it.estimatedMinutes.coerceAtLeast(0) }
        val taskRatio = if (tasks.isEmpty()) 0f else done.size.toFloat() / tasks.size
        val rawMinuteRatio = if (target > 0) doneMinutes.toFloat() / target else taskRatio
        val minuteRatio = if (rawMinuteRatio.isFinite()) rawMinuteRatio.coerceIn(0f, 1f) else taskRatio.coerceIn(0f, 1f)
        return Progress(
            totalTasks = tasks.size,
            completedTasks = done.size,
            targetMinutes = target,
            completedMinutes = doneMinutes,
            plannedXp = tasks.sumOf { it.xpReward.coerceAtLeast(0) },
            completedTaskXp = done.sumOf { it.xpReward.coerceAtLeast(0) },
            taskFraction = taskRatio.coerceIn(0f, 1f),
            minuteFraction = if (tasks.isNotEmpty() && done.size == tasks.size) 1f else minuteRatio
        )
    }

    /** First incomplete task index, or 0 when all tasks are complete (review mode); -1 for an empty list. */
    fun initialIndex(tasks: List<PlanTask>): Int {
        if (tasks.isEmpty()) return -1
        val firstOpen = tasks.indexOfFirst { !it.completed }
        return if (firstOpen >= 0) firstOpen else 0
    }

    /** Index of the next incomplete task after [fromIndex], wrapping once; -1 if none remain. */
    fun nextIncompleteIndex(tasks: List<PlanTask>, fromIndex: Int): Int {
        if (tasks.isEmpty() || tasks.all { it.completed }) return -1
        val start = if (fromIndex in tasks.indices) fromIndex + 1 else 0
        for (step in tasks.indices) {
            val idx = (start + step) % tasks.size
            if (!tasks[idx].completed) return idx
        }
        return -1
    }

    /** Skip target: next task after [fromIndex] (wrapping), preferring incomplete tasks when any exist. */
    fun skipIndex(tasks: List<PlanTask>, fromIndex: Int): Int {
        if (tasks.size <= 1) return initialIndex(tasks)
        val nextOpen = nextIncompleteIndex(tasks, fromIndex)
        if (nextOpen >= 0) return nextOpen
        val start = if (fromIndex in tasks.indices) fromIndex + 1 else 0
        return start % tasks.size
    }

    fun safeIndex(tasks: List<PlanTask>, requested: Int): Int {
        if (tasks.isEmpty()) return -1
        return if (requested in tasks.indices) requested else initialIndex(tasks)
    }

    /**
     * Streak risk uses the same threshold as [StreakCalculator] (>=10 XP today): an existing streak carried
     * from yesterday is at risk until the learner records meaningful study today.
     */
    fun isStreakAtRisk(currentStreak: Int, lastActiveDate: java.time.LocalDate?, today: java.time.LocalDate, todayXp: Long): Boolean {
        return currentStreak > 0 && lastActiveDate == today.minusDays(1) && todayXp < StreakCalculator.MIN_DAILY_XP
    }
}
