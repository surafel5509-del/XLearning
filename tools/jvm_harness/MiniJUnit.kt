// Sandbox-only minimal JUnit4 + Truth surface so pure-JVM tests in app/src/test can execute
// without downloading Maven artifacts (dl.google.com / repo.maven.apache.org are blocked here).
// Gradle test runs use the real junit:junit:4.13.2 and com.google.truth:truth:1.4.4 artifacts.
@file:Suppress("unused", "UNUSED_PARAMETER")

package org.junit

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test
