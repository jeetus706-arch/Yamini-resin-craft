package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ResinOrder
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.PaymentStatusChip
import com.example.ui.components.ResinProductImage
import com.example.util.UpiPaymentHelper
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OrdersScreen(
    ordersState: UiState<List<ResinOrder>>,
    onSubmitUpiPayment: (orderId: String, buyerUpiId: String, utRef: String) -> Unit,
    onCancelOrder: (orderId: String) -> Unit,
    onBrowseStore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activePayOrder by remember { mutableStateOf<ResinOrder?>(null) }

    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(16.dp)) {
                ErrorBannerCard(message = ordersState.message)
            }
        }
        is UiState.Success -> {
            val orders = ordersState.data
            if (orders.isEmpty()) {
                Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        title = "No resin orders yet",
                        subtitle = "Explore handcrafted coasters, ocean trays, and botanical resin jewelry in the store.",
                        actionLabel = "Browse Store",
                        onAction = onBrowseStore
                    )
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(orders, key = { it.id }) { order ->
                        BuyerOrderCard(
                            order = order,
                            onPayNowClick = { activePayOrder = order },
                            onCancelClick = { onCancelOrder(order.id) }
                        )
                    }
                }
            }
        }
    }

    activePayOrder?.let { order ->
        BuyerUpiPaymentDialog(
            order = order,
            onDismiss = { activePayOrder = null },
            onSubmit = { upiId, utRef ->
                onSubmitUpiPayment(order.id, upiId, utRef)
                activePayOrder = null
            }
        )
    }
}

@Composable
private fun BuyerOrderCard(
    order: ResinOrder,
    onPayNowClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val placedDate = order.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Just now"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = placedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OrderStatusChip(status = order.orderStatusEnum)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                ResinProductImage(
                    photoSource = order.productPhoto,
                    contentDescription = order.productTitle,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.productTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Qty: ${order.quantity} • ${order.paymentMethodEnum.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = UpiPaymentHelper.formatInr(order.totalAmountInr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Deliver to: ${order.buyerName} (${order.buyerPhone})\n${order.buyerAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (order.customNote.isNotBlank()) {
                Text(
                    text = "Custom note: ${order.customNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaymentStatusChip(status = order.paymentStatusEnum)
                if (order.upiTransactionRef.isNotBlank()) {
                    Text(
                        text = "UTR: ${order.upiTransactionRef}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val canSubmitUpi = order.paymentMethodEnum == PaymentMethod.UPI &&
                order.paymentStatusEnum == PaymentStatus.PENDING &&
                order.orderStatusEnum != OrderStatus.CANCELLED &&
                order.orderStatusEnum != OrderStatus.DELIVERED

            val canCancel = order.orderStatusEnum == OrderStatus.PENDING

            if (canSubmitUpi || canCancel) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canSubmitUpi) {
                        Button(
                            onClick = onPayNowClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pay / Submit UTR")
                        }
                    }
                    if (canCancel) {
                        OutlinedButton(
                            onClick = onCancelClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel Order")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyerUpiPaymentDialog(
    order: ResinOrder,
    onDismiss: () -> Unit,
    onSubmit: (buyerUpiId: String, utRef: String) -> Unit
) {
    val context = LocalContext.current
    var buyerUpi by remember { mutableStateOf(order.buyerUpiId) }
    var utRef by remember { mutableStateOf(order.upiTransactionRef) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val payeeVpa = UpiPaymentHelper.resolvePayeeVpa(order.sellerUpiId, order.sellerUpiNumber)
    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parsed = UpiPaymentHelper.parseUpiResponse(result.data)
        if (parsed.transactionRef.isNotBlank()) {
            utRef = parsed.transactionRef
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete UPI Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Amount: ${UpiPaymentHelper.formatInr(order.totalAmountInr)}\nSeller UPI: ${payeeVpa.ifBlank { "Contact seller" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (payeeVpa.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val uri = UpiPaymentHelper.buildUpiPayUri(
                                payeeVpa = payeeVpa,
                                payeeName = "ResinCraft Studio",
                                amountInr = order.totalAmountInr,
                                transactionNote = "Order ${order.id.take(8)}",
                                transactionRefId = order.id.take(12)
                            )
                            try {
                                upiLauncher.launch(UpiPaymentHelper.buildUpiChooserIntent(uri))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No UPI app installed. Pay $payeeVpa and enter UTR below.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open UPI App")
                    }
                }
                OutlinedTextField(
                    value = buyerUpi,
                    onValueChange = { buyerUpi = it.take(80) },
                    label = { Text("Your UPI ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = utRef,
                    onValueChange = { utRef = it.take(80) },
                    label = { Text("UPI Transaction / UTR Ref *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (buyerUpi.trim().isBlank() || utRef.trim().length < 4) {
                    errorMsg = "Enter both your UPI ID and UTR/Reference ID."
                } else {
                    onSubmit(buyerUpi.trim(), utRef.trim())
                }
            }) {
                Text("Submit Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
