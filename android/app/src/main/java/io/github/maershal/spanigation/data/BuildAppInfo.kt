package io.github.maershal.spanigation.data

import io.github.maershal.spanigation.BuildConfig
import io.github.maershal.spanigation.domain.AppInfo

/** Translates generated build constants into the domain model. */
fun readBuildAppInfo(): AppInfo = AppInfo(
    versionName = BuildConfig.VERSION_NAME,
    isTrialBuild = BuildConfig.DEBUG,
)
