package com.example.fruitmerge

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.example.fruitmerge.R
import kotlinx.coroutines.delay

@OptIn(ExperimentalTextApi::class)
@Composable
fun GameScreen(viewModel: GameViewModel = viewModel()) {
    val fruits by viewModel.fruits.collectAsState()
    val gameState by viewModel.gameState.collectAsState()
    val score by viewModel.score.collectAsState()
    val currentX by viewModel.currentX.collectAsState()
    val currentTier by viewModel.currentTier.collectAsState()
    val nextTier by viewModel.nextTier.collectAsState()
    val canDrop by viewModel.canDrop.collectAsState()
    val hasSavedGame by viewModel.hasSavedGame.collectAsState()

    val context = LocalContext.current
    val activity = context as Activity

    val batch1 = ImageBitmap.imageResource(R.drawable.fruits_batch_1)
    val batch2 = ImageBitmap.imageResource(R.drawable.fruits_batch_2)

    val textMeasurer = rememberTextMeasurer()

    val gameWidth = 360f
    val gameHeight = 640f
    val gameOverY = 120f
    val dropY = 50f

    var screenToGameScale by remember { mutableFloatStateOf(1f) }
    var showReviveCountdown by remember { mutableStateOf(false) }
    var reviveTimer by remember { mutableIntStateOf(3) }
    var showSelectorTool by remember { mutableStateOf(false) }

    LaunchedEffect(gameState) {
        if (gameState == GameState.GAME_OVER) {
            showReviveCountdown = true
            reviveTimer = 3
            while (reviveTimer > 0 && showReviveCountdown) {
                delay(1000L)
                reviveTimer--
            }
            if (showReviveCountdown) {
                showReviveCountdown = false
                AdManager.showInterstitial(activity)
                PlayServicesManager.submitScore(context, score)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFE7E5E4))
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header & Play Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Game Container (Strict 9:16)
                Box(
                    modifier = Modifier
                        .aspectRatio(9f / 16f)
                        .fillMaxHeight()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(Color(0xFFFFFAF0))
                        .onGloballyPositioned { layoutCoordinates ->
                            screenToGameScale = layoutCoordinates.size.width.toFloat() / gameWidth
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                viewModel.updatePointerX(down.position.x / screenToGameScale)
                                
                                var isCanceled = false
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change != null) {
                                        viewModel.updatePointerX(change.position.x / screenToGameScale)
                                        if (change.isConsumed) isCanceled = true
                                    }
                                } while (change?.pressed == true && !isCanceled)
                                
                                if (!isCanceled) {
                                    viewModel.dropFruit()
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val scaleX = size.width / gameWidth
                        val scaleY = size.height / gameHeight

                        fun drawFruitSprite(x: Float, y: Float, tier: FruitTier) {
                            val id = tier.spriteId
                            val bitmap = if (id < 16) batch1 else batch2
                            val localId = id % 16
                            val row = localId / 4
                            val col = localId % 4
                            val r = tier.radius * scaleX
                            
                            val visualYOffset = when(tier) {
                                FruitTier.PINEAPPLE -> -12f * scaleY
                                FruitTier.CHERRY -> -4f * scaleY
                                FruitTier.PEAR -> -6f * scaleY
                                else -> 0f
                            }

                            val visualScale = tier.drawScale
                            val drawR = r * visualScale
                            
                            drawImage(
                                image = bitmap,
                                srcOffset = IntOffset(col * 500, row * 500),
                                srcSize = IntSize(500, 500),
                                dstOffset = IntOffset((x * scaleX - drawR).toInt(), (y * scaleY + visualYOffset - drawR).toInt()),
                                dstSize = IntSize((drawR * 2).toInt(), (drawR * 2).toInt())
                            )
                        }

                        drawLine(
                            color = Color.Black.copy(alpha = 0.1f),
                            start = Offset(0f, gameOverY * scaleY),
                            end = Offset(size.width, gameOverY * scaleY),
                            strokeWidth = 4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 20f))
                        )

                        if (canDrop && gameState == GameState.PLAYING) {
                            drawLine(
                                color = Color.Black.copy(alpha = 0.05f),
                                start = Offset(currentX * scaleX, dropY * scaleY),
                                end = Offset(currentX * scaleX, size.height),
                                strokeWidth = 4f
                            )
                            drawFruitSprite(currentX, dropY, currentTier)
                        }

                        for (f in fruits) {
                            drawFruitSprite(f.x, f.y, f.tier)
                        }
                    }

                    // HUD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Text("SCORE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("$score", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.DarkGray)
                        }

                        // Power-up Buttons
                        Column(horizontalAlignment = Alignment.End) {
                            Button(onClick = { viewModel.activateLightningZap() }, 
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFACC15)),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.size(40.dp)) {
                                Text("⚡", fontSize = 18.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { showSelectorTool = true }, 
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF60A5FA)),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.size(40.dp)) {
                                Text("🎯", fontSize = 18.sp)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NEXT", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            FruitImage(nextTier, modifier = Modifier.size(40.dp).clipToBounds())
                        }
                    }
                }
            }

            // Bottom Ad Banner
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(50.dp),
                factory = { context ->
                    AdView(context).apply {
                        setAdSize(AdSize.BANNER)
                        adUnitId = "ca-app-pub-3940256099942544/6300978111"
                        loadAd(AdRequest.Builder().build())
                    }
                }
            )
        }

        // Overlays
        if (gameState == GameState.START) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(Color.White, RoundedCornerShape(32.dp)).padding(32.dp)
                ) {
                    Text("Fruit Merge", fontSize = 32.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { viewModel.startGame() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Text("NEW GAME")
                    }
                    if (hasSavedGame) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { viewModel.continueLastGame() }, 
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                            modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Text("CONTINUE")
                        }
                    }
                }
            }
        }

        if (showReviveCountdown) {
            AlertDialog(
                onDismissRequest = { showReviveCountdown = false },
                title = { Text("Save Your Game?") },
                text = { Text("Watch an ad to clear some space and keep playing! \n\nTime left: $reviveTimer") },
                confirmButton = {
                    Button(onClick = {
                        AdManager.showRewarded(activity) {
                            viewModel.reviveGame()
                            showReviveCountdown = false
                        }
                    }) { Text("WATCH AD") }
                },
                dismissButton = {
                    TextButton(onClick = { showReviveCountdown = false }) { Text("NO THANKS") }
                }
            )
        }

        if (showSelectorTool) {
            AlertDialog(
                onDismissRequest = { showSelectorTool = false },
                title = { Text("Select Next Fruit") },
                text = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        listOf(FruitTier.PLUM, FruitTier.ORANGE, FruitTier.APPLE, FruitTier.PEAR).forEach { tier ->
                            Box(modifier = Modifier.size(48.dp).clickable { 
                                viewModel.selectNextFruit(tier)
                                showSelectorTool = false 
                            }) {
                                FruitImage(tier, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showSelectorTool = false }) { Text("CLOSE") } }
            )
        }

        if (gameState == GameState.GAME_OVER && !showReviveCountdown) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(Color.White, RoundedCornerShape(32.dp)).padding(32.dp)
                ) {
                    Text("Game Over!", fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("Score: $score", fontSize = 24.sp, color = Color(0xFF22C55E))
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { viewModel.startGame() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Text("PLAY AGAIN")
                    }
                }
            }
        }
    }
}

@Composable
fun FruitImage(tier: FruitTier, modifier: Modifier = Modifier) {
    val batch1 = ImageBitmap.imageResource(R.drawable.fruits_batch_1)
    val batch2 = ImageBitmap.imageResource(R.drawable.fruits_batch_2)
    val id = tier.spriteId
    val bitmap = if (id < 16) batch1 else batch2
    val localId = id % 16
    val row = localId / 4
    val col = localId % 4

    Canvas(modifier = modifier.clipToBounds()) {
        val visualScale = tier.drawScale
        val drawWidth = size.width * visualScale
        val drawHeight = size.height * visualScale
        drawImage(
            image = bitmap,
            srcOffset = IntOffset(col * 500, row * 500),
            srcSize = IntSize(500, 500),
            dstOffset = IntOffset(((size.width - drawWidth) / 2).toInt(), ((size.height - drawHeight) / 2).toInt()),
            dstSize = IntSize(drawWidth.toInt(), drawHeight.toInt())
        )
    }
}
