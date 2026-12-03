package org.fosssuite.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import org.fosssuite.model.AppEntry

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SuiteApp(vm: SuiteViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    BackHandler(enabled = state.step == Step.Bundles || state.step == Step.Review) { vm.back() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AnimatedContent(
            targetState = state.step,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(spatial) { if (forward) it / 3 else -it / 3 } + fadeIn(effects)) togetherWith
                    (slideOutHorizontally(spatial) { if (forward) -it / 3 else it / 3 } + fadeOut(effects))
            },
            label = "wizard-step",
        ) { step ->
            when (step) {
                Step.Welcome -> WelcomeScreen(state.rom.name, vm::start)
                Step.Bundles -> BundlesScreen(state, vm::toggleBundle, vm::toReview)
                Step.Review -> ReviewScreen(state, vm::choose, vm::install)
                Step.Installing -> InstallingScreen(state, vm::finish)
            }
        }
    }
}

/** Springy press feedback shared by all tappable cards. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun pressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "press-scale",
    )
    return scale
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeScreen(romName: String, onStart: () -> Unit) {
    val spin by rememberInfiniteTransition(label = "hero").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "hero-rotation",
    )
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(176.dp)
                .rotate(spin)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Spacer(Modifier.height(40.dp))
        Text("Foss Suite", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Set up your privacy ROM with open-source apps in a few taps.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Detected ROM: $romName",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(40.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Get started", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun BundlesScreen(state: UiState, onToggle: (String) -> Unit, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Text(
            "Choose bundles",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        Text(
            "Pick what you need. You can fine-tune every app next.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.catalog.bundles.sortedBy { if (it.id == "base") 0 else 1 }, key = { it.id }) { bundle ->
                val index = state.catalog.bundles.indexOf(bundle)
                StaggeredEntrance(index) {
                    SelectableCard(
                        selected = bundle.id in state.selectedBundles,
                        onClick = { onToggle(bundle.id) },
                    ) {
                        Text(bundle.name, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(bundle.description, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${bundle.apps.size} apps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        Button(
            onClick = onContinue,
            enabled = state.selectedBundles.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
        ) { Text("Review apps", style = MaterialTheme.typography.titleMedium) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StaggeredEntrance(index: Int, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 70L)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 3 } +
            scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.9f),
    ) { content() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectableCard(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "card-color",
    )
    // Corner radius morphs between selected and unselected for an expressive feel.
    val corner by animateFloatAsState(
        if (selected) 36f else 20f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "card-corner",
    )
    Card(
        onClick = onClick,
        interactionSource = source,
        shape = RoundedCornerShape(corner.coerceAtLeast(0f).dp),
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = Modifier.fillMaxWidth().scale(pressScale(source)),
    ) {
        Column(Modifier.padding(20.dp)) { content() }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReviewScreen(state: UiState, onChoose: (String, String) -> Unit, onInstall: () -> Unit) {
    val context = LocalContext.current
    val count = state.selection.size
    // Read the theme's motion specs here: the transition lambda below is not composable.
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "title") {
                Text("Review apps", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "One app per category. Tap the selected one to skip it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.categories.forEach { categoryId ->
                val category = state.catalog.categoriesById[categoryId] ?: return@forEach
                val apps = state.catalog.apps.filter { it.category == categoryId }
                item(key = "h-$categoryId") {
                    Column(Modifier.animateItem()) {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    if (categoryId in state.rom.ships) {
                        Text(
                            "${state.rom.name} already ships one",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    }
                }
                items(apps, key = { it.id }) { app ->
                    AppRow(
                        modifier = Modifier.animateItem(),
                        app = app,
                        selected = state.selection[categoryId] == app.id,
                        installed = app.packageName in state.installedPackages,
                        onClick = { onChoose(categoryId, app.id) },
                    )
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (context.packageManager.canRequestPackageInstalls()) {
                    onInstall()
                } else {
                    // One-time grant so Foss Suite is allowed to install apps.
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                    )
                }
            },
            expanded = count > 0,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(24.dp),
            text = {
                AnimatedContent(
                    targetState = count,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(spatial) { if (up) it else -it } + fadeIn(effects)) togetherWith
                            (slideOutVertically(spatial) { if (up) -it else it } + fadeOut(effects))
                    },
                    label = "install-count",
                ) { n -> Text("Install $n app${if (n == 1) "" else "s"}") }
            },
            icon = {},
        )
    }
}

@Composable
private fun AppRow(modifier: Modifier, app: AppEntry, selected: Boolean, installed: Boolean, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(app.name, style = MaterialTheme.typography.titleSmall)
            Text(
                app.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val tags = buildList {
                add(app.license)
                if (installed) add("Already installed")
                if (!app.verified) add("Unverified source")
            }.joinToString(" · ")
            Text(tags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InstallingScreen(state: UiState, onFinish: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (state.allDone) "All done" else "Installing",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f),
            )
            AnimatedVisibility(visible = !state.allDone, enter = fadeIn(), exit = fadeOut()) {
                LoadingIndicator(Modifier.size(48.dp))
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.jobs, key = { it.app.id }) { job ->
                Column(Modifier.fillMaxWidth().animateItem()) {
                    Text(job.app.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        job.message?.let { "${job.status.label}: $it" } ?: job.status.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (job.status) {
                            JobStatus.Failed -> MaterialTheme.colorScheme.error
                            JobStatus.Done -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    AnimatedVisibility(visible = job.status == JobStatus.Downloading) {
                        LinearWavyProgressIndicator(
                            progress = { job.progress },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = state.allDone, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
            Button(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
            ) { Text("Done", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
