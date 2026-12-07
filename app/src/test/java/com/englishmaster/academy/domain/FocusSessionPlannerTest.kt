package com.englishmaster.academy.domain

import com.englishmaster.academy.domain.engine.analytics.FocusSessionPlanner
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.domain.model.StudyPlan
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class FocusSessionPlannerTest {

    private fun task(id: String, minutes: Int = 5, xp: Int = 15, done: Boolean = false) = PlanTask(
        id = id,
        type = PlanTaskType.LESSON,
        titleEn = "Task $id",
        titleAm = "ተግባር $id",
        refId = "ref_$id",
        estimatedMinutes = minutes,
        xpReward = xp,
        completed = done
    )

    @Test
    fun `empty plan is safe and never complete`() {
        val p = FocusSessionPlanner.progressOf(null)
        assertThat(p.isEmpty).isTrue()
        assertThat(p.allComplete).isFalse()
        assertThat(p.taskFraction).isEqualTo(0f)
        assertThat(p.minuteFraction).isEqualTo(0f)
        assertThat(FocusSessionPlanner.initialIndex(emptyList())).isEqualTo(-1)
        assertThat(FocusSessionPlanner.nextIncompleteIndex(emptyList(), 0)).isEqualTo(-1)
        assertThat(FocusSessionPlanner.skipIndex(emptyList(), 0)).isEqualTo(-1)
        assertThat(FocusSessionPlanner.safeIndex(emptyList(), 4)).isEqualTo(-1)
    }

    @Test
    fun `initial index picks first open task and zero when all done`() {
        val tasks = listOf(task("a", done = true), task("b", done = true), task("c"), task("d"))
        assertThat(FocusSessionPlanner.initialIndex(tasks)).isEqualTo(2)
        assertThat(FocusSessionPlanner.safeIndex(tasks, 99)).isEqualTo(2)
        assertThat(FocusSessionPlanner.safeIndex(tasks, 3)).isEqualTo(3)
        val allDone = tasks.map { it.copy(completed = true) }
        assertThat(FocusSessionPlanner.initialIndex(allDone)).isEqualTo(0)
        assertThat(FocusSessionPlanner.nextIncompleteIndex(allDone, 0)).isEqualTo(-1)
    }

    @Test
    fun `next incomplete advances in order then wraps once`() {
        val tasks = listOf(task("a"), task("b", done = true), task("c"), task("d", done = true))
        assertThat(FocusSessionPlanner.nextIncompleteIndex(tasks, 0)).isEqualTo(2)
        assertThat(FocusSessionPlanner.nextIncompleteIndex(tasks, 2)).isEqualTo(0)
        val afterA = tasks.mapIndexed { i, t -> if (i == 0) t.copy(completed = true) else t }
        assertThat(FocusSessionPlanner.nextIncompleteIndex(afterA, 0)).isEqualTo(2)
        val allDone = afterA.map { it.copy(completed = true) }
        assertThat(FocusSessionPlanner.nextIncompleteIndex(allDone, 2)).isEqualTo(-1)
    }

    @Test
    fun `skip prefers open tasks and handles single item and out of range`() {
        val tasks = listOf(task("a", done = true), task("b"), task("c"))
        assertThat(FocusSessionPlanner.skipIndex(tasks, 1)).isEqualTo(2)
        assertThat(FocusSessionPlanner.skipIndex(tasks, 2)).isEqualTo(1)
        assertThat(FocusSessionPlanner.skipIndex(tasks, -5)).isEqualTo(1)
        val single = listOf(task("only"))
        assertThat(FocusSessionPlanner.skipIndex(single, 0)).isEqualTo(0)
        val allDone = tasks.map { it.copy(completed = true) }
        assertThat(FocusSessionPlanner.skipIndex(allDone, 1)).isEqualTo(2)
    }

    @Test
    fun `progress separates task ratio from clamped minute ratio and ignores negative rewards`() {
        val plan = StudyPlan(
            profileId = "p1",
            date = LocalDate.of(2026, 12, 7),
            targetMinutes = 10,
            completedMinutes = 0,
            tasks = listOf(
                task("a", minutes = 12, xp = 20, done = true),
                task("b", minutes = 5, xp = -10, done = false),
                task("c", minutes = -3, xp = 15, done = true),
                task("d", minutes = 5, xp = 15, done = false)
            ),
            generatedBy = "AUTO_WEAKNESS"
        )
        val p = FocusSessionPlanner.progressOf(plan)
        assertThat(p.totalTasks).isEqualTo(4)
        assertThat(p.completedTasks).isEqualTo(2)
        assertThat(p.allComplete).isFalse()
        assertThat(p.taskFraction).isEqualTo(0.5f)
        assertThat(p.minuteFraction).isEqualTo(1f) // 12/10 clamps to 100% of planned minutes
        assertThat(p.completedMinutes).isEqualTo(12)
        assertThat(p.plannedXp).isEqualTo(50)
        assertThat(p.completedTaskXp).isEqualTo(35)
        val finished = FocusSessionPlanner.progressOf(plan.copy(tasks = plan.tasks.map { it.copy(completed = true) }))
        assertThat(finished.allComplete).isTrue()
        assertThat(finished.taskFraction).isEqualTo(1f)
        assertThat(finished.minuteFraction).isEqualTo(1f)
    }

    @Test
    fun `streak risk requires carried streak from yesterday below daily threshold`() {
        val today = LocalDate.of(2026, 12, 7)
        val yesterday = today.minusDays(1)
        assertThat(FocusSessionPlanner.isStreakAtRisk(4, yesterday, today, todayXp = 9)).isTrue()
        assertThat(FocusSessionPlanner.isStreakAtRisk(4, yesterday, today, todayXp = 10)).isFalse()
        assertThat(FocusSessionPlanner.isStreakAtRisk(4, today, today, todayXp = 0)).isFalse()
        assertThat(FocusSessionPlanner.isStreakAtRisk(0, null, today, todayXp = 0)).isFalse()
        assertThat(FocusSessionPlanner.isStreakAtRisk(3, today.minusDays(4), today, todayXp = 0)).isFalse()
    }
}
