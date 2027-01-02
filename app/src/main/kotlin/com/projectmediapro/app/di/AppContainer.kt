package com.projectmediapro.app.di


import android.content.ComponentCallbacks2
import android.content.Context
import com.projectmediapro.app.BuildConfig
import com.projectmediapro.app.data.export.AndroidExportSaver
import com.projectmediapro.app.data.export.AndroidFrameSnapshotSaver
import com.projectmediapro.app.data.export.ExportSaver
import com.projectmediapro.app.data.export.FrameSnapshotSaver
import com.projectmediapro.app.data.export.Media3VideoExporter
import com.projectmediapro.app.data.export.VideoExporter
import com.projectmediapro.app.data.export.usableBytesNear
import com.projectmediapro.app.data.media.AndroidAudioImporter
import com.projectmediapro.app.data.media.AndroidFreezeFrameExtractor
import com.projectmediapro.app.data.media.AndroidOverlayImporter
import com.projectmediapro.app.data.media.AndroidVideoAudioExtractor
import com.projectmediapro.app.data.media.AndroidVideoImporter
import com.projectmediapro.app.data.media.AudioImporter
import com.projectmediapro.app.data.media.CustomFontStorage
import com.projectmediapro.app.data.media.MotionLyricPackStorage
import com.projectmediapro.app.data.media.FreezeFrameExtractor
import com.projectmediapro.app.data.media.OverlayImporter
import com.projectmediapro.app.data.media.ProjectMediaStorage
import com.projectmediapro.app.data.media.VideoAudioExtractor
import com.projectmediapro.app.data.media.VideoImporter
import com.projectmediapro.app.data.media.VoiceoverRecorder
import com.projectmediapro.app.data.project.FileProjectRepository
import com.projectmediapro.app.data.project.ProjectRepository
import com.projectmediapro.app.data.template.FileTemplateRepository
import com.projectmediapro.app.data.template.ProjectTemplateSaver
import com.projectmediapro.app.data.template.TemplateProjectCreator
import com.projectmediapro.app.data.template.TemplateRepository
import com.projectmediapro.app.export.AndroidExportForegroundController
import com.projectmediapro.app.export.ExportForegroundController
import com.projectmediapro.app.settings.AppStorageInspector
import com.projectmediapro.app.settings.DataStoreThemePreferencesStore
import com.projectmediapro.app.settings.PrivacyPolicyDataSource
import com.projectmediapro.app.settings.RawResourcePrivacyPolicyDataSource
import com.projectmediapro.app.settings.ThemePreferencesStore
import com.projectmediapro.feature.captions.CaptionRepository
import com.projectmediapro.feature.captions.FileCaptionRepository
import com.projectmediapro.feature.captions.MediaCodecPcmAudioExtractor
import com.projectmediapro.feature.captions.MediaCodecStereoPcmAudioExtractor
import com.projectmediapro.feature.captions.OfflineHeuristicTranscriptionEngine
import com.projectmediapro.feature.captions.PcmAudioExtractor
import com.projectmediapro.feature.captions.TranscriptionEngine
import com.projectmediapro.app.playback.DeviceMemoryBudget
import com.projectmediapro.app.playback.effects.AutoCutoutRegistry
import com.projectmediapro.app.playback.effects.DepthBlurRegistry
import com.projectmediapro.feature.captions.LyricsIsolationAndAlignEngine
import com.projectmediapro.feature.captions.OnnxModelManager
import com.projectmediapro.feature.captions.ReflectiveSherpaBackend
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList


/**
 * Manual dependency wiring for the whole app. The constructor performs ZERO disk I/O
 * (only [File] handle creation); all filesystem work happens lazily inside repositories
 * and engines on their own IO dispatchers, so app startup never janks the main thread.
 */
class AppContainer(appContext: Context) {


    private val context: Context = appContext.applicationContext


    val themePreferencesStore: ThemePreferencesStore by lazy { DataStoreThemePreferencesStore(context) }
    val privacyPolicyDataSource: PrivacyPolicyDataSource by lazy { RawResourcePrivacyPolicyDataSource(context) }


    val mediaStorage: ProjectMediaStorage by lazy {
        ProjectMediaStorage(rootDirectory = File(context.filesDir, "media"))
    }
    val fontsDirectory: File = File(context.filesDir, "fonts")
    val customFontStorage: CustomFontStorage by lazy { CustomFontStorage(fontsDirectory = fontsDirectory) }
    val motionPacksDirectory: File = File(context.filesDir, "motion_lyric_packs")
    val motionLyricPackStorage: MotionLyricPackStorage by lazy { MotionLyricPackStorage(packsDirectory = motionPacksDirectory) }


    val videoImporter: VideoImporter by lazy { AndroidVideoImporter(context = context, storage = mediaStorage) }
    val audioImporter: AudioImporter by lazy { AndroidAudioImporter(context = context, storage = mediaStorage) }
    val overlayImporter: OverlayImporter by lazy { AndroidOverlayImporter(context = context, storage = mediaStorage) }


    val captionRepository: CaptionRepository by lazy {
        FileCaptionRepository(directory = File(context.filesDir, "captions"))
    }


    val projectRepository: ProjectRepository by lazy {
        FileProjectRepository(
            directory = File(context.filesDir, "projects"),
            mediaStorage = mediaStorage,
            onProjectDeleted = { projectId -> captionRepository.deleteCaptions(projectId) },
            onProjectDuplicated = { sourceProjectId, targetProjectId ->
                captionRepository.loadCaptions(sourceProjectId)?.let { document ->
                    captionRepository.saveCaptions(document.copy(projectId = targetProjectId))
                }
            },
        )
    }


    val templateMediaStorage: ProjectMediaStorage by lazy {
        ProjectMediaStorage(rootDirectory = File(context.filesDir, "template_media"))
    }
    // NOTE: template media imports intentionally reuse the PROJECT media importers (see
    // templateProjectCreator below); no separate template_*Importer wiring is needed.


    val templateRepository: TemplateRepository by lazy {
        FileTemplateRepository(
            directory = File(context.filesDir, "templates"),
            mediaStorage = templateMediaStorage,
        )
    }


    val templateProjectCreator: TemplateProjectCreator by lazy {
        TemplateProjectCreator(
            projectRepository = projectRepository,
            projectMediaStorage = mediaStorage,
            templateMediaStorage = templateMediaStorage,
            videoImporter = videoImporter,
            audioImporter = audioImporter,
            overlayImporter = overlayImporter,
            captionRepository = captionRepository,
        )
    }


    val projectTemplateSaver: ProjectTemplateSaver by lazy {
        ProjectTemplateSaver(
            templateRepository = templateRepository,
            projectMediaStorage = mediaStorage,
            templateMediaStorage = templateMediaStorage,
        )
    }


    val videoExporter: VideoExporter by lazy { Media3VideoExporter(context = context) }
    val freezeFrameExtractor: FreezeFrameExtractor by lazy { AndroidFreezeFrameExtractor() }
    val videoAudioExtractor: VideoAudioExtractor by lazy { AndroidVideoAudioExtractor() }
    val exportSaver: ExportSaver by lazy { AndroidExportSaver(context = context) }
    val exportForegroundController: ExportForegroundController by lazy { AndroidExportForegroundController(context = context) }
    val frameSnapshotSaver: FrameSnapshotSaver by lazy { AndroidFrameSnapshotSaver(context = context) }
    val exportTempDirectory: File = File(context.cacheDir, "exports")
    val cacheSpaceProvider: () -> Long = { usableBytesNear(exportTempDirectory) }


    val pcmSpoolDirectory: File = File(context.cacheDir, "pcm_spool")
    val pcmAudioExtractor: PcmAudioExtractor by lazy { MediaCodecPcmAudioExtractor(spoolDirectory = pcmSpoolDirectory) }
    val onnxModelsDirectory: File = File(context.filesDir, "onnx_models")
    val aiIntraOpThreads: Int by lazy { DeviceMemoryBudget.resolve(context).aiIntraOpThreads }
    val onnxModelManager: OnnxModelManager by lazy {
        OnnxModelManager(modelsDirectory = onnxModelsDirectory).also {
            val threads = aiIntraOpThreads
            AutoCutoutRegistry.setIntraOpThreads(threads)
            DepthBlurRegistry.setIntraOpThreads(threads)
            it.refreshStateAsync()
        }
    }
    val lyricsIsolationAndAlignEngine: LyricsIsolationAndAlignEngine by lazy {
        LyricsIsolationAndAlignEngine(
            stereoExtractor = MediaCodecStereoPcmAudioExtractor(spoolDirectory = pcmSpoolDirectory),
            monoExtractor = pcmAudioExtractor,
            sherpaBackend = ReflectiveSherpaBackend(intraOpThreads = aiIntraOpThreads),
        )
    }
    val transcriptionEngine: TranscriptionEngine by lazy { OfflineHeuristicTranscriptionEngine() }


    val storageInspector: AppStorageInspector by lazy {
        AppStorageInspector(
            projectsMediaDirs = listOf(
                File(context.filesDir, "projects"),
                File(context.filesDir, "media"),
                File(context.filesDir, "captions"),
                File(context.filesDir, "templates"),
                File(context.filesDir, "template_media"),
                fontsDirectory,
                File(context.filesDir, "luts"),
                motionPacksDirectory,
            ),
            modelDirs = listOf(onnxModelsDirectory),
            exportCacheDir = exportTempDirectory,
        )
    }


    val appVersionName: String = BuildConfig.VERSION_NAME


    fun newVoiceoverRecorder(projectId: String): VoiceoverRecorder =
        VoiceoverRecorder(context = context, storage = mediaStorage, projectId = projectId)


    private val cacheTrimmers = CopyOnWriteArrayList<() -> Unit>()


    /**
     * Playback/thumbnail/overlay caches rebuilt in Chunks 3-4 register here so
     * [onTrimMemory] can release them under memory pressure without the app entry
     * point depending on editor internals.
     */
    fun registerCacheTrimmer(trimmer: () -> Unit): () -> Unit {
        cacheTrimmers.add(trimmer)
        return { cacheTrimmers.remove(trimmer) }
    }


    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            cacheTrimmers.forEach { trimmer -> runCatching { trimmer() } }
        }
    }
}
