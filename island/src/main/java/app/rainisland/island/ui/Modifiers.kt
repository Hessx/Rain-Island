package app.rainisland.island.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

internal fun Modifier.clickableRole(onClick: () -> Unit): Modifier =
    clickable(role = Role.Button, onClick = onClick)
