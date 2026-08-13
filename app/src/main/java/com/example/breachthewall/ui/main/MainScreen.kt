package com.example.breachthewall.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.example.breachthewall.R
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey

@Composable
fun getDrawableForWall(hp: Int, colIndex: Int): Int {
    val segment = when (colIndex) {
        0 -> "left"
        6 -> "right"
        else -> "mid"
    }
    
    val state = if (hp > 5) "full" else if (hp > 0) "half" else "destroyed"
    val resName = "ic_wall_${segment}_$state"
    
    val context = LocalContext.current
    val resId = context.resources.getIdentifier(resName, "drawable", context.packageName)
    
    return if (resId != 0) resId else R.drawable.ic_wall
}

@Composable
fun getDrawableForType(type: DefenderType): Int {
    return when (type) {
        DefenderType.ATTACKER -> R.drawable.ic_attacker
        DefenderType.BUILDER -> R.drawable.ic_builder
        DefenderType.CANNON -> R.drawable.ic_cannon
        DefenderType.DEATH -> R.drawable.ic_death
        DefenderType.UPGRADER -> R.drawable.ic_upgrader
        DefenderType.HOSPITAL -> R.drawable.ic_hospital
        DefenderType.SNIPER -> R.drawable.ic_sniper
        DefenderType.SHIELD -> R.drawable.ic_shield
        DefenderType.MAGE -> R.drawable.ic_mage
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    onItemClick: (NavKey) -> Unit = {},
    viewModel: MainScreenViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val events = viewModel.events
    
    val slotCoords = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
    val activeAnimations = remember { mutableStateListOf<CombatEvent>() }
    
    LaunchedEffect(events) {
        events.collect { event ->
            activeAnimations.add(event)
            launch {
                delay(500)
                activeAnimations.remove(event)
            }
        }
    }

    var overlayCoords by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    Box(modifier = modifier.fillMaxSize().onGloballyPositioned { overlayCoords = it.positionInRoot() }) {
        Image(
            painter = painterResource(id = R.drawable.bg_battlefield),
            contentDescription = "Background",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.8f))

            // North Defenders Back Line (7-13)
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 7..13) {
                    DefenderSlot(
                        defender = state.northDefenders[i],
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["north_def_$i"] = it.boundsInRoot() }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // North Defenders Front Line (0-6)
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    DefenderSlot(
                        defender = state.northDefenders[i],
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["north_def_$i"] = it.boundsInRoot() }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // North Wall
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    WallPiece(
                        hp = state.northWallHp[i],
                        isSouth = false,
                        colIndex = i,
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["north_wall_$i"] = it.boundsInRoot() }
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Middle Area (Spawn Pool or Game Over)
            if (state.isGameOver) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(80.dp).background(Color.Red.copy(alpha = 0.5f)).padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Game Over! Winner: ${state.winner}",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                ) {
                    state.spawnPool.forEachIndexed { index, defender ->
                        SpawnItem(
                            index = index,
                            defender = defender,
                            isSelected = state.selectedSpawnIndex == index,
                            onClick = { viewModel.selectSpawn(index) }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // South Wall
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    WallPiece(
                        hp = state.southWallHp[i],
                        isSouth = true,
                        colIndex = i,
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["south_wall_$i"] = it.boundsInRoot() }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // South Defenders Front Line (0-6)
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    val defender = state.southDefenders[i]
                    val selectedSpawn = state.selectedSpawnIndex?.let { state.spawnPool.getOrNull(it) }
                    val isHighlight = selectedSpawn != null && (defender == null || (defender.type == selectedSpawn.type && defender.baseLevel < 3))
                    DefenderSlot(
                        defender = defender,
                        isHighlight = isHighlight,
                        onClick = { viewModel.placeSelectedSpawn(i) },
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["south_def_$i"] = it.boundsInRoot() }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // South Defenders Back Line (7-13)
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 7..13) {
                    val defender = state.southDefenders[i]
                    val selectedSpawn = state.selectedSpawnIndex?.let { state.spawnPool.getOrNull(it) }
                    val isHighlight = selectedSpawn != null && (defender == null || (defender.type == selectedSpawn.type && defender.baseLevel < 3))
                    DefenderSlot(
                        defender = defender,
                        isHighlight = isHighlight,
                        onClick = { viewModel.placeSelectedSpawn(i) },
                        modifier = Modifier.weight(1f).onGloballyPositioned { slotCoords["south_def_$i"] = it.boundsInRoot() }
                    )
                }
            }
            Spacer(Modifier.weight(0.8f))
        }

        // Animation Overlay
        AnimationOverlay(activeAnimations, slotCoords, overlayCoords)
    }
}

@Composable
fun AnimationOverlay(
    activeAnimations: List<CombatEvent>, 
    coords: Map<String, androidx.compose.ui.geometry.Rect>,
    overlayCoords: androidx.compose.ui.geometry.Offset
) {
    for (event in activeAnimations) {
        key(event.id) {
            val animProgress = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(event) {
                animProgress.animateTo(1f, androidx.compose.animation.core.tween(500))
            }
            val p = animProgress.value

            when (event) {
                is CombatEvent.Projectile -> {
                    val startId = if (event.sourceIsSouth) "south_def_${event.sourceIndex}" else "north_def_${event.sourceIndex}"
                    val endId = if (event.sourceIsSouth) "north_wall_${event.targetCol}" else "south_wall_${event.targetCol}"
                    val startRect = coords[startId]
                    val endRect = coords[endId]
                    if (startRect != null && endRect != null) {
                        val currentX = lerp(startRect.center.x, endRect.center.x, p) - overlayCoords.x
                        val currentY = lerp(startRect.center.y, endRect.center.y, p) - overlayCoords.y
                        val rotation = if (event.sourceIsSouth) 180f else 0f
                        val size = if (event.isCannon) 50.dp else 30.dp
                        Image(
                            painter = painterResource(id = if (event.isCannon) R.drawable.ic_cannonball else R.drawable.ic_arrow),
                            contentDescription = null,
                            modifier = Modifier
                                .offset { IntOffset((currentX - (size.value/2)).toInt(), (currentY - (size.value/2)).toInt()) }
                                .size(size)
                                .rotate(rotation)
                        )
                    }
                }
                is CombatEvent.Heal -> {
                    val targetId = if (event.sourceIsSouth) "south_wall_${event.targetCol}" else "north_wall_${event.targetCol}"
                    val rect = coords[targetId]
                    if (rect != null) {
                        val scale = lerp(2f, 1f, p)
                        Image(
                            painter = painterResource(id = R.drawable.ic_builder_anim),
                            contentDescription = null,
                            modifier = Modifier
                                .offset { IntOffset((rect.center.x - overlayCoords.x).toInt() - 20, (rect.center.y - overlayCoords.y).toInt() - 20) }
                                .size(40.dp)
                                .scale(scale)
                        )
                    }
                }
                is CombatEvent.Kill -> {
                    val targetId = if (event.targetIsSouth) "south_def_${event.targetIndex}" else "north_def_${event.targetIndex}"
                    val rect = coords[targetId]
                    if (rect != null) {
                        val startY = rect.center.y - 150f
                        val currentY = lerp(startY, rect.center.y, p) - overlayCoords.y
                        Image(
                            painter = painterResource(id = R.drawable.ic_death_anim),
                            contentDescription = null,
                            modifier = Modifier
                                .offset { IntOffset((rect.center.x - overlayCoords.x).toInt() - 30, currentY.toInt() - 30) }
                                .size(60.dp)
                        )
                    }
                }
                is CombatEvent.Aura -> {
                    val targetId = if (event.targetIsSouth) "south_def_${event.targetIndex}" else "north_def_${event.targetIndex}"
                    val rect = coords[targetId]
                    if (rect != null) {
                        val scale = lerp(1f, 2f, p)
                        val alpha = lerp(1f, 0f, p)
                        Image(
                            painter = painterResource(id = R.drawable.ic_aura),
                            contentDescription = null,
                            modifier = Modifier
                                .offset { IntOffset((rect.center.x - overlayCoords.x).toInt() - 20, (rect.center.y - overlayCoords.y).toInt() - 20) }
                                .size(40.dp)
                                .scale(scale)
                                .alpha(alpha)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WallPiece(hp: Int, isSouth: Boolean, colIndex: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = getDrawableForWall(hp, colIndex)),
            contentDescription = "Wall",
            modifier = Modifier
                .wrapContentSize(unbounded = true)
                .graphicsLayer {
                    val currentScale = 0.3f
                    scaleX = currentScale 
                    scaleY = currentScale
                    
                    // Shift to perfectly center the bottom half (South) or top half (North)
                    val scaledHeight = size.height * currentScale
                    translationY = if (isSouth) {
                        -(scaledHeight * 0.25f)
                    } else {
                        scaledHeight * 0.25f
                    }
                },
            contentScale = ContentScale.None
        )
        if (hp > 0) {
            Text(text = hp.toString(), style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
    }
}

@Composable
fun DefenderSlot(defender: Defender?, isHighlight: Boolean = false, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val bgColor = if (isHighlight) Color.Green.copy(alpha = 0.3f) else Color.Transparent
    val borderColor = if (isHighlight) Color.Green else Color.Transparent
    val borderWidth = if (isHighlight) 2.dp else 0.dp
    val context = LocalContext.current

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(bgColor)
            .border(borderWidth, borderColor)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (defender != null) {
            val infiniteTransition = rememberInfiniteTransition(label = "idle_anim")
            
            // Randomize start offsets so defenders don't move perfectly in sync like robots
            val hash = Math.abs(defender.id.hashCode())
            
            // Simulate breathing: slight vertical stretch anchored at the bottom
            val scaleY by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.04f, // 4% stretch
                animationSpec = infiniteRepeatable(
                    animation = tween(1100 + (hash % 300), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(hash % 1000)
                ),
                label = "breath"
            )
            
            // Simulate swaying: subtle organic left/right tilt
            val rotationZ by infiniteTransition.animateFloat(
                initialValue = -1.5f,
                targetValue = 1.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2300 + (hash % 500), easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset((hash / 2) % 1500)
                ),
                label = "sway"
            )

            // Animation state for Death
            var deathAnimFrame by remember { mutableIntStateOf(0) }
            
            LaunchedEffect(defender.timer) {
                if (defender.type == DefenderType.DEATH) {
                    if (defender.timer >= defender.maxTimer - 1) {
                        // Play the animation evenly over the last 1000ms
                        deathAnimFrame = 0
                        delay(250)
                        deathAnimFrame = 1
                        delay(250)
                        deathAnimFrame = 2
                        delay(250)
                        deathAnimFrame = 3
                    } else {
                        deathAnimFrame = 0
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                // Defender Sprite
                val drawableId = if (defender.type == DefenderType.DEATH) {
                    val resName = "ic_death_anim_$deathAnimFrame"
                    val resId = context.resources.getIdentifier(resName, "drawable", context.packageName)
                    if (resId != 0) resId else R.drawable.ic_death
                } else {
                    getDrawableForType(defender.type)
                }

                Image(
                    painter = painterResource(id = drawableId),
                    contentDescription = defender.type.name,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f) // Anchor at feet
                        this.scaleX = 2f
                        this.scaleY = scaleY * 2f
                        this.rotationZ = rotationZ
                    }
                )

                // Progress Fill (bottom to top)
                if (defender.type != DefenderType.UPGRADER && defender.type != DefenderType.SHIELD) {
                    val progress = (defender.timer.toFloat() / defender.maxTimer).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(progress)
                            .background(Color.Blue.copy(alpha = 0.5f))
                            .align(Alignment.BottomCenter)
                    )
                }

                // Countdown in center
                if (defender.type != DefenderType.UPGRADER && defender.type != DefenderType.SHIELD) {
                    val countdown = (defender.maxTimer - defender.timer).coerceAtLeast(0)
                    Text(
                        text = countdown.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Hospital Stored Bodies
                if (defender.type == DefenderType.HOSPITAL) {
                    Text(
                        text = "Bodies: ${defender.storedBodies.size}/${defender.effectiveLevel}",
                        color = Color.Red,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.BottomStart).padding(2.dp)
                    )
                }

                // Level in top right
                Text(
                    text = "Lv.${defender.effectiveLevel}",
                    color = Color.Yellow,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                )
            }
        }
    }
}

@Composable
fun SpawnItem(
    index: Int,
    defender: Defender,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(80.dp)
            .background(Color.Green)
            .border(if (isSelected) 3.dp else 1.dp, if (isSelected) Color.Yellow else Color.Black)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = getDrawableForType(defender.type)),
            contentDescription = defender.type.name,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = "Lv.${defender.baseLevel}",
            color = Color.Yellow,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
        )
    }
}
