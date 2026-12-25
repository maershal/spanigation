package io.github.maershal.spanigation.domain.backup

/** Whether a restore that was interrupted between the database and the preferences has been finished. */
enum class StartupRestoreState {
    /** Not known yet. Nothing may read the preferences or start a round. */
    CHECKING,

    /** There is nothing to finish, or the database cannot be opened, which the app reports elsewhere. */
    READY,

    /** The tables are restored and the preferences are not. The owner has to try again before learning. */
    FAILED,
}
