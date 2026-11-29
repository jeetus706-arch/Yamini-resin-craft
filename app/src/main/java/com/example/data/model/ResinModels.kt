package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PaymentMethod(val label: String) {
    UPI("Online UPI"),
    COD("Cash on Delivery");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    PAID_REPORTED("Paid (Awaiting Seller Check)"),
    VERIFIED("Payment Verified"),
    FAILED("Payment Failed");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Order Placed"),
    CONFIRMED("Confirmed"),
    CRAFTING("Crafting Resin"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

val RESIN_CATEGORIES = listOf(
    "All",
    "Coasters",
    "Trays",
    "Wall Art",
    "Jewelry",
    "Keychains",
    "Clocks",
    "Home Decor",
    "Custom Gift"
)

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val shopName: String = "ResinCraft Studio",
    val sellerPayeeName: String = "ResinCraft Studio",
    val sellerUpiId: String = "",
    val sellerUpiNumber: String = "",
    val sellerPhone: String = "",
    val sellerCity: String = "",
    val shopTagline: String = "Handcrafted Ocean & Geode Epoxy Art",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val addressLine: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = "",
    val buyerUpiId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedAddress(): String =
        listOf(addressLine.trim(), city.trim(), state.trim(), pincode.trim())
            .filter { it.isNotEmpty() }
            .joinToString(", ")

    fun hasDeliveryDetails(): Boolean =
        fullName.trim().length >= 2 &&
            phone.trim().length >= 7 &&
            addressLine.trim().length >= 3 &&
            city.trim().isNotEmpty() &&
            pincode.trim().length >= 4
}

@Keep
@IgnoreExtraProperties
data class ResinProduct(
    @DocumentId val id: String = "",
    val sellerUid: String = "",
    val title: String = "",
    val category: String = "Coasters",
    val priceInr: Double = 0.0,
    val description: String = "",
    val dimensions: String = "",
    val resinType: String = "",
    val colors: String = "",
    val weight: String = "",
    val makingTime: String = "",
    val careInstructions: String = "",
    val stock: Long = 1L,
    val available: Boolean = true,
    val customizable: Boolean = false,
    val photos: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResinOrder(
    @DocumentId val id: String = "",
    val buyerUid: String = "",
    val sellerUid: String = "",
    val productId: String = "",
    val productTitle: String = "",
    val productPhoto: String = "",
    val quantity: Long = 1L,
    val unitPriceInr: Double = 0.0,
    val totalAmountInr: Double = 0.0,
    val customNote: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val buyerAddress: String = "",
    val buyerUpiId: String = "",
    val sellerUpiId: String = "",
    val sellerUpiNumber: String = "",
    val paymentMethod: String = PaymentMethod.UPI.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val upiTransactionRef: String = "",
    val status: String = OrderStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val orderStatusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
}
