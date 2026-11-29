package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.RESIN_CATEGORIES
import com.example.data.model.ResinOrder
import com.example.data.model.ResinProduct
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.PaymentStatusChip
import com.example.ui.components.ResinProductImage
import com.example.util.ImageUtils
import com.example.util.UpiPaymentHelper
import kotlinx.coroutines.launch

@Composable
fun SellerStudioScreen(
    currentUserId: String,
    currentUserName: String,
    sellerProductsState: UiState<List<ResinProduct>>,
    sellerOrdersState: UiState<List<ResinOrder>>,
    storeSettingsState: UiState<StoreSettings?>,
    isBusy: Boolean,
    onSaveProduct: (ResinProduct, onSuccess: () -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSeedSamples: () -> Unit,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus, paymentStatus: PaymentStatus) -> Unit,
    onSaveStoreSettings: (StoreSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<ResinProduct?>(null) }
    var showProductForm by remember { mutableStateOf(false) }

    val tabs = listOf("Products", "Orders", "UPI & Shop")

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (selectedTab == 0 && !showProductForm) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductForm = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add resin product")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    val icon = when (idx) {
                        0 -> Icons.Rounded.Inventory2
                        1 -> Icons.Rounded.ReceiptLong
                        else -> Icons.Rounded.AccountBalanceWallet
                    }
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            when (selectedTab) {
                0 -> SellerProductsTab(
                    productsState = sellerProductsState,
                    isBusy = isBusy,
                    onAddClick = {
                        editingProduct = null
                        showProductForm = true
                    },
                    onEditClick = { product ->
                        editingProduct = product
                        showProductForm = true
                    },
                    onDeleteClick = onDeleteProduct,
                    onSeedSamples = onSeedSamples
                )
                1 -> SellerOrdersTab(
                    ordersState = sellerOrdersState,
                    onUpdateOrderStatus = onUpdateOrderStatus
                )
                else -> SellerUpiSettingsTab(
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    storeSettingsState = storeSettingsState,
                    isBusy = isBusy,
                    onSave = onSaveStoreSettings
                )
            }
        }
    }

    if (showProductForm) {
        AddEditProductDialog(
            initialProduct = editingProduct,
            isBusy = isBusy,
            onDismiss = { showProductForm = false },
            onSave = { product ->
                onSaveProduct(product) {
                    showProductForm = false
                }
            }
        )
    }
}

@Composable
private fun SellerProductsTab(
    productsState: UiState<List<ResinProduct>>,
    isBusy: Boolean,
    onAddClick: () -> Unit,
    onEditClick: (ResinProduct) -> Unit,
    onDeleteClick: (String) -> Unit,
    onSeedSamples: () -> Unit
) {
    when (productsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
            ErrorBannerCard(productsState.message)
        }
        is UiState.Success -> {
            val products = productsState.data
            if (products.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyStatePanel(
                        title = "Add your resin creations",
                        subtitle = "Upload product photos, resin type, dimensions, curing time, care guide, and price in ₹.",
                        actionLabel = "Add Resin Product",
                        onAction = onAddClick
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSeedSamples,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("seed_samples_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load 3 Studio Sample Pieces")
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(products, key = { it.id }) { product ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ResinProductImage(
                                    photoSource = product.photos.firstOrNull(),
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(product.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${product.category} • ${UpiPaymentHelper.formatInr(product.priceInr)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Stock: ${product.stock} • ${if (product.available) "Listed" else "Hidden"} • ${product.photos.size} photo(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onEditClick(product) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit product")
                                }
                                IconButton(onClick = { onDeleteClick(product.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete product", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerOrdersTab(
    ordersState: UiState<List<ResinOrder>>,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus, paymentStatus: PaymentStatus) -> Unit
) {
    val context = LocalContext.current
    when (ordersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
            ErrorBannerCard(ordersState.message)
        }
        is UiState.Success -> {
            val orders = ordersState.data
            if (orders.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        title = "No incoming orders yet",
                        subtitle = "When buyers place an order with their delivery details and UPI payment, it will appear here."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(orders, key = { it.id }) { order ->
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
                                        text = order.productTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OrderStatusChip(status = order.orderStatusEnum)
                                }

                                Text(
                                    text = "Qty: ${order.quantity} • Total: ${UpiPaymentHelper.formatInr(order.totalAmountInr)} (${order.paymentMethodEnum.label})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Buyer: ${order.buyerName}", style = MaterialTheme.typography.titleSmall)
                                        Text("Phone: ${order.buyerPhone}", style = MaterialTheme.typography.bodySmall)
                                        Text("Address: ${order.buyerAddress}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = {
                                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.buyerPhone}"))
                                        try { context.startActivity(dialIntent) } catch (_: Exception) {}
                                    }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call buyer", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }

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
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (order.buyerUpiId.isNotBlank()) {
                                            Text("Buyer UPI: ${order.buyerUpiId}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (order.upiTransactionRef.isNotBlank()) {
                                            Text("UTR Ref: ${order.upiTransactionRef}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // Seller Fulfillment & UPI Verification Actions
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (order.paymentMethodEnum == PaymentMethod.UPI && order.paymentStatusEnum != PaymentStatus.VERIFIED) {
                                        item {
                                            Button(onClick = {
                                                val nextStatus = if (order.orderStatusEnum == OrderStatus.PENDING) OrderStatus.CONFIRMED else order.orderStatusEnum
                                                onUpdateOrderStatus(order.id, nextStatus, PaymentStatus.VERIFIED)
                                            }) {
                                                Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Verify UPI & Confirm")
                                            }
                                        }
                                    }
                                    if (order.orderStatusEnum == OrderStatus.PENDING || order.orderStatusEnum == OrderStatus.CONFIRMED) {
                                        item {
                                            OutlinedButton(onClick = {
                                                onUpdateOrderStatus(order.id, OrderStatus.CRAFTING, order.paymentStatusEnum)
                                            }) { Text("Mark Crafting") }
                                        }
                                    }
                                    if (order.orderStatusEnum == OrderStatus.CRAFTING || order.orderStatusEnum == OrderStatus.CONFIRMED) {
                                        item {
                                            OutlinedButton(onClick = {
                                                onUpdateOrderStatus(order.id, OrderStatus.SHIPPED, order.paymentStatusEnum)
                                            }) { Text("Mark Shipped") }
                                        }
                                    }
                                    if (order.orderStatusEnum == OrderStatus.SHIPPED) {
                                        item {
                                            Button(onClick = {
                                                onUpdateOrderStatus(order.id, OrderStatus.DELIVERED, PaymentStatus.VERIFIED)
                                            }) { Text("Mark Delivered") }
                                        }
                                    }
                                    if (order.orderStatusEnum != OrderStatus.DELIVERED && order.orderStatusEnum != OrderStatus.CANCELLED) {
                                        item {
                                            TextButton(onClick = {
                                                onUpdateOrderStatus(order.id, OrderStatus.CANCELLED, order.paymentStatusEnum)
                                            }) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerUpiSettingsTab(
    currentUserId: String,
    currentUserName: String,
    storeSettingsState: UiState<StoreSettings?>,
    isBusy: Boolean,
    onSave: (StoreSettings) -> Unit
) {
    val existing = (storeSettingsState as? UiState.Success)?.data
    var shopName by remember { mutableStateOf("ResinCraft Studio") }
    var payeeName by remember { mutableStateOf(currentUserName.ifBlank { "ResinCraft Studio" }) }
    var sellerUpiId by remember { mutableStateOf("") }
    var sellerUpiNumber by remember { mutableStateOf("") }
    var sellerPhone by remember { mutableStateOf("") }
    var sellerCity by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("Handcrafted Ocean & Geode Epoxy Art") }
    var hydrated by remember { mutableStateOf(false) }

    LaunchedEffect(existing) {
        if (existing != null && !hydrated) {
            shopName = existing.shopName
            payeeName = existing.sellerPayeeName
            sellerUpiId = existing.sellerUpiId
            sellerUpiNumber = existing.sellerUpiNumber
            sellerPhone = existing.sellerPhone
            sellerCity = existing.sellerCity
            tagline = existing.shopTagline
            hydrated = true
        }
    }

    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Receive Buyer Payments Directly via UPI",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Enter your UPI ID (e.g. name@okicici) and/or your 10-digit UPI Mobile Number. When buyers pay online at checkout, funds go straight to this UPI account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it.take(60) },
                    label = { Text("Studio / Shop Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payeeName,
                    onValueChange = { payeeName = it.take(60) },
                    label = { Text("UPI Payee / Account Holder Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sellerUpiId,
                    onValueChange = { sellerUpiId = it.take(80) },
                    label = { Text("Seller UPI ID (VPA)") },
                    placeholder = { Text("e.g. resincraft@okicici or 9876543210@ybl") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("seller_upi_id_input")
                )
                OutlinedTextField(
                    value = sellerUpiNumber,
                    onValueChange = { sellerUpiNumber = it.filter { c -> c.isDigit() }.take(13) },
                    label = { Text("Seller UPI Mobile Number") },
                    placeholder = { Text("10-digit UPI-linked mobile number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("seller_upi_number_input")
                )
                OutlinedTextField(
                    value = sellerPhone,
                    onValueChange = { sellerPhone = it.take(20) },
                    label = { Text("Studio Contact Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sellerCity,
                    onValueChange = { sellerCity = it.take(60) },
                    label = { Text("Studio City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it.take(140) },
                    label = { Text("Storefront Tagline") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (errorText != null) {
            Text(errorText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                val upiIdClean = sellerUpiId.trim()
                val upiNumClean = sellerUpiNumber.trim()
                when {
                    shopName.trim().length < 2 -> errorText = "Shop name must be at least 2 characters."
                    payeeName.trim().length < 2 -> errorText = "Payee name must be at least 2 characters."
                    upiIdClean.isEmpty() && upiNumClean.isEmpty() ->
                        errorText = "Please enter at least your Seller UPI ID or UPI Number."
                    upiIdClean.isNotEmpty() && !UpiPaymentHelper.isValidUpiId(upiIdClean) ->
                        errorText = "Enter a valid UPI ID (e.g. name@bank)."
                    upiNumClean.isNotEmpty() && !UpiPaymentHelper.isValidPhoneOrUpiNumber(upiNumClean) ->
                        errorText = "Enter a valid 10-digit UPI mobile number."
                    else -> {
                        errorText = null
                        onSave(
                            StoreSettings(
                                ownerUid = existing?.ownerUid ?: currentUserId,
                                shopName = shopName.trim(),
                                sellerPayeeName = payeeName.trim(),
                                sellerUpiId = upiIdClean,
                                sellerUpiNumber = upiNumClean,
                                sellerPhone = sellerPhone.trim(),
                                sellerCity = sellerCity.trim(),
                                shopTagline = tagline.trim()
                            )
                        )
                    }
                }
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_seller_upi_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Saving...")
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save UPI & Shop Settings")
            }
        }
    }
}

@Composable
private fun AddEditProductDialog(
    initialProduct: ResinProduct?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ResinProduct) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(initialProduct?.title.orEmpty()) }
    var category by remember { mutableStateOf(initialProduct?.category ?: "Coasters") }
    var priceText by remember { mutableStateOf(initialProduct?.priceInr?.let { if (it > 0) it.toInt().toString() else "" }.orEmpty()) }
    var stockText by remember { mutableStateOf((initialProduct?.stock ?: 5L).toString()) }
    var dimensions by remember { mutableStateOf(initialProduct?.dimensions.orEmpty()) }
    var resinType by remember { mutableStateOf(initialProduct?.resinType.orEmpty()) }
    var colors by remember { mutableStateOf(initialProduct?.colors.orEmpty()) }
    var weight by remember { mutableStateOf(initialProduct?.weight.orEmpty()) }
    var makingTime by remember { mutableStateOf(initialProduct?.makingTime.orEmpty()) }
    var careInstructions by remember { mutableStateOf(initialProduct?.careInstructions.orEmpty()) }
    var description by remember { mutableStateOf(initialProduct?.description.orEmpty()) }
    var available by remember { mutableStateOf(initialProduct?.available ?: true) }
    var customizable by remember { mutableStateOf(initialProduct?.customizable ?: true) }
    val photos = remember { mutableStateListOf<String>().apply { addAll(initialProduct?.photos.orEmpty()) } }

    var isProcessingImages by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessingImages = true
                for (uri in uris) {
                    if (photos.size >= 3) break
                    val compressed = ImageUtils.compressUriToDataUri(context, uri)
                    if (compressed != null) {
                        photos.add(compressed)
                    } else {
                        Toast.makeText(context, "Could not compress one of the images", Toast.LENGTH_SHORT).show()
                    }
                }
                isProcessingImages = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProduct == null) "Add Resin Product" else "Edit Resin Product") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Photos (up to 3)", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = photos.size < 3 && !isProcessingImages
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isProcessingImages) "Adding..." else "Pick Photos (${photos.size}/3)")
                    }
                }

                // Studio Preset Quick Thumbnails (if seller wants instant studio photo or doesn't have gallery photos on emulator)
                if (photos.size < 3) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = listOf(
                            "drawable:img_resin_coaster" to "Coaster",
                            "drawable:img_resin_tray" to "Tray",
                            "drawable:img_resin_pendant" to "Pendant"
                        )
                        items(presets) { (key, label) ->
                            FilterChip(
                                selected = photos.contains(key),
                                onClick = {
                                    if (!photos.contains(key) && photos.size < 3) photos.add(key)
                                },
                                label = { Text("+ $label Photo") }
                            )
                        }
                    }
                }

                if (photos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photos.toList()) { photo ->
                            Box {
                                ResinProductImage(
                                    photoSource = photo,
                                    contentDescription = "Selected product photo",
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                IconButton(
                                    onClick = { photos.remove(photo) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Product Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RESIN_CATEGORIES.filter { it != "All" }) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' }.take(9) },
                        label = { Text("Price (₹ INR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Stock Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = dimensions,
                    onValueChange = { dimensions = it.take(80) },
                    label = { Text("Dimensions / Size") },
                    placeholder = { Text("e.g. 12 x 8 inches") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = resinType,
                    onValueChange = { resinType = it.take(80) },
                    label = { Text("Resin Type & Finish") },
                    placeholder = { Text("e.g. UV Crystal Clear Epoxy, High-Gloss") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = colors,
                    onValueChange = { colors = it.take(120) },
                    label = { Text("Colors & Inclusions") },
                    placeholder = { Text("e.g. Turquoise, Gold Leaf, Dried Flowers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.take(40) },
                        label = { Text("Weight") },
                        placeholder = { Text("e.g. 450 g") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = makingTime,
                        onValueChange = { makingTime = it.take(60) },
                        label = { Text("Making Time") },
                        placeholder = { Text("e.g. 4-6 days") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = careInstructions,
                    onValueChange = { careInstructions = it.take(400) },
                    label = { Text("Care Instructions") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1500) },
                    label = { Text("Full Product Details & Story") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible in Store", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = available, onCheckedChange = { available = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Accept Custom Orders", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = customizable, onCheckedChange = { customizable = it })
                }

                if (formError != null) {
                    Text(formError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    val stock = stockText.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 2 -> formError = "Title must be at least 2 characters."
                        price <= 0.0 -> formError = "Please enter a valid INR price."
                        else -> {
                            formError = null
                            onSave(
                                ResinProduct(
                                    id = initialProduct?.id.orEmpty(),
                                    sellerUid = initialProduct?.sellerUid.orEmpty(),
                                    title = title.trim(),
                                    category = category,
                                    priceInr = price,
                                    description = description.trim(),
                                    dimensions = dimensions.trim(),
                                    resinType = resinType.trim(),
                                    colors = colors.trim(),
                                    weight = weight.trim(),
                                    makingTime = makingTime.trim(),
                                    careInstructions = careInstructions.trim(),
                                    stock = stock,
                                    available = available,
                                    customizable = customizable,
                                    photos = photos.toList()
                                )
                            )
                        }
                    }
                },
                enabled = !isBusy && !isProcessingImages
            ) {
                Text(if (initialProduct == null) "Publish Product" else "Update Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
