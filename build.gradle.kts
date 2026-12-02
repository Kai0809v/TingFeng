// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // 注意：模块已改用 AGP 9 内置 Kotlin，这里 apply false 不再"应用"插件，
    // 只借它把 KGP 2.4.10 放进 buildscript classpath——
    // 内置 Kotlin 默认 KGP 只有 2.2.10，读不了 Kotlin 2.4 元数据，删掉会编译失败。
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}
