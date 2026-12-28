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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.RentPaymentEntity
import com.example.domain.CurrencyFormat
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.LedgerDate
import com.example.domain.PaymentMethod
import com.example.domain.ReceiptTextFormatter
import com.example.domain.RentRollEntry
import com.example.ui.adaptive.LedgerDateSaver
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecordPaymentSheet(
    entry: RentRollEntry,
    initialAmountCents: Long? = null,
    defaultPaymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    onDismiss: () -> Unit,
    onSave: (
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        method: PaymentMethod,
        note: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultAmount = initialAmountCents ?: if (entry.remainingCents > 0L) entry.remainingCents else entry.expectedCents
    val entryKey = "${entry.lease.id}_${entry.billingPeriod}_${initialAmountCents}_${defaultPaymentMethod.name}"
    var amountText by rememberSaveable(entryKey) {
        mutableStateOf(CurrencyFormat.centsToInputString(defaultAmount))
    }
    var paymentMethod by rememberSaveable(entryKey) { mutableStateOf(defaultPaymentMethod) }
    var paidDate by rememberSaveable(entryKey, stateSaver = LedgerDateSaver) {
        mutableStateOf(LedgerDate.today())
    }
    var note by rememberSaveable(entryKey) { mutableStateOf("") }
    var amountError by rememberSaveable(entryKey) { mutableStateOf(false) }
    var pickingDate by rememberSaveable(entryKey) { mutableStateOf(false) }

    if (pickingDate) {
        LedgerDatePickerDialog(
            initialDate = paidDate,
            onDismiss = { pickingDate = false },
            onDateSelected = { selected ->
                paidDate = selected
                pickingDate = false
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
                text = stringResource(R.string.form_payment_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${entry.property.name} • ${entry.unit.unitLabel} • ${entry.lease.tenantName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "${entry.billingPeriod.formatFull()} • Balance ${CurrencyFormat.formatCents(entry.remainingCents)}",
                style = LedgerNumberSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    if (amountError) amountError = false
                },
                label = { Text(stringResource(R.string.form_payment_amount_label)) },
                isError = amountError,
                supportingText = if (amountError) {
                    { Text(stringResource(R.string.error_invalid_amount)) }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            DatePickerFieldButton(
                label = stringResource(R.string.form_payment_date_label),
                date = paidDate,
                onClick = { pickingDate = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_date_button"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.form_payment_method_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val methods = PaymentMethod.entries
                methods.forEachIndexed { index, method ->
                    ToggleButton(
                        checked = method == paymentMethod,
                        onCheckedChange = { paymentMethod = method },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            methods.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { role = Role.RadioButton }
                            .testTag("payment_method_${method.name.lowercase()}"),
                    ) {
                        Text(method.label)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.form_payment_reference_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_note_input"),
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
                        .testTag("payment_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val cents = CurrencyFormat.parseToCents(amountText)
                        if (cents == null || cents <= 0L) {
                            amountError = true
                        } else {
                            onSave(cents, paidDate.toEpochDay(), paymentMethod, note)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("payment_save_button"),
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
fun RenewLeaseSheet(
    alert: ExpiringLeaseAlert,
    onDismiss: () -> Unit,
    onConfirmRenewal: (newEndEpochDay: Long, newMonthlyRentCents: Long?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LedgerDate.today() }
    val baseDate = remember(alert) {
        if (alert.leaseEndDate > today) alert.leaseEndDate else today
    }
    var newEndDate by rememberSaveable(alert.lease.id, stateSaver = LedgerDateSaver) {
        mutableStateOf(baseDate.plusMonths(12))
    }
    var selectedTermMonths by rememberSaveable(alert.lease.id) { mutableStateOf<Int?>(12) }
    var rentText by rememberSaveable(alert.lease.id) {
        mutableStateOf(CurrencyFormat.centsToInputString(alert.unit.monthlyRentCents))
    }
    var rentError by rememberSaveable(alert.lease.id) { mutableStateOf(false) }
    var pickingDate by rememberSaveable(alert.lease.id) { mutableStateOf(false) }

    if (pickingDate) {
        LedgerDatePickerDialog(
            initialDate = newEndDate,
            onDismiss = { pickingDate = false },
            onDateSelected = { selected ->
                newEndDate = selected
                selectedTermMonths = null
                pickingDate = false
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
                text = stringResource(R.string.form_renew_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${alert.property.name} • ${alert.unit.unitLabel} • ${alert.lease.tenantName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Current end date: ${alert.leaseEndDate.formatShort()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            DatePickerFieldButton(
                label = stringResource(R.string.form_renew_new_end_label),
                date = newEndDate,
                onClick = { pickingDate = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("renew_end_date_button"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            val termOptions = listOf(6 to "+6 mo", 12 to "+12 mo", 24 to "+24 mo")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                termOptions.forEachIndexed { index, (months, label) ->
                    ToggleButton(
                        checked = selectedTermMonths == months,
                        onCheckedChange = {
                            selectedTermMonths = months
                            newEndDate = baseDate.plusMonths(months)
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
                            .testTag("renew_preset_${months}m"),
                    ) {
                        Text(label)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = rentText,
                onValueChange = {
                    rentText = it
                    if (rentError) rentError = false
                },
                label = { Text(stringResource(R.string.form_renew_rent_label)) },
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
                    .fillMaxWidth()
                    .testTag("renew_rent_input"),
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
                        .testTag("renew_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val parsedRent = CurrencyFormat.parseToCents(rentText)
                        val startDate = LedgerDate.fromEpochDay(alert.lease.leaseStartEpochDay)
                        if (parsedRent == null || parsedRent <= 0L) {
                            rentError = true
                        } else if (newEndDate <= startDate) {
                            newEndDate = startDate.plusMonths(12)
                        } else {
                            onConfirmRenewal(newEndDate.toEpochDay(), parsedRent)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("renew_save_button"),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PaymentReceiptDialog(
    entry: RentRollEntry,
    onDismiss: () -> Unit,
    onRequestDeletePayment: (RentPaymentEntity) -> Unit,
) {
    val context = LocalContext.current
    val payments = entry.payments
    if (payments.isEmpty()) {
        onDismiss()
        return
    }
    var selectedPaymentId by rememberSaveable(payments.size) { mutableStateOf(payments.first().id) }
    val selectedPayment = payments.firstOrNull { it.id == selectedPaymentId } ?: payments.first()
    val paidInFull = entry.remainingCents == 0L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .padding(vertical = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.receipt_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = selectedPayment.receiptNumber,
                            style = LedgerNumberMediumStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onDismiss,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.testTag("receipt_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                StatusPill(
                    text = stringResource(
                        if (paidInFull) R.string.receipt_paid_in_full
                        else R.string.receipt_partial_stamp
                    ),
                    containerColor = if (paidInFull) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (paidInFull) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                ReceiptDetailRow(
                    label = stringResource(R.string.receipt_property_unit_label),
                    value = "${entry.property.name} • ${entry.unit.unitLabel}",
                )
                ReceiptDetailRow(
                    label = stringResource(R.string.receipt_tenant_label),
                    value = entry.lease.tenantName,
                )
                ReceiptDetailRow(
                    label = stringResource(R.string.receipt_billing_period_label),
                    value = entry.billingPeriod.formatFull(),
                )
                ReceiptDetailRow(
                    label = stringResource(R.string.receipt_paid_date_label),
                    value = LedgerDate.fromEpochDay(selectedPayment.paidDateEpochDay).formatShort(),
                )
                ReceiptDetailRow(
                    label = stringResource(R.string.receipt_method_label),
                    value = PaymentMethod.fromStored(selectedPayment.paymentMethod).label,
                )
                if (selectedPayment.note.isNotBlank()) {
                    ReceiptDetailRow(
                        label = stringResource(R.string.form_payment_reference_label),
                        value = selectedPayment.note,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                ReceiptAmountRow(
                    label = stringResource(R.string.receipt_monthly_rent_label),
                    amount = CurrencyFormat.formatCentsExact(entry.expectedCents),
                )
                ReceiptAmountRow(
                    label = stringResource(R.string.receipt_amount_paid_label),
                    amount = CurrencyFormat.formatCentsExact(selectedPayment.amountPaidCents),
                    highlight = true,
                )
                ReceiptAmountRow(
                    label = stringResource(R.string.receipt_balance_label),
                    amount = CurrencyFormat.formatCentsExact(entry.remainingCents),
                )

                if (payments.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.receipt_payments_history),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    payments.forEach { payment ->
                        val isSelected = payment.id == selectedPayment.id
                        Surface(
                            onClick = { selectedPaymentId = payment.id },
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .heightIn(min = 48.dp)
                                .testTag("receipt_history_item_${payment.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = payment.receiptNumber,
                                        style = LedgerNumberSmallStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = LedgerDate.fromEpochDay(payment.paidDateEpochDay).formatShort(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = CurrencyFormat.formatCentsExact(payment.amountPaidCents),
                                    style = LedgerNumberSmallStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        val shareText = ReceiptTextFormatter.buildShareText(entry, selectedPayment)
                        launchShareReceipt(context, shareText, selectedPayment.receiptNumber)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("receipt_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.receipt_share))
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { onRequestDeletePayment(selectedPayment) },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("receipt_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.receipt_delete_payment))
                }
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.58f),
        )
    }
}

@Composable
private fun ReceiptAmountRow(
    label: String,
    amount: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = amount,
            style = if (highlight) LedgerNumberMediumStyle else LedgerNumberSmallStyle,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (isDestructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
                modifier = Modifier.testTag("confirm_dialog_ok"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_dialog_cancel"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
