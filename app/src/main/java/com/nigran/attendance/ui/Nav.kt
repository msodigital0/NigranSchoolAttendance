package com.nigran.attendance.ui

import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf

sealed class Route {
    data object Home : Route()
    data object Notifications : Route()
    data object Profile : Route()
    data object Students : Route()
    data class StudentForm(val id: String?) : Route()
    data object AttClasses : Route()
    data class AttClass(val className: String) : Route()
    data object StaffAtt : Route()
    data object Reports : Route()
    data class Exams(val forResults: Boolean) : Route()
    data class ExamDetail(val id: String) : Route()
    data class Marks(val examId: String) : Route()
    data class Results(val examId: String) : Route()
    data object Complaints : Route()
    data object Notices : Route()
    data object Fees : Route()
    data object Calendar : Route()
    data object Staff : Route()
    data object Settings : Route()
    data object Audit : Route()
    data object QrCards : Route()
}

class Nav(val stack: SnapshotStateList<Route>) {
    val current: Route get() = stack.last()
    fun push(r: Route) {
        stack.add(r)
    }
    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    /** نیچے کی پٹی (Home / Notifications / Profile) کے لیے */
    fun tab(r: Route) {
        stack.clear()
        stack.add(Route.Home)
        if (r != Route.Home) stack.add(r)
    }
}

val LocalNav = staticCompositionLocalOf<Nav> { error("Nav not provided") }
