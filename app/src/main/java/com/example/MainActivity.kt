package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.theme.*
import java.util.Locale

class GameEngine {
    val W = 40
    val H = 60
    
    // 0: empty, 1: captured, 2: trail, 3: temp fill
    var grid = Array(W) { x -> IntArray(H) { y -> if (x == 0 || x == W - 1 || y == 0 || y == H - 1) 1 else 0 } }
    var playerX = W / 2
    var playerY = 0
    var dx = 0
    var dy = 0
    var isDrawing = false
    var trail = mutableListOf<Pair<Int, Int>>()
    
    var enemyX = W / 2f
    var enemyY = H / 2f
    var enemyDx = 0.5f
    var enemyDy = 0.4f
    
    var lives = 3
    var score = 0
    
    val totalEmpty = (W - 2) * (H - 2)
    var capturedEmpty = 0
    var capturedPercent = 0f
    
    var tick = 0L
    var gameOver = false

    fun update() {
        if (gameOver) return
        
        // Update enemy position
        var nextEnX = enemyX + enemyDx
        var nextEnY = enemyY + enemyDy
        
        var bounced = false
        val cx = enemyX.toInt().coerceIn(0, W - 1)
        val cy = enemyY.toInt().coerceIn(0, H - 1)
        val ncx = nextEnX.toInt().coerceIn(0, W - 1)
        val ncy = nextEnY.toInt().coerceIn(0, H - 1)
        
        if (grid[ncx][cy] == 1) {
            enemyDx = -enemyDx
            nextEnX = enemyX + enemyDx
            bounced = true
        }
        if (grid[cx][ncy] == 1) {
            enemyDy = -enemyDy
            nextEnY = enemyY + enemyDy
            bounced = true
        }
        if (!bounced && grid[ncx][ncy] == 1) {
             enemyDx = -enemyDx
             enemyDy = -enemyDy
             nextEnX = enemyX + enemyDx
             nextEnY = enemyY + enemyDy
        }
        enemyX = nextEnX
        enemyY = nextEnY
        
        // Check if enemy hits trail
        if (grid[enemyX.toInt().coerceIn(0, W - 1)][enemyY.toInt().coerceIn(0, H - 1)] == 2) {
            die()
            return
        }
        
        // Player movement
        if (dx != 0 || dy != 0) {
            val nx = playerX + dx
            val ny = playerY + dy
            if (nx in 0 until W && ny in 0 until H) {
                val cell = grid[nx][ny]
                if (isDrawing) {
                    if (cell == 2) {
                        die() // Hit own trail
                    } else if (cell == 1) {
                        playerX = nx
                        playerY = ny
                        captureRegion()
                    } else if (cell == 0) {
                        playerX = nx
                        playerY = ny
                        grid[nx][ny] = 2
                        trail.add(nx to ny)
                        if (nx == enemyX.toInt() && ny == enemyY.toInt()) die()
                    }
                } else {
                    if (cell == 1) {
                        playerX = nx
                        playerY = ny
                    } else if (cell == 0) {
                        isDrawing = true
                        playerX = nx
                        playerY = ny
                        grid[nx][ny] = 2
                        trail.add(nx to ny)
                    }
                }
            } else {
                dx = 0
                dy = 0
            }
        }
        tick++
    }

    private fun captureRegion() {
        for ((tx, ty) in trail) {
            grid[tx][ty] = 1
            capturedEmpty++
        }
        
        val ex = enemyX.toInt().coerceIn(0, W - 1)
        val ey = enemyY.toInt().coerceIn(0, H - 1)
        
        val q = mutableListOf<Pair<Int, Int>>()
        if (grid[ex][ey] == 0) {
            q.add(ex to ey)
            grid[ex][ey] = 3
        }
        
        var head = 0
        while (head < q.size) {
            val (cx, cy) = q[head++]
            for (dir in arrayOf(0 to -1, 0 to 1, -1 to 0, 1 to 0)) {
                val nx = cx + dir.first
                val ny = cy + dir.second
                if (nx in 0 until W && ny in 0 until H && grid[nx][ny] == 0) {
                    grid[nx][ny] = 3
                    q.add(nx to ny)
                }
            }
        }
        
        var capturedThisTime = 0
        for (x in 0 until W) {
            for (y in 0 until H) {
                if (grid[x][y] == 0) {
                    grid[x][y] = 1
                    capturedThisTime++
                } else if (grid[x][y] == 3) {
                    grid[x][y] = 0
                }
            }
        }
        
        capturedEmpty += capturedThisTime
        score += (capturedThisTime + trail.size) * 10
        capturedPercent = (capturedEmpty.toFloat() / totalEmpty.toFloat()) * 100f
        if (capturedPercent > 100f) capturedPercent = 100f
        
        trail.clear()
        isDrawing = false
        dx = 0
        dy = 0
    }

    private fun die() {
        lives--
        if (lives <= 0) {
            gameOver = true
        } else {
            for ((tx, ty) in trail) {
                grid[tx][ty] = 0
            }
            trail.clear()
            isDrawing = false
            dx = 0
            dy = 0
            for (x in 0 until W) {
                if (grid[x][0] == 1) {
                    playerX = x
                    playerY = 0
                    break
                }
            }
        }
    }
}

class GameViewModel : ViewModel() {
    val engine = GameEngine()
    var tick by mutableStateOf(0L)
    
    init {
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(40)
                engine.update()
                tick = engine.tick
            }
        }
    }
    
    fun move(ndx: Int, ndy: Int) {
        if (engine.isDrawing) {
            if (ndx != 0 && ndx == -engine.dx) return
            if (ndy != 0 && ndy == -engine.dy) return
        }
        engine.dx = ndx
        engine.dy = ndy
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BackgroundDark
                ) {
                    val viewModel: GameViewModel = viewModel()
                    QixGameScreen(viewModel)
                }
            }
        }
    }
}

@Composable
fun QixGameScreen(viewModel: GameViewModel) {
    val tick = viewModel.tick
    val engine = viewModel.engine

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        HeaderSection(engine.score, engine.capturedPercent, tick)
        GameBoard(
            engine = engine,
            tick = tick,
            onMove = { dx, dy -> viewModel.move(dx, dy) },
            modifier = Modifier.weight(1f)
        )
        DPadControls(
            onUp = { viewModel.move(0, -1) },
            onDown = { viewModel.move(0, 1) },
            onLeft = { viewModel.move(-1, 0) },
            onRight = { viewModel.move(1, 0) }
        )
    }
}

@Composable
fun HeaderSection(score: Int, percent: Float, tick: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(HeaderGradientStart, Color.Transparent)
                )
            )
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "LEVEL 14",
                    color = AccentPurple,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Cyber Grid Alpha",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .background(BorderDark, RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF938F99), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SCORE",
                    color = AccentPurple,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = String.format(Locale.getDefault(), "%,d", score),
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "TERRITORY CAPTURED",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = String.format(Locale.getDefault(), "%.0f", percent),
                        color = AccentPurple,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "% / 80%",
                        color = AccentPurple.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .background(BorderDark, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
            ) {
                val fillFraction = (percent / 100f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFraction)
                        .fillMaxHeight()
                        .background(AccentPurple)
                )
            }
        }
    }
}

@Composable
fun GameBoard(
    engine: GameEngine,
    tick: Long,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alphaPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alphaPulse"
    )

    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .background(HeaderGradientStart, RoundedCornerShape(24.dp))
            .border(2.dp, BorderDark, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) {
                        if (kotlin.math.abs(dragAmount.x) > 3) {
                            if (dragAmount.x > 0) onMove(1, 0) else onMove(-1, 0)
                        }
                    } else {
                        if (kotlin.math.abs(dragAmount.y) > 3) {
                            if (dragAmount.y > 0) onMove(0, 1) else onMove(0, -1)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val currentTick = tick // Force redraw on tick change
            val cellW = size.width / engine.W
            val cellH = size.height / engine.H
            val gridSpacing = 20.dp.toPx()

            // Draw Grid Background lines
            for (x in 0..size.width.toInt() step gridSpacing.toInt()) {
                drawLine(
                    color = GridLine,
                    start = Offset(x.toFloat(), 0f),
                    end = Offset(x.toFloat(), size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            for (y in 0..size.height.toInt() step gridSpacing.toInt()) {
                drawLine(
                    color = GridLine,
                    start = Offset(0f, y.toFloat()),
                    end = Offset(size.width, y.toFloat()),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Draw Captured Regions (1) and Trail (2)
            for (x in 0 until engine.W) {
                for (y in 0 until engine.H) {
                    val cell = engine.grid[x][y]
                    if (cell == 1) {
                        drawRect(
                            color = AccentPurpleTranslucent,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 1f, cellH + 1f)
                        )
                    } else if (cell == 2) {
                        drawRect(
                            color = AccentPink,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 1f, cellH + 1f)
                        )
                    }
                }
            }

            // Draw Player
            drawCircle(
                color = Color.White,
                radius = maxOf(cellW, cellH) * 1.5f,
                center = Offset(engine.playerX * cellW + cellW/2, engine.playerY * cellH + cellH/2)
            )

            // Draw Enemy
            val ex = engine.enemyX * cellW + cellW/2
            val ey = engine.enemyY * cellH + cellH/2
            drawPath(
                path = Path().apply {
                    val halfSize = maxOf(cellW, cellH) * 3f
                    moveTo(ex, ey - halfSize)
                    lineTo(ex + halfSize, ey)
                    lineTo(ex, ey + halfSize)
                    lineTo(ex - halfSize, ey)
                    close()
                },
                color = AccentPink,
                style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Miter)
            )
            drawCircle(
                color = AccentPink,
                radius = 3.dp.toPx(),
                center = Offset(ex, ey)
            )
        }

        // Overlay Hearts
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (i in 0 until 3) {
                Text("❤", color = if (i < engine.lives) AccentPink else BorderDark, fontSize = 20.sp)
            }
        }

        // Pulse Icon
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(40.dp)
                .background(SurfaceDark, RoundedCornerShape(12.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(AccentPurple.copy(alpha = alphaPulse), RoundedCornerShape(4.dp))
            )
        }
        
        // Inner shadow effect
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(12.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
        )
        
        if (engine.gameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "GAME OVER",
                    color = AccentPink,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (engine.capturedPercent >= 80f) {
             Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "LEVEL COMPLETED",
                    color = AccentPurple,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun DPadControls(onUp: () -> Unit, onDown: () -> Unit, onLeft: () -> Unit, onRight: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        DPadButton(direction = "UP", onClick = onUp)

        Row(
            horizontalArrangement = Arrangement.spacedBy(48.dp)
        ) {
            DPadButton(direction = "LEFT", onClick = onLeft)
            DPadButton(direction = "RIGHT", onClick = onRight)
        }

        DPadButton(direction = "DOWN", onClick = onDown)
    }
}

@Composable
fun DPadButton(direction: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .background(SurfaceDark, CircleShape)
            .border(1.dp, BorderDark, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val path = Path()
            when (direction) {
                "UP" -> {
                    path.moveTo(size.width / 2f, size.height * 0.1f)
                    path.lineTo(size.width * 0.9f, size.height * 0.9f)
                    path.lineTo(size.width * 0.1f, size.height * 0.9f)
                }
                "DOWN" -> {
                    path.moveTo(size.width * 0.1f, size.height * 0.1f)
                    path.lineTo(size.width * 0.9f, size.height * 0.1f)
                    path.lineTo(size.width / 2f, size.height * 0.9f)
                }
                "LEFT" -> {
                    path.moveTo(size.width * 0.9f, size.height * 0.1f)
                    path.lineTo(size.width * 0.9f, size.height * 0.9f)
                    path.lineTo(size.width * 0.1f, size.height / 2f)
                }
                "RIGHT" -> {
                    path.moveTo(size.width * 0.1f, size.height * 0.1f)
                    path.lineTo(size.width * 0.1f, size.height * 0.9f)
                    path.lineTo(size.width * 0.9f, size.height / 2f)
                }
            }
            path.close()
            drawPath(path, color = AccentPurple)
        }
    }
}

