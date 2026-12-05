package com.caleb.prism

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme

@Composable internal fun LookControls(library: LookLibrary, scene: Scene) {
    val colors = KlobTheme.colors
    var name by rememberSaveable { mutableStateOf("") }
    var dialog by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<LookPreset?>(null) }
    var deleting by remember { mutableStateOf<LookPreset?>(null) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Saved Looks", color = colors.text, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        SettingHelp("Look library")
        TextButton(onClick = { rename = null; name = scene.title; dialog = true }, enabled = library.looks.size < 32, shape = KlobShape) { Text("Save new") }
    }
    Text("Pattern, tuning, and effects // audio and timing stay connected", color = colors.muted, fontSize = 11.sp)
    OverlaySlider("Transition time", library.seconds, 0f..8f, if (library.seconds == 0f) "Cut" else "%.1f s".format(library.seconds),
        0, null, {}, library::duration)
    library.queued?.let { queued ->
        Surface(color = colors.hover, shape = KlobShape, border = BorderStroke(1.dp, colors.line)) {
            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                Text("Queued // ${queued.name}", color = colors.text)
                Text(library.message, color = colors.muted, fontSize = 11.sp)
                Row {
                    TextButton(onClick = { library.applyNow(queued) }, shape = KlobShape) { Text("Apply now") }
                    TextButton(onClick = library::cancel, shape = KlobShape) { Text("Cancel") }
                    SettingHelp("Phrase cue")
                }
            }
        }
    }
    if (library.queued == null && library.message.isNotBlank()) Text(library.message, color = colors.muted, fontSize = 11.sp)
    FilterChip(
        selected = favorites,
        onClick = { favorites = !favorites },
        label = { Text("Favorites") },
        shape = KlobShape,
        colors = klobFilterChipColors(),
        border = klobFilterChipBorder(favorites),
    )
    val visible = library.looks.filter { !favorites || it.favorite }
    if (visible.isEmpty()) Text(if (favorites) "Star a look to add a favorite." else "Save a look to start your library. Up to 32 looks.", color = colors.muted, fontSize = 12.sp)
    visible.forEach { look ->
        key(look.id) {
            var menu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { library.favorite(look) }, modifier = Modifier.semantics { contentDescription = "${if (look.favorite) "Unfavorite" else "Favorite"} ${look.name}" }) {
                    Text(if (look.favorite) "★" else "☆", fontSize = 23.sp,
                        color = if (look.favorite) colors.accent else colors.text)
                }
                Column(Modifier.weight(1f)) {
                    Text(look.name, color = colors.text, fontSize = 13.sp)
                    Text(look.settings.scene.title, color = colors.muted, fontSize = 10.sp)
                }
                TextButton(onClick = { library.applyNow(look) }, shape = KlobShape, modifier = Modifier.semantics { contentDescription = "Apply ${look.name}" }) { Text("Play", fontSize = 11.sp) }
                TextButton(onClick = { library.queue(look) }, shape = KlobShape, modifier = Modifier.semantics { contentDescription = "Queue ${look.name} on next phrase" }) { Text("Cue", fontSize = 11.sp) }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Options for ${look.name}" }) { Text("⋮", fontSize = 23.sp, color = colors.text) }
                    DropdownMenu(menu, { menu = false }, shape = KlobShape, containerColor = floatingSurface()) {
                        DropdownMenuItem({ Text("Rename") }, { menu = false; rename = look; name = look.name; dialog = true })
                        DropdownMenuItem({ Text("Delete") }, { menu = false; deleting = look })
                    }
                }
            }
        }
    }
    if (dialog) AlertDialog(
        onDismissRequest = { dialog = false },
        shape = KlobShape,
        containerColor = floatingSurface(),
        titleContentColor = colors.text,
        textContentColor = colors.text,
        title = { Text(if (rename == null) "Save Look" else "Rename Look") },
        text = { OutlinedTextField(name, { name = it.take(40) }, label = { Text("Look name") }, singleLine = true, shape = KlobShape) },
        confirmButton = {
            Button(
                onClick = { if (rename == null) library.save(name) else library.rename(rename!!, name); dialog = false },
                enabled = name.isNotBlank(),
                shape = KlobShape,
                colors = klobPrimaryButtonColors(),
                border = klobPrimaryButtonBorder(name.isNotBlank()),
            ) { Text("SAVE") }
        },
        dismissButton = { TextButton(onClick = { dialog = false }, shape = KlobShape) { Text("Cancel") } },
    )
    deleting?.let { look ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            shape = KlobShape,
            containerColor = floatingSurface(),
            titleContentColor = colors.text,
            textContentColor = colors.text,
            title = { Text("Delete ${look.name}?") },
            text = { Text("This removes the saved look from this device.") },
            confirmButton = {
                TextButton(onClick = { library.delete(look); deleting = null }, shape = KlobShape) {
                    Text("DELETE", color = colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }, shape = KlobShape) { Text("Cancel") } },
        )
    }
}
