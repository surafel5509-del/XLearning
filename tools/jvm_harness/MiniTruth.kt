// Sandbox-only minimal Truth surface for local JVM execution; Gradle uses com.google.truth:truth:1.4.4.
@file:Suppress("unused", "UNUSED_PARAMETER")

package com.google.common.truth


class MiniSubject<T>(private val actual: T, private val label: String = "value") {
    private fun fail(msg: String): Nothing =
        throw AssertionError("$label: $msg (actual=$actual)")

    fun isEqualTo(expected: Any?) {
        if (actual != expected) fail("expected <$expected>")
    }

    fun isNotEqualTo(other: Any?) {
        if (actual == other) fail("expected a value different from <$other>")
    }

    fun isTrue() {
        if (actual != true) fail("expected <true>")
    }

    fun isFalse() {
        if (actual != false) fail("expected <false>")
    }

    fun isNull() {
        if (actual != null) fail("expected <null>")
    }

    fun isNotNull() {
        if (actual == null) fail("expected non-null")
    }

    fun isEmpty() {
        val empty = when (val a = actual) {
            is String -> a.isEmpty()
            is Collection<*> -> a.isEmpty()
            is Map<*, *> -> a.isEmpty()
            else -> error("isEmpty unsupported for ${a?.javaClass}")
        }
        if (!empty) fail("expected empty")
    }

    fun isNotEmpty() {
        val nonEmpty = when (val a = actual) {
            is String -> a.isNotEmpty()
            is Collection<*> -> a.isNotEmpty()
            is Map<*, *> -> a.isNotEmpty()
            else -> error("isNotEmpty unsupported for ${a?.javaClass}")
        }
        if (!nonEmpty) fail("expected non-empty")
    }

    fun hasSize(n: Int) {
        val size = when (val a = actual) {
            is Collection<*> -> a.size
            is Map<*, *> -> a.size
            is String -> a.length
            else -> error("hasSize unsupported for ${a?.javaClass}")
        }
        if (size != n) fail("expected size <$n> but was <$size>")
    }

    fun contains(item: Any?) {
        val ok = when (val a = actual) {
            is String -> item is String && a.contains(item)
            is Collection<*> -> a.contains(item)
            is Map<*, *> -> a.containsKey(item)
            else -> false
        }
        if (!ok) fail("expected to contain <$item>")
    }

    fun doesNotContain(item: Any?) {
        val found = when (val a = actual) {
            is String -> item is String && a.contains(item)
            is Collection<*> -> a.contains(item)
            else -> false
        }
        if (found) fail("expected NOT to contain <$item>")
    }
}

object Truth {
    @JvmStatic
    fun <T> assertThat(actual: T): MiniSubject<T> = MiniSubject(actual)
}
