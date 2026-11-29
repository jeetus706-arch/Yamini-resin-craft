package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ResinProduct
import com.example.data.model.StoreSettings
import com.example.data.model.UserProfile
import com.example.ui.components.ResinProductImage
import com.example.util.UpiPaymentHelper
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    product: ResinProduct,
    quantity: Long,
    customNote: String,
    userProfile: UserProfile?,
    defaultUserName: String,
    storeSettings: StoreSettings?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onPlaceOrder: (
        buyerName: String,
        buyerPhone: String,
        addressLine: String,
        city: String,
        state: String,
        pincode: String,
        buyerUpiId: String,
        saveToProfile: Boolean,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        upiTransactionRef: String
    ) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var buyerName by remember { mutableStateOf("") }
    var buyerPhone by remember { mutableStateOf("") }
    var addressLine by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("") }
    var buyerUpiId by remember { mutableStateOf("") }
    var saveToProfile by remember { mutableStateOf(true) }

    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(userProfile, defaultUserName) {
        if (!initialized) {
            buyerName = userProfile?.fullName?.ifBlank { defaultUserName } ?: defaultUserName
            buyerPhone = userProfile?.phone.orEmpty()
            addressLine = userProfile?.addressLine.orEmpty()
            city = userProfile?.city.orEmpty()
            state = userProfile?.state.orEmpty()
            pincode = userProfile?.pincode.orEmpty()
            buyerUpiId = userProfile?.buyerUpiId.orEmpty()
            if (userProfile != null) initialized = true
        }
    }

    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var upiTxnRef by remember { mutableStateOf("") }
    var upiAppStatusMessage by remember { mutableStateOf<String?>(null) }
    var upiPaidViaApp by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val totalAmount = product.priceInr * quantity
    val sellerUpiId = storeSettings?.sellerUpiId.orEmpty().trim()
    val sellerUpiNumber = storeSettings?.sellerUpiNumber.orEmpty().trim()
    val sellerPayeeName = storeSettings?.sellerPayeeName?.ifBlank { "ResinCraft Studio" } ?: "ResinCraft Studio"
    val payeeVpa = UpiPaymentHelper.resolvePayeeVpa(sellerUpiId, sellerUpiNumber)
    val hasSellerUpi = payeeVpa.isNotBlank()

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parsed = UpiPaymentHelper.parseUpiResponse(result.data)
        when (parsed.status) {
            "SUCCESS" -> {
                upiPaidViaApp = true
                if (parsed.transactionRef.isNotBlank()) {
                    upiTxnRef = parsed.transactionRef
                }
                upiAppStatusMessage = "UPI payment succeeded! Verify reference & confirm your order below."
            }
            "FAILURE", "FAILED" -> {
                upiAppStatusMessage = "UPI payment was not completed (${parsed.responseCode.ifBlank { "cancelled" }}). You can retry or pay via UTR."
            }
            else -> {
                upiAppStatusMessage = "Returned from UPI app. If you completed the transfer, enter the 12-digit UTR/Ref ID below."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checkout & UPI Payment") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Order Summary
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ResinProductImage(
                        photoSource = product.photos.firstOrNull(),
                        contentDescription = product.title,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(product.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text(
                            text = "Qty: $quantity • ${UpiPaymentHelper.formatInr(product.priceInr)} each",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (customNote.isNotBlank()) {
                            Text(
                                text = "Note: $customNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Text(
                        text = UpiPaymentHelper.formatInr(totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Delivery Address & Contact Section
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delivery Name, Contact & Address", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = buyerName,
                        onValueChange = { buyerName = it.take(80) },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_name_input")
                    )
                    OutlinedTextField(
                        value = buyerPhone,
                        onValueChange = { buyerPhone = it.take(20) },
                        label = { Text("Contact Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_phone_input")
                    )
                    OutlinedTextField(
                        value = addressLine,
                        onValueChange = { addressLine = it.take(200) },
                        label = { Text("House / Street / Landmark *") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_address_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it.take(60) },
                            label = { Text("City *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pincode,
                            onValueChange = { pincode = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("Pincode *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it.take(60) },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { saveToProfile = !saveToProfile }
                    ) {
                        Checkbox(checked = saveToProfile, onCheckedChange = { saveToProfile = it })
                        Text(
                            text = "Save these details to my account for future orders",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Payment Method Section
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Payment Option", style = MaterialTheme.typography.titleMedium)
                    }

                    PaymentMethodOption(
                        selected = paymentMethod == PaymentMethod.UPI,
                        title = "Online UPI Payment (Direct to Seller)",
                        subtitle = "Pay via GPay, PhonePe, Paytm or any UPI app",
                        onClick = { paymentMethod = PaymentMethod.UPI }
                    )

                    PaymentMethodOption(
                        selected = paymentMethod == PaymentMethod.COD,
                        title = "Cash on Delivery (COD)",
                        subtitle = "Pay when your handcrafted resin piece arrives",
                        onClick = { paymentMethod = PaymentMethod.COD }
                    )

                    if (paymentMethod == PaymentMethod.UPI) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (!hasSellerUpi) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Seller hasn't added their UPI ID or UPI Number yet. Please select Cash on Delivery or ask Seller to configure UPI in Seller Studio.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        } else {
                            // Seller UPI account card
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Pay Directly To Seller Account",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Payee: $sellerPayeeName",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (sellerUpiId.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("UPI ID: $sellerUpiId", style = MaterialTheme.typography.bodyMedium)
                                            IconButton(onClick = {
                                                clipboard.setText(AnnotatedString(sellerUpiId))
                                                Toast.makeText(context, "Seller UPI ID copied", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    if (sellerUpiNumber.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("UPI Number: $sellerUpiNumber", style = MaterialTheme.typography.bodyMedium)
                                            IconButton(onClick = {
                                                clipboard.setText(AnnotatedString(sellerUpiNumber))
                                                Toast.makeText(context, "Seller UPI Number copied", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI Number", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = buyerUpiId,
                                onValueChange = { buyerUpiId = it.take(80) },
                                label = { Text("Your UPI ID / Number *") },
                                placeholder = { Text("e.g. yourname@okicici or 9876543210") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_buyer_upi_input")
                            )

                            OutlinedButton(
                                onClick = {
                                    val txnRef = "RC" + UUID.randomUUID().toString().take(8).uppercase()
                                    val uri = UpiPaymentHelper.buildUpiPayUri(
                                        payeeVpa = payeeVpa,
                                        payeeName = sellerPayeeName,
                                        amountInr = totalAmount,
                                        transactionNote = "ResinCraft ${product.title.take(25)}",
                                        transactionRefId = txnRef
                                    )
                                    try {
                                        upiLauncher.launch(UpiPaymentHelper.buildUpiChooserIntent(uri))
                                    } catch (_: ActivityNotFoundException) {
                                        upiAppStatusMessage = "No UPI app installed on this device. Please send ${UpiPaymentHelper.formatInr(totalAmount)} to $payeeVpa from your phone's UPI app and enter the UTR/Ref ID below."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("launch_upi_app_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open UPI App & Pay ${UpiPaymentHelper.formatInr(totalAmount)}")
                            }

                            if (upiAppStatusMessage != null) {
                                Surface(
                                    color = if (upiPaidViaApp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (upiPaidViaApp) Icons.Rounded.CheckCircle else Icons.Rounded.Payments,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(upiAppStatusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = upiTxnRef,
                                onValueChange = { upiTxnRef = it.take(80) },
                                label = { Text("UPI Transaction / UTR Reference ID (after paying)") },
                                placeholder = { Text("e.g. 432198765432 (or leave blank to pay later)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_upi_ref_input")
                            )
                        }
                    }
                }
            }

            if (formError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cleanName = buyerName.trim()
                    val cleanPhone = buyerPhone.trim()
                    val cleanAddr = addressLine.trim()
                    val cleanCity = city.trim()
                    val cleanPin = pincode.trim()
                    val cleanBuyerUpi = buyerUpiId.trim()
                    val cleanRef = upiTxnRef.trim()

                    when {
                        cleanName.length < 2 -> formError = "Please enter your full name."
                        cleanPhone.length < 7 -> formError = "Please enter a valid contact number."
                        cleanAddr.length < 3 -> formError = "Please enter your street/house address."
                        cleanCity.isEmpty() -> formError = "Please enter your city."
                        cleanPin.length < 4 -> formError = "Please enter your pincode."
                        paymentMethod == PaymentMethod.UPI && !hasSellerUpi ->
                            formError = "Seller UPI is not configured yet. Choose Cash on Delivery."
                        paymentMethod == PaymentMethod.UPI && cleanBuyerUpi.isEmpty() ->
                            formError = "Please enter your UPI ID or UPI mobile number."
                        else -> {
                            formError = null
                            val resolvedPayStatus = if (paymentMethod == PaymentMethod.UPI && (upiPaidViaApp || cleanRef.isNotBlank())) {
                                PaymentStatus.PAID_REPORTED
                            } else {
                                PaymentStatus.PENDING
                            }
                            onPlaceOrder(
                                cleanName,
                                cleanPhone,
                                cleanAddr,
                                cleanCity,
                                state.trim(),
                                cleanPin,
                                cleanBuyerUpi,
                                saveToProfile,
                                paymentMethod,
                                resolvedPayStatus,
                                cleanRef
                            )
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("place_order_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Placing Order...")
                } else {
                    Text(
                        text = if (paymentMethod == PaymentMethod.UPI) {
                            "Place Order (${UpiPaymentHelper.formatInr(totalAmount)})"
                        } else {
                            "Place COD Order (${UpiPaymentHelper.formatInr(totalAmount)})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
