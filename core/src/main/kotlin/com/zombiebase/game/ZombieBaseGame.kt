package com.zombiebase.game

import com.badlogic.gdx.Game

class ZombieBaseGame : Game() {

    lateinit var save: SaveData
        private set

    override fun create() {
        save = SaveData()
        setScreen(GameScreen(this))
    }
}
