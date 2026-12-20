package io.github.maershal.spanigation

import io.github.maershal.spanigation.data.readBuildAppInfo
import io.github.maershal.spanigation.domain.AppInfo

/** The single place where dependencies are created and wired by hand. */
class AppContainer(
    val appInfo: AppInfo = readBuildAppInfo(),
)
