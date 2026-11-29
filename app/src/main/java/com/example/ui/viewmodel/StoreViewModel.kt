package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ResinStoreRepository
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ResinOrder
import com.example.data.model.ResinProduct
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StoreMode {
    BUYER,
    SELLER
}

sealed interface StoreEvent {
    data class ShowMessage(val message: String) : StoreEvent
    data class OrderPlaced(val orderId: String) : StoreEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModel(
    private val repository: ResinStoreRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isBootstrapAdmin: Boolean =
        isEmailVerified && currentUserEmail.equals("jeetus706@gmail.com", ignoreCase = true)

    private val _events = MutableSharedFlow<StoreEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StoreEvent> = _events.asSharedFlow()

    private val _selectedMode = MutableStateFlow<StoreMode?>(null)
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val storeSettingsState: StateFlow<UiState<StoreSettings?>> =
        repository.observeStoreSettings()
            .toUiState("store_settings")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val isSeller: StateFlow<Boolean> = storeSettingsState
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val settings = state.data
                    isBootstrapAdmin || settings == null || settings.ownerUid == currentUserId
                }
                else -> isBootstrapAdmin
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isBootstrapAdmin
        )

    val activeMode: StateFlow<StoreMode> = combine(_selectedMode, isSeller) { chosen, seller ->
        if (!seller) StoreMode.BUYER else (chosen ?: StoreMode.BUYER)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StoreMode.BUYER
    )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("user_profile")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val catalogProductsState: StateFlow<UiState<List<ResinProduct>>> =
        repository.observeCatalogProducts()
            .toUiState("catalog_products")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val sellerProductsState: StateFlow<UiState<List<ResinProduct>>> =
        isSeller.flatMapLatest { seller ->
            if (!seller) flowOf(UiState.Success(emptyList()))
            else repository.observeSellerProducts(currentUserId, isBootstrapAdmin).toUiState("seller_products")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val buyerOrdersState: StateFlow<UiState<List<ResinOrder>>> =
        repository.observeBuyerOrders(currentUserId)
            .toUiState("buyer_orders")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val sellerOrdersState: StateFlow<UiState<List<ResinOrder>>> =
        isSeller.flatMapLatest { seller ->
            if (!seller) flowOf(UiState.Success(emptyList()))
            else repository.observeSellerOrders(currentUserId, isBootstrapAdmin).toUiState("seller_orders")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setMode(mode: StoreMode) {
        _selectedMode.value = mode
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun saveStoreSettings(settings: StoreSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveStoreSettings(settings)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("Shop & UPI settings saved")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Failed to save settings")) }
            )
        }
    }

    fun saveUserProfile(profile: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUserProfile(profile)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("Delivery & UPI details saved")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Failed to save profile")) }
            )
        }
    }

    fun saveProduct(product: ResinProduct, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            // Ensure store_settings/config exists if seller saves a product first
            val currentSettings = (storeSettingsState.value as? UiState.Success)?.data
            if (currentSettings == null) {
                repository.saveStoreSettings(
                    StoreSettings(
                        ownerUid = currentUserId,
                        shopName = "ResinCraft Studio",
                        sellerPayeeName = currentUserName.ifBlank { "ResinCraft Studio" }
                    )
                )
            }
            val result = repository.saveProduct(product)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(StoreEvent.ShowMessage(if (product.id.isBlank()) "Product published!" else "Product updated!"))
                    onSuccess()
                },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Could not save product")) }
            )
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(productId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("Product deleted")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Failed to delete product")) }
            )
        }
    }

    fun seedSampleResinProducts() {
        viewModelScope.launch {
            _isBusy.value = true
            val currentSettings = (storeSettingsState.value as? UiState.Success)?.data
            if (currentSettings == null) {
                repository.saveStoreSettings(
                    StoreSettings(
                        ownerUid = currentUserId,
                        shopName = "ResinCraft Studio",
                        sellerPayeeName = currentUserName.ifBlank { "ResinCraft Studio" }
                    )
                )
            }
            val samples = listOf(
                ResinProduct(
                    title = "Ocean Wave Geode Serving Tray",
                    category = "Trays",
                    priceInr = 1850.0,
                    description = "Hand-poured multi-layer ocean wave epoxy tray finished with delicate seafoam lacing and solid brass handles.",
                    dimensions = "14 x 9 inches",
                    resinType = "UV Crystal Clear Art Epoxy, Glossy",
                    colors = "Deep Teal, Pearl White, Gold Leaf",
                    weight = "640 g",
                    makingTime = "5-7 days",
                    careInstructions = "Wipe gently with a soft damp microfiber cloth. Do not place hot pans or wash in dishwasher.",
                    stock = 6L,
                    available = true,
                    customizable = true,
                    photos = listOf("drawable:img_resin_tray")
                ),
                ResinProduct(
                    title = "Emerald & Gold Geode Coaster Set (4 Pcs)",
                    category = "Coasters",
                    priceInr = 899.0,
                    description = "Set of 4 luxury agate-style resin coasters embedded with crushed crystal quartz and hand-gilded gold rims.",
                    dimensions = "4.2 inches diameter each",
                    resinType = "Heat-Resistant Crystal Epoxy",
                    colors = "Emerald Green, Gold Foil, Clear Quartz",
                    weight = "320 g",
                    makingTime = "3-4 days",
                    careInstructions = "Suitable for warm mugs. Clean with mild soap and lukewarm water.",
                    stock = 12L,
                    available = true,
                    customizable = true,
                    photos = listOf("drawable:img_resin_coaster")
                ),
                ResinProduct(
                    title = "Pressed Lavender Botanical Pendant",
                    category = "Jewelry",
                    priceInr = 549.0,
                    description = "Real dried lavender blossoms preserved inside crystal-clear dome resin with 24k gold flakes and brass chain.",
                    dimensions = "1.4 inch pendant, 18 inch chain",
                    resinType = "Jeweler's Grade UV Resin",
                    colors = "Crystal Clear, Lavender, Gold Flake",
                    weight = "28 g",
                    makingTime = "2-3 days",
                    careInstructions = "Store away from direct prolonged sunlight and perfume sprays.",
                    stock = 15L,
                    available = true,
                    customizable = false,
                    photos = listOf("drawable:img_resin_pendant")
                )
            )
            var failures = 0
            samples.forEach { sample ->
                if (repository.saveProduct(sample).isFailure) failures++
            }
            _isBusy.value = false
            if (failures == 0) {
                _events.tryEmit(StoreEvent.ShowMessage("3 studio sample pieces added!"))
            } else {
                _events.tryEmit(StoreEvent.ShowMessage("Added samples with $failures error(s)"))
            }
        }
    }

    fun placeOrder(
        product: ResinProduct,
        quantity: Long,
        customNote: String,
        buyerName: String,
        buyerPhone: String,
        addressLine: String,
        city: String,
        state: String,
        pincode: String,
        buyerUpiId: String,
        saveDetailsToProfile: Boolean,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        upiTransactionRef: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val fullAddress = listOf(addressLine.trim(), city.trim(), state.trim(), pincode.trim())
                .filter { it.isNotEmpty() }
                .joinToString(", ")

            if (saveDetailsToProfile) {
                repository.saveUserProfile(
                    UserProfile(
                        userId = currentUserId,
                        fullName = buyerName.trim(),
                        email = currentUserEmail,
                        phone = buyerPhone.trim(),
                        addressLine = addressLine.trim(),
                        city = city.trim(),
                        state = state.trim(),
                        pincode = pincode.trim(),
                        buyerUpiId = buyerUpiId.trim()
                    )
                )
            }

            val settings = (storeSettingsState.value as? UiState.Success)?.data
            val result = repository.placeOrder(
                product = product,
                quantity = quantity,
                customNote = customNote,
                buyerName = buyerName,
                buyerPhone = buyerPhone,
                buyerAddress = fullAddress,
                buyerUpiId = buyerUpiId,
                sellerUpiId = settings?.sellerUpiId.orEmpty(),
                sellerUpiNumber = settings?.sellerUpiNumber.orEmpty(),
                paymentMethod = paymentMethod,
                paymentStatus = paymentStatus,
                upiTransactionRef = upiTransactionRef
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { orderId -> _events.tryEmit(StoreEvent.OrderPlaced(orderId)) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Could not place order")) }
            )
        }
    }

    fun submitUpiPayment(orderId: String, buyerUpiId: String, utRef: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitUpiPayment(orderId, buyerUpiId, utRef)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("UPI payment details submitted!")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Failed to update payment")) }
            )
        }
    }

    fun cancelOrderByBuyer(orderId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.cancelOrderByBuyer(orderId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("Order cancelled")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Cannot cancel order")) }
            )
        }
    }

    fun updateOrderStatusBySeller(orderId: String, status: OrderStatus, paymentStatus: PaymentStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateOrderStatusBySeller(orderId, status, paymentStatus)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit(StoreEvent.ShowMessage("Order updated to ${status.label}")) },
                onFailure = { _events.tryEmit(StoreEvent.ShowMessage(it.localizedMessage ?: "Failed to update order")) }
            )
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }

    private companion object {
        const val TAG = "StoreViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
