// Business rules in pure Kotlin (money, installments, payments, reports): no Android, so it
// compiles fast and its tests run on a plain JVM. Mirrors the SQL functions (shared/rule-cases).
plugins {
    id("tat.jvm.library")
}

dependencies {
    testImplementation(libs.kotlinx.serialization.json)
}
