package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.ResinStoreRepository
import com.example.data.model.ResinProduct
import com.example.data.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BuyerShopScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellerStudioScreen
import com.example.ui.theme.ResinCraftTheme
import com.example.ui.viewmodel.StoreEvent
import com.example.ui.viewmodel.StoreMode
import com.example.ui.viewmodel.StoreViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_SHOP = "shop"
private const val ROUTE_ORDERS = "orders"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_DETAIL = "detail/{productId}"
private const val ROUTE_CHECKOUT = "checkout/{productId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ResinCraftTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: StoreViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StoreViewModel(
                            repository = ResinStoreRepository(db),
                            currentUserId = user.uid,
                            currentUserEmail = user.email.orEmpty(),
                            currentUserName = user.displayName.orEmpty(),
                            isEmailVerified = user.isEmailVerified
                        )
                    }
                }
            )
            ResinCraftAuthenticatedApp(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResinCraftAuthenticatedApp(viewModel: StoreViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val isSeller by viewModel.isSeller.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val storeSettingsState by viewModel.storeSettingsState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val catalogProductsState by viewModel.catalogProductsState.collectAsStateWithLifecycle()
    val sellerProductsState by viewModel.sellerProductsState.collectAsStateWithLifecycle()
    val buyerOrdersState by viewModel.buyerOrdersState.collectAsStateWithLifecycle()
    val sellerOrdersState by viewModel.sellerOrdersState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var pendingQuantity by remember { mutableLongStateOf(1L) }
    var pendingCustomNote by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StoreEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is StoreEvent.OrderPlaced -> {
                    snackbarHostState.showSnackbar("Order placed! Track it under My Orders.")
                    navController.navigate(ROUTE_ORDERS) {
                        popUpTo(ROUTE_SHOP) { inclusive = false }
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showChrome = activeMode == StoreMode.SELLER ||
        currentRoute in listOf(ROUTE_SHOP, ROUTE_ORDERS, ROUTE_PROFILE)

    val allKnownProducts: List<ResinProduct> = remember(catalogProductsState, sellerProductsState) {
        val catalog = (catalogProductsState as? UiState.Success)?.data.orEmpty()
        val seller = (sellerProductsState as? UiState.Success)?.data.orEmpty()
        (catalog + seller).distinctBy { it.id }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (showChrome) {
                    TopAppBar(
                        title = {
                            Text(
                                text = if (activeMode == StoreMode.SELLER) "Seller Studio" else "ResinCraft",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        actions = {
                            if (isSeller) {
                                Row(
                                    modifier = Modifier.padding(end = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = activeMode == StoreMode.BUYER,
                                        onClick = { viewModel.setMode(StoreMode.BUYER) },
                                        label = { Text("Store") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("mode_buyer_chip")
                                    )
                                    FilterChip(
                                        selected = activeMode == StoreMode.SELLER,
                                        onClick = { viewModel.setMode(StoreMode.SELLER) },
                                        label = { Text("Seller") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary
                                        ),
                                        modifier = Modifier.testTag("mode_seller_chip")
                                    )
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && activeMode == StoreMode.BUYER && currentRoute in listOf(ROUTE_SHOP, ROUTE_ORDERS, ROUTE_PROFILE)) {
                    NavigationBar {
                        BuyerNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(ROUTE_SHOP) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (activeMode == StoreMode.SELLER) {
                SellerStudioScreen(
                    currentUserId = viewModel.currentUserId,
                    currentUserName = viewModel.currentUserName,
                    sellerProductsState = sellerProductsState,
                    sellerOrdersState = sellerOrdersState,
                    storeSettingsState = storeSettingsState,
                    isBusy = isBusy,
                    onSaveProduct = viewModel::saveProduct,
                    onDeleteProduct = viewModel::deleteProduct,
                    onSeedSamples = viewModel::seedSampleResinProducts,
                    onUpdateOrderStatus = viewModel::updateOrderStatusBySeller,
                    onSaveStoreSettings = viewModel::saveStoreSettings,
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen && currentRoute in listOf(ROUTE_SHOP, ROUTE_ORDERS, ROUTE_PROFILE)) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Spacer(modifier = Modifier.weight(1f))
                            BuyerNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(ROUTE_SHOP) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_SHOP,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_SHOP) {
                            BuyerShopScreen(
                                productsState = catalogProductsState,
                                storeSettingsState = storeSettingsState,
                                userProfileState = userProfileState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                isSeller = isSeller,
                                onSearchChange = viewModel::updateSearchQuery,
                                onCategorySelected = viewModel::selectCategory,
                                onProductClick = { product ->
                                    navController.navigate("detail/${product.id}")
                                },
                                onOpenSellerStudio = { viewModel.setMode(StoreMode.SELLER) },
                                onCompleteProfileClick = {
                                    navController.navigate(ROUTE_PROFILE) {
                                        popUpTo(ROUTE_SHOP) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                        composable(ROUTE_ORDERS) {
                            OrdersScreen(
                                ordersState = buyerOrdersState,
                                onSubmitUpiPayment = viewModel::submitUpiPayment,
                                onCancelOrder = viewModel::cancelOrderByBuyer,
                                onBrowseStore = {
                                    navController.navigate(ROUTE_SHOP) {
                                        popUpTo(ROUTE_SHOP) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(ROUTE_PROFILE) {
                            ProfileScreen(
                                userId = viewModel.currentUserId,
                                userEmail = viewModel.currentUserEmail,
                                userName = viewModel.currentUserName,
                                profileState = userProfileState,
                                isBusy = isBusy,
                                onSaveProfile = viewModel::saveUserProfile
                            )
                        }
                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("productId") { type = NavType.StringType })
                        ) { entry ->
                            val productId = entry.arguments?.getString("productId").orEmpty()
                            val product = allKnownProducts.firstOrNull { it.id == productId }
                            if (product != null) {
                                ProductDetailScreen(
                                    product = product,
                                    onBack = { navController.popBackStack() },
                                    onBuyNow = { qty, note ->
                                        pendingQuantity = qty
                                        pendingCustomNote = note
                                        navController.navigate("checkout/${product.id}")
                                    }
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Product not found")
                                }
                            }
                        }
                        composable(
                            route = ROUTE_CHECKOUT,
                            arguments = listOf(navArgument("productId") { type = NavType.StringType })
                        ) { entry ->
                            val productId = entry.arguments?.getString("productId").orEmpty()
                            val product = allKnownProducts.firstOrNull { it.id == productId }
                            if (product != null) {
                                CheckoutScreen(
                                    product = product,
                                    quantity = pendingQuantity,
                                    customNote = pendingCustomNote,
                                    userProfile = (userProfileState as? UiState.Success)?.data,
                                    defaultUserName = viewModel.currentUserName,
                                    storeSettings = (storeSettingsState as? UiState.Success)?.data,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onPlaceOrder = { name, phone, addr, city, state, pin, buyerUpi, saveProfile, payMethod, payStatus, utRef ->
                                        viewModel.placeOrder(
                                            product = product,
                                            quantity = pendingQuantity,
                                            customNote = pendingCustomNote,
                                            buyerName = name,
                                            buyerPhone = phone,
                                            addressLine = addr,
                                            city = city,
                                            state = state,
                                            pincode = pin,
                                            buyerUpiId = buyerUpi,
                                            saveDetailsToProfile = saveProfile,
                                            paymentMethod = payMethod,
                                            paymentStatus = payStatus,
                                            upiTransactionRef = utRef
                                        )
                                    }
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Product unavailable")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NavItem(
    val route: String,
    val label: String,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector
)

private val BuyerNavItems = listOf(
    NavItem(ROUTE_SHOP, "Shop", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavItem(ROUTE_ORDERS, "My Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavItem(ROUTE_PROFILE, "Account", Icons.Rounded.Person, Icons.Outlined.Person)
)
