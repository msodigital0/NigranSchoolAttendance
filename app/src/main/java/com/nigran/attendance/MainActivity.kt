package com.nigran.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nigran.attendance.data.Gate
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.School
import com.nigran.attendance.data.UserProfile
import com.nigran.attendance.notify.NotificationWorker
import com.nigran.attendance.notify.Notifier
import com.nigran.attendance.ui.AppLanguage
import com.nigran.attendance.ui.AttClassScreen
import com.nigran.attendance.ui.AttClassesScreen
import com.nigran.attendance.ui.AuditScreen
import com.nigran.attendance.ui.AuthFlow
import com.nigran.attendance.ui.CalendarScreen
import com.nigran.attendance.ui.CameraAccess
import com.nigran.attendance.ui.ComplaintsScreen
import com.nigran.attendance.ui.ExamDetailScreen
import com.nigran.attendance.ui.ExamsScreen
import com.nigran.attendance.ui.FeesScreen
import com.nigran.attendance.ui.HomeScreen
import com.nigran.attendance.ui.LocalAppLanguage
import com.nigran.attendance.ui.LocalCamera
import com.nigran.attendance.ui.LocalMe
import com.nigran.attendance.ui.LocalNav
import com.nigran.attendance.ui.LocalNotifs
import com.nigran.attendance.ui.LocalSchool
import com.nigran.attendance.ui.LocalSetLang
import com.nigran.attendance.ui.LocalVoice
import com.nigran.attendance.ui.LockScreen
import com.nigran.attendance.ui.MarksScreen
import com.nigran.attendance.ui.Nav
import com.nigran.attendance.ui.NotificationsScreen
import com.nigran.attendance.ui.NoticesScreen
import com.nigran.attendance.ui.ProfileScreen
import com.nigran.attendance.ui.QrCardsScreen
import com.nigran.attendance.ui.ReportsScreen
import com.nigran.attendance.ui.ResultsScreen
import com.nigran.attendance.ui.Route
import com.nigran.attendance.ui.SettingsScreen
import com.nigran.attendance.ui.StaffAttScreen
import com.nigran.attendance.ui.StaffScreen
import com.nigran.attendance.ui.StudentFormScreen
import com.nigran.attendance.ui.StudentsScreen
import com.nigran.attendance.ui.nigranTypography
import com.nigran.attendance.ui.toast
import com.nigran.attendance.voice.VoiceAnnouncer
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private lateinit var voice: VoiceAnnouncer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voice = VoiceAnnouncer(this)
        Notifier.ensureChannel(this)
        setContent { NigranRoot(voice) }
    }

    override fun onDestroy() {
        voice.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun NigranRoot(voice: VoiceAnnouncer) {
    val ctx = LocalContext.current
    var lang by remember { mutableStateOf(Prefs.lang(ctx)) }
    var camGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camGranted = it }
    val me by Repo.me.collectAsState()
    val school by Repo.school.collectAsState()
    val gate by Repo.gate.collectAsState()

    LaunchedEffect(Unit) { Repo.restore(ctx) }
    LaunchedEffect(Unit) { Repo.errors.collect { toast(ctx, it) } }

    val dir = if (lang == AppLanguage.URDU) LayoutDirection.Rtl else LayoutDirection.Ltr
    val setLang: (AppLanguage) -> Unit = { l ->
        lang = l
        Prefs.setLang(ctx, l)
    }

    CompositionLocalProvider(
        LocalAppLanguage provides lang,
        LocalLayoutDirection provides dir,
        LocalCamera provides CameraAccess(camGranted) { camLauncher.launch(Manifest.permission.CAMERA) },
        LocalSetLang provides setLang,
        LocalVoice provides voice
    ) {
        MaterialTheme(typography = nigranTypography(lang)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val g = gate
                val m = me
                when {
                    g is Gate.Loading -> Spinner()
                    g is Gate.LoggedOut -> AuthFlow(lang, setLang)
                    g is Gate.Locked -> LockScreen(g.reason)
                    m != null -> MainApp(m, school)
                    else -> Spinner()
                }
            }
        }
    }
}

@Composable
private fun Spinner() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun MainApp(me: UserProfile, school: School) {
    val ctx = LocalContext.current
    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    val nav = remember { Nav(stack) }
    val notifs by remember { Repo.notifications() }.collectAsState(initial = emptyList())
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // پس منظر میں اطلاعات کا ورکر
    LaunchedEffect(me.uid) {
        if (Prefs.lastNotif(ctx) == 0L) Prefs.setLastNotif(ctx, System.currentTimeMillis())
        Notifier.ensureChannel(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "nigran_notif",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NotificationWorker>(15, TimeUnit.MINUTES).build()
        )
    }

    // ایپ کھلی ہو تو نئی اطلاعات فوراً فون پر دکھائیں
    LaunchedEffect(notifs) {
        val since = Prefs.lastNotif(ctx)
        Notifier.fresh(notifs, me.uid, since).forEach {
            Notifier.post(ctx, it.createdAt.toInt(), it.title, it.body)
        }
        val newest = notifs.maxOfOrNull { it.createdAt } ?: since
        if (newest > since) Prefs.setLastNotif(ctx, newest)
    }

    BackHandler(enabled = stack.size > 1) { nav.pop() }

    CompositionLocalProvider(
        LocalNav provides nav,
        LocalMe provides me,
        LocalSchool provides school,
        LocalNotifs provides notifs
    ) {
        when (val r = nav.current) {
            Route.Home -> HomeScreen()
            Route.Notifications -> NotificationsScreen()
            Route.Profile -> ProfileScreen()
            Route.Students -> StudentsScreen()
            is Route.StudentForm -> StudentFormScreen(r.id)
            Route.AttClasses -> AttClassesScreen()
            is Route.AttClass -> AttClassScreen(r.className)
            Route.StaffAtt -> StaffAttScreen()
            Route.Reports -> ReportsScreen()
            is Route.Exams -> ExamsScreen(r.forResults)
            is Route.ExamDetail -> ExamDetailScreen(r.id)
            is Route.Marks -> MarksScreen(r.examId)
            is Route.Results -> ResultsScreen(r.examId)
            Route.Complaints -> ComplaintsScreen()
            Route.Notices -> NoticesScreen()
            Route.Fees -> FeesScreen()
            Route.Calendar -> CalendarScreen()
            Route.Staff -> StaffScreen()
            Route.Settings -> SettingsScreen()
            Route.Audit -> AuditScreen()
            Route.QrCards -> QrCardsScreen()
        }
    }
}
