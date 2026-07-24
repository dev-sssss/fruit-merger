package com.example.fruitmerge

data class PhysicsFruit(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var tier: FruitTier,
    var merged: Boolean = false,
    var age: Int = 0
)
