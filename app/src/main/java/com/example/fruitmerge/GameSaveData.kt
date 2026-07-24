package com.example.fruitmerge

data class GameSaveData(
    val score: Int,
    val fruits: List<FruitState>
)

data class FruitState(
    val x: Float,
    val y: Float,
    val tierOrdinal: Int,
    val id: Int,
    val age: Int
)
