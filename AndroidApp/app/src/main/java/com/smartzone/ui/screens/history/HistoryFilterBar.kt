
package com.smartzone.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.smartzone.ui.theme.*

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// HISTORY FILTER BAR
// =========================================

@Composable
fun HistoryFilterBar(

    filters: HistoryFilterState,

    onEventTypeChange: (HistoryEventType) -> Unit,

    onDateFilterChange: (HistoryDateFilter) -> Unit,

    onSortOrderChange: (HistorySortOrder) -> Unit,

    onCustomRangeChange: (LocalDate, LocalDate) -> Unit,

    onResetFilters: () -> Unit

) {

    var showDateRangeDialog by remember {
        mutableStateOf(false)
    }

    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = SmartZoneBorder,
                shape = shape
            ),
        color = SmartZoneSurface,
        shape = shape
    ) {

        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            // =================================
            // FILTER HEADER
            // =================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(21.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Filters",
                    color = SmartZoneTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    onClick = onResetFilters,
                    enabled = filters.hasActiveFilters,
                    contentPadding = PaddingValues(
                        horizontal = 8.dp
                    )
                ) {

                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (filters.hasActiveFilters) {
                            SmartZonePrimary
                        } else {
                            SmartZoneTextMuted
                        }
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        text = "Reset",
                        color = if (filters.hasActiveFilters) {
                            SmartZonePrimary
                        } else {
                            SmartZoneTextMuted
                        },
                        fontSize = 12.sp
                    )
                }
            }


            // =================================
            // EVENT TYPE SELECTOR
            // =================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(7.dp)
            ) {

                HistoryEventType.entries.forEach { eventType ->

                    val selected =
                        filters.eventType == eventType

                    val accent = when (eventType) {

                        HistoryEventType.ALL ->
                            SmartZonePrimary

                        HistoryEventType.ENTRY ->
                            SmartZoneDanger

                        HistoryEventType.EXIT ->
                            SmartZoneSuccess
                    }

                    FilterChip(
                        selected = selected,

                        onClick = {
                            onEventTypeChange(eventType)
                        },

                        modifier = Modifier.weight(1f),

                        label = {

                            Box(
                                modifier =
                                    Modifier.fillMaxWidth(),
                                contentAlignment =
                                    Alignment.Center
                            ) {

                                Text(
                                    text = eventType.label,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow =
                                        TextOverflow.Ellipsis,
                                    fontWeight = if (selected) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    }
                                )
                            }
                        },

                        shape = RoundedCornerShape(10.dp),

                        colors =
                            FilterChipDefaults.filterChipColors(
                                containerColor =
                                    SmartZoneBackground,
                                labelColor =
                                    SmartZoneTextSecondary,
                                selectedContainerColor =
                                    accent.copy(alpha = 0.15f),
                                selectedLabelColor = accent
                            ),

                        border =
                            FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SmartZoneBorder,
                                selectedBorderColor =
                                    accent.copy(alpha = 0.6f)
                            )
                    )
                }
            }


            // =================================
            // DATE AND SORT DROPDOWNS
            // =================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(10.dp)
            ) {

                HistoryDropdown(
                    modifier = Modifier.weight(1f),

                    label = "Date range",

                    selectedValue =
                        filters.dateFilter.label,

                    options =
                        HistoryDateFilter.entries.map {
                            it.label
                        },

                    onOptionSelected = { index ->

                        val selected =
                            HistoryDateFilter.entries[index]

                        if (
                            selected ==
                            HistoryDateFilter.CUSTOM
                        ) {
                            showDateRangeDialog = true
                        } else {
                            onDateFilterChange(selected)
                        }
                    }
                )

                HistoryDropdown(
                    modifier = Modifier.weight(1f),

                    label = "Sort by",

                    selectedValue =
                        filters.sortOrder.label,

                    options =
                        HistorySortOrder.entries.map {
                            it.label
                        },

                    onOptionSelected = { index ->

                        onSortOrderChange(
                            HistorySortOrder.entries[index]
                        )
                    }
                )
            }


            // =================================
            // CUSTOM RANGE SUMMARY
            // =================================

            if (
                filters.dateFilter ==
                HistoryDateFilter.CUSTOM
            ) {

                val start = filters.customStartDate
                val end = filters.customEndDate

                if (start != null && end != null) {

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = SmartZonePrimary.copy(
                            alpha = 0.07f
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {

                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            Icon(
                                imageVector =
                                    Icons.Default.DateRange,
                                contentDescription = null,
                                tint = SmartZonePrimary,
                                modifier = Modifier.size(17.dp)
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text =
                                    "${formatFilterDate(start)}" +
                                            " – " +
                                            formatFilterDate(end),
                                color = SmartZonePrimary,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )

                            TextButton(
                                onClick = {
                                    showDateRangeDialog = true
                                },
                                contentPadding =
                                    PaddingValues(4.dp)
                            ) {

                                Text(
                                    text = "Edit",
                                    color = SmartZonePrimary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }


    // =====================================
    // CUSTOM DATE RANGE DIALOG
    // =====================================

    if (showDateRangeDialog) {

        HistoryDateRangeDialog(

            initialStart = filters.customStartDate,

            initialEnd = filters.customEndDate,

            onDismiss = {
                showDateRangeDialog = false
            },

            onConfirm = { start, end ->

                onCustomRangeChange(start, end)

                showDateRangeDialog = false
            }
        )
    }
}


// =========================================
// REUSABLE DROPDOWN
// =========================================

@Composable
private fun HistoryDropdown(

    modifier: Modifier = Modifier,

    label: String,

    selectedValue: String,

    options: List<String>,

    onOptionSelected: (Int) -> Unit

) {

    var expanded by remember {
        mutableStateOf(false)
    }

    Column(modifier = modifier) {

        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(6.dp))

        Box {

            OutlinedButton(

                onClick = {
                    expanded = true
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),

                shape = RoundedCornerShape(10.dp),

                contentPadding = PaddingValues(
                    horizontal = 10.dp
                ),

                border =
                    androidx.compose.foundation.BorderStroke(
                        1.dp,
                        SmartZoneBorder
                    ),

                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = SmartZoneBackground,
                        contentColor = SmartZoneTextPrimary
                    )

            ) {

                Text(
                    text = selectedValue,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Icon(
                    imageVector =
                        Icons.Default.ArrowDropDown,
                    contentDescription = "Open $label",
                    tint = SmartZoneTextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            DropdownMenu(

                expanded = expanded,

                onDismissRequest = {
                    expanded = false
                },

                modifier = Modifier.background(
                    SmartZoneSurface
                )

            ) {

                options.forEachIndexed { index, option ->

                    DropdownMenuItem(

                        text = {

                            Text(
                                text = option,
                                color = if (
                                    option == selectedValue
                                ) {
                                    SmartZonePrimary
                                } else {
                                    SmartZoneTextPrimary
                                },
                                fontSize = 13.sp
                            )
                        },

                        trailingIcon = {

                            if (option == selectedValue) {

                                Icon(
                                    imageVector =
                                        Icons.Default.Check,
                                    contentDescription =
                                        "Selected",
                                    tint = SmartZonePrimary,
                                    modifier =
                                        Modifier.size(18.dp)
                                )
                            }
                        },

                        onClick = {

                            expanded = false

                            onOptionSelected(index)
                        }
                    )
                }
            }
        }
    }
}


// =========================================
// CUSTOM DATE RANGE PICKER
// =========================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDateRangeDialog(

    initialStart: LocalDate?,

    initialEnd: LocalDate?,

    onDismiss: () -> Unit,

    onConfirm: (LocalDate, LocalDate) -> Unit

) {

    val today = LocalDate.now()

    val pickerState = rememberDateRangePickerState(

        initialSelectedStartDateMillis =
            initialStart?.toPickerMillis(),

        initialSelectedEndDateMillis =
            initialEnd?.toPickerMillis(),

        selectableDates = object : SelectableDates {

            override fun isSelectableDate(
                utcTimeMillis: Long
            ): Boolean {

                return !pickerMillisToDate(
                    utcTimeMillis
                ).isAfter(today)
            }

            override fun isSelectableYear(
                year: Int
            ): Boolean {

                return year <= today.year
            }
        }
    )

    val startMillis =
        pickerState.selectedStartDateMillis

    val endMillis =
        pickerState.selectedEndDateMillis

    val validRange =
        startMillis != null &&
                endMillis != null &&
                startMillis <= endMillis &&
                !pickerMillisToDate(endMillis).isAfter(today)

    DatePickerDialog(

        onDismissRequest = onDismiss,

        colors = DatePickerDefaults.colors(
            containerColor = SmartZoneSurface
        ),

        confirmButton = {

            TextButton(
                enabled = validRange,

                onClick = {

                    val start =
                        pickerState.selectedStartDateMillis

                    val end =
                        pickerState.selectedEndDateMillis

                    if (
                        start != null &&
                        end != null &&
                        start <= end &&
                        !pickerMillisToDate(end).isAfter(today)
                    ) {

                        onConfirm(
                            pickerMillisToDate(start),
                            pickerMillisToDate(end)
                        )
                    }
                }

            ) {

                Text(
                    text = "Apply",
                    color = if (validRange) {
                        SmartZonePrimary
                    } else {
                        SmartZoneTextMuted
                    }
                )
            }
        },

        dismissButton = {

            TextButton(onClick = onDismiss) {

                Text(
                    text = "Cancel",
                    color = SmartZoneTextSecondary
                )
            }
        }

    ) {

        DateRangePicker(

            state = pickerState,

            modifier = Modifier.height(480.dp),

            title = {

                Text(
                    text = "Select date range",
                    color = SmartZoneTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(16.dp)
                )
            },

            showModeToggle = true,

            colors = DatePickerDefaults.colors(

                containerColor =
                    SmartZoneSurface,

                titleContentColor =
                    SmartZoneTextPrimary,

                headlineContentColor =
                    SmartZoneTextPrimary,

                weekdayContentColor =
                    SmartZoneTextSecondary,

                dayContentColor =
                    SmartZoneTextPrimary,

                disabledDayContentColor =
                    SmartZoneTextMuted.copy(alpha = 0.5f),

                selectedDayContainerColor =
                    SmartZonePrimary,

                selectedDayContentColor =
                    Color.Black,

                todayContentColor =
                    SmartZonePrimary,

                todayDateBorderColor =
                    SmartZonePrimary,

                dayInSelectionRangeContainerColor =
                    SmartZonePrimary.copy(alpha = 0.15f),

                dayInSelectionRangeContentColor =
                    SmartZoneTextPrimary
            )
        )
    }
}


// =========================================
// DATE CONVERSION
// =========================================

private fun LocalDate.toPickerMillis(): Long {

    return atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()
}


private fun pickerMillisToDate(
    millis: Long
): LocalDate {

    return Instant.ofEpochMilli(millis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
}


private fun formatFilterDate(
    date: LocalDate
): String {

    return date.format(
        DateTimeFormatter.ofPattern(
            "MMM dd, yyyy",
            Locale.ENGLISH
        )
    )
}
