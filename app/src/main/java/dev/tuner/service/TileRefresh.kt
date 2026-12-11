package dev.tuner.service

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import dev.tuner.tiles.CaffeineTile

object TileRefresh {
    /** Asks the system to re-read the Caffeine tile's state, e.g. after the screen turned it off. */
    fun request(context: Context) {
        runCatching { TileService.requestListeningState(context, ComponentName(context, CaffeineTile::class.java)) }
    }
}
