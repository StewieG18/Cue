package com.jhouanese.cue.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.getSelectedDate
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhouanese.cue.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineDateDialog(
    today: LocalDate,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val firstSelectableMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val selectableDates = remember(firstSelectableMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis >= firstSelectableMillis
            }
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = today.year..maxOf(today.year + 100, initialDate.year),
        selectableDates = selectableDates,
    )
    val selectedDate = pickerState.getSelectedDate()?.takeUnless { it.isBefore(today) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = selectedDate != null,
                onClick = { selectedDate?.let(onDateSelected) },
            ) {
                Text(stringResource(R.string.add_task_next))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeadlineTimeDialog(
    date: LocalDate,
    initialTime: LocalTime,
    now: ZonedDateTime,
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit,
) {
    fun deadlineMillis(time: LocalTime): Long = date.atTime(time).atZone(now.zone).toInstant().toEpochMilli()

    CueTimeDialog(
        initialTime = initialTime,
        onDismiss = onDismiss,
        isTimeAllowed = { deadlineMillis(it) >= now.toInstant().toEpochMilli() },
        onTimeSelected = {
            val millis = deadlineMillis(it)
            if (millis >= System.currentTimeMillis()) onTimeSelected(millis)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CueTimeDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    isTimeAllowed: (LocalTime) -> Boolean = { true },
    onTimeSelected: (LocalTime) -> Unit,
) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    val selectedTime = LocalTime.of(pickerState.hour, pickerState.minute)
    val canConfirm = isTimeAllowed(selectedTime)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 600.dp),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.add_task_select_time),
                    modifier = Modifier.align(Alignment.Start),
                    style = MaterialTheme.typography.titleMedium,
                )
                TimePicker(state = pickerState)
                if (!canConfirm) {
                    Text(
                        text = stringResource(R.string.add_task_past_deadline),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_cancel)) }
                    TextButton(
                        enabled = canConfirm,
                        onClick = { onTimeSelected(selectedTime) },
                    ) {
                        Text(stringResource(R.string.add_task_set_time))
                    }
                }
            }
        }
    }
}
