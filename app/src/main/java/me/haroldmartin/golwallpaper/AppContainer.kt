package me.haroldmartin.golwallpaper

import android.content.Context
import me.haroldmartin.golwallpaper.data.AndroidCalendarRepository
import me.haroldmartin.golwallpaper.data.CalendarPreferences
import me.haroldmartin.golwallpaper.data.FileExternalOverlayStore
import me.haroldmartin.golwallpaper.data.ObserveUiStateImpl
import me.haroldmartin.golwallpaper.data.OverlayContextCache
import me.haroldmartin.golwallpaper.data.SaveBgColorImpl
import me.haroldmartin.golwallpaper.data.SaveFgColorImpl
import me.haroldmartin.golwallpaper.data.SaveLayersImpl
import me.haroldmartin.golwallpaper.data.SaveSettingsImpl
import me.haroldmartin.golwallpaper.data.UserDataStore
import me.haroldmartin.golwallpaper.domain.LoadCalendarAgenda
import me.haroldmartin.golwallpaper.utils.AndroidOverlayImageValidator
import me.haroldmartin.golwallpaper.utils.SaveScreensaver
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Suppress("LateinitUsage", "AvoidVarsExceptWithDelegate", "InjectDispatcher")
object AppContainer {
    lateinit var userDataStore: UserDataStore
        private set
    lateinit var calendarPreferences: CalendarPreferences
        private set
    lateinit var calendarRepository: AndroidCalendarRepository
        private set
    lateinit var externalOverlayStore: FileExternalOverlayStore
        private set
    lateinit var overlayContextCache: OverlayContextCache
        private set
    lateinit var applicationContext: Context
        private set

    val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val loadCalendarAgenda get() = LoadCalendarAgenda(
        repository = calendarRepository,
        clock = Clock.systemUTC(),
        zoneId = ZoneId::systemDefault,
    )
    val observeUiState get() = ObserveUiStateImpl(
        dataStore = userDataStore,
        calendarPreferences = calendarPreferences,
        externalOverlayStore = externalOverlayStore,
        defaultDispatcher = defaultDispatcher(),
    )
    val saveBgColor get() = SaveBgColorImpl(userDataStore)
    val saveFgColor get() = SaveFgColorImpl(userDataStore)
    val saveLayers get() = SaveLayersImpl(userDataStore)
    val saveSettings get() = SaveSettingsImpl(userDataStore)
    val saveScreensaver get() = SaveScreensaver(
        dataStore = userDataStore,
        calendarPreferences = calendarPreferences,
        loadCalendarAgenda = loadCalendarAgenda,
        externalOverlayStore = externalOverlayStore,
        overlayContextCache = overlayContextCache,
        ioDispatcher = Dispatchers.IO,
    )

    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    fun init(context: Context) {
        if (!::userDataStore.isInitialized) {
            applicationContext = context.applicationContext
            userDataStore = UserDataStore(context = applicationContext)
            calendarPreferences = CalendarPreferences(
                context = applicationContext,
                scope = ioScope,
            )
            calendarRepository = AndroidCalendarRepository(
                context = applicationContext,
                ioDispatcher = Dispatchers.IO,
            )
            externalOverlayStore = FileExternalOverlayStore(
                baseDir = applicationContext.noBackupFilesDir,
                imageValidator = AndroidOverlayImageValidator,
            )
            overlayContextCache = OverlayContextCache()
            ioScope.launch {
                externalOverlayStore.getOverlaysSnapshot()
            }
        }
    }
}
