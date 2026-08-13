package com.example.breachthewall.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class DefenderSubType { UNIT, BUILDING }

enum class DefenderType(val symbol: String, val subType: DefenderSubType) {
    ATTACKER("A", DefenderSubType.UNIT),
    BUILDER("B", DefenderSubType.UNIT),
    CANNON("C", DefenderSubType.UNIT),
    DEATH("D", DefenderSubType.UNIT),
    UPGRADER("U", DefenderSubType.UNIT),
    HOSPITAL("H", DefenderSubType.BUILDING),
    SNIPER("S", DefenderSubType.UNIT),
    SHIELD("O", DefenderSubType.BUILDING),
    MAGE("M", DefenderSubType.UNIT)
}

data class Defender(
    val type: DefenderType,
    val timer: Int = 0,
    val maxTimer: Int = 1,
    val baseLevel: Int = 1,
    val effectiveLevel: Int = 1,
    val storedBodies: List<DefenderType> = emptyList(),
    val id: String = UUID.randomUUID().toString()
)

sealed class CombatEvent {
    val id: String = UUID.randomUUID().toString()
    data class Projectile(val sourceIndex: Int, val targetCol: Int, val isCannon: Boolean, val sourceIsSouth: Boolean) : CombatEvent()
    data class Heal(val targetCol: Int, val sourceIsSouth: Boolean) : CombatEvent()
    data class Kill(val targetIndex: Int, val targetIsSouth: Boolean) : CombatEvent()
    data class Aura(val targetIndex: Int, val targetIsSouth: Boolean) : CombatEvent()
}

data class GameState(
    val southWallHp: List<Int> = List(7) { 10 },
    val northWallHp: List<Int> = List(7) { 10 },
    val southDefenders: List<Defender?> = List(14) { null },
    val northDefenders: List<Defender?> = List(14) { null },
    val spawnPool: List<Defender> = emptyList(),
    val selectedSpawnIndex: Int? = null,
    val isGameOver: Boolean = false,
    val winner: String? = null
)

class MainScreenViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GameState())
    val uiState: StateFlow<GameState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CombatEvent>(extraBufferCapacity = 100)
    val events: SharedFlow<CombatEvent> = _events.asSharedFlow()

    init {
        startGameLoop()
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            while (true) {
                delay(1000)
                if (!_uiState.value.isGameOver) {
                    processCombat()
                }
            }
        }

        viewModelScope.launch {
            while (true) {
                if (!_uiState.value.isGameOver) {
                    processSpawns()
                }
                delay(5000)
            }
        }
    }

    private fun getUpgraderBonus(index: Int, defenders: List<Defender?>, resolveAuraLevel: Boolean): Int {
        var bonus = 0
        for (u in 0..13) {
            if (u == index) continue
            val upgrader = defenders[u]
            if (upgrader?.type == DefenderType.UPGRADER) {
                val dx = Math.abs((index % 7) - (u % 7))
                val dy = Math.abs((index / 7) - (u / 7))
                
                val L = if (resolveAuraLevel) {
                    minOf(3, upgrader.baseLevel + getUpgraderBonus(u, defenders, false))
                } else {
                    upgrader.baseLevel
                }
                
                val inRange = when (L) {
                    1 -> dy == 0 && dx == 1
                    2 -> (dy == 0 && dx == 1) || (dy == 1 && dx == 0)
                    else -> dx <= 1 && dy <= 1
                }
                if (inRange) bonus++
            }
        }
        return bonus
    }

    fun getEffectiveLevel(index: Int, defender: Defender, defenders: List<Defender?>): Int {
        return minOf(3, defender.baseLevel + getUpgraderBonus(index, defenders, true))
    }

    private fun processCombat() {
        val currentState = _uiState.value
        val newSouthWall = currentState.southWallHp.toMutableList()
        val newNorthWall = currentState.northWallHp.toMutableList()
        
        val newSouthDefenders = currentState.southDefenders.toMutableList()
        val newNorthDefenders = currentState.northDefenders.toMutableList()

        fun isShielded(index: Int, sideDefenders: List<Defender?>): Boolean {
            val col = index % 7
            val row = index / 7
            for (u in sideDefenders.indices) {
                if (u == index) continue
                val ally = sideDefenders[u]
                if (ally?.type == DefenderType.SHIELD) {
                    val ax = u % 7
                    val ay = u / 7
                    if (Math.abs(col - ax) <= 1 && Math.abs(row - ay) <= 1) return true
                }
            }
            return false
        }

        fun storeBodyInHospital(sideDefenders: MutableList<Defender?>, type: DefenderType) {
            for (i in sideDefenders.indices) {
                val defender = sideDefenders[i]
                if (defender?.type == DefenderType.HOSPITAL) {
                    if (defender.storedBodies.size < defender.effectiveLevel) {
                        sideDefenders[i] = defender.copy(storedBodies = defender.storedBodies + type)
                        break
                    }
                }
            }
        }

        fun processSide(
            defenders: MutableList<Defender?>,
            opponentDefenders: MutableList<Defender?>,
            ownWall: MutableList<Int>,
            opponentWall: MutableList<Int>,
            isSouth: Boolean
        ) {
            for (i in defenders.indices) {
                val defender = defenders[i] ?: continue
                val effectiveLevel = getEffectiveLevel(i, defender, defenders)
                val col = i % 7
                
                var newTimer = defender.timer + 1
                var shouldResetTimer = false
                
                val maxTimer = when (defender.type) {
                    DefenderType.CANNON -> 10
                    DefenderType.HOSPITAL -> 15
                    DefenderType.SNIPER -> 5
                    DefenderType.MAGE -> 4
                    DefenderType.DEATH -> when (effectiveLevel) {
                        1 -> 10
                        2 -> 7
                        else -> 4
                    }
                    else -> 1
                }

                if (effectiveLevel > defender.baseLevel) {
                    _events.tryEmit(CombatEvent.Aura(i, isSouth))
                }

                when (defender.type) {
                    DefenderType.ATTACKER -> {
                        val damage = effectiveLevel
                        if (opponentWall[col] > 0) {
                            opponentWall[col] = (opponentWall[col] - damage).coerceAtLeast(0)
                            _events.tryEmit(CombatEvent.Projectile(i, col, false, isSouth))
                        }
                        shouldResetTimer = true
                    }
                    DefenderType.BUILDER -> {
                        val heal = effectiveLevel
                        if (ownWall[col] > 0 && ownWall[col] < 10) {
                            ownWall[col] = (ownWall[col] + heal).coerceAtMost(10)
                            _events.tryEmit(CombatEvent.Heal(col, isSouth))
                        }
                        shouldResetTimer = true
                    }
                    DefenderType.CANNON -> {
                        if (newTimer >= maxTimer) {
                            val damage = effectiveLevel * 5
                            if (opponentWall[col] > 0) {
                                opponentWall[col] = (opponentWall[col] - damage).coerceAtLeast(0)
                                _events.tryEmit(CombatEvent.Projectile(i, col, true, isSouth))
                            }
                            shouldResetTimer = true
                        }
                    }
                    DefenderType.DEATH -> {
                        if (newTimer >= maxTimer) {
                            val validEnemyIndices = opponentDefenders.indices.filter { idx ->
                                val opp = opponentDefenders[idx]
                                opp != null && opp.type.subType != DefenderSubType.BUILDING && !isShielded(idx, opponentDefenders)
                            }
                            if (validEnemyIndices.isNotEmpty()) {
                                val target = validEnemyIndices.random()
                                val killedType = opponentDefenders[target]!!.type
                                opponentDefenders[target] = null 
                                storeBodyInHospital(opponentDefenders, killedType)
                                _events.tryEmit(CombatEvent.Kill(target, !isSouth))
                            }
                            shouldResetTimer = true
                        }
                    }
                    DefenderType.SNIPER -> {
                        if (newTimer >= maxTimer) {
                            val chance = 0.25f * effectiveLevel
                            _events.tryEmit(CombatEvent.Projectile(i, col, false, isSouth))
                            if (Math.random() < chance) {
                                val targetIndexFront = col
                                val targetIndexBack = col + 7
                                var killedType: DefenderType? = null
                                
                                val target1 = opponentDefenders[targetIndexFront]
                                val target2 = opponentDefenders[targetIndexBack]
                                
                                if (target1 != null && target1.type.subType != DefenderSubType.BUILDING && !isShielded(targetIndexFront, opponentDefenders)) {
                                    killedType = target1.type
                                    opponentDefenders[targetIndexFront] = null
                                } else if (target2 != null && target2.type.subType != DefenderSubType.BUILDING && !isShielded(targetIndexBack, opponentDefenders)) {
                                    killedType = target2.type
                                    opponentDefenders[targetIndexBack] = null
                                }
                                
                                if (killedType != null) {
                                    storeBodyInHospital(opponentDefenders, killedType)
                                    _events.tryEmit(CombatEvent.Kill(if (killedType == target1?.type) targetIndexFront else targetIndexBack, !isSouth))
                                }
                            }
                            shouldResetTimer = true
                        }
                    }
                    DefenderType.MAGE -> {
                        if (newTimer >= maxTimer) {
                            val damage = effectiveLevel // Scales with level
                            opponentWall[col] = (opponentWall[col] - damage).coerceAtLeast(0)
                            if (col > 0) opponentWall[col - 1] = (opponentWall[col - 1] - damage).coerceAtLeast(0)
                            if (col < 6) opponentWall[col + 1] = (opponentWall[col + 1] - damage).coerceAtLeast(0)
                            
                            _events.tryEmit(CombatEvent.Projectile(i, col, false, isSouth))
                            shouldResetTimer = true
                        }
                    }
                    DefenderType.HOSPITAL -> {
                        if (newTimer >= maxTimer && defender.storedBodies.isNotEmpty()) {
                            val row = i / 7
                            val adjacentIndices = mutableListOf<Int>()
                            for (dx in -1..1) {
                                for (dy in -1..1) {
                                    if (dx == 0 && dy == 0) continue
                                    val nx = col + dx
                                    val ny = row + dy
                                    if (nx in 0..6 && ny in 0..1) {
                                        val nIndex = ny * 7 + nx
                                        if (defenders[nIndex] == null) {
                                            adjacentIndices.add(nIndex)
                                        }
                                    }
                                }
                            }
                            if (adjacentIndices.isNotEmpty()) {
                                val spawnIndex = adjacentIndices.random()
                                val bodyType = defender.storedBodies.first()
                                val newBodies = defender.storedBodies.drop(1)
                                
                                val defaultMaxTimer = when(bodyType) {
                                    DefenderType.ATTACKER -> 3; DefenderType.BUILDER -> 4; DefenderType.CANNON -> 5; DefenderType.DEATH -> 6; DefenderType.HOSPITAL -> 15; DefenderType.SNIPER -> 5; DefenderType.MAGE -> 4; else -> 1
                                }
                                defenders[spawnIndex] = Defender(type = bodyType, baseLevel = 1, maxTimer = defaultMaxTimer)
                                
                                defenders[i] = defender.copy(timer = 0, maxTimer = maxTimer, effectiveLevel = effectiveLevel, storedBodies = newBodies)
                                shouldResetTimer = true
                                _events.tryEmit(CombatEvent.Heal(col, isSouth))
                            }
                        }
                    }
                    DefenderType.UPGRADER, DefenderType.SHIELD -> {
                        shouldResetTimer = true
                    }
                }

                if (shouldResetTimer) newTimer = 0
                // Safe update to preserve Hospital stored bodies modification
                if (defenders[i] != null && defenders[i]?.id == defender.id) {
                    val currentStored = defenders[i]?.storedBodies ?: defender.storedBodies
                    defenders[i] = defender.copy(timer = newTimer, maxTimer = maxTimer, effectiveLevel = effectiveLevel, storedBodies = currentStored)
                }
            }
        }

        processSide(newSouthDefenders, newNorthDefenders, newSouthWall, newNorthWall, true)
        processSide(newNorthDefenders, newSouthDefenders, newNorthWall, newSouthWall, false)

        fun hasContiguousBreach(wall: List<Int>): Boolean {
            var count = 0
            for (hp in wall) {
                if (hp == 0) {
                    count++
                    if (count >= 4) return true
                } else {
                    count = 0
                }
            }
            return false
        }

        val southDestroyed = hasContiguousBreach(newSouthWall)
        val northDestroyed = hasContiguousBreach(newNorthWall)

        var gameOver = false
        var winner: String? = null

        if (southDestroyed && northDestroyed) {
            gameOver = true
            winner = "Draw"
        } else if (southDestroyed) {
            gameOver = true
            winner = "North (Opponent)"
        } else if (northDestroyed) {
            gameOver = true
            winner = "South (Player)"
        }

        _uiState.value = currentState.copy(
            southWallHp = newSouthWall,
            northWallHp = newNorthWall,
            southDefenders = newSouthDefenders,
            northDefenders = newNorthDefenders,
            isGameOver = gameOver,
            winner = winner
        )
    }

    private fun processSpawns() {
        val currentState = _uiState.value
        val types = DefenderType.entries.toTypedArray()
        
        val newSpawnPool = List(3) { Defender(type = types.random()) }

        val newNorthDefenders = currentState.northDefenders.toMutableList()
        val randomType = types.random()
        
        val upgradableSlots = newNorthDefenders.indices.filter { 
            newNorthDefenders[it]?.type == randomType && newNorthDefenders[it]!!.baseLevel < 3 
        }
        
        if (upgradableSlots.isNotEmpty()) {
            val target = upgradableSlots.random()
            val existing = newNorthDefenders[target]!!
            newNorthDefenders[target] = existing.copy(baseLevel = existing.baseLevel + 1)
        } else {
            val emptySlots = newNorthDefenders.indices.filter { newNorthDefenders[it] == null }
            if (emptySlots.isNotEmpty()) {
                val target = emptySlots.random()
                newNorthDefenders[target] = Defender(type = randomType)
            }
        }

        _uiState.value = currentState.copy(
            spawnPool = newSpawnPool,
            selectedSpawnIndex = null,
            northDefenders = newNorthDefenders
        )
    }

    fun selectSpawn(index: Int) {
        val currentState = _uiState.value
        if (currentState.isGameOver || index !in currentState.spawnPool.indices) return
        _uiState.value = currentState.copy(selectedSpawnIndex = index)
    }

    fun placeSelectedSpawn(targetSlotIndex: Int) {
        val currentState = _uiState.value
        val spawnIndex = currentState.selectedSpawnIndex ?: return
        
        if (currentState.isGameOver) return
        if (spawnIndex !in currentState.spawnPool.indices) return
        if (targetSlotIndex !in currentState.southDefenders.indices) return

        val spawnDefender = currentState.spawnPool[spawnIndex]
        val existingDefender = currentState.southDefenders[targetSlotIndex]
        val newSouthDefenders = currentState.southDefenders.toMutableList()

        if (existingDefender == null) {
            newSouthDefenders[targetSlotIndex] = spawnDefender
        } else if (existingDefender.type == spawnDefender.type && existingDefender.baseLevel < 3) {
            newSouthDefenders[targetSlotIndex] = existingDefender.copy(baseLevel = existingDefender.baseLevel + 1)
        } else {
            return
        }

        _uiState.value = currentState.copy(
            southDefenders = newSouthDefenders,
            spawnPool = emptyList(),
            selectedSpawnIndex = null
        )
    }
}
