package org.fosssuite.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.fosssuite.catalog.CatalogRepository
import org.fosssuite.catalog.SelectionPlanner
import org.fosssuite.install.ApkSignatures
import org.fosssuite.install.InstallOutcome
import org.fosssuite.install.Installer
import org.fosssuite.install.PackageInstallerBackend
import org.fosssuite.model.AppEntry
import org.fosssuite.model.Catalog
import org.fosssuite.model.RomProfile
import org.fosssuite.rom.RomDetector
import org.fosssuite.source.Downloader
import org.fosssuite.source.EntryJarVerifier
import org.fosssuite.source.FDroidRepo
import org.fosssuite.source.FDroidRepoClient
import org.fosssuite.source.FDroidResolver
import org.fosssuite.source.GitHubResolver
import org.fosssuite.source.SharedPrefsFreshnessStore
import org.fosssuite.source.SignerPolicy
import org.fosssuite.source.SourceResolver
import java.io.File

enum class Step { Welcome, Bundles, Review, Installing }

enum class JobStatus(val label: String) {
    Queued("Waiting"),
    Resolving("Finding latest version"),
    Downloading("Downloading"),
    Installing("Waiting for you to confirm"),
    Done("Installed"),
    Cancelled("Cancelled"),
    Failed("Failed"),
}

data class InstallJob(
    val app: AppEntry,
    val status: JobStatus = JobStatus.Queued,
    val progress: Float = 0f,
    val message: String? = null,
) {
    val finished get() = status == JobStatus.Done || status == JobStatus.Cancelled || status == JobStatus.Failed
}

data class UiState(
    val step: Step = Step.Welcome,
    val catalog: Catalog,
    val rom: RomProfile,
    val installedPackages: Set<String>,
    val selectedBundles: Set<String> = setOf("base"),
    /** When true, categories the detected ROM already ships start unselected. */
    val skipShipped: Boolean = true,
    /** category id -> chosen app id; a missing key means "skip this category". */
    val selection: Map<String, String> = emptyMap(),
    val jobs: List<InstallJob> = emptyList(),
) {
    val categories get() = SelectionPlanner.candidateCategories(catalog, selectedBundles)
    val allDone get() = jobs.isNotEmpty() && jobs.all { it.finished }
}

class SuiteViewModel(application: Application) : AndroidViewModel(application) {
    private val pm = application.packageManager
    private val client = OkHttpClient()
    private val catalogForSources = CatalogRepository(application).load()
    private val resolvers: Map<String, SourceResolver> = mapOf(
        "fdroid" to FDroidResolver(
            repo = FDroidRepoClient(
                http = client,
                baseUrl = FDroidRepo.BASE_URL,
                workDir = File(application.cacheDir, "fdroid"),
                verifier = EntryJarVerifier(FDroidRepo.PINNED_SIGNERS),
                freshness = SharedPrefsFreshnessStore(application),
            ),
            baseUrl = FDroidRepo.BASE_URL,
            wanted = catalogForSources.apps
                .filter { it.source.type == "fdroid" }
                .map { it.source.packageName ?: it.packageName }
                .toSet(),
        ),
        "github" to GitHubResolver(client),
    )
    private val signatures = ApkSignatures(pm)
    private val downloader = Downloader(client, File(application.cacheDir, "apks"))
    private val installer: Installer = PackageInstallerBackend(application)

    private val _state: MutableStateFlow<UiState>
    val state: StateFlow<UiState>

    init {
        val catalog = CatalogRepository(application).load()
        val installed = catalog.apps.map { it.packageName }.filter { RomDetector.isInstalled(pm, it) }.toSet()
        val rom = RomDetector.detect(catalog.roms, pm)
        val initial = UiState(catalog = catalog, rom = rom, installedPackages = installed)
        _state = MutableStateFlow(
            initial.copy(selection = SelectionPlanner.defaults(catalog, initial.selectedBundles, rom, installed)),
        )
        state = _state.asStateFlow()
    }

    fun start() = _state.update { it.copy(step = Step.Bundles) }

    /** Steps back through the wizard; returns false when there is nothing to go back to. */
    fun back(): Boolean {
        val prev = when (_state.value.step) {
            Step.Bundles -> Step.Welcome
            Step.Review -> Step.Bundles
            else -> return false
        }
        _state.update { it.copy(step = prev) }
        return true
    }

    fun toggleBundle(id: String) = _state.update {
        val bundles = if (id in it.selectedBundles) it.selectedBundles - id else it.selectedBundles + id
        it.copy(
            selectedBundles = bundles,
            selection = SelectionPlanner.defaults(it.catalog, bundles, it.rom, it.installedPackages, it.skipShipped),
        )
    }

    fun setSkipShipped(skip: Boolean) = _state.update {
        it.copy(
            skipShipped = skip,
            selection = SelectionPlanner.defaults(it.catalog, it.selectedBundles, it.rom, it.installedPackages, skip),
        )
    }

    fun toReview() = _state.update { it.copy(step = Step.Review) }

    /** Picks [appId] for its category, or clears the category if it is already picked. */
    fun choose(categoryId: String, appId: String) = _state.update {
        val next = if (it.selection[categoryId] == appId) it.selection - categoryId
        else it.selection + (categoryId to appId)
        it.copy(selection = next)
    }

    fun install() {
        val s = _state.value
        val apps = s.categories.mapNotNull { s.selection[it] }.mapNotNull { s.catalog.appsById[it] }
        if (apps.isEmpty()) return
        _state.update { it.copy(step = Step.Installing, jobs = apps.map(::InstallJob)) }
        viewModelScope.launch {
            // Sequential on purpose: each install may need a system confirmation dialog.
            apps.forEach { app -> runJob(app) }
        }
    }

    fun finish() = _state.update {
        val installed = it.catalog.apps.map { a -> a.packageName }.filter { p -> RomDetector.isInstalled(pm, p) }.toSet()
        it.copy(
            step = Step.Welcome,
            jobs = emptyList(),
            installedPackages = installed,
            // Recompute so apps that were just installed are not preselected again.
            selection = SelectionPlanner.defaults(it.catalog, it.selectedBundles, it.rom, installed, it.skipShipped),
        )
    }

    private suspend fun runJob(app: AppEntry) {
        fun update(block: (InstallJob) -> InstallJob) = _state.update { st ->
            st.copy(jobs = st.jobs.map { if (it.app.id == app.id) block(it) else it })
        }
        try {
            update { it.copy(status = JobStatus.Resolving) }
            val resolver = resolvers[app.source.type] ?: error("Unknown source '${app.source.type}'")
            val apk = resolver.resolve(app)
            update { it.copy(status = JobStatus.Downloading) }
            val file = downloader.download(apk) { p -> update { it.copy(progress = p) } }
            val outcome = try {
                // Hash and size were checked while downloading. Now check who signed the APK.
                SignerPolicy.verify(signatures.signerSha256s(file), apk.signers)
                update { it.copy(status = JobStatus.Installing, progress = 1f) }
                installer.install(file, app.packageName)
            } finally {
                file.delete()
            }
            update {
                when (outcome) {
                    InstallOutcome.Success -> it.copy(status = JobStatus.Done)
                    InstallOutcome.Cancelled -> it.copy(status = JobStatus.Cancelled)
                    is InstallOutcome.Failure -> it.copy(status = JobStatus.Failed, message = outcome.message)
                }
            }
        } catch (e: Exception) {
            update { it.copy(status = JobStatus.Failed, message = e.message) }
        }
    }
}
