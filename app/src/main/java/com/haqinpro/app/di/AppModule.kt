package com.haqinpro.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.haqinpro.app.data.AppCatalog
import com.haqinpro.app.data.HaqinDatabase
import com.haqinpro.app.data.ProjectDao
import com.haqinpro.app.data.ProjectRepository
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.data.TemplateDao
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.engine.AndroidStorageProbe
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.engine.Workspace
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.install.ApkInstaller
import com.haqinpro.engine.install.SilentInstaller
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.sign.KeyStoreManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import com.haqinpro.engine.verify.ApkVerifierWrapper

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): HaqinDatabase =
        Room.databaseBuilder(context, HaqinDatabase::class.java, "haqin.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun projectDao(database: HaqinDatabase): ProjectDao = database.projectDao()

    @Provides
    fun templateDao(database: HaqinDatabase): TemplateDao = database.templateDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("haqin_settings") }

    @Provides
    @Singleton
    fun settingsRepository(store: DataStore<Preferences>): SettingsRepository = SettingsRepository(store)

    @Provides
    @Singleton
    fun projectRepository(dao: ProjectDao): ProjectRepository = ProjectRepository(dao)

    @Provides
    @Singleton
    fun templateRepository(dao: TemplateDao): TemplateRepository = TemplateRepository(dao)

    @Provides
    @Singleton
    fun engineLogger(): EngineLogger = EngineLogger()

    @Provides
    @Singleton
    fun payloadBuilder(@ApplicationContext context: Context): PayloadBuilder = PayloadBuilder(context)

    @Provides
    @Singleton
    fun taskRegistry(): com.haqinpro.engine.tasks.TaskRegistry =
        com.haqinpro.engine.tasks.TaskRegistry()

    @Provides
    @Singleton
    fun keyStoreManager(@ApplicationContext context: Context): KeyStoreManager =
        KeyStoreManager(File(context.filesDir, "keys"))

    @Provides
    @Singleton
    fun storageProbe(@ApplicationContext context: Context): StorageProbe =
        AndroidStorageProbe(context)

    @Provides
    @Singleton
    fun pipeline(
        @ApplicationContext context: Context,
        payloadBuilder: PayloadBuilder,
        logger: EngineLogger,
        storage: StorageProbe,
    ): Pipeline = Pipeline(
        payloadBuilder = payloadBuilder,
        logger = logger,
        storage = storage,
        // The final gate also asks the platform to parse the package it is about to hand over.
        verifier = ApkVerifierWrapper(context),
    )

    @Provides
    @Singleton
    fun installer(@ApplicationContext context: Context): ApkInstaller = ApkInstaller(context)

    @Provides
    @Singleton
    fun silentInstaller(@ApplicationContext context: Context): SilentInstaller =
        SilentInstaller(context)

    @Provides
    @Singleton
    fun appCatalog(@ApplicationContext context: Context): AppCatalog = AppCatalog(context)

    @Provides
    @Singleton
    fun workspace(@ApplicationContext context: Context): Workspace = Workspace(
        root = File(context.filesDir, "workspaces"),
        outputs = File(context.getExternalFilesDir(null) ?: context.filesDir, "outputs"),
    )

    @Provides
    @Singleton
    fun engineFacade(
        @ApplicationContext context: Context,
        pipeline: Pipeline,
        logger: EngineLogger,
        keyStoreManager: KeyStoreManager,
        projectRepository: ProjectRepository,
        settingsRepository: SettingsRepository,
        workspace: Workspace,
        installer: ApkInstaller,
    ): EngineFacade = EngineFacade(
        context = context,
        pipeline = pipeline,
        logger = logger,
        keyStoreManager = keyStoreManager,
        projects = projectRepository,
        settings = settingsRepository,
        workspace = workspace,
        installer = installer,
    )
}
