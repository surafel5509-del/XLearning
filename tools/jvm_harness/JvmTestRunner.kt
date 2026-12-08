package tools.jvmharness

import java.lang.reflect.InvocationTargetException

/** Discovers com.englishmaster.academy.domain.*Test classes and runs their @Test methods. */
object JvmTestRunner {
    @JvmStatic
    fun main(args: Array<String>) {
        val classNames = listOf(
            "com.englishmaster.academy.domain.SpacedRepetitionEngineTest",
            "com.englishmaster.academy.domain.AnalyticsEngineTest",
            "com.englishmaster.academy.domain.PlacementAndReadabilityTest",
            "com.englishmaster.academy.domain.GameEngineTest",
            "com.englishmaster.academy.domain.SearchUtilsTest",
            "com.englishmaster.academy.domain.TranslatorWritingTutorTest",
            "com.englishmaster.academy.domain.FocusSessionPlannerTest",
            "com.englishmaster.academy.domain.PictureQuizPlannerTest",
            "com.englishmaster.academy.domain.LearningPathPlannerTest"
        )
        var passed = 0
        val failures = mutableListOf<String>()
        val started = System.nanoTime()
        for (cn in classNames) {
            val cls = Class.forName(cn)
            val instance = cls.getDeclaredConstructor().newInstance()
            val methods = cls.declaredMethods
                .filter { m -> m.annotations.any { it.annotationClass.qualifiedName == "org.junit.Test" } }
                .sortedBy { it.name }
            for (m in methods) {
                val name = "${cls.simpleName} > ${m.name}"
                try {
                    m.isAccessible = true
                    m.invoke(instance)
                    passed++
                    println("  PASS  $name")
                } catch (t: InvocationTargetException) {
                    val cause = t.targetException ?: t
                    failures.add("$name: ${cause.javaClass.simpleName}: ${cause.message}")
                    System.err.println("  FAIL  $name\n        ${cause.stackTraceToString().lineSequence().take(8).joinToString("\n        ")}")
                } catch (t: Throwable) {
                    failures.add("$name: $t")
                    System.err.println("  FAIL  $name: $t")
                }
            }
        }
        val ms = (System.nanoTime() - started) / 1_000_000
        println("[jvm-tests] classes=${classNames.size} passed=$passed failed=${failures.size} elapsedMs=$ms")
        if (failures.isNotEmpty()) {
            failures.forEach { System.err.println("  FAILURE: $it") }
            kotlin.system.exitProcess(1)
        }
    }
}
