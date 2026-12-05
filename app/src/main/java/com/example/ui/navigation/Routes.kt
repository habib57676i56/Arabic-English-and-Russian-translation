package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object StudioRoute

@Serializable
object ModelsRoute

@Serializable
object SettingsRoute

@Serializable
data class PlayerRoute(val videoId: Long)
