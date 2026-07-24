package com.example.fruitmerge

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = GameDataStore(application)

    private val _fruits = MutableStateFlow<List<PhysicsFruit>>(emptyList())
    val fruits: StateFlow<List<PhysicsFruit>> = _fruits.asStateFlow()

    private val _gameState = MutableStateFlow(GameState.START)
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()

    private val _highScore = MutableStateFlow(0)
    val highScore: StateFlow<Int> = _highScore.asStateFlow()

    private val _currentX = MutableStateFlow(360f / 2)
    val currentX: StateFlow<Float> = _currentX.asStateFlow()

    private val _currentTier = MutableStateFlow(FruitTier.entries[0])
    val currentTier: StateFlow<FruitTier> = _currentTier.asStateFlow()

    private val _nextTier = MutableStateFlow(FruitTier.entries[0])
    val nextTier: StateFlow<FruitTier> = _nextTier.asStateFlow()

    private val _canDrop = MutableStateFlow(true)
    val canDrop: StateFlow<Boolean> = _canDrop.asStateFlow()

    private val _hasSavedGame = MutableStateFlow(false)
    val hasSavedGame: StateFlow<Boolean> = _hasSavedGame.asStateFlow()

    // Power-ups
    private val _selectedFruitTier = MutableStateFlow<FruitTier?>(null)
    val selectedFruitTier: StateFlow<FruitTier?> = _selectedFruitTier.asStateFlow()

    private var nextId = 1
    private val gravity = 0.85f
    private val restitution = 0.25f
    private val damping = 0.995f
    private val gameWidth = 360f
    private val gameHeight = 640f
    private val gameOverY = 120f
    private val dropY = 50f
    private val fixedTimeStep = 16L

    init {
        checkSavedGame()
        rollNextFruits()
        rollNextFruits()
        viewModelScope.launch {
            while (true) {
                if (_gameState.value == GameState.PLAYING) {
                    updatePhysics()
                }
                delay(fixedTimeStep)
            }
        }
    }

    private fun checkSavedGame() {
        viewModelScope.launch {
            dataStore.getSavedGame().firstOrNull()?.let {
                _hasSavedGame.value = true
            }
        }
    }

    fun continueLastGame() {
        viewModelScope.launch {
            dataStore.getSavedGame().firstOrNull()?.let { save ->
                _score.value = save.score
                _fruits.value = save.fruits.map {
                    PhysicsFruit(
                        id = it.id,
                        x = it.x,
                        y = it.y,
                        tier = FruitTier.entries[it.tierOrdinal],
                        age = it.age
                    )
                }
                nextId = (save.fruits.maxOfOrNull { it.id } ?: 0) + 1
                _gameState.value = GameState.PLAYING
                _canDrop.value = true
            }
        }
    }

    fun startGame() {
        _fruits.value = emptyList()
        _score.value = 0
        _gameState.value = GameState.PLAYING
        _canDrop.value = true
        nextId = 1
        rollNextFruits()
        rollNextFruits()
        viewModelScope.launch {
            dataStore.clearSave()
        }
    }

    fun saveGame() {
        viewModelScope.launch {
            val saveData = GameSaveData(
                score = _score.value,
                fruits = _fruits.value.map {
                    FruitState(it.x, it.y, it.tier.ordinal, it.id, it.age)
                }
            )
            dataStore.saveGame(saveData)
        }
    }

    fun reviveGame() {
        _gameState.value = GameState.PLAYING
        _canDrop.value = true
        _fruits.update { current ->
            val threshold = gameOverY + (gameHeight - gameOverY) * 0.25f
            current.filter { it.y > threshold }
        }
    }

    // Power-up: Lightning Zap
    fun activateLightningZap() {
        val current = _fruits.value
        var bestPair: Pair<PhysicsFruit, PhysicsFruit>? = null
        var minDist = Float.MAX_VALUE

        for (i in current.indices) {
            for (j in i + 1 until current.size) {
                if (current[i].tier == current[j].tier && current[i].tier != FruitTier.WATERMELON) {
                    val dx = current[i].x - current[j].x
                    val dy = current[i].y - current[j].y
                    val dist = dx * dx + dy * dy
                    if (dist < minDist) {
                        minDist = dist
                        bestPair = current[i] to current[j]
                    }
                }
            }
        }

        bestPair?.let { (f1, f2) ->
            // Trigger merge by moving them together instantly
            f1.x = (f1.x + f2.x) / 2
            f1.y = (f1.y + f2.y) / 2
            f2.x = f1.x
            f2.y = f1.y
        }
    }

    // Power-up: Fruit Selector
    fun selectNextFruit(tier: FruitTier) {
        _nextTier.value = tier
    }

    fun updatePointerX(x: Float) {
        val r = _currentTier.value.radius
        _currentX.value = x.coerceIn(r, gameWidth - r)
    }

    fun dropFruit() {
        if (!_canDrop.value || _gameState.value != GameState.PLAYING) return
        _canDrop.value = false

        // Add a tiny random offset to prevent perfect vertical stacking
        val jitter = (Math.random().toFloat() - 0.5f) * 0.2f
        
        val newFruit = PhysicsFruit(
            id = nextId++,
            x = _currentX.value + jitter,
            y = dropY,
            tier = _currentTier.value
        )

        _fruits.update { it + newFruit }

        viewModelScope.launch {
            delay(1000L)
            if (_gameState.value == GameState.PLAYING) {
                rollNextFruits()
                _canDrop.value = true
            }
        }
    }

    private fun rollNextFruits() {
        _currentTier.value = _nextTier.value
        // Temporarily set to 0..7 for testing scaling
        val randomTierIndex = (0..7).random()
        _nextTier.value = FruitTier.entries[randomTierIndex]
    }

    private fun updatePhysics() {
        val currentFruits = _fruits.value.map { it.copy() }.toMutableList()
        var gainedScore = 0
        val merges = mutableListOf<Pair<PhysicsFruit, PhysicsFruit>>()

        // Sub-stepping for better collision reliability (especially for fast falling fruits)
        val subSteps = 2
        val subStepGravity = gravity / subSteps

        for (step in 0 until subSteps) {
            for (f in currentFruits) {
                if (f.merged) continue
                f.age++
                f.vy += subStepGravity
                f.vx *= damping
                f.vy *= damping

                f.x += f.vx / subSteps
                f.y += f.vy / subSteps

                // Zero out micro-velocities to prevent jitter
                if (abs(f.vx) < 0.01f) f.vx = 0f
                if (abs(f.vy) < 0.01f) f.vy = 0f

                val r = f.tier.radius

                // Walls
                if (f.x - r < 0) {
                    f.x = r
                    f.vx = abs(f.vx) * restitution
                } else if (f.x + r > gameWidth) {
                    f.x = gameWidth - r
                    f.vx = -abs(f.vx) * restitution
                }

                // Floor
                if (f.y + r > gameHeight) {
                    f.y = gameHeight - r
                    f.vy = -abs(f.vy) * restitution
                    f.vx *= 0.8f
                }
            }

            val iterations = 8
            for (iter in 0 until iterations) {
                for (i in currentFruits.indices) {
                    for (j in i + 1 until currentFruits.size) {
                        val f1 = currentFruits[i]
                        val f2 = currentFruits[j]
                        if (f1.merged || f2.merged) continue

                        val dx = f2.x - f1.x
                        val dy = f2.y - f1.y
                        val distSq = dx * dx + dy * dy
                        val r1 = f1.tier.radius
                        val r2 = f2.tier.radius
                        val minDist = r1 + r2

                        if (distSq < minDist * minDist) {
                            var dist = sqrt(distSq)
                            val nx: Float
                            val ny: Float

                            if (dist == 0f) {
                                dist = 0.001f
                                nx = 1f
                                ny = 0f
                            } else {
                                nx = dx / dist
                                ny = dy / dist
                            }

                            if (step == 0 && iter == 0 && f1.tier == f2.tier && f1.tier.ordinal < FruitTier.entries.size - 1) {
                                f1.merged = true
                                f2.merged = true
                                merges.add(f1 to f2)
                                continue
                            }

                            val overlap = minDist - dist
                            val m1 = r1 * r1
                            val m2 = r2 * r2
                            val sumM = m1 + m2
                            val ratio1 = m2 / sumM
                            val ratio2 = m1 / sumM

                            f1.x -= nx * overlap * ratio1
                            f1.y -= ny * overlap * ratio1
                            f2.x += nx * overlap * ratio2
                            f2.y += ny * overlap * ratio2

                            if (iter == iterations - 1) {
                                val rvx = f2.vx - f1.vx
                                val rvy = f2.vy - f1.vy
                                val velAlongNormal = rvx * nx + rvy * ny

                                if (velAlongNormal < 0) {
                                    val jVal = -(1 + restitution) * velAlongNormal / (1 / m1 + 1 / m2)
                                    val ix = jVal * nx
                                    val iy = jVal * ny

                                    f1.vx -= ix / m1
                                    f1.vy -= iy / m1
                                    f2.vx += ix / m2
                                    f2.vy += iy / m2
                                }
                            }
                        }
                    }
                }
            }
        }

        if (merges.isNotEmpty()) {
            merges.forEach { (f1, f2) ->
                val newTier = FruitTier.entries[f1.tier.ordinal + 1]
                gainedScore += newTier.score
                
                val centerX = (f1.x + f2.x) / 2f
                val centerY = (f1.y + f2.y) / 2f
                
                currentFruits.add(
                    PhysicsFruit(
                        id = nextId++,
                        x = centerX,
                        y = centerY,
                        tier = newTier
                    )
                )

                // Apply Merge Impulse to neighbors
                val impulseRadius = newTier.radius * 3.5f
                for (fruit in currentFruits) {
                    if (fruit.merged || fruit.id == nextId - 1) continue
                    val dx = fruit.x - centerX
                    val dy = fruit.y - centerY
                    val distSq = dx * dx + dy * dy
                    if (distSq < impulseRadius * impulseRadius && distSq > 0) {
                        val dist = sqrt(distSq)
                        val force = (impulseRadius - dist) / impulseRadius
                        fruit.vx += (dx / dist) * force * 15f
                        fruit.vy -= (dy / dist) * force * 8f
                    }
                }
            }
            _score.update { it + gainedScore }
        }

        val finalFruits = currentFruits.filter { !it.merged }
        _fruits.value = finalFruits

        var isOver = false
        for (f in finalFruits) {
            if (f.age > 100 && f.y - f.tier.radius < gameOverY) {
                isOver = true
                break
            }
        }

        if (isOver) {
            if (_score.value > _highScore.value) _highScore.value = _score.value
            _gameState.value = GameState.GAME_OVER
        }
    }
}
