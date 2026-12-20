package io.github.maershal.spanigation.domain

/** Facts about the installed build that the user can see. */
data class AppInfo(
    val versionName: String,
    val isTrialBuild: Boolean,
)
