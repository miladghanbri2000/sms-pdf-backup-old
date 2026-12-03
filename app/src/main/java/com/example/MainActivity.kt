package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import com.example.data.contacts.ContactsResolver
import com.example.data.contacts.PickedContact
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.model.PdfBackupRecord
import com.example.data.pdf.PdfBackupGenerator
import com.example.ui.MainViewModel
import com.example.ui.components.AddOrImportBottomSheet
import com.example.ui.components.ComplianceInfoDialog
import com.example.ui.components.JalaliDateRangeDialog
import com.example.ui.components.OperationProgressDialog
import com.example.ui.screens.BackupsScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.PdfPreviewScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.theme.PersianBackupTheme

private const val ROUTE_RECORDS = "records"
private const val ROUTE_CONTACTS = "contacts"
private const val ROUTE_BACKUPS = "backups"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "persian_comm_backup.db"
        ).build()
    }

    private val preferencesManager by lazy { PreferencesManager(applicationContext) }

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application, database, preferencesManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val storedDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val isDark = storedDark ?: systemDark

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                PersianBackupTheme(darkTheme = isDark) {
                    PersianBackupApp(
                        viewModel = viewModel,
                        isDarkTheme = isDark,
                        onToggleTheme = { viewModel.setDarkTheme(!isDark) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (streamUri != null) {
            viewModel.importFromUri(streamUri)
            return
        }
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!sharedText.isNullOrBlank()) {
            viewModel.importFromText(sharedText)
        }
    }
}

@Composable
private fun PersianBackupApp(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val filteredRecords by viewModel.filteredRecords.collectAsStateWithLifecycle()
    val selectedRecordIds by viewModel.selectedRecordIds.collectAsStateWithLifecycle()
    val selectedChatKeys by viewModel.selectedChatKeys.collectAsStateWithLifecycle()
    val contacts by viewModel.contactSummaries.collectAsStateWithLifecycle()
    val pdfBackups by viewModel.pdfBackups.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val operationProgress by viewModel.operationProgress.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var showAddImportSheet by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var pickedContact by remember { mutableStateOf<PickedContact?>(null) }
    var previewingBackup by remember { mutableStateOf<PdfBackupRecord?>(null) }
    var pendingSaveBackup by remember { mutableStateOf<PdfBackupRecord?>(null) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFromUri(uri)
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val backup = pendingSaveBackup
        pendingSaveBackup = null
        if (uri != null && backup != null) {
            viewModel.saveBackupToUriWithProgress(backup, uri)
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val dataUri = result.data?.data
        if (dataUri != null) {
            pickedContact = ContactsResolver.readPickedPhoneContact(context, dataUri)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.syncContactNames()
        } else {
            viewModel.notifyMessage("برای تطبیق خودکار نام مخاطبین، دسترسی به دفترچه تلفن لازم است.")
        }
    }

    fun launchFileImport() {
        openDocumentLauncher.launch(
            arrayOf(
                "text/xml",
                "application/xml",
                "text/csv",
                "text/comma-separated-values",
                "application/json",
                "text/plain",
                "*/*"
            )
        )
    }

    fun requestSyncContacts() {
        if (ContactsResolver.hasContactsPermission(context)) {
            viewModel.syncContactNames()
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    fun saveBackupToDevice(backup: PdfBackupRecord) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.saveSingleBackupToDownloads(backup) { fallbackBackup ->
                pendingSaveBackup = fallbackBackup
                createPdfLauncher.launch(fallbackBackup.fileName)
            }
        } else {
            pendingSaveBackup = backup
            createPdfLauncher.launch(backup.fileName)
        }
    }

    fun openBackupsTab() {
        navController.navigate(ROUTE_BACKUPS) {
            popUpTo(ROUTE_RECORDS) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Live linear progress dialog for backup, PDF conversion, and saving
    OperationProgressDialog(progress = operationProgress)

    val activePreview = previewingBackup
    if (activePreview != null) {
        PdfPreviewScreen(
            backup = activePreview,
            onBack = { previewingBackup = null },
            onSaveToDevice = { saveBackupToDevice(activePreview) },
            onShare = { PdfBackupGenerator.sharePdf(context, activePreview) }
        )
        return
    }

    val navTabs = remember {
        listOf(
            NavTab(
                route = ROUTE_RECORDS,
                labelRes = R.string.nav_records,
                selectedIcon = Icons.Rounded.Forum,
                unselectedIcon = Icons.Outlined.Forum,
                testTag = "nav_tab_records"
            ),
            NavTab(
                route = ROUTE_CONTACTS,
                labelRes = R.string.nav_contacts,
                selectedIcon = Icons.Rounded.Contacts,
                unselectedIcon = Icons.Outlined.Contacts,
                testTag = "nav_tab_contacts"
            ),
            NavTab(
                route = ROUTE_BACKUPS,
                labelRes = R.string.nav_backups,
                selectedIcon = Icons.Rounded.FolderCopy,
                unselectedIcon = Icons.Outlined.FolderCopy,
                testTag = "nav_tab_backups"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_RECORDS

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == ROUTE_RECORDS) {
                    FloatingActionButton(
                        onClick = { showAddImportSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_record")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add_record)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_RECORDS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_RECORDS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_RECORDS
                    ) {
                        composable(ROUTE_RECORDS) {
                            RecordsScreen(
                                records = filteredRecords,
                                totalRecordsCount = allRecords.size,
                                filterState = filterState,
                                resolvedDateBounds = viewModel.resolveDateBounds(filterState),
                                selectedRecordIds = selectedRecordIds,
                                isDarkTheme = isDarkTheme,
                                isGeneratingPdf = isGeneratingPdf,
                                isImporting = isImporting,
                                onToggleTheme = onToggleTheme,
                                onShowInfo = { showInfoDialog = true },
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectCategory = viewModel::updateCategoryFilter,
                                onSelectDatePreset = viewModel::selectDatePreset,
                                onOpenCustomDateRange = { showDateRangeDialog = true },
                                onClearContactFilter = { viewModel.filterByContact(null) },
                                onClearAllFilters = viewModel::clearAllFilters,
                                onToggleRecordSelection = viewModel::toggleRecordSelection,
                                onSelectAllRecords = viewModel::selectAllFilteredRecords,
                                onClearRecordSelection = viewModel::clearRecordSelection,
                                onLaunchFileImport = { launchFileImport() },
                                onOpenAddImportSheet = { showAddImportSheet = true },
                                onExportSinglePdf = {
                                    viewModel.generateSinglePdf { generated ->
                                        previewingBackup = generated
                                    }
                                },
                                onExportSeparateChatPdfs = {
                                    viewModel.generateSeparatePdfsForRecords { created ->
                                        if (created.size == 1) {
                                            previewingBackup = created.first()
                                        } else {
                                            openBackupsTab()
                                        }
                                    }
                                },
                                onDeleteRecord = viewModel::deleteRecord
                            )
                        }

                        composable(ROUTE_CONTACTS) {
                            ContactsScreen(
                                contacts = contacts,
                                selectedChatKeys = selectedChatKeys,
                                activeDateLabel = viewModel.formatDateRangeLabel(filterState),
                                isGeneratingPdf = isGeneratingPdf,
                                onSyncContacts = { requestSyncContacts() },
                                onToggleChatSelection = viewModel::toggleChatSelection,
                                onSelectAllChats = viewModel::selectAllVisibleChats,
                                onClearChatSelection = viewModel::clearChatSelection,
                                onExportSeparateChatPdfs = {
                                    viewModel.generateSeparatePdfsForContacts { created ->
                                        if (created.size == 1) {
                                            previewingBackup = created.first()
                                        } else {
                                            openBackupsTab()
                                        }
                                    }
                                },
                                onViewContactRecords = { contact ->
                                    viewModel.filterByContact(contact)
                                    navController.navigate(ROUTE_RECORDS) {
                                        popUpTo(ROUTE_RECORDS) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onExportContactPdf = { contact ->
                                    viewModel.generatePdfForContact(contact) { generated ->
                                        previewingBackup = generated
                                    }
                                }
                            )
                        }

                        composable(ROUTE_BACKUPS) {
                            BackupsScreen(
                                backups = pdfBackups,
                                onPreviewPdf = { backup -> previewingBackup = backup },
                                onSaveToDevice = { backup -> saveBackupToDevice(backup) },
                                onSaveAllToDevice = viewModel::saveAllBackupsToDownloads,
                                onSharePdf = { backup -> PdfBackupGenerator.sharePdf(context, backup) },
                                onDeleteBackup = viewModel::deleteBackup
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddImportSheet) {
        AddOrImportBottomSheet(
            pickedContact = pickedContact,
            onClearPickedContact = { pickedContact = null },
            onDismiss = { showAddImportSheet = false },
            onLaunchFilePicker = { launchFileImport() },
            onLaunchContactPicker = {
                val pickIntent = Intent(Intent.ACTION_PICK).apply {
                    type = ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
                }
                pickContactLauncher.launch(pickIntent)
            },
            onImportRawText = viewModel::importFromText,
            onSaveManualRecord = viewModel::addManualRecord
        )
    }

    if (showDateRangeDialog) {
        JalaliDateRangeDialog(
            initialStart = filterState.customStartDate,
            initialEnd = filterState.customEndDate,
            onDismiss = { showDateRangeDialog = false },
            onConfirmRange = { start, end ->
                viewModel.setCustomDateRange(start, end)
                showDateRangeDialog = false
            }
        )
    }

    if (showInfoDialog) {
        ComplianceInfoDialog(onDismiss = { showInfoDialog = false })
    }
}
