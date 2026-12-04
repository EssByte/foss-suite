package org.fosssuite.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import org.fosssuite.catalog.SelectionPlanner
import org.fosssuite.model.AppEntry
import org.fosssuite.model.Category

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
                Step.Bundles -> BundlesScreen(state, vm::toggleBundle, vm::setSkipShipped, vm::toReview) { vm.back() }
                Step.Review -> ReviewScreen(state, vm::choose, vm::install) { vm.back() }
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
        Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
            // Only the shape turns; the shield on top stays upright.
            Box(
                Modifier
                    .fillMaxSize()
                    .rotate(spin)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Icon(
                Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(80.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
        Text("Foss Suite", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Set up your privacy ROM with open-source apps in a few taps.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        MiniChip(
            Icons.Rounded.PhoneAndroid,
            "Detected ROM: $romName",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
            Feature(Icons.Rounded.Code, "Open source only", "Every app is free software with a clear licence.")
            Feature(Icons.Rounded.VerifiedUser, "Checked downloads", "Each file is verified by hash and signing key before install.")
            Feature(Icons.Rounded.TouchApp, "You stay in control", "Android asks you to confirm every install.")
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Get started", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        IconBadge(
            icon,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            size = 44.dp,
            iconSize = 22.dp,
        )
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Back arrow + title block shared by the Bundles and Review screens. */
@Composable
private fun ScreenHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Column(Modifier.padding(start = 8.dp, top = 8.dp, end = 24.dp, bottom = 8.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BundlesScreen(
    state: UiState,
    onToggle: (String) -> Unit,
    onSkipShipped: (Boolean) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("Choose bundles", "Pick what you need. You can fine-tune every app next.", onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.catalog.bundles.sortedBy { if (it.id == "base") 0 else 1 }, key = { it.id }) { bundle ->
                val index = state.catalog.bundles.indexOf(bundle)
                val selected = bundle.id in state.selectedBundles
                StaggeredEntrance(index) {
                    SelectableCard(selected = selected, onClick = { onToggle(bundle.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            val iconScale by animateFloatAsState(
                                if (selected) 1.08f else 1f,
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                label = "bundle-icon-scale",
                            )
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .scale(iconScale)
                                    .clip(MaterialShapes.Cookie6Sided.toShape())
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondaryContainer,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    bundleIcon(bundle.id),
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(bundle.name, style = MaterialTheme.typography.titleLarge)
                                Text(bundle.description, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${bundle.apps.size} apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Crossfade(targetState = selected, label = "bundle-check") { on ->
                                Icon(
                                    if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (on) "Selected" else "Not selected",
                                    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (state.rom.ships.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconBadge(
                    Icons.Rounded.PhoneAndroid,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(Modifier.weight(1f)) {
                    Text("Skip what ${state.rom.name} already ships", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Those categories start unselected. You can still pick one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.skipShipped, onCheckedChange = onSkipShipped)
            }
        }
        Button(
            onClick = onContinue,
            enabled = state.selectedBundles.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
        ) {
            Text("Review apps", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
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
private fun ReviewScreen(
    state: UiState,
    onChoose: (String, String) -> Unit,
    onInstall: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val count = state.selection.size
    // Read the theme's motion specs here: the transition lambda below is not composable.
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val appsByCategory = remember(state.catalog) { state.catalog.apps.groupBy { it.category } }
    val rows = remember(state.catalog, state.selectedBundles) {
        SelectionPlanner.candidateCategories(state.catalog, state.selectedBundles)
            .mapNotNull { state.catalog.categoriesById[it] }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "title") {
                ScreenHeader(
                    "Your apps",
                    "Switch off anything you do not want. Tap a row to see other choices.",
                    onBack,
                )
            }
            items(rows, key = { it.id }) { category ->
                CategoryCard(
                    category = category,
                    apps = appsByCategory[category.id].orEmpty(),
                    selectedId = state.selection[category.id],
                    installed = state.installedPackages,
                    shipsNote = if (category.id in state.rom.ships) "${state.rom.name} already ships one" else null,
                    expanded = expanded == category.id,
                    onToggleExpanded = { expanded = if (expanded == category.id) null else category.id },
                    onChoose = { appId -> onChoose(category.id, appId) },
                )
            }
            item(key = "note") {
                Text(
                    "These apps have not been tested on a device yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                )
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
            icon = { Icon(Icons.Rounded.InstallMobile, contentDescription = null) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppRow(modifier: Modifier, app: AppEntry, selected: Boolean, installed: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "row-color",
    )
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppAvatar(app, installed)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(app.name, style = MaterialTheme.typography.titleSmall)
            Text(
                app.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniChip(
                    Icons.Rounded.Code,
                    app.license,
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (installed) {
                    MiniChip(
                        Icons.Rounded.CheckCircle,
                        "Installed",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                if (!app.verified) {
                    MiniChip(
                        Icons.Rounded.GppMaybe,
                        "Unverified",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        Crossfade(targetState = selected, label = "row-check") { on ->
            if (on) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Icon(
                    Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Not selected",
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/** One category: the app that will be installed, a switch to skip it, and the alternatives when opened. */
@Composable
private fun CategoryCard(
    category: Category,
    apps: List<AppEntry>,
    selectedId: String?,
    installed: Set<String>,
    shipsNote: String?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onChoose: (String) -> Unit,
) {
    val selected = apps.firstOrNull { it.id == selectedId }
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggleExpanded).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (selected != null) {
                    AppAvatar(selected, selected.packageName in installed)
                } else {
                    IconBadge(
                        categoryIcon(category.id),
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 48.dp,
                        iconSize = 24.dp,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(selected?.name ?: "Skipped", style = MaterialTheme.typography.titleMedium)
                    if (shipsNote != null) {
                        Text(
                            shipsNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = selected != null,
                    onCheckedChange = { on ->
                        if (on) apps.firstOrNull()?.let { onChoose(it.id) } else selected?.let { onChoose(it.id) }
                    },
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    apps.forEach { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { if (app.id != selectedId) onChoose(app.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(selected = app.id == selectedId, onClick = null)
                            Column {
                                Text(app.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    app.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    listOfNotNull(app.license, if (app.packageName in installed) "Already installed" else null)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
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
                val tint = when (job.status) {
                    JobStatus.Failed -> MaterialTheme.colorScheme.error
                    JobStatus.Done -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppAvatar(job.app, installed = job.status == JobStatus.Done)
                    Column(Modifier.weight(1f)) {
                        Text(job.app.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            job.message?.let { "${job.status.label}: $it" } ?: job.status.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = tint,
                        )
                        AnimatedVisibility(visible = job.status == JobStatus.Downloading) {
                            LinearWavyProgressIndicator(
                                progress = { job.progress },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                    }
                    Crossfade(targetState = job.status, label = "job-status") { status ->
                        Icon(
                            statusIcon(status),
                            contentDescription = status.label,
                            tint = when (status) {
                                JobStatus.Failed -> MaterialTheme.colorScheme.error
                                JobStatus.Done -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = state.allDone, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
            Button(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Done", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
