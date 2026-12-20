package com.zombiebase.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences

/**
 * Persistent progress stored in SharedPreferences (via libGDX Preferences).
 * Upgrade levels and best day survive a game over; day/scrap/base HP are
 * the current run and are saved at every dawn so the app can resume.
 */
class SaveData {

    private val prefs: Preferences = Gdx.app.getPreferences("zombie-base-save")

    var day: Int = 1
    var scrap: Int = 0
    var baseHp: Float = -1f // -1 means "full" for a fresh run

    var wallLevel: Int = 0
    var damageLevel: Int = 0
    var fireRateLevel: Int = 0
    var speedLevel: Int = 0

    var bestDay: Int = 0

    init {
        load()
    }

    fun load() {
        day = prefs.getInteger("day", 1).coerceAtLeast(1)
        scrap = prefs.getInteger("scrap", 0).coerceAtLeast(0)
        baseHp = prefs.getFloat("baseHp", -1f)
        wallLevel = prefs.getInteger("wallLevel", 0)
        damageLevel = prefs.getInteger("damageLevel", 0)
        fireRateLevel = prefs.getInteger("fireRateLevel", 0)
        speedLevel = prefs.getInteger("speedLevel", 0)
        bestDay = prefs.getInteger("bestDay", 0)
    }

    fun save() {
        prefs.putInteger("day", day)
        prefs.putInteger("scrap", scrap)
        prefs.putFloat("baseHp", baseHp)
        prefs.putInteger("wallLevel", wallLevel)
        prefs.putInteger("damageLevel", damageLevel)
        prefs.putInteger("fireRateLevel", fireRateLevel)
        prefs.putInteger("speedLevel", speedLevel)
        prefs.putInteger("bestDay", bestDay)
        prefs.flush()
    }

    /** Reset the current run after a game over. Upgrades are kept (meta progression). */
    fun resetRun() {
        day = 1
        scrap = 0
        baseHp = -1f
        save()
    }
}
