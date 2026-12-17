package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.data.RazorpayInitResult
import com.example.model.*
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RoleBadge
import com.example.ui.theme.*

@Composable
fun WishlistScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    wishlistState: UiState<List<WishlistItem>>,
    courses: List<Course>,
    enrolledIds: Set<String>,
    cartIds: Set<String>,
    onBack: () -> Unit,
    onOpenCourseDetail: (String) -> Unit,
    onToggleWishlist: (Course) -> Unit,
    onEnrollFree: (Course) -> Unit,
    onAddToCart: (Course) -> Unit,
    onOpenCart: () -> Unit
) {
    val strings = LocalAppStrings.current
    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.wishlist,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage,
                cartCount = cartIds.size,
                onCartClick = onOpenCart
            )
        }
    ) { padding ->
        when (wishlistState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text(wishlistState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val items = wishlistState.data
                if (items.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Default.FavoriteBorder,
                            title = "Wishlist is Empty",
                            subtitle = "Tap the heart icon on any batch to save it here for later."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items, key = { it.courseId }) { wish ->
                            val course = courses.firstOrNull { it.id == wish.courseId }
                            val isEnrolled = enrolledIds.contains(wish.courseId)
                            val inCart = cartIds.contains(wish.courseId)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(wish.courseTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${wish.batchName} • ${if (wish.priceInr == 0L) strings.freeBadge else "₹${wish.priceInr}"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (course != null) {
                                            IconButton(onClick = { onToggleWishlist(course) }) {
                                                Icon(Icons.Default.Favorite, contentDescription = "Remove from wishlist", tint = LiveRed)
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenCourseDetail(wish.courseId) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text("View Details")
                                        }
                                        if (course != null) {
                                            Button(
                                                onClick = {
                                                    when {
                                                        isEnrolled -> onOpenCourseDetail(course.id)
                                                        course.priceInr == 0L || course.freeCourse -> onEnrollFree(course)
                                                        inCart -> onOpenCart()
                                                        else -> onAddToCart(course)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Text(
                                                    when {
                                                        isEnrolled -> strings.enrolledBadge
                                                        course.priceInr == 0L || course.freeCourse -> strings.enrollFree
                                                        inCart -> strings.goToCart
                                                        else -> strings.addToCart
                                                    }
                                                )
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
}

@Composable
fun CartAndCheckoutScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    cartState: UiState<List<CartItem>>,
    appliedCoupon: CouponCode?,
    razorpayState: RazorpayInitResult?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onApplyCoupon: (String, Long) -> Unit,
    onClearCoupon: () -> Unit,
    onInitiateCheckout: (List<CartItem>, Long) -> Unit,
    onVerifyPayment: (internalOrderId: String, rzpOrderId: String, rzpPaymentId: String, rzpSignature: String, courseIds: List<String>) -> Unit,
    onDismissRazorpayDialog: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val itemsList = (cartState as? UiState.Success)?.data ?: emptyList()
    val subtotal = itemsList.sumOf { it.priceInr }
    val discountInr = if (appliedCoupon != null) {
        minOf((subtotal * appliedCoupon.discountPercent) / 100L, appliedCoupon.maxDiscountInr)
    } else 0L
    val payableInr = (subtotal - discountInr).coerceAtLeast(if (subtotal > 0L) 1L else 0L)

    var couponInput by remember { mutableStateOf("") }
    var paymentIdInput by remember { mutableStateOf("") }
    var signatureInput by remember { mutableStateOf("") }
    var localPaymentStatusNote by remember { mutableStateOf<String?>(null) }

    if (razorpayState != null) {
        AlertDialog(
            onDismissRequest = onDismissRazorpayDialog,
            title = {
                Text(
                    when (razorpayState) {
                        is RazorpayInitResult.BackendNotConfigured -> "Razorpay Backend Setup Required"
                        is RazorpayInitResult.OrderCreated -> "Razorpay Order & Verification"
                        is RazorpayInitResult.Failure -> "Payment Initialization Error"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (razorpayState) {
                        is RazorpayInitResult.BackendNotConfigured -> {
                            Text(
                                "Paid course enrollments require server-side Razorpay order creation and HMAC-SHA256 signature verification (no client-side fake confirmations).\n\n" +
                                    "• RAZORPAY_KEY_ID configured: ${razorpayState.keyIdConfigured}\n" +
                                    "• PAYMENT_BACKEND_BASE_URL configured: ${razorpayState.backendUrlConfigured}\n\n" +
                                    "Configure both in AI Studio Secrets, and keep RAZORPAY_KEY_SECRET strictly on your backend server.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is RazorpayInitResult.OrderCreated -> {
                            val ord = razorpayState.orderResponse
                            Text(
                                "Order ID: ${ord.orderId}\nRazorpay Order ID: ${ord.razorpayOrderId}\nPayable: ₹${ord.amountPaise / 100}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!ord.checkoutUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ord.checkoutUrl)))
                                        } catch (_: Exception) {
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Razorpay Checkout Link")
                                }
                            }
                            HorizontalDivider()
                            Text(
                                "Server HMAC-SHA256 Signature Verification (webhook or callback receipt):",
                                style = MaterialTheme.typography.labelMedium
                            )
                            OutlinedTextField(
                                value = paymentIdInput,
                                onValueChange = { paymentIdInput = it },
                                label = { Text("razorpay_payment_id (pay_...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = signatureInput,
                                onValueChange = { signatureInput = it },
                                label = { Text("razorpay_signature") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            localPaymentStatusNote?.let { note ->
                                Text(note, style = MaterialTheme.typography.bodySmall, color = LiveRed)
                            }
                        }
                        is RazorpayInitResult.Failure -> {
                            Text(razorpayState.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                if (razorpayState is RazorpayInitResult.OrderCreated) {
                    Button(
                        onClick = {
                            onVerifyPayment(
                                razorpayState.orderResponse.orderId,
                                razorpayState.orderResponse.razorpayOrderId,
                                paymentIdInput.trim(),
                                signatureInput.trim(),
                                itemsList.map { it.courseId }
                            )
                        },
                        enabled = !isBusy && paymentIdInput.isNotBlank() && signatureInput.isNotBlank()
                    ) {
                        Text("Verify on Server")
                    }
                } else {
                    Button(onClick = onDismissRazorpayDialog) { Text("OK") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (razorpayState is RazorpayInitResult.OrderCreated) {
                        TextButton(onClick = {
                            localPaymentStatusNote = "Payment cancelled/pending. No course unlocked until server verifies."
                        }) {
                            Text("Mark Cancelled")
                        }
                    }
                    TextButton(onClick = {
                        localPaymentStatusNote = null
                        onDismissRazorpayDialog()
                    }) {
                        Text("Close")
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.cartTitle,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        if (itemsList.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingCart,
                    title = strings.cartTitle,
                    subtitle = strings.emptyCartMessage
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(itemsList, key = { it.courseId }) { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.courseTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${item.batchName} • ₹${item.priceInr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onRemoveFromCart(item.courseId) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove from cart", tint = LiveRed)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(strings.applyCoupon, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (appliedCoupon != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${appliedCoupon.code} (${appliedCoupon.discountPercent}% off, -₹$discountInr)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SuccessGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(onClick = onClearCoupon) { Text("Remove") }
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = couponInput,
                                            onValueChange = { couponInput = it.uppercase() },
                                            label = { Text(strings.couponHint) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { onApplyCoupon(couponInput, subtotal) },
                                            enabled = couponInput.isNotBlank(),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Apply")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal (${itemsList.size} items)", style = MaterialTheme.typography.bodyMedium)
                            Text("₹$subtotal", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (discountInr > 0L) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Coupon Discount", style = MaterialTheme.typography.bodyMedium, color = SuccessGreen)
                                Text("-₹$discountInr", style = MaterialTheme.typography.bodyMedium, color = SuccessGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Payable Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("₹$payableInr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "Razorpay UPI / Cards / NetBanking • Server-verified enrollment",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onInitiateCheckout(itemsList, payableInr) },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("razorpay_checkout_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = PureWhite, strokeWidth = 2.dp)
                            else Text("${strings.checkoutWithRazorpay} • ₹$payableInr")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyCoursesAndPurchasesScreen(
    showPurchasesTabInitially: Boolean,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    enrollmentsState: UiState<List<Enrollment>>,
    ordersState: UiState<List<PurchaseOrder>>,
    refundRequestsState: UiState<List<RefundRequest>>,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onRequestRefund: (PurchaseOrder, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var tab by remember(showPurchasesTabInitially) { mutableIntStateOf(if (showPurchasesTabInitially) 1 else 0) }
    var refundTargetOrder by remember { mutableStateOf<PurchaseOrder?>(null) }
    var refundReason by remember { mutableStateOf("") }

    if (refundTargetOrder != null) {
        val ord = refundTargetOrder!!
        AlertDialog(
            onDismissRequest = { refundTargetOrder = null },
            title = { Text("${strings.requestRefund} • ₹${ord.amountInr}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Order: ${ord.razorpayOrderId.ifBlank { ord.id }}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = refundReason,
                        onValueChange = { refundReason = it },
                        label = { Text("Reason for Refund Request") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestRefund(ord, refundReason.ifBlank { "Requested by student" })
                        refundTargetOrder = null
                        refundReason = ""
                    }
                ) { Text("Submit Request") }
            },
            dismissButton = {
                TextButton(onClick = { refundTargetOrder = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            AimTopBar(
                title = if (tab == 0) strings.myCourses else strings.myPurchases,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.myCourses) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.myPurchases) })
            }
            if (tab == 0) {
                val list = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
                if (list.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.School,
                            title = "No Enrolled Courses",
                            subtitle = "Enroll in a free foundation batch or purchase a batch to start learning."
                        )
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(list, key = { it.courseId }) { enr ->
                            ElevatedCard(onClick = { onOpenCourse(enr.courseId) }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(enr.courseTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${enr.batchName} • ${enr.paymentStatus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    LinearProgressIndicator(
                                        progress = { (enr.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp)
                                    )
                                    Text("${enr.progressPercent}% completed", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else {
                val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
                val refunds = (refundRequestsState as? UiState.Success)?.data ?: emptyList()
                if (orders.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = "No Purchases Yet",
                            subtitle = "Your free enrollments and Razorpay orders will appear here."
                        )
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(orders, key = { it.id }) { ord ->
                            val existingRefund = refunds.firstOrNull { it.orderId == ord.id }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Order #${ord.razorpayOrderId.ifBlank { ord.id.take(8) }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(ord.status, style = MaterialTheme.typography.labelMedium, color = if (ord.status == "PAID" || ord.status == "FREE_ENROLLED") SuccessGreen else AmberGold)
                                    }
                                    Text(ord.courseTitles.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Amount: ₹${ord.amountInr}" +
                                            if (ord.couponCode.isNotBlank()) " • Coupon ${ord.couponCode} (-₹${ord.discountInr})" else "",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    if (existingRefund != null) {
                                        Text(
                                            "Refund Status: ${existingRefund.status}" +
                                                if (existingRefund.refundReferenceId.isNotBlank()) " (${existingRefund.refundReferenceId})" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (existingRefund.status == "PROCESSED") SuccessGreen else AmberGold
                                        )
                                    } else if (ord.status == "PAID") {
                                        OutlinedButton(
                                            onClick = { refundTargetOrder = ord },
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Text(strings.requestRefund)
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
fun DoubtsSupportScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    doubtsState: UiState<List<DoubtTicket>>,
    courses: List<Course>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitDoubt: (courseId: String, courseTitle: String, subject: String, question: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var subject by remember { mutableStateOf("Physics") }
    var question by remember { mutableStateOf("") }
    val selectedCourse = courses.firstOrNull()

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.doubtsSupport,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ask Faculty Doubt / Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject / Topic") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = question,
                            onValueChange = { question = it },
                            label = { Text("Describe your question clearly") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSubmitDoubt(
                                    selectedCourse?.id ?: "general",
                                    selectedCourse?.title ?: "General Support",
                                    subject,
                                    question
                                )
                                question = ""
                            },
                            enabled = !isBusy && subject.trim().isNotBlank() && question.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(strings.submitDoubt)
                        }
                    }
                }
            }

            item { Text("Your Doubt History", style = MaterialTheme.typography.titleLarge) }

            val list = (doubtsState as? UiState.Success)?.data ?: emptyList()
            if (list.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Forum,
                        title = "No Doubts Submitted",
                        subtitle = "Ask any academic concept question or technical support request above."
                    )
                }
            } else {
                items(list, key = { it.id }) { doubt ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(doubt.subject, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    doubt.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (doubt.status == "resolved") SuccessGreen else AmberGold
                                )
                            }
                            Text(doubt.question, style = MaterialTheme.typography.bodyMedium)
                            if (doubt.replyText.isNotBlank()) {
                                Surface(color = IceBlueSurface, shape = RoundedCornerShape(10.dp)) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text("Faculty Reply (${doubt.repliedByName}):", style = MaterialTheme.typography.labelSmall, color = RoyalBlue600)
                                        Text(doubt.replyText, style = MaterialTheme.typography.bodySmall)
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
fun CertificatesScreen(
    studentName: String,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    enrollmentsState: UiState<List<Enrollment>>,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val enrollments = (enrollmentsState as? UiState.Success)?.data ?: emptyList()
    val certified = enrollments.filter { it.certificateIssued }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.certificates,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (certified.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.WorkspacePremium,
                        title = "Complete a Course to Earn a Certificate",
                        subtitle = "Watch lectures and mark all lessons completed in any enrolled batch to unlock your verified AIM CLASSES AND LIBRARY certificate."
                    )
                }
            } else {
                items(certified, key = { it.courseId }) { enr ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(containerColor = PureWhite)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_certificate_seal_1797524893711),
                                contentDescription = "Certificate Seal",
                                modifier = Modifier.size(88.dp)
                            )
                            Text("CERTIFICATE OF COMPLETION", style = MaterialTheme.typography.labelLarge, color = Navy900)
                            Text(studentName, style = MaterialTheme.typography.headlineSmall, color = RoyalBlue600)
                            Text("has successfully completed", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            Text(enr.courseTitle, style = MaterialTheme.typography.titleMedium, color = Navy950, fontWeight = FontWeight.Bold)
                            Text("Verified Code: ${enr.certificateCode}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    announcementsState: UiState<List<Announcement>>,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val list = (announcementsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.notifications,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "All Caught Up",
                    subtitle = "No announcements or notifications yet."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.id }) { ann ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = if (ann.priority == "important") AmberGoldBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Navy950)
                                Text(ann.audience.uppercase(), style = MaterialTheme.typography.labelSmall, color = RoyalBlue600)
                            }
                            Text(ann.message, style = MaterialTheme.typography.bodySmall, color = SlateTextPrimary)
                            Text("By ${ann.authorName}", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndSettingsScreen(
    profile: UserProfile?,
    role: UserRole,
    email: String,
    emailVerified: Boolean,
    notificationsGranted: Boolean,
    language: AppLanguage,
    darkMode: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onRequestNotificationsPermission: () -> Unit,
    onSendEmailVerification: () -> Unit,
    onRefreshEmailVerification: () -> Unit,
    onRequestPasswordReset: (String) -> Unit,
    onLinkPassword: (String) -> Unit,
    onOpenMyCourses: () -> Unit,
    onOpenPurchases: () -> Unit,
    onOpenWishlist: () -> Unit,
    onOpenAssignments: () -> Unit,
    onOpenDoubts: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTeacherDashboard: () -> Unit,
    onOpenSuperAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showLinkPasswordDialog by remember { mutableStateOf(false) }
    var newAccountPassword by remember { mutableStateOf("") }
    val passwordLinked = remember(emailVerified, email) { com.example.data.hasPasswordProviderLinked() }

    if (showLinkPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showLinkPasswordDialog = false },
            title = { Text("Set Account Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Link an Email/Password credential to $email via Firebase Auth so password reset emails also work for this account.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newAccountPassword,
                        onValueChange = { newAccountPassword = it },
                        label = { Text("New Password (min 8 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLinkPassword(newAccountPassword)
                        newAccountPassword = ""
                        showLinkPasswordDialog = false
                    },
                    enabled = newAccountPassword.length >= 8
                ) { Text("Link Password") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.profile,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(profile?.name?.ifBlank { "AIM Learner" } ?: "AIM Learner", style = MaterialTheme.typography.titleLarge)
                                Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            RoleBadge(role = role, language = language)
                        }
                        Text(
                            "Target Exam: ${profile?.targetExam ?: "JEE"} • Points: ${profile?.totalPoints ?: 0} • Streak: ${profile?.streakDays ?: 1}d",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (role == UserRole.TEACHER || role == UserRole.SUPER_ADMIN) {
                item {
                    Button(
                        onClick = onOpenTeacherDashboard,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.CoPresent, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.teacherDashboardTitle)
                    }
                }
            }

            if (role == UserRole.SUPER_ADMIN) {
                item {
                    Button(
                        onClick = onOpenSuperAdminDashboard,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold)
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.superAdminDashboardTitle)
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                    Column {
                        ProfileNavRow(Icons.Default.School, strings.myCourses, onOpenMyCourses)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.ReceiptLong, strings.myPurchases, onOpenPurchases)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.Favorite, strings.wishlist, onOpenWishlist)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.AssignmentTurnedIn, strings.assignments, onOpenAssignments)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.WorkspacePremium, strings.certificates, onOpenCertificates)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.Forum, strings.doubtsSupport, onOpenDoubts)
                        HorizontalDivider()
                        ProfileNavRow(Icons.Default.Notifications, strings.notifications, onOpenNotifications)
                        HorizontalDivider()
                        ProfileNavRow(
                            Icons.Default.Settings,
                            if (role == UserRole.SUPER_ADMIN) "Admin Settings & Services" else strings.settings,
                            onOpenSettings
                        )
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.accountSecurity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Email Verification Status", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (emailVerified) "VERIFIED" else "PENDING",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (emailVerified) SuccessGreen else AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!emailVerified) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onSendEmailVerification, modifier = Modifier.weight(1f).height(48.dp)) {
                                    Text("Send Verification")
                                }
                                OutlinedButton(onClick = onRefreshEmailVerification, modifier = Modifier.weight(1f).height(48.dp)) {
                                    Text("Refresh Status")
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { if (email.isNotBlank()) onRequestPasswordReset(email) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Password Reset Email")
                        }
                        if (!passwordLinked) {
                            OutlinedButton(
                                onClick = { showLinkPasswordDialog = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Set / Link Account Password")
                            }
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.pushNotifications, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (notificationsGranted) "ENABLED" else "OFF",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (notificationsGranted) SuccessGreen else AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!notificationsGranted) {
                            Button(
                                onClick = onRequestNotificationsPermission,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Enable Live & Payment Alerts")
                            }
                        }
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.settings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.languageLabel, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = language == AppLanguage.HI,
                                onCheckedChange = { onToggleLanguage() }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.darkModeLabel, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = darkMode,
                                onCheckedChange = onToggleDarkMode
                            )
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_btn"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut)
                }
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
