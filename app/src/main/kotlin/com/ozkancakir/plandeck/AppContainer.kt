package com.ozkancakir.plandeck

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.ozkancakir.plandeck.data.firebase.FirebaseRoomRepository
import com.ozkancakir.plandeck.data.local.DataStoreSettings
import com.ozkancakir.plandeck.data.local.LocalSessionHistory
import com.ozkancakir.plandeck.data.local.SessionDatabase
import com.ozkancakir.plandeck.data.local.settingsDataStore
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.SessionHistory
import com.ozkancakir.plandeck.domain.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Creates and connects the objects that live as long as the app. */
interface AppContainer {
    val settings: SettingsStore
    val history: SessionHistory

    /** Null if the app was built without a server, see docs/FIREBASE_SETUP.md. */
    val rooms: RoomRepository?
}

class DefaultAppContainer(private val context: Context) : AppContainer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val localSettings by lazy {
        val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        DataStoreSettings(settingsDataStore(ioScope) { context.preferencesDataStoreFile("settings") })
    }

    override val settings: SettingsStore get() = localSettings

    override val history: SessionHistory by lazy {
        val database = Room.databaseBuilder(context, SessionDatabase::class.java, SessionDatabase.NAME).build()
        LocalSessionHistory(database.sessionDao(), now = System::currentTimeMillis)
    }

    override val rooms: RoomRepository? by lazy {
        firebaseServices()?.let { (auth, database) ->
            FirebaseRoomRepository(auth, database, localSettings).also { rooms ->
                scope.launch { rooms.deleteAbandonedRooms() }
            }
        }
    }

    private fun firebaseServices(): Pair<FirebaseAuth, FirebaseDatabase>? {
        val emulatorHost = BuildConfig.FIREBASE_EMULATOR_HOST
        return when {
            emulatorHost.isNotEmpty() -> localEmulators(emulatorHost)
            FirebaseApp.getApps(context).isEmpty() -> null
            else -> FirebaseAuth.getInstance() to FirebaseDatabase.getInstance()
        }
    }

    /** Uses the emulators on a development computer. The project id is made up, and nothing reaches the internet. */
    private fun localEmulators(host: String): Pair<FirebaseAuth, FirebaseDatabase> {
        val options = FirebaseOptions.Builder()
            .setProjectId("demo-plandeck")
            .setApplicationId("1:1:android:1")
            .setApiKey("local-emulator")
            .setDatabaseUrl("https://demo-plandeck-default-rtdb.firebaseio.com")
            .build()
        val app = FirebaseApp.initializeApp(context, options, "emulator")
        return FirebaseAuth.getInstance(app).apply { useEmulator(host, AUTH_EMULATOR_PORT) } to
            FirebaseDatabase.getInstance(app).apply { useEmulator(host, DATABASE_EMULATOR_PORT) }
    }

    private companion object {
        const val AUTH_EMULATOR_PORT = 9099
        const val DATABASE_EMULATOR_PORT = 9000
    }
}
