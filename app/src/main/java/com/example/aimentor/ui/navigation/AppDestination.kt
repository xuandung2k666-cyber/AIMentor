package com.example.aimentor.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import com.example.aimentor.R

/**
 * File: AppDestination.kt
 * Tầng: UI (Navigation) — định nghĩa các tab chính trên BottomNavigationView
 * và các route màn hình phụ.
 */
enum class MainTab(
    val route: String,
    @param:IdRes val menuItemId: Int,
    @param:StringRes val labelResId: Int,
    @param:DrawableRes val iconResId: Int
) {
    ASK_AI(
        route = "ask_ai",
        menuItemId = R.id.nav_ask_ai,
        labelResId = R.string.tab_ask_ai,
        iconResId = R.drawable.ic_auto_awesome
    ),
    LIBRARY(
        route = "library",
        menuItemId = R.id.nav_library,
        labelResId = R.string.tab_library,
        iconResId = R.drawable.ic_bookmarks
    ),
    PRACTICE(
        route = "practice",
        menuItemId = R.id.nav_practice,
        labelResId = R.string.tab_practice,
        iconResId = R.drawable.ic_quiz
    ),
    PROGRESS(
        route = "progress",
        menuItemId = R.id.nav_progress,
        labelResId = R.string.tab_progress,
        iconResId = R.drawable.ic_bar_chart
    )
}

object AppRoutes {
    const val SETTINGS = "settings"
    const val PRIVACY_POLICY = "privacy_policy"
}
