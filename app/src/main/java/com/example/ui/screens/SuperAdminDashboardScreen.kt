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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.data.AdminBackendHealthResponse
import com.example.model.*
import com.example.ui.components.AimTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.*

@Composable
fun SuperAdminDashboardScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    usersState: UiState<List<UserProfile>>,
    teacherRequestsState: UiState<List<TeacherRequest>>,
    coursesState: UiState<List<Course>>,
    ordersState: UiState<List<PurchaseOrder>>,
    couponsState: UiState<List<CouponCode>>,
    refundRequestsState: UiState<List<RefundRequest>>,
    integrationConfigsState: UiState<List<IntegrationConfig>>,
    auditLogsState: UiState<List<AuditLog>>,
    errorLogsState: UiState<List<ErrorLog>>,
    backendHealth: AdminBackendHealthResponse?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onApproveTeacher: (TeacherRequest) -> Unit,
    onRejectTeacher: (TeacherRequest) -> Unit,
    onChangeUserRole: (UserProfile, UserRole) -> Unit,
    onSaveCoupon: (code: String, discountPercent: Long, maxDiscountInr: Long, minOrderInr: Long, active: Boolean) -> Unit,
    onProcessRefund: (RefundRequest, Boolean) -> Unit,
    onUpdateIntegrationConfig: (providerId: String, providerName: String, enabled: Boolean, envMode: String, notes: String) -> Unit,
    onRefreshBackendHealth: () -> Unit,
    onSeedCurriculum: () -> Unit,
    onOpenTeacherStudio: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val requests = (teacherRequestsState as? UiState.Success)?.data ?: emptyList()
    val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
    val paidRevenueInr = orders.filter { it.status == "PAID" }.sumOf { it.amountInr }
    val refundedInr = orders.filter { it.status == "REFUNDED" }.sumOf { it.amountInr }

    Scaffold(
        topBar = {
            AimTopBar(
                title = strings.superAdminDashboardTitle,
                onBack = onBack,
                language = language,
                onToggleLanguage = onToggleLanguage
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Admin Settings") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Approvals (${requests.count { it.status == "pending" }})") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Users (${users.size})") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Coupons & Refunds") })
                Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text("Orders (${orders.size})") })
                Tab(selected = selectedTab == 6, onClick = { selectedTab = 6 }, text = { Text("Audit & Logs") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricCard(Icons.Default.CurrencyRupee, "Paid Revenue", "₹$paidRevenueInr", SuccessGreen, Modifier.weight(1f))
                                StatMetricCard(Icons.Default.Undo, "Refunded", "₹$refundedInr", AmberGold, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricCard(Icons.Default.Group, "Registered Users", "${users.size}", RoyalBlue600, Modifier.weight(1f))
                                StatMetricCard(Icons.Default.MenuBook, "Active Courses", "${courses.size}", Navy900, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricCard(Icons.Default.VerifiedUser, "Pending Teachers", "${requests.count { it.status == "pending" }}", AmberGold, Modifier.weight(1f))
                                StatMetricCard(Icons.Default.ReceiptLong, "Total Orders", "${orders.size}", RoyalBlue500, Modifier.weight(1f))
                            }
                        }
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Quick Academy Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Button(
                                        onClick = onSeedCurriculum,
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_seed_btn")
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.seedCatalogButton)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenTeacherStudio,
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Default.CoPresent, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Open Teacher Studio (Create Courses / Tests)")
                                    }
                                    OutlinedButton(
                                        onClick = { selectedTab = 1 },
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_open_settings_btn")
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Admin Settings & Service Health")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> AdminIntegrationsTab(
                    configsState = integrationConfigsState,
                    backendHealth = backendHealth,
                    isBusy = isBusy,
                    onRefreshBackendHealth = onRefreshBackendHealth,
                    onUpdateConfig = onUpdateIntegrationConfig
                )
                2 -> {
                    if (requests.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Default.VerifiedUser,
                                title = "No Teacher Requests",
                                subtitle = "Applications submitted from the Teacher Login page appear here."
                            )
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(requests, key = { it.userId }) { req ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(req.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(req.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = RoyalBlue600)
                                        }
                                        Text("${req.email} • ${req.subject} • ${req.qualification} (${req.experienceYears} yrs)", style = MaterialTheme.typography.bodySmall)
                                        if (req.status == "pending") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = { onApproveTeacher(req) },
                                                    modifier = Modifier.weight(1f),
                                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                                ) { Text("Approve") }
                                                OutlinedButton(
                                                    onClick = { onRejectTeacher(req) },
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
                3 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(users, key = { it.userId }) { user ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        RoleBadge(role = user.parsedRole, language = language)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        UserRole.entries.forEach { targetRole ->
                                            FilterChip(
                                                selected = user.parsedRole == targetRole,
                                                onClick = { onChangeUserRole(user, targetRole) },
                                                label = { Text(targetRole.labelEn) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> AdminCouponsRefundsTab(
                    couponsState = couponsState,
                    refundsState = refundRequestsState,
                    isBusy = isBusy,
                    onSaveCoupon = onSaveCoupon,
                    onProcessRefund = onProcessRefund
                )
                5 -> {
                    if (orders.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(Icons.Default.ReceiptLong, "No Orders Recorded", "Student free enrollments and paid Razorpay orders appear here.")
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(orders, key = { it.id }) { ord ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(ord.razorpayOrderId.ifBlank { ord.id.take(10) }, style = MaterialTheme.typography.titleSmall)
                                            Text(ord.status, style = MaterialTheme.typography.labelSmall, color = if (ord.status == "PAID" || ord.status == "FREE_ENROLLED") SuccessGreen else AmberGold)
                                        }
                                        Text(ord.courseTitles.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                                        Text("User: ${ord.userId.take(10)}... • ₹${ord.amountInr} (${ord.environment})", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> AdminLogsTab(auditLogsState = auditLogsState, errorLogsState = errorLogsState)
            }
        }
    }
}
