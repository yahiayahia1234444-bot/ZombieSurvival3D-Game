package com.example.data

import android.content.Context
import com.example.game.model.ShelterRoom
import com.example.game.model.ShelterState
import org.json.JSONObject

/** Synchronous device-local persistence for Shelter upgrade levels. */
class WorldMetaStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(userId: String): ShelterState {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return ShelterState()
        return runCatching {
            val obj = JSONObject(raw)
            val rooms = ShelterRoom.entries.associateWith { room ->
                obj.optInt(room.name, 1).coerceIn(1, room.maxLevel)
            }
            ShelterState(
                roomLevels = rooms,
                shelterSupplies = obj.optInt("supplies", 0).coerceAtLeast(0)
            )
        }.getOrDefault(ShelterState())
    }

    fun save(userId: String, state: ShelterState) {
        val obj = JSONObject().apply {
            ShelterRoom.entries.forEach { room ->
                put(room.name, state.levelOf(room))
            }
            put("supplies", state.shelterSupplies)
        }
        prefs.edit().putString(KEY_PREFIX + userId, obj.toString()).commit()
    }

    companion object {
        private const val PREFS_NAME = "zombie_world_meta"
        private const val KEY_PREFIX = "shelter_"
    }
}
