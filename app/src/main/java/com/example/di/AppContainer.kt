package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.BuildConfig
import com.example.R
import com.example.data.auth.AuthRepository
import com.example.data.firestore.FavouritesRepository
import com.example.data.local.KaunasGoDatabase
import com.example.data.local.KaunasSeedLoader
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.AuthTokenInterceptor
import com.example.data.remote.RequestBudgetTracker
import com.example.data.remote.TransitApiService
import com.example.data.remote.TransitRepository
import com.example.domain.KaunasJourneyPlanner
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val firebaseAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val database: KaunasGoDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            KaunasGoDatabase::class.java,
            "kaunasgo.db",
        )
            .addMigrations(KaunasGoDatabase.MIGRATION_1_2, KaunasGoDatabase.MIGRATION_2_3)
            .build()
    }

    val preferencesStore: UserPreferencesStore by lazy {
        UserPreferencesStore(appContext)
    }

    val budgetTracker: RequestBudgetTracker by lazy {
        RequestBudgetTracker(preferencesStore)
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .addInterceptor(AuthTokenInterceptor(firebaseAuth))
            .addInterceptor(logging)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val transitApiService: TransitApiService by lazy {
        val configured = BuildConfig.BACKEND_BASE_URL.trim()
        val baseUrl = if (configured.isNotEmpty()) {
            if (configured.endsWith("/")) configured else "$configured/"
        } else {
            "https://www.visimarsrutai.lt/"
        }
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TransitApiService::class.java)
    }

    val seedLoader: KaunasSeedLoader by lazy {
        KaunasSeedLoader(appContext, moshi, database)
    }

    val transitRepository: TransitRepository by lazy {
        TransitRepository(
            api = transitApiService,
            seedLoader = seedLoader,
            database = database,
            budgetTracker = budgetTracker,
            firebaseAuth = firebaseAuth,
        )
    }

    val journeyPlanner: KaunasJourneyPlanner by lazy {
        KaunasJourneyPlanner(
            transitRepository = transitRepository,
            api = transitApiService,
        )
    }

    val favouritesRepository: FavouritesRepository by lazy {
        FavouritesRepository(
            firestore = firestore,
            auth = firebaseAuth,
            savedPlaceDao = database.savedPlaceDao(),
        )
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(firebaseAuth = firebaseAuth)
    }
}
