package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PropertyEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity
import com.example.domain.CurrencyFormat
import com.example.domain.LedgerDate
import com.example.domain.PropertyType
import com.example.ui.adaptive.LedgerDateSaver

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PropertyFormSheet(
    existing: PropertyEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, address: String, type: PropertyType, notes: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var address by rememberSaveable(existing?.id) { mutableStateOf(existing?.address.orEmpty()) }
    var propertyType by rememberSaveable(existing?.id) {
        mutableStateOf(
            existing?.let { PropertyType.fromStored(it.propertyType) } ?: PropertyType.APARTMENT
        )
    }
    var notes by rememberSaveable(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var nameError by rememberSaveable(existing?.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(
                    if (existing == null) R.string.form_property_add_title
                    else R.string.form_property_edit_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError && it.isNotBlank()) nameError = false
                },
                label = { Text(stringResource(R.string.form_property_name_label)) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.error_required_field)) }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("property_name_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.form_property_address_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("property_address_input"),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.form_property_type_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val types = PropertyType.entries
                types.forEachIndexed { index, type ->
                    val selected = type == propertyType
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = { propertyType = type },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            types.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { role = Role.RadioButton }
                            .testTag("property_type_${type.name.lowercase()}"),
                    ) {
                        Text(type.label)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.form_notes_label)) },
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("property_notes_input"),
            )
            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("property_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            nameError = true
                        } else {
                            onSave(name, address, propertyType, notes)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("property_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UnitFormSheet(
    existing: UnitEntity?,
    onDismiss: () -> Unit,
    onSave: (
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        depositCents: Long,
        notes: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var unitLabel by rememberSaveable(existing?.id) { mutableStateOf(existing?.unitLabel.orEmpty()) }
    var rentText by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { CurrencyFormat.centsToInputString(it.monthlyRentCents) }.orEmpty())
    }
    var dueDayText by rememberSaveable(existing?.id) {
        mutableStateOf((existing?.dueDayOfMonth ?: 1).toString())
    }
    var depositText by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { CurrencyFormat.centsToInputString(it.securityDepositCents) }.orEmpty())
    }
    var notes by rememberSaveable(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }

    var labelError by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var rentError by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var dueDayError by rememberSaveable(existing?.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(
                    if (existing == null) R.string.form_unit_add_title
                    else R.string.form_unit_edit_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = unitLabel,
                onValueChange = {
                    unitLabel = it
                    if (labelError && it.isNotBlank()) labelError = false
                },
                label = { Text(stringResource(R.string.form_unit_label)) },
                isError = labelError,
                supportingText = if (labelError) {
                    { Text(stringResource(R.string.error_required_field)) }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unit_label_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = rentText,
                    onValueChange = {
                        rentText = it
                        if (rentError) rentError = false
                    },
                    label = { Text(stringResource(R.string.form_monthly_rent_label)) },
                    isError = rentError,
                    supportingText = if (rentError) {
                        { Text(stringResource(R.string.error_invalid_amount)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("unit_rent_input"),
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = {
                        dueDayText = it.filter { ch -> ch.isDigit() }.take(2)
                        if (dueDayError) dueDayError = false
                    },
                    label = { Text(stringResource(R.string.form_due_day_label)) },
                    isError = dueDayError,
                    supportingText = if (dueDayError) {
                        { Text(stringResource(R.string.error_invalid_due_day)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unit_due_day_input"),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = depositText,
                onValueChange = { depositText = it },
                label = { Text(stringResource(R.string.form_deposit_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unit_deposit_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.form_notes_label)) },
                minLines = 2,
                maxLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unit_notes_input"),
            )
            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("unit_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val rentCents = CurrencyFormat.parseToCents(rentText)
                        val dueDay = dueDayText.toIntOrNull()
                        val depositCents = CurrencyFormat.parseToCents(depositText) ?: 0L
                        val validLabel = unitLabel.isNotBlank()
                        val validRent = rentCents != null && rentCents > 0L
                        val validDue = dueDay != null && dueDay in 1..31
                        labelError = !validLabel
                        rentError = !validRent
                        dueDayError = !validDue
                        if (validLabel && validRent && validDue) {
                            onSave(unitLabel, rentCents!!, dueDay!!, depositCents, notes)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("unit_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TenantLeaseFormSheet(
    unitLabel: String,
    existing: TenantLeaseEntity?,
    onDismiss: () -> Unit,
    onSave: (
        tenantName: String,
        phone: String,
        email: String,
        startEpochDay: Long,
        endEpochDay: Long,
        notes: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LedgerDate.today() }
    var tenantName by rememberSaveable(existing?.id) { mutableStateOf(existing?.tenantName.orEmpty()) }
    var phone by rememberSaveable(existing?.id) { mutableStateOf(existing?.phone.orEmpty()) }
    var email by rememberSaveable(existing?.id) { mutableStateOf(existing?.email.orEmpty()) }
    var startDate by rememberSaveable(existing?.id, stateSaver = LedgerDateSaver) {
        mutableStateOf(
            existing?.let { LedgerDate.fromEpochDay(it.leaseStartEpochDay) } ?: today
        )
    }
    var endDate by rememberSaveable(existing?.id, stateSaver = LedgerDateSaver) {
        mutableStateOf(
            existing?.let { LedgerDate.fromEpochDay(it.leaseEndEpochDay) } ?: today.plusMonths(12)
        )
    }
    var selectedTermMonths by rememberSaveable(existing?.id) { mutableStateOf<Int?>(12) }
    var notes by rememberSaveable(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }

    var nameError by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var dateRangeError by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var pickingStartDate by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var pickingEndDate by rememberSaveable(existing?.id) { mutableStateOf(false) }

    if (pickingStartDate) {
        LedgerDatePickerDialog(
            initialDate = startDate,
            onDismiss = { pickingStartDate = false },
            onDateSelected = { selected ->
                startDate = selected
                if (endDate <= selected) {
                    endDate = selected.plusMonths(12)
                    selectedTermMonths = 12
                }
                dateRangeError = false
                pickingStartDate = false
            },
        )
    }
    if (pickingEndDate) {
        LedgerDatePickerDialog(
            initialDate = endDate,
            onDismiss = { pickingEndDate = false },
            onDateSelected = { selected ->
                endDate = selected
                selectedTermMonths = null
                dateRangeError = endDate <= startDate
                pickingEndDate = false
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(
                    if (existing == null) R.string.form_lease_assign_title
                    else R.string.form_lease_edit_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = tenantName,
                onValueChange = {
                    tenantName = it
                    if (nameError && it.isNotBlank()) nameError = false
                },
                label = { Text(stringResource(R.string.form_tenant_name_label)) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.error_required_field)) }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_name_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.form_tenant_phone_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_phone_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.form_tenant_email_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_email_input"),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DatePickerFieldButton(
                    label = stringResource(R.string.form_lease_start_label),
                    date = startDate,
                    onClick = { pickingStartDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lease_start_date_button"),
                )
                DatePickerFieldButton(
                    label = stringResource(R.string.form_lease_end_label),
                    date = endDate,
                    onClick = { pickingEndDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lease_end_date_button"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            val termOptions = listOf(6 to "6 mo", 12 to "12 mo", 24 to "24 mo")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                termOptions.forEachIndexed { index, (months, label) ->
                    ToggleButton(
                        checked = selectedTermMonths == months,
                        onCheckedChange = {
                            selectedTermMonths = months
                            endDate = startDate.plusMonths(months)
                            dateRangeError = false
                        },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            termOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { role = Role.RadioButton }
                            .testTag("lease_preset_${months}m"),
                    ) {
                        Text(label)
                    }
                }
            }

            if (dateRangeError) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.error_invalid_date_range),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.form_notes_label)) },
                minLines = 2,
                maxLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lease_notes_input"),
            )
            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("lease_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val validName = tenantName.isNotBlank()
                        val validDates = endDate > startDate
                        nameError = !validName
                        dateRangeError = !validDates
                        if (validName && validDates) {
                            onSave(
                                tenantName,
                                phone,
                                email,
                                startDate.toEpochDay(),
                                endDate.toEpochDay(),
                                notes,
                            )
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("lease_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun DatePickerFieldButton(
    label: String,
    date: LedgerDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = date.formatShort(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = stringResource(R.string.cd_pick_date),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerDatePickerDialog(
    initialDate: LedgerDate,
    onDismiss: () -> Unit,
    onDateSelected: (LedgerDate) -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDate.toUtcMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onDateSelected(LedgerDate.fromUtcMillis(millis))
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("date_picker_confirm"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("date_picker_cancel"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    ) {
        DatePicker(state = state)
    }
}
