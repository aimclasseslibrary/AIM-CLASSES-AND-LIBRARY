package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AimRoute {
    @Serializable data object Home : AimRoute
    @Serializable data object Batches : AimRoute
    @Serializable data object LiveClasses : AimRoute
    @Serializable data object Tests : AimRoute
    @Serializable data object Profile : AimRoute

    @Serializable data class CourseDetail(val courseId: String) : AimRoute
    @Serializable data class VideoPlayer(
        val title: String,
        val videoUrl: String,
        val isLive: Boolean = false,
        val courseId: String = "",
        val lessonId: String = "",
        val totalLessons: Int = 1,
        val startPositionSeconds: Long = 0L
    ) : AimRoute
    @Serializable data class PdfViewer(val title: String, val pdfUrl: String) : AimRoute
    @Serializable data class TestRunner(val testId: String) : AimRoute

    @Serializable data object Cart : AimRoute
    @Serializable data object Wishlist : AimRoute
    @Serializable data object Assignments : AimRoute
    @Serializable data object MyCourses : AimRoute
    @Serializable data object Purchases : AimRoute
    @Serializable data object Rankings : AimRoute
    @Serializable data object Doubts : AimRoute
    @Serializable data object Certificates : AimRoute
    @Serializable data object Notifications : AimRoute
    @Serializable data object Settings : AimRoute
    @Serializable data object TeacherDashboard : AimRoute
    @Serializable data object SuperAdminDashboard : AimRoute
}
