package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.UserRole
import com.example.data.repository.AuthHelper
import com.example.data.repository.PerformanceRepository
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.NotificationsSheet
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DailyProgressScreen
import com.example.ui.screens.EmployeeDashboardScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.ExcelImportScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsAndProfileScreen
import com.example.ui.screens.TargetsAndTasksScreen
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiWarningContainer
import com.example.ui.theme.NiWarningOrange
import com.example.ui.viewmodel.DataScope
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ProfileBootState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_EMPLOYEES = "employees"
const val ROUTE_TARGETS = "targets"
const val ROUTE_DAILY_PROGRESS = "daily_progress"
const val ROUTE_EXCEL_IMPORT = "excel_import"
const val ROUTE_REPORTS = "reports"
const val ROUTE_SETTINGS = "settings"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val targetTabIndex: Int = 0
)

@Composable
fun AppNavigation() {
    val authFlow = remember { AuthHelper.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedWorkspace(uid = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(uid: String) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val repo = PerformanceRepository(db)
                return MainViewModel(db, repo, uid) as T
            }
        }
    )

    val bootState by viewModel.profileBoot.collectAsStateWithLifecycle()
    val dashboardData by viewModel.dashboardState.collectAsStateWithLifecycle()
    val trendMonths by viewModel.trendMonths.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        if (!snackbarMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            viewModel.clearSnackbar()
        }
    }

    fun performSignOut() {
        AuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {}
        )
    }

    when (val state = bootState) {
        is ProfileBootState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NiRedPrimary)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "NATIONAL INDUSTRIES",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NiRedPrimary
                    )
                    Text(
                        "Syncing centralized performance workspace...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        is ProfileBootState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Text(
                        "Workspace Initialization Error",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { viewModel.bootstrapProfile() }) {
                            Text("Retry")
                        }
                        OutlinedButton(onClick = { performSignOut() }) {
                            Text("Sign Out")
                        }
                    }
                }
            }
            return
        }

        is ProfileBootState.Ready -> {
            val data = dashboardData ?: return
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

            var targetsInitialTab by remember { mutableIntStateOf(0) }
            var showNotificationsSheet by remember { mutableStateOf(false) }

            val role = data.account.roleEnum()
            val isAdminOrSupervisor = role != UserRole.EMPLOYEE
            val labels = AppStrings.forLanguage(AppLanguage.fromCode(data.account.preferredLanguage))

            val navItems = remember(role, labels) {
                if (isAdminOrSupervisor) {
                    listOf(
                        NavDestinationItem(ROUTE_HOME, labels.dashboard, Icons.Filled.Dashboard, "nav_dashboard"),
                        NavDestinationItem(ROUTE_EMPLOYEES, labels.employees, Icons.Filled.Group, "nav_employees"),
                        NavDestinationItem(ROUTE_TARGETS, labels.targetMgmt, Icons.Filled.Flag, "nav_targets"),
                        NavDestinationItem(ROUTE_REPORTS, labels.reports, Icons.Filled.Assessment, "nav_reports"),
                        NavDestinationItem(ROUTE_SETTINGS, labels.settings, Icons.Filled.Settings, "nav_settings")
                    )
                } else {
                    listOf(
                        NavDestinationItem(ROUTE_HOME, labels.dashboard, Icons.Filled.Dashboard, "nav_home"),
                        NavDestinationItem(ROUTE_TARGETS, labels.myTargets, Icons.Filled.Flag, "nav_my_targets", 0),
                        NavDestinationItem(ROUTE_DAILY_PROGRESS, "Daily Log", Icons.Filled.EditCalendar, "nav_daily_log"),
                        NavDestinationItem(ROUTE_REPORTS, labels.reports, Icons.Filled.Assessment, "nav_reports"),
                        NavDestinationItem(ROUTE_SETTINGS, labels.profile, Icons.Filled.Person, "nav_profile")
                    )
                }
            }

            fun navigateToTab(route: String, targetTab: Int = 0) {
                if (route == ROUTE_TARGETS) {
                    targetsInitialTab = targetTab
                }
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val topTitle = when (currentRoute) {
                ROUTE_HOME -> if (isAdminOrSupervisor) "NI Operations BI" else labels.appTitle
                ROUTE_EMPLOYEES -> "Employee Master"
                ROUTE_TARGETS -> if (isAdminOrSupervisor) "Targets, Tasks & Approvals" else "My Targets & Tasks"
                ROUTE_DAILY_PROGRESS -> "Daily Progress Entry"
                ROUTE_EXCEL_IMPORT -> "Excel Bulk Import"
                ROUTE_REPORTS -> "Performance Reports"
                ROUTE_SETTINGS -> if (isAdminOrSupervisor) "Settings & Audit" else "Profile & Preferences"
                else -> labels.appTitle
            }

            val isSecondaryScreen = currentRoute == ROUTE_EXCEL_IMPORT ||
                (isAdminOrSupervisor && currentRoute == ROUTE_DAILY_PROGRESS)

            if (showNotificationsSheet) {
                NotificationsSheet(
                    notifications = data.notifications,
                    onMarkRead = { viewModel.markNotificationRead(it) },
                    onDismiss = { showNotificationsSheet = false }
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(Modifier.height(12.dp))
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route, item.targetTabIndex) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                            if (isAdminOrSupervisor) {
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_EXCEL_IMPORT,
                                    onClick = { navController.navigate(ROUTE_EXCEL_IMPORT) },
                                    icon = { Icon(Icons.Filled.UploadFile, contentDescription = "Excel Import") },
                                    label = { Text("Excel") }
                                )
                                NavigationRailItem(
                                    selected = currentRoute == ROUTE_DAILY_PROGRESS,
                                    onClick = { navController.navigate(ROUTE_DAILY_PROGRESS) },
                                    icon = { Icon(Icons.Filled.TaskAlt, contentDescription = "Daily Log") },
                                    label = { Text("Daily") }
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = topTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (data.dataScope == DataScope.DEMO_DATA) {
                                            Spacer(Modifier.height(0.dp))
                                            Surface(
                                                color = NiWarningContainer,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.padding(start = 8.dp)
                                            ) {
                                                Text(
                                                    text = "DEMO",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = NiWarningOrange,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                navigationIcon = {
                                    if (isSecondaryScreen) {
                                        IconButton(onClick = { navController.popBackStack() }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Navigate back"
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    if (isAdminOrSupervisor && !useRail) {
                                        IconButton(
                                            onClick = { navController.navigate(ROUTE_DAILY_PROGRESS) },
                                            modifier = Modifier.testTag("topbar_daily_log_btn")
                                        ) {
                                            Icon(Icons.Filled.EditCalendar, contentDescription = "Daily Progress Log")
                                        }
                                        IconButton(
                                            onClick = { navController.navigate(ROUTE_EXCEL_IMPORT) },
                                            modifier = Modifier.testTag("topbar_excel_import_btn")
                                        ) {
                                            Icon(Icons.Filled.UploadFile, contentDescription = "Excel Import")
                                        }
                                    }
                                    NotificationBellButton(
                                        unreadCount = data.unreadNotificationCount,
                                        onClick = { showNotificationsSheet = true }
                                    )
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                    navItems.forEach { item ->
                                        val selected = currentRoute == item.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(item.route, item.targetTabIndex) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = {
                                                Text(
                                                    item.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_HOME,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(ROUTE_HOME) {
                                    if (isAdminOrSupervisor) {
                                        AdminDashboardScreen(
                                            data = data,
                                            trendMonths = trendMonths,
                                            onTrendMonthsChange = { viewModel.setTrendMonths(it) },
                                            onUpdateFilters = { viewModel.updateFilters(it) },
                                            onClearFilters = { viewModel.clearFilters() },
                                            onToggleScope = { viewModel.setDataScope(it) },
                                            onSeedOrgDemo = { viewModel.seedDemoDataset(data.account) },
                                            onOpenExcelImport = { navController.navigate(ROUTE_EXCEL_IMPORT) },
                                            onOpenApprovals = { navigateToTab(ROUTE_TARGETS, 3) },
                                            onOpenNotifications = { showNotificationsSheet = true }
                                        )
                                    } else {
                                        EmployeeDashboardScreen(
                                            data = data,
                                            onOpenDailyProgress = { navigateToTab(ROUTE_DAILY_PROGRESS) },
                                            onOpenTargets = { navigateToTab(ROUTE_TARGETS, 0) },
                                            onOpenTasks = { navigateToTab(ROUTE_TARGETS, 2) },
                                            onOpenNotifications = { showNotificationsSheet = true },
                                            onToggleScope = { viewModel.setDataScope(it) },
                                            onSeedPersonalDemo = { viewModel.seedDemoDataset(data.account) }
                                        )
                                    }
                                }

                                composable(ROUTE_EMPLOYEES) {
                                    EmployeesScreen(
                                        data = data,
                                        onSaveEmployee = { emp, isEdit -> viewModel.saveEmployee(emp, isEdit) },
                                        onDeleteEmployee = { id -> viewModel.deleteEmployee(id) },
                                        onCreateDepartment = { code, name, head ->
                                            viewModel.createDepartment(code, name, head)
                                        },
                                        onUpdateDepartment = { dept -> viewModel.updateDepartment(dept) },
                                        onDeleteDepartment = { id -> viewModel.deleteDepartment(id) },
                                        onCommitEmployeeCsvImport = { fileName, rows, overwrite, onComplete ->
                                            viewModel.commitEmployeeCsvImport(fileName, rows, overwrite, onComplete)
                                        },
                                        onShowMessage = { msg -> viewModel.showMessage(msg) }
                                    )
                                }

                                composable(ROUTE_TARGETS) {
                                    TargetsAndTasksScreen(
                                        data = data,
                                        initialTab = targetsInitialTab,
                                        onCreateSalesTarget = { viewModel.createSalesTarget(it) },
                                        onUpdateSalesTarget = { viewModel.updateSalesTarget(it) },
                                        onDeleteSalesTarget = { viewModel.deleteSalesTarget(it) },
                                        onCreateProductionTarget = { viewModel.createProductionTarget(it) },
                                        onUpdateProductionTarget = { viewModel.updateProductionTarget(it) },
                                        onDeleteProductionTarget = { viewModel.deleteProductionTarget(it) },
                                        onCreateWorkTask = { viewModel.createWorkTask(it) },
                                        onUpdateWorkTask = { viewModel.updateWorkTask(it) },
                                        onDeleteWorkTask = { viewModel.deleteWorkTask(it) },
                                        onReviewTask = { task, approved, remarks ->
                                            viewModel.reviewTask(task, approved, remarks, data.account.displayName)
                                        },
                                        onSubmitChangeRequest = { viewModel.submitChangeRequest(it) },
                                        onReviewChangeRequest = { req, approved, remarks ->
                                            viewModel.reviewChangeRequest(req, approved, remarks, data.account.displayName)
                                        },
                                        onOpenDailyProgress = { navController.navigate(ROUTE_DAILY_PROGRESS) },
                                        onOpenExcelImport = { navController.navigate(ROUTE_EXCEL_IMPORT) }
                                    )
                                }

                                composable(ROUTE_DAILY_PROGRESS) {
                                    DailyProgressScreen(
                                        data = data,
                                        onSubmitSales = { target, amt, qty, cust, rem, attNote, att ->
                                            viewModel.submitSalesProgress(
                                                target, amt, qty, cust, rem, attNote, data.account.displayName, att
                                            )
                                        },
                                        onSubmitProduction = { target, prod, rej, rem, attNote, att ->
                                            viewModel.submitProductionProgress(
                                                target, prod, rej, rem, attNote, data.account.displayName, att
                                            )
                                        },
                                        onSubmitTask = { task, pct, hours, desc, submitApproval, attNote, att ->
                                            viewModel.submitTaskProgress(
                                                task, pct, hours, desc, submitApproval, attNote, data.account.displayName, att
                                            )
                                        },
                                        onEditEntry = { orig, sAmt, pQty, rQty, tPct, rem ->
                                            viewModel.editDailyProgress(
                                                orig, sAmt, pQty, rQty, tPct, rem, data.account.displayName
                                            )
                                        }
                                    )
                                }

                                composable(ROUTE_EXCEL_IMPORT) {
                                    ExcelImportScreen(
                                        data = data,
                                        isBusy = isBusy,
                                        onCommitImport = { fileName, rows, overwrite, onComplete ->
                                            viewModel.commitExcelImport(fileName, rows, overwrite, onComplete)
                                        },
                                        onShowMessage = { viewModel.showMessage(it) },
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }

                                composable(ROUTE_REPORTS) {
                                    ReportsScreen(
                                        data = data,
                                        onShowMessage = { viewModel.showMessage(it) }
                                    )
                                }

                                composable(ROUTE_SETTINGS) {
                                    SettingsAndProfileScreen(
                                        data = data,
                                        isBusy = isBusy,
                                        onSetLanguage = { viewModel.setLanguage(it) },
                                        onToggleScope = { viewModel.setDataScope(it) },
                                        onSeedDemo = { viewModel.seedDemoDataset(data.account) },
                                        onSaveSettings = { viewModel.saveSettings(it) },
                                        onOpenNotifications = { showNotificationsSheet = true },
                                        onSignOut = { performSignOut() }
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
