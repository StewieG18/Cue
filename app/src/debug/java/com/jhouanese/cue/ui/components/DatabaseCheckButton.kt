package com.jhouanese.cue.ui.components

import android.content.Intent
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jhouanese.cue.DatabaseCheckActivity
import com.jhouanese.cue.R

@Composable
internal fun DatabaseCheckButton(onSelected: () -> Unit) {
    val context = LocalContext.current
    DropdownMenuItem(
        text = { Text(stringResource(R.string.database_check_action)) },
        onClick = {
            onSelected()
            context.startActivity(Intent(context, DatabaseCheckActivity::class.java))
        },
    )
}
