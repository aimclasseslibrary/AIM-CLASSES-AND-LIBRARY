package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.UiState
import com.example.data.AdminBackendHealthResponse
import com.example.data.ProviderAdapterRegistry
import com.example.model.*
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*

private val MANAGED_PROVIDERS = listOf(
    "razorpay" to "Razorpay Payment Gateway",
    "agora" to "Agora Interactive Live",
    "zoom" to "Zoom Video SDK",
    "mux" to "Mux Video Hosting",
    "cloudflare_stream" to "Cloudflare Stream",
    "fcm" to "Firebase Cloud Messaging"
)

@Composable
fun AdminSettingsScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    configsState: UiState<List<IntegrationConfig>>,
    backendHealth: AdminBackendHealthResponse?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefreshBackendHealth: () -> Unit,
    onUpdateConfig: (providerId: String, providerName: String, enabled: Boolean, envMode: String, notes: String) -> Unit
) {
    Scaffold(
        topBar = {
            AimTopBar(
                title = "Admin Settings & Services",
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AdminIntegrationsTab(
                configsState = configsState,
                backendHealth = backendHealth,
                isBusy = isBusy,
                onRefreshBackendHealth = onRefreshBackendHealth,
                onUpdateConfig = onUpdateConfig
            )
        }
    }
}

@Composable
fun AccountSettingsScreen(
    language: AppLanguage,
    darkMode: Boolean,
    notificationsGranted: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onRequestNotificationsPermission: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            AimTopBar(
                title = "App Settings",
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Preferences & Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hindi Language (हिन्दी)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = language == AppLanguage.HI, onCheckedChange = { onToggleLanguage() })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Dark Theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Push Notifications", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (notificationsGranted) "ENABLED" else "DISABLED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (notificationsGranted) SuccessGreen else AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!notificationsGranted) {
                        Button(onClick = onRequestNotificationsPermission, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Enable Live & Payment Notifications")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminIntegrationsTab(
    configsState: UiState<List<IntegrationConfig>>,
    backendHealth: AdminBackendHealthResponse?,
    isBusy: Boolean,
    onRefreshBackendHealth: () -> Unit,
    onUpdateConfig: (providerId: String, providerName: String, enabled: Boolean, envMode: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    val configs = (configsState as? UiState.Success)?.data ?: emptyList()
    val clientStatuses = remember(context) { ProviderAdapterRegistry.inspectClientStatuses(context) }
    val readyCount = clientStatuses.count { it.clientConfigured }
    val missingCount = clientStatuses.size - readyCount

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Service Readiness Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(
                            color = if (missingCount == 0) SuccessGreenBg else AmberGoldBg,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "$readyCount/${clientStatuses.size} Client Ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (missingCount == 0) SuccessGreen else Navy950,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Button(
                        onClick = onRefreshBackendHealth,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_health_check_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Verify Live Backend Health (/api/v1/admin/health)")
                    }
                    if (backendHealth != null) {
                        Surface(color = IceBlueSurface, shape = MaterialTheme.shapes.small) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Mode: ${backendHealth.environment.uppercase()} • DB: ${backendHealth.firebaseDatabaseId.take(18)}...",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Auth=${backendHealth.authReady} • Firestore=${backendHealth.firestoreReady} • Storage=${backendHealth.storageBucketConfigured} • FCM=${backendHealth.fcmReady}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "App Check=${if (backendHealth.appCheckEnforced) "ENFORCED" else "SAFE DEV"} • CORS=${backendHealth.corsOriginsConfigured}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Razorpay=${backendHealth.providers.razorpay.ready} (Webhook=${backendHealth.providers.razorpay.webhookSecretConfigured})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Live (${backendHealth.liveStreamProvider.uppercase()}): HLS=${backendHealth.hlsReady}, Agora=${backendHealth.providers.agora.ready}, Zoom=${backendHealth.providers.zoom.ready}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Video (${backendHealth.videoHostingProvider.uppercase()}): Mux=${backendHealth.providers.mux.ready}, Cloudflare=${backendHealth.providers.cloudflare_stream.ready}, Webhook=${backendHealth.videoWebhookSecretConfigured}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    } else {
                        Text(
                            "Deploy /backend and configure PAYMENT_BACKEND_BASE_URL in AI Studio Secrets to verify server-side Razorpay, Agora, Zoom, Mux & Cloudflare secrets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Text("Configured vs Missing Services (${clientStatuses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

        items(clientStatuses, key = { it.providerId }) { st ->
            val backendEntryStatus: Pair<Boolean, List<String>>? = when (st.providerId) {
                "firebase_auth" -> backendHealth?.let { it.authReady to emptyList() }
                "firestore" -> backendHealth?.let { it.firestoreReady to emptyList() }
                "firebase_storage" -> backendHealth?.let { it.storageBucketConfigured to emptyList() }
                "app_check" -> backendHealth?.let { true to emptyList() }
                "fcm" -> backendHealth?.let { it.fcmReady to emptyList() }
                "backend_api" -> backendHealth?.let { true to emptyList() }
                "razorpay" -> backendHealth?.let {
                    val missing = it.providers.razorpay.missingKeys +
                        if (it.providers.razorpay.webhookSecretConfigured == true) emptyList() else listOf("RAZORPAY_WEBHOOK_SECRET")
                    (it.providers.razorpay.ready && it.providers.razorpay.webhookSecretConfigured == true) to missing
                }
                "agora" -> backendHealth?.let { it.providers.agora.ready to it.providers.agora.missingKeys }
                "zoom" -> backendHealth?.let { it.providers.zoom.ready to it.providers.zoom.missingKeys }
                "mux" -> backendHealth?.let {
                    val missing = it.providers.mux.missingKeys +
                        if (it.videoWebhookSecretConfigured) emptyList() else listOf("VIDEO_WEBHOOK_SECRET")
                    (it.providers.mux.ready && it.videoWebhookSecretConfigured) to missing
                }
                "cloudflare_stream" -> backendHealth?.let {
                    val missing = it.providers.cloudflare_stream.missingKeys +
                        if (it.videoWebhookSecretConfigured) emptyList() else listOf("VIDEO_WEBHOOK_SECRET")
                    (it.providers.cloudflare_stream.ready && it.videoWebhookSecretConfigured) to missing
                }
                else -> null
            }

            val overallOk = st.clientConfigured && (backendEntryStatus?.first != false)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    1.dp,
                    if (overallOk) SuccessGreen.copy(alpha = 0.45f) else AmberGold.copy(alpha = 0.6f)
                )
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(st.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = RoyalBlue600)
                            Text(st.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = if (overallOk) SuccessGreenBg else AmberGoldBg,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = when {
                                    backendEntryStatus == null && st.clientConfigured -> "CLIENT READY"
                                    overallOk -> "FULLY READY"
                                    else -> "MISSING KEYS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overallOk) SuccessGreen else Navy950,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (st.statusDetail.isNotBlank()) {
                        Text(st.statusDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (st.missingClientKeys.isNotEmpty()) {
                        Text("Missing APK / Console Setup: ${st.missingClientKeys.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = LiveRed)
                    }
                    if (backendEntryStatus != null && backendEntryStatus.second.isNotEmpty()) {
                        Text("Backend Missing Env: ${backendEntryStatus.second.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = LiveRed)
                    }
                    Text("Backend / Console Keys: ${st.requiredBackendEnvKeys.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                }
            }
        }

        item { Text("Integration Mode & Toggle Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

        items(MANAGED_PROVIDERS, key = { it.first }) { (pid, pname) ->
            val existing = configs.firstOrNull { it.providerId == pid }
            var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: false) }
            var envMode by remember(existing) { mutableStateOf(existing?.environmentMode ?: "test") }
            var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(pname, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = envMode == "test", onClick = { envMode = "test" }, label = { Text("Test Mode") })
                        FilterChip(selected = envMode == "live", onClick = { envMode = "live" }, label = { Text("Live Production") })
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Admin Configuration Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateConfig(pid, pname, enabled, envMode, notes) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save $pname Settings") }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = IceBlueSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, RoyalBlue500.copy(alpha = 0.3f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Firebase Console Activation Checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("1. Enable Firebase Storage & deploy storage.rules + firestore.rules", style = MaterialTheme.typography.bodySmall)
                    Text("2. Register debug token / release SHA-256 Play Integrity in App Check (keep ENFORCE_APP_CHECK=false during dev)", style = MaterialTheme.typography.bodySmall)
                    Text("3. Enable Google & Email/Password providers in Firebase Auth", style = MaterialTheme.typography.bodySmall)
                    Text("4. Deploy /backend and configure PAYMENT_BACKEND_BASE_URL + public keys in AI Studio Secrets", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun AdminCouponsRefundsTab(
    couponsState: UiState<List<CouponCode>>,
    refundsState: UiState<List<RefundRequest>>,
    isBusy: Boolean,
    onSaveCoupon: (code: String, discountPercent: Long, maxDiscountInr: Long, minOrderInr: Long, active: Boolean) -> Unit,
    onProcessRefund: (RefundRequest, Boolean) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var discountPct by remember { mutableStateOf("20") }
    var maxDiscount by remember { mutableStateOf("500") }
    var minOrder by remember { mutableStateOf("499") }
    var active by remember { mutableStateOf(true) }

    val coupons = (couponsState as? UiState.Success)?.data ?: emptyList()
    val refunds = (refundsState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create / Update Discount Coupon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(code, { code = it.uppercase() }, label = { Text("Coupon Code (e.g., AIM20)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(discountPct, { discountPct = it.filter(Char::isDigit) }, label = { Text("Discount %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(maxDiscount, { maxDiscount = it.filter(Char::isDigit) }, label = { Text("Max ₹ Off") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(minOrder, { minOrder = it.filter(Char::isDigit) }, label = { Text("Min Order ₹") }, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Coupon Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Button(
                        onClick = {
                            onSaveCoupon(code, discountPct.toLongOrNull() ?: 10L, maxDiscount.toLongOrNull() ?: 500L, minOrder.toLongOrNull() ?: 0L, active)
                            code = ""
                        },
                        enabled = !isBusy && code.trim().length >= 3,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Coupon") }
                }
            }
        }

        item { Text("Active & Saved Coupons (${coupons.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

        items(coupons, key = { it.id }) { c ->
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.code} • ${c.discountPercent}% OFF (max ₹${c.maxDiscountInr})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Min order: ₹${c.minOrderInr} • ${if (c.active) "ACTIVE" else "DISABLED"}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { onSaveCoupon(c.code, c.discountPercent, c.maxDiscountInr, c.minOrderInr, !c.active) }) {
                        Text(if (c.active) "Disable" else "Enable")
                    }
                }
            }
        }

        item { Text("Student Refund Requests (${refunds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

        if (refunds.isEmpty()) {
            item { EmptyStateCard(Icons.Default.CurrencyRupee, "No Refund Requests", "Student refund requests for Razorpay orders appear here.") }
        } else {
            items(refunds, key = { it.id }) { req ->
                Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Order #${req.razorpayOrderId.ifBlank { req.orderId.take(8) }} • ₹${req.amountInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(req.status, style = MaterialTheme.typography.labelSmall, color = if (req.status == "PROCESSED") SuccessGreen else AmberGold)
                        }
                        Text("Reason: ${req.reason}", style = MaterialTheme.typography.bodySmall)
                        if (req.refundReferenceId.isNotBlank()) {
                            Text("Razorpay Refund ID: ${req.refundReferenceId}", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                        }
                        if (req.status == "REQUESTED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onProcessRefund(req, true) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                ) { Text("Approve & Refund") }
                                OutlinedButton(
                                    onClick = { onProcessRefund(req, false) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed)
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminLogsTab(
    auditLogsState: UiState<List<AuditLog>>,
    errorLogsState: UiState<List<ErrorLog>>
) {
    var mode by remember { mutableIntStateOf(0) }
    val audits = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val errors = (errorLogsState as? UiState.Success)?.data ?: emptyList()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Audit Logs (${audits.size})") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Error Logs (${errors.size})") })
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mode == 0) {
                if (audits.isEmpty()) {
                    item { EmptyStateCard(Icons.Default.History, "No Audit Entries", "Admin actions like approvals, role changes, and integration updates appear here.") }
                } else {
                    items(audits, key = { it.id }) { log ->
                        Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${log.action} • ${log.targetPath}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                Text("Actor: ${log.actorRole} (${log.actorId.take(8)}...)", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                            }
                        }
                    }
                }
            } else {
                if (errors.isEmpty()) {
                    item { EmptyStateCard(Icons.Default.CheckCircle, "Zero Recorded Errors", "Integration or API failures are logged here for diagnostics.") }
                } else {
                    items(errors, key = { it.id }) { err ->
                        Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = LiveRedBg, border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.3f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(err.source, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LiveRed)
                                Text(err.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
