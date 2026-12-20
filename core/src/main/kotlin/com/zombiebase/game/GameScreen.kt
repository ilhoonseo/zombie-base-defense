package com.zombiebase.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.FitViewport
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Core gameplay screen with four phases:
 *  DAY      - roam the ruins, collect scrap crates before the timer ends.
 *  NIGHT    - zombie waves march on the base; auto-aim shooting defends it.
 *  UPGRADE  - spend scrap between days.
 *  GAME_OVER- base or player fell; restart keeps upgrade levels.
 *
 * Controls: drag anywhere to move (virtual joystick). Shooting is automatic
 * at the nearest zombie in range. UI text is English because the built-in
 * libGDX font has no Korean glyphs; a Korean font is on the roadmap.
 */
class GameScreen(private val game: ZombieBaseGame) : ScreenAdapter() {

    private enum class Phase { DAY, NIGHT, UPGRADE, GAME_OVER }

    private class Zombie(
        val pos: Vector2,
        var hp: Float,
        val maxHp: Float,
        val speed: Float,
        val baseDamage: Float,
        val playerDamage: Float,
        val brute: Boolean
    ) {
        var attackTimer = 0f
        var wanderTarget = Vector2(pos)
        var wanderTimer = 0f
        var hitFlash = 0f
        val radius: Float get() = if (brute) 26f else 17f
    }

    private class Bullet(val pos: Vector2, val vel: Vector2, var life: Float)

    private class Pickup(val pos: Vector2, val isMedkit: Boolean, val amount: Int)

    private class FloatText(val pos: Vector2, val text: String, val color: Color) {
        var life = 1.1f
    }

    private class Button(val rect: Rectangle, val label: String, val enabled: Boolean, val action: () -> Unit)

    companion object {
        const val WORLD_W = 800f
        const val WORLD_H = 450f
        const val DAY_LENGTH = 60f
        val BASE_POS = Vector2(WORLD_W / 2f, WORLD_H / 2f + 10f)
        const val BASE_RADIUS = 62f
    }

    private val save get() = game.save

    private val camera = OrthographicCamera()
    private val viewport = FitViewport(WORLD_W, WORLD_H, camera)
    private val batch = SpriteBatch()
    private val shapes = ShapeRenderer()
    private val font = BitmapFont()
    private val layout = GlyphLayout()
    private val ground = PixelArt.groundTexture()

    private var phase = Phase.DAY
    private var phaseTimer = DAY_LENGTH
    private var elapsed = 0f

    // Player state
    private val playerPos = Vector2(BASE_POS.x, BASE_POS.y - 110f)
    private var playerHp = 100f
    private var facingRight = true
    private var walkTime = 0f
    private var fireTimer = 0f

    // Base state
    private var baseHp = 100f

    // Entities
    private val zombies = mutableListOf<Zombie>()
    private val bullets = mutableListOf<Bullet>()
    private val pickups = mutableListOf<Pickup>()
    private val floatTexts = mutableListOf<FloatText>()
    private val decorations = mutableListOf<Vector2>()

    // Night wave state
    private var spawnQueue = 0
    private var spawnTimer = 0f
    private var spawnedCount = 0

    // Joystick input
    private var joystickActive = false
    private val joystickBase = Vector2()
    private val joystickKnob = Vector2()
    private var wasTouched = false

    init {
        font.setUseIntegerPositions(false)
        // Fixed decoration spots away from the base.
        val spots = arrayOf(
            70f to 380f, 150f to 90f, 700f to 390f, 730f to 80f,
            90f to 220f, 690f to 230f, 260f to 400f, 540f to 60f
        )
        for ((x, y) in spots) decorations.add(Vector2(x, y))

        baseHp = if (save.baseHp > 0f) min(save.baseHp, baseMaxHp()) else baseMaxHp()
        startDay()
    }

    // ----- Derived stats from upgrade levels -----
    private fun baseMaxHp() = 100f + save.wallLevel * 50f
    private fun bulletDamage() = 12f + save.damageLevel * 6f
    private fun fireRate() = 2.2f + save.fireRateLevel * 0.5f
    private fun playerSpeed() = 155f + save.speedLevel * 15f
    private fun playerMaxHp() = 100f

    // ----- Phase transitions -----
    private fun startDay() {
        phase = Phase.DAY
        phaseTimer = DAY_LENGTH
        zombies.clear()
        bullets.clear()
        pickups.clear()
        playerPos.set(BASE_POS.x, BASE_POS.y - 110f)

        repeat(12) {
            pickups.add(Pickup(randomFieldPos(), isMedkit = false, amount = MathUtils.random(6, 14)))
        }
        repeat(2) {
            pickups.add(Pickup(randomFieldPos(), isMedkit = true, amount = 30))
        }
        val wanderers = min(2 + save.day / 2, 8)
        repeat(wanderers) {
            val p = randomFieldPos()
            val hp = 20f + save.day * 6f
            zombies.add(
                Zombie(p, hp, hp, speed = 30f, baseDamage = 3f, playerDamage = 6f, brute = false)
            )
        }
        persist()
    }

    private fun startNight() {
        phase = Phase.NIGHT
        spawnQueue = 8 + save.day * 4
        spawnedCount = 0
        spawnTimer = 1.0f
        addFloatText(Vector2(BASE_POS.x, BASE_POS.y + 120f), "NIGHT ${save.day} - DEFEND THE BASE!", Color(1f, 0.45f, 0.4f, 1f))
    }

    private fun dawn() {
        save.day += 1
        if (save.day > save.bestDay) save.bestDay = save.day
        playerHp = min(playerMaxHp(), playerHp + 25f)
        phase = Phase.UPGRADE
        persist()
    }

    private fun gameOver() {
        if (save.day > save.bestDay) save.bestDay = save.day
        phase = Phase.GAME_OVER
        persist()
    }

    private fun persist() {
        save.baseHp = baseHp
        save.save()
    }

    private fun randomFieldPos(): Vector2 {
        while (true) {
            val x = MathUtils.random(40f, WORLD_W - 40f)
            val y = MathUtils.random(40f, WORLD_H - 40f)
            if (Vector2.dst(x, y, BASE_POS.x, BASE_POS.y) > BASE_RADIUS + 70f) return Vector2(x, y)
        }
    }

    // ----- Update -----
    override fun render(delta: Float) {
        val dt = min(delta, 0.05f)
        elapsed += dt
        update(dt)
        draw()
    }

    private fun update(dt: Float) {
        when (phase) {
            Phase.DAY -> {
                phaseTimer -= dt
                updatePlayer(dt)
                updateZombies(dt, night = false)
                updateBullets(dt)
                updatePickups()
                if (phaseTimer <= 0f) startNight()
            }
            Phase.NIGHT -> {
                updateSpawning(dt)
                updatePlayer(dt)
                updateZombies(dt, night = true)
                updateBullets(dt)
                updatePickups()
                if (spawnQueue == 0 && zombies.isEmpty()) dawn()
            }
            Phase.UPGRADE, Phase.GAME_OVER -> updateButtons()
        }

        val iter = floatTexts.iterator()
        while (iter.hasNext()) {
            val ft = iter.next()
            ft.life -= dt
            ft.pos.y += 26f * dt
            if (ft.life <= 0f) iter.remove()
        }
        wasTouched = Gdx.input.isTouched
    }

    private fun touchWorld(): Vector2 {
        val v = Vector2(Gdx.input.x.toFloat(), Gdx.input.y.toFloat())
        return viewport.unproject(v)
    }

    private fun updatePlayer(dt: Float) {
        // Virtual joystick: drag anywhere.
        if (Gdx.input.isTouched) {
            val touch = touchWorld()
            if (!joystickActive) {
                joystickActive = true
                joystickBase.set(touch)
            }
            joystickKnob.set(touch)
        } else {
            joystickActive = false
        }

        if (joystickActive) {
            val dx = joystickKnob.x - joystickBase.x
            val dy = joystickKnob.y - joystickBase.y
            val len = sqrt(dx * dx + dy * dy)
            if (len > 12f) {
                val scale = min(len, 60f) / len
                val moveX = dx * scale / 60f * playerSpeed() * dt
                val moveY = dy * scale / 60f * playerSpeed() * dt
                playerPos.x = MathUtils.clamp(playerPos.x + moveX, 24f, WORLD_W - 24f)
                playerPos.y = MathUtils.clamp(playerPos.y + moveY, 24f, WORLD_H - 24f)
                if (dx > 4f) facingRight = true else if (dx < -4f) facingRight = false
                walkTime += dt
            }
        }

        // Auto-aim shooting at the nearest zombie in range.
        fireTimer -= dt
        if (fireTimer <= 0f) {
            val target = zombies
                .filter { it.pos.dst(playerPos) <= 270f }
                .minByOrNull { it.pos.dst(playerPos) }
            if (target != null) {
                val dir = Vector2(target.pos).sub(playerPos).nor()
                val muzzle = Vector2(playerPos.x + dir.x * 18f, playerPos.y + 14f + dir.y * 18f)
                bullets.add(Bullet(muzzle, Vector2(dir).scl(560f), life = 0.55f))
                fireTimer = 1f / fireRate()
                if (dir.x > 0.1f) facingRight = true else if (dir.x < -0.1f) facingRight = false
            } else {
                fireTimer = 0.05f
            }
        }
    }

    private fun updateSpawning(dt: Float) {
        if (spawnQueue <= 0) return
        spawnTimer -= dt
        if (spawnTimer > 0f) return
        spawnTimer = max(0.4f, 1.7f - save.day * 0.1f)
        spawnQueue--
        spawnedCount++

        val edge = MathUtils.random(3)
        val pos = when (edge) {
            0 -> Vector2(MathUtils.random(0f, WORLD_W), WORLD_H + 24f)
            1 -> Vector2(MathUtils.random(0f, WORLD_W), -24f)
            2 -> Vector2(-24f, MathUtils.random(0f, WORLD_H))
            else -> Vector2(WORLD_W + 24f, MathUtils.random(0f, WORLD_H))
        }
        val brute = save.day >= 3 && spawnedCount % 10 == 0
        val hpBase = 26f + save.day * 11f
        val hp = if (brute) hpBase * 6f else hpBase
        val speedBase = min(38f + save.day * 2.2f, 78f) * MathUtils.random(0.85f, 1.15f)
        zombies.add(
            Zombie(
                pos = pos,
                hp = hp,
                maxHp = hp,
                speed = if (brute) speedBase * 0.55f else speedBase,
                baseDamage = (3f + save.day * 0.7f) * if (brute) 3f else 1f,
                playerDamage = (7f + save.day * 0.5f) * if (brute) 2f else 1f,
                brute = brute
            )
        )
    }

    private fun updateZombies(dt: Float, night: Boolean) {
        val iter = zombies.iterator()
        while (iter.hasNext()) {
            val z = iter.next()
            if (z.hp <= 0f) {
                save.scrap += if (z.brute) 25 else MathUtils.random(1, 3)
                addFloatText(Vector2(z.pos.x, z.pos.y + 24f), "+SCRAP", Color(1f, 0.85f, 0.4f, 1f))
                iter.remove()
                continue
            }
            z.hitFlash = max(0f, z.hitFlash - dt)
            z.attackTimer -= dt

            val distToPlayer = z.pos.dst(playerPos)
            val distToBase = z.pos.dst(BASE_POS)

            // Contact damage to the player.
            if (distToPlayer < z.radius + 16f && z.attackTimer <= 0f) {
                playerHp -= z.playerDamage
                z.attackTimer = 0.8f
                addFloatText(Vector2(playerPos.x, playerPos.y + 34f), "-${z.playerDamage.toInt()} HP", Color(1f, 0.4f, 0.4f, 1f))
                if (playerHp <= 0f) {
                    playerHp = 0f
                    gameOver()
                    return
                }
            }

            val target: Vector2 = when {
                night -> BASE_POS
                distToPlayer < 170f -> playerPos
                else -> {
                    z.wanderTimer -= dt
                    if (z.wanderTimer <= 0f) {
                        z.wanderTimer = MathUtils.random(2f, 4f)
                        z.wanderTarget = randomFieldPos()
                    }
                    z.wanderTarget
                }
            }

            if (night && distToBase <= BASE_RADIUS + z.radius) {
                // Chewing on the base wall.
                if (z.attackTimer <= 0f) {
                    baseHp -= z.baseDamage
                    z.attackTimer = 1.0f
                    if (baseHp <= 0f) {
                        baseHp = 0f
                        gameOver()
                        return
                    }
                }
            } else {
                val dir = Vector2(target).sub(z.pos)
                val len = dir.len()
                if (len > 4f) {
                    dir.scl(z.speed * dt / len)
                    z.pos.add(dir)
                }
            }
        }
    }

    private fun updateBullets(dt: Float) {
        val iter = bullets.iterator()
        while (iter.hasNext()) {
            val b = iter.next()
            b.life -= dt
            b.pos.x += b.vel.x * dt
            b.pos.y += b.vel.y * dt
            var consumed = b.life <= 0f
            if (!consumed) {
                for (z in zombies) {
                    if (z.hp > 0f && z.pos.dst(b.pos) <= z.radius + 4f) {
                        z.hp -= bulletDamage()
                        z.hitFlash = 0.08f
                        consumed = true
                        break
                    }
                }
            }
            if (consumed) iter.remove()
        }
    }

    private fun updatePickups() {
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            if (p.pos.dst(playerPos) <= 34f) {
                if (p.isMedkit) {
                    playerHp = min(playerMaxHp(), playerHp + p.amount)
                    addFloatText(Vector2(playerPos.x, playerPos.y + 34f), "+${p.amount} HP", Color(0.5f, 1f, 0.6f, 1f))
                } else {
                    save.scrap += p.amount
                    addFloatText(Vector2(p.pos.x, p.pos.y + 22f), "+${p.amount} SCRAP", Color(1f, 0.85f, 0.4f, 1f))
                }
                iter.remove()
            }
        }
    }

    private fun addFloatText(pos: Vector2, text: String, color: Color) {
        floatTexts.add(FloatText(pos, text, color))
    }

    // ----- Upgrade / game-over buttons -----
    private fun upgradeButtons(): List<Button> {
        val buttons = mutableListOf<Button>()
        val x = WORLD_W / 2f - 230f
        var y = WORLD_H - 150f
        val w = 460f
        val h = 44f
        val gap = 10f

        fun add(label: String, cost: Int, enabled: Boolean = true, action: () -> Unit) {
            buttons.add(Button(Rectangle(x, y, w, h), "$label   [$cost SCRAP]", enabled && save.scrap >= cost) {
                if (save.scrap >= cost) {
                    save.scrap -= cost
                    action()
                    persist()
                }
            })
            y -= h + gap
        }

        add("WALL HP +50  (Lv.${save.wallLevel})", 30 + save.wallLevel * 25) {
            save.wallLevel++
            baseHp = min(baseMaxHp(), baseHp + 50f)
        }
        add("WEAPON DAMAGE +6  (Lv.${save.damageLevel})", 25 + save.damageLevel * 20) {
            save.damageLevel++
        }
        add("FIRE RATE +0.5/s  (Lv.${save.fireRateLevel})", 25 + save.fireRateLevel * 20) {
            save.fireRateLevel++
        }
        add("MOVE SPEED +15  (Lv.${save.speedLevel})", 20 + save.speedLevel * 15) {
            save.speedLevel++
        }
        add("REPAIR BASE +60 HP", 20, enabled = baseHp < baseMaxHp()) {
            baseHp = min(baseMaxHp(), baseHp + 60f)
        }
        buttons.add(Button(Rectangle(x, y - 6f, w, 52f), "START DAY ${save.day}", true) {
            startDay()
        })
        return buttons
    }

    private fun gameOverButtons(): List<Button> {
        return listOf(
            Button(Rectangle(WORLD_W / 2f - 170f, 120f, 340f, 56f), "RESTART (KEEP UPGRADES)", true) {
                save.resetRun()
                baseHp = baseMaxHp()
                playerHp = playerMaxHp()
                startDay()
            }
        )
    }

    private fun currentButtons(): List<Button> = when (phase) {
        Phase.UPGRADE -> upgradeButtons()
        Phase.GAME_OVER -> gameOverButtons()
        else -> emptyList()
    }

    private fun updateButtons() {
        if (Gdx.input.isTouched && !wasTouched) {
            val touch = touchWorld()
            for (button in currentButtons()) {
                if (button.enabled && button.rect.contains(touch.x, touch.y)) {
                    button.action()
                    break
                }
            }
        }
    }

    // ----- Drawing -----
    private fun draw() {
        Gdx.gl.glClearColor(0.13f, 0.16f, 0.12f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        camera.update()
        batch.projectionMatrix = camera.combined
        shapes.projectionMatrix = camera.combined

        batch.begin()
        batch.color = Color.WHITE
        batch.draw(ground, 0f, 0f, WORLD_W, WORLD_H)
        for (d in decorations) {
            batch.draw(PixelArt.deadTree, d.x - 20f, d.y - 6f, 40f, 37f)
        }
        for (p in pickups) {
            val bob = MathUtils.sin(elapsed * 3f + p.pos.x) * 2f
            if (p.isMedkit) {
                batch.draw(PixelArt.medkit, p.pos.x - 17f, p.pos.y - 14f + bob, 34f, 28f)
            } else {
                batch.draw(PixelArt.crate, p.pos.x - 18f, p.pos.y - 18f + bob, 36f, 36f)
            }
        }
        // Base fort.
        batch.draw(PixelArt.base, BASE_POS.x - 95f, BASE_POS.y - 52f, 190f, 100f)

        // Entities sorted so lower on screen draws in front.
        val sortedZombies = zombies.sortedByDescending { it.pos.y }
        for (z in sortedZombies) {
            val tex = if (z.brute) PixelArt.zombieBrute else PixelArt.zombie
            val w = if (z.brute) 62f else 44f
            val h = if (z.brute) 62f else 44f
            val wobble = MathUtils.sin(elapsed * 6f + z.pos.x * 0.1f) * 2f
            batch.color = if (z.hitFlash > 0f) Color(1f, 0.55f, 0.55f, 1f) else Color.WHITE
            batch.draw(tex, z.pos.x - w / 2f, z.pos.y - h / 2f + wobble, w, h)
        }
        batch.color = Color.WHITE

        // Player with walk bob and facing flip.
        val bob = if (joystickActive) abs(MathUtils.sin(walkTime * 10f)) * 3f else 0f
        val pw = 46f
        val ph = 50f
        if (facingRight) {
            batch.draw(PixelArt.player, playerPos.x - pw / 2f, playerPos.y - ph / 2f + bob, pw, ph)
        } else {
            batch.draw(PixelArt.player, playerPos.x + pw / 2f, playerPos.y - ph / 2f + bob, -pw, ph)
        }
        batch.end()

        // Bullets, HP bars, night tint, joystick.
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(1f, 0.9f, 0.45f, 1f)
        for (b in bullets) shapes.circle(b.pos.x, b.pos.y, 3.5f)
        for (z in zombies) {
            if (z.hp < z.maxHp) {
                val w = if (z.brute) 52f else 36f
                val ratio = MathUtils.clamp(z.hp / z.maxHp, 0f, 1f)
                shapes.color = Color(0f, 0f, 0f, 0.55f)
                shapes.rect(z.pos.x - w / 2f, z.pos.y + z.radius + 8f, w, 5f)
                shapes.color = Color(0.85f, 0.3f, 0.25f, 1f)
                shapes.rect(z.pos.x - w / 2f, z.pos.y + z.radius + 8f, w * ratio, 5f)
            }
        }
        if (phase == Phase.NIGHT) {
            shapes.color = Color(0.05f, 0.08f, 0.28f, 0.42f)
            shapes.rect(0f, 0f, WORLD_W, WORLD_H)
        }
        if (joystickActive && (phase == Phase.DAY || phase == Phase.NIGHT)) {
            shapes.color = Color(1f, 1f, 1f, 0.18f)
            shapes.circle(joystickBase.x, joystickBase.y, 52f)
            val dx = joystickKnob.x - joystickBase.x
            val dy = joystickKnob.y - joystickBase.y
            val len = sqrt(dx * dx + dy * dy)
            val scale = if (len > 52f) 52f / len else 1f
            shapes.color = Color(1f, 1f, 1f, 0.4f)
            shapes.circle(joystickBase.x + dx * scale, joystickBase.y + dy * scale, 24f)
        }
        shapes.end()

        drawHud()
        if (phase == Phase.UPGRADE) drawUpgradeOverlay()
        if (phase == Phase.GAME_OVER) drawGameOverOverlay()
    }

    private fun drawText(text: String, x: Float, y: Float, scale: Float, color: Color, center: Boolean = false) {
        font.data.setScale(scale)
        font.color = color
        if (center) {
            layout.setText(font, text)
            font.draw(batch, text, x - layout.width / 2f, y)
        } else {
            font.draw(batch, text, x, y)
        }
    }

    private fun drawHud() {
        // Bars (shapes first, then text).
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Base HP bar, top center.
        val barW = 300f
        val baseRatio = MathUtils.clamp(baseHp / baseMaxHp(), 0f, 1f)
        shapes.color = Color(0f, 0f, 0f, 0.55f)
        shapes.rect(WORLD_W / 2f - barW / 2f, WORLD_H - 30f, barW, 14f)
        shapes.color = Color(0.45f, 0.75f, 0.4f, 1f)
        shapes.rect(WORLD_W / 2f - barW / 2f, WORLD_H - 30f, barW * baseRatio, 14f)
        // Player HP bar, bottom left.
        val playerRatio = MathUtils.clamp(playerHp / playerMaxHp(), 0f, 1f)
        shapes.color = Color(0f, 0f, 0f, 0.55f)
        shapes.rect(16f, 16f, 180f, 12f)
        shapes.color = Color(0.85f, 0.35f, 0.3f, 1f)
        shapes.rect(16f, 16f, 180f * playerRatio, 12f)
        shapes.end()

        batch.begin()
        drawText("BASE ${baseHp.toInt()}/${baseMaxHp().toInt()}", WORLD_W / 2f, WORLD_H - 36f, 1.1f, Color.WHITE, center = true)
        drawText("HP ${playerHp.toInt()}", 16f, 44f, 1.1f, Color.WHITE)

        val phaseLabel = when (phase) {
            Phase.DAY -> "DAY ${save.day}  -  ${max(0, phaseTimer.toInt())}s TO NIGHT"
            Phase.NIGHT -> "NIGHT ${save.day}  -  ZOMBIES LEFT: ${zombies.size + spawnQueue}"
            Phase.UPGRADE -> "DAWN OF DAY ${save.day}"
            Phase.GAME_OVER -> "GAME OVER"
        }
        drawText(phaseLabel, 16f, WORLD_H - 14f, 1.5f, Color(1f, 0.95f, 0.8f, 1f))
        drawText("SCRAP: ${save.scrap}", WORLD_W - 170f, WORLD_H - 14f, 1.5f, Color(1f, 0.85f, 0.4f, 1f))
        if (phase == Phase.DAY) {
            drawText("COLLECT CRATES!", WORLD_W / 2f, 40f, 1.3f, Color(1f, 1f, 1f, 0.85f), center = true)
        }
        for (ft in floatTexts) {
            val c = Color(ft.color)
            c.a = MathUtils.clamp(ft.life, 0f, 1f)
            drawText(ft.text, ft.pos.x, ft.pos.y, 1.2f, c, center = true)
        }
        batch.end()
    }

    private fun drawPanelAndButtons(title: String, subtitle: String) {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(0f, 0f, 0f, 0.62f)
        shapes.rect(0f, 0f, WORLD_W, WORLD_H)
        for (button in currentButtons()) {
            shapes.color = if (button.enabled) Color(0.24f, 0.42f, 0.28f, 0.95f) else Color(0.3f, 0.3f, 0.3f, 0.9f)
            shapes.rect(button.rect.x, button.rect.y, button.rect.width, button.rect.height)
        }
        shapes.end()

        batch.begin()
        drawText(title, WORLD_W / 2f, WORLD_H - 42f, 2.4f, Color(1f, 0.95f, 0.8f, 1f), center = true)
        drawText(subtitle, WORLD_W / 2f, WORLD_H - 76f, 1.4f, Color.WHITE, center = true)
        for (button in currentButtons()) {
            val color = if (button.enabled) Color.WHITE else Color(0.65f, 0.65f, 0.65f, 1f)
            drawText(
                button.label,
                button.rect.x + button.rect.width / 2f,
                button.rect.y + button.rect.height / 2f + 8f,
                1.35f,
                color,
                center = true
            )
        }
        batch.end()
    }

    private fun drawUpgradeOverlay() {
        drawPanelAndButtons(
            "YOU SURVIVED THE NIGHT",
            "SCRAP: ${save.scrap}   -   BASE HP: ${baseHp.toInt()}/${baseMaxHp().toInt()}"
        )
    }

    private fun drawGameOverOverlay() {
        drawPanelAndButtons(
            "THE BASE HAS FALLEN",
            "SURVIVED TO DAY ${save.day}   -   BEST: DAY ${max(save.bestDay, save.day)}"
        )
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun dispose() {
        batch.dispose()
        shapes.dispose()
        font.dispose()
        ground.dispose()
        PixelArt.player.dispose()
        PixelArt.zombie.dispose()
        PixelArt.zombieBrute.dispose()
        PixelArt.crate.dispose()
        PixelArt.medkit.dispose()
        PixelArt.base.dispose()
        PixelArt.deadTree.dispose()
    }
}
