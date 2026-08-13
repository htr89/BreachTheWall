# Breach The Wall

Breach The Wall is a fast-paced, real-time strategic auto-battler built with Jetpack Compose. Two sides (North and South) face off with automated defenders behind a wall. Players must dynamically spawn, position, and level up units to break through the opponent's wall while keeping their own intact!

## Gameplay Mechanics

### The Board
- **Walls**: Each side has an 8-segment wall. Each segment starts with 10 HP. The game ends when one side loses 4 or more wall segments.
- **Defenders**: Behind each wall are two lines of defenders (Front Line and Back Line). 
- **Spawn Pool**: Players draw randomly from a pool of 3 defender types in the center of the screen, placing them strategically on their side of the board.

### Defender Types
1. **Attacker (A)**: Deals 1/2/3 damage per second to the opposite wall segment.
2. **Builder (B)**: Heals 1/2/3 HP per second to their own wall segment directly in front of them (max 10 HP).
3. **Cannon (C)**: Takes 10 seconds to charge, then deals a massive 5/10/15 damage to the opposite wall.
4. **Death (D)**: Kills one random enemy defender anywhere on the board. Cooldown decreases with level (10s / 7s / 4s).
5. **Upgrader (U)**: Radiates an aura that temporarily gives +1 Level to surrounding friendly defenders. 
   - Level 1: Buffs Left & Right
   - Level 2: Buffs Left, Right, Front, Back
   - Level 3: Buffs all 8 surrounding slots (including diagonals)

### Leveling System
Defenders can reach a maximum of **Level 3**. 
- **Direct Level Up**: Place an identical defender from the spawn pool directly on top of an existing defender to permanently increase its base level.
- **Upgrader Aura**: An upgrader temporarily boosts the *effective level* of nearby units. (Auras from multiple upgraders do not stack on a single unit, but the highest base level upgrader dictates the aura's reach).

## Technical Details
- **Architecture**: MVI/MVVM utilizing Kotlin Coroutines and Flow for real-time game loops.
- **UI**: 100% Jetpack Compose.
- **Animations**: Custom transient event-driven animation system that translates coordinate positions dynamically based on real-time layout bounds.
