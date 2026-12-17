package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.AppRoute
import com.example.ui.components.parseColorSafe
import com.example.ui.screens.*
import com.example.ui.theme.BrandBluePrimary
import com.example.ui.theme.BrandCyanAccent
import kotlinx.coroutines.launch

private data class NavDestination(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val section: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BizGrowAppShell(
    viewModel: MainViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedRoute by viewModel.selectedRoute.collectAsStateWithLifecycle()
    val canNavigateBack by viewModel.canNavigateBack.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val businessesState by viewModel.businesses.collectAsStateWithLifecycle()
    val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
    val customersState by viewModel.customers.collectAsStateWithLifecycle()
    val leadsState by viewModel.leads.collectAsStateWithLifecycle()
    val pipelinesState by viewModel.pipelines.collectAsStateWithLifecycle()
    val labelsState by viewModel.labels.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasks.collectAsStateWithLifecycle()
    val activitiesState by viewModel.activities.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val messagesState by viewModel.messages.collectAsStateWithLifecycle()
    val waCampaignsState by viewModel.whatsAppCampaigns.collectAsStateWithLifecycle()
    val adCampaignsState by viewModel.adCampaigns.collectAsStateWithLifecycle()
    val socialPostsState by viewModel.socialPosts.collectAsStateWithLifecycle()
    val workflowsState by viewModel.workflows.collectAsStateWithLifecycle()
    val automationLogsState by viewModel.automationLogs.collectAsStateWithLifecycle()
    val teamState by viewModel.teamMembers.collectAsStateWithLifecycle()
    val integrationsState by viewModel.integrations.collectAsStateWithLifecycle()
    val aiGenerationsState by viewModel.aiGenerations.collectAsStateWithLifecycle()
    val plansState by viewModel.subscriptionPlans.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogs.collectAsStateWithLifecycle()
    val adminAllUsersState by viewModel.adminAllUsers.collectAsStateWithLifecycle()

    val aiContentState by viewModel.aiContentState.collectAsStateWithLifecycle()
    val aiImageState by viewModel.aiImageState.collectAsStateWithLifecycle()
    val adCopyGenerating by viewModel.adCopyGenerating.collectAsStateWithLifecycle()

    val whatsAppPhoneId by viewModel.whatsAppPhoneId.collectAsStateWithLifecycle()
    val whatsAppToken by viewModel.whatsAppToken.collectAsStateWithLifecycle()
    val metaAccountId by viewModel.metaAccountId.collectAsStateWithLifecycle()
    val metaAccessToken by viewModel.metaAccessToken.collectAsStateWithLifecycle()

    val s = stringsFor(language)

    LaunchedEffect(viewModel) {
        viewModel.snackMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = canNavigateBack) {
        viewModel.navigateBack()
    }

    val destinations = remember(language, viewModel.isSuperAdmin) {
        buildList {
            add(NavDestination(AppRoute.DASHBOARD, s.navDashboard, Icons.Filled.Dashboard, "CORE"))
            add(NavDestination(AppRoute.BUSINESSES, s.navBusinesses, Icons.Filled.Business, "CORE"))
            add(NavDestination(AppRoute.CRM_OVERVIEW, s.navCrm, Icons.Filled.Hub, "CRM"))
            add(NavDestination(AppRoute.LEADS, s.navLeads, Icons.Filled.Leaderboard, "CRM"))
            add(NavDestination(AppRoute.CUSTOMERS, s.navCustomers, Icons.Filled.People, "CRM"))
            add(NavDestination(AppRoute.PIPELINE, s.navPipeline, Icons.Filled.ViewKanban, "CRM"))
            add(NavDestination(AppRoute.LABELS, s.navLabels, Icons.Filled.Label, "CRM"))
            add(NavDestination(AppRoute.WHATSAPP_INBOX, s.navWhatsAppInbox, Icons.Filled.Chat, "CHANNELS & ADS"))
            add(NavDestination(AppRoute.WHATSAPP_CAMPAIGNS, s.navWhatsAppCampaigns, Icons.Filled.Campaign, "CHANNELS & ADS"))
            add(NavDestination(AppRoute.FACEBOOK_ADS, s.navFacebookAds, Icons.Filled.ThumbUp, "CHANNELS & ADS"))
            add(NavDestination(AppRoute.GOOGLE_ADS, s.navGoogleAds, Icons.Filled.AdsClick, "CHANNELS & ADS"))
            add(NavDestination(AppRoute.SOCIAL_MEDIA, s.navSocialMedia, Icons.Filled.Share, "CHANNELS & ADS"))
            add(NavDestination(AppRoute.AI_IMAGE_STUDIO, s.navAiImageStudio, Icons.Filled.AutoAwesome, "AI & AUTOMATION"))
            add(NavDestination(AppRoute.AI_CONTENT_WRITER, s.navAiContentWriter, Icons.Filled.EditNote, "AI & AUTOMATION"))
            add(NavDestination(AppRoute.AUTOMATION, s.navAutomation, Icons.Filled.AccountTree, "AI & AUTOMATION"))
            add(NavDestination(AppRoute.TASKS, s.navTasks, Icons.Filled.TaskAlt, "AI & AUTOMATION"))
            add(NavDestination(AppRoute.ANALYTICS, s.navAnalytics, Icons.Filled.BarChart, "MANAGEMENT"))
            add(NavDestination(AppRoute.TEAM, s.navTeam, Icons.Filled.Groups, "MANAGEMENT"))
            add(NavDestination(AppRoute.INTEGRATIONS, s.navIntegrations, Icons.Filled.Extension, "MANAGEMENT"))
            add(NavDestination(AppRoute.BILLING, s.navBilling, Icons.Filled.CreditCard, "MANAGEMENT"))
            add(NavDestination(AppRoute.APP_INSTALL, s.navAppInstall, Icons.Filled.InstallMobile, "MANAGEMENT"))
            add(NavDestination(AppRoute.SETTINGS, s.navSettings, Icons.Filled.Settings, "MANAGEMENT"))
            if (viewModel.isSuperAdmin) {
                add(NavDestination(AppRoute.SUPER_ADMIN, s.navSuperAdmin, Icons.Filled.AdminPanelSettings, "ADMIN"))
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var businessDropdownOpen by remember { mutableStateOf(false) }
    val allBusinesses = (businessesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        @Composable
        fun DrawerContentBody(onSelectRoute: (AppRoute) -> Unit) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(280.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = BrandBluePrimary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(s.appTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            activeBusiness?.name ?: s.noBusinessSelected,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandCyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                var lastSection = ""
                destinations.forEach { dest ->
                    if (dest.section != lastSection) {
                        lastSection = dest.section
                        Text(
                            text = dest.section,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp)
                        )
                    }
                    NavigationDrawerItem(
                        icon = { Icon(dest.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = selectedRoute == dest.route,
                        onClick = { onSelectRoute(dest.route) },
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("nav_${dest.route.name.lowercase()}")
                    )
                }
            }
        }

        @Composable
        fun MainScaffoldContent() {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            if (!isWide) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        title = {
                            Box {
                                FilledTonalButton(
                                    onClick = { businessDropdownOpen = true },
                                    modifier = Modifier.testTag("business_switcher_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    val dotColor = parseColorSafe(activeBusiness?.brandColorHex)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(dotColor, RoundedCornerShape(4.dp))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = activeBusiness?.name ?: s.createFirstBusiness,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 160.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch business")
                                }

                                DropdownMenu(
                                    expanded = businessDropdownOpen,
                                    onDismissRequest = { businessDropdownOpen = false }
                                ) {
                                    allBusinesses.forEach { biz ->
                                        DropdownMenuItem(
                                            text = { Text("${biz.name} (${biz.category})") },
                                            leadingIcon = {
                                                if (biz.id == activeBusiness?.id) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, tint = BrandBluePrimary)
                                                }
                                            },
                                            onClick = {
                                                viewModel.switchBusiness(biz.id)
                                                businessDropdownOpen = false
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("+ ${s.navBusinesses}") },
                                        onClick = {
                                            businessDropdownOpen = false
                                            viewModel.navigateTo(AppRoute.BUSINESSES)
                                        }
                                    )
                                }
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = { viewModel.toggleLanguage() },
                                modifier = Modifier.testTag("topbar_language_toggle")
                            ) {
                                Text(s.switchLanguage, fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(
                                onClick = { viewModel.setDarkMode(!darkMode) },
                                modifier = Modifier.testTag("topbar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = "Toggle theme"
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedRoute) {
                        AppRoute.DASHBOARD -> DashboardScreen(
                            language = language,
                            activeBusiness = activeBusiness,
                            customersState = customersState,
                            leadsState = leadsState,
                            tasksState = tasksState,
                            adCampaignsState = adCampaignsState,
                            messagesState = messagesState,
                            activitiesState = activitiesState,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.BUSINESSES -> BusinessManagementScreen(
                            businessesState = businessesState,
                            activeBusiness = activeBusiness,
                            onSelectBusiness = viewModel::switchBusiness,
                            onSaveBusiness = viewModel::saveBusiness,
                            onDeleteBusiness = viewModel::deleteBusiness
                        )
                        AppRoute.CRM_OVERVIEW -> CrmOverviewScreen(
                            activeBusiness = activeBusiness,
                            customersState = customersState,
                            leadsState = leadsState,
                            labelsState = labelsState,
                            activitiesState = activitiesState,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.CUSTOMERS -> CustomersScreen(
                            language = language,
                            activeBusiness = activeBusiness,
                            customersState = customersState,
                            labelsState = labelsState,
                            onSaveCustomer = viewModel::saveCustomer,
                            onDeleteCustomer = viewModel::deleteCustomer,
                            onImportCsv = viewModel::importCustomersFromCsv,
                            onExportCsvText = viewModel::exportCustomersCsv,
                            onNotify = viewModel::notify,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.LEADS -> LeadsScreen(
                            language = language,
                            activeBusiness = activeBusiness,
                            leadsState = leadsState,
                            pipelinesState = pipelinesState,
                            labelsState = labelsState,
                            teamState = teamState,
                            onSaveLead = viewModel::saveLead,
                            onConvertLead = viewModel::convertLeadToCustomer,
                            onDeleteLead = viewModel::deleteLead,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.PIPELINE -> PipelineScreen(
                            activeBusiness = activeBusiness,
                            pipelinesState = pipelinesState,
                            leadsState = leadsState,
                            onMoveLeadStage = viewModel::moveLeadStage,
                            onSavePipeline = viewModel::savePipeline,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.LABELS -> LabelsScreen(
                            activeBusiness = activeBusiness,
                            labelsState = labelsState,
                            onSaveLabel = viewModel::saveLabel,
                            onDeleteLabel = viewModel::deleteLabel,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.WHATSAPP_INBOX -> WhatsAppInboxScreen(
                            activeBusiness = activeBusiness,
                            conversationsState = conversationsState,
                            messagesState = messagesState,
                            phoneNumberId = whatsAppPhoneId,
                            accessToken = whatsAppToken,
                            onSetCredentials = viewModel::setWhatsAppRuntimeCredentials,
                            onCreateThread = viewModel::createWhatsAppThread,
                            onSendReply = viewModel::sendWhatsAppReply,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.WHATSAPP_CAMPAIGNS -> WhatsAppCampaignsScreen(
                            activeBusiness = activeBusiness,
                            campaignsState = waCampaignsState,
                            labelsState = labelsState,
                            onSaveCampaign = viewModel::saveWhatsAppCampaign,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.FACEBOOK_ADS -> AdsManagerScreen(
                            platform = "META",
                            activeBusiness = activeBusiness,
                            campaignsState = adCampaignsState,
                            isGeneratingCopy = adCopyGenerating,
                            onGenerateAiCopy = viewModel::generateAdCopyForForm,
                            onSaveCampaign = viewModel::saveAdCampaign,
                            onToggleStatus = viewModel::toggleAdCampaignStatus,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.GOOGLE_ADS -> AdsManagerScreen(
                            platform = "GOOGLE",
                            activeBusiness = activeBusiness,
                            campaignsState = adCampaignsState,
                            isGeneratingCopy = adCopyGenerating,
                            onGenerateAiCopy = viewModel::generateAdCopyForForm,
                            onSaveCampaign = viewModel::saveAdCampaign,
                            onToggleStatus = viewModel::toggleAdCampaignStatus,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.SOCIAL_MEDIA -> SocialMediaScreen(
                            activeBusiness = activeBusiness,
                            postsState = socialPostsState,
                            aiContentState = aiContentState,
                            onGenerateCaption = viewModel::generateAiContent,
                            onSavePost = viewModel::saveSocialPost,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.AI_IMAGE_STUDIO -> AiImageStudioScreen(
                            activeBusiness = activeBusiness,
                            aiImageState = aiImageState,
                            savedGenerationsState = aiGenerationsState,
                            onGeneratePoster = { ctx, template, offer, style, ratio, langLabel ->
                                viewModel.generateAiPoster(ctx, template, offer, style, ratio, langLabel)
                            },
                            onNotify = viewModel::notify,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.AI_CONTENT_WRITER -> AiContentWriterScreen(
                            activeBusiness = activeBusiness,
                            aiContentState = aiContentState,
                            savedGenerationsState = aiGenerationsState,
                            onGenerateContent = viewModel::generateAiContent,
                            onSaveContent = viewModel::saveGeneratedContent,
                            onNotify = viewModel::notify,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.AUTOMATION -> AutomationBuilderScreen(
                            activeBusiness = activeBusiness,
                            workflowsState = workflowsState,
                            logsState = automationLogsState,
                            teamState = teamState,
                            onSaveWorkflow = viewModel::saveWorkflow,
                            onToggleWorkflow = viewModel::toggleWorkflow,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.TASKS -> TasksScreen(
                            activeBusiness = activeBusiness,
                            tasksState = tasksState,
                            teamState = teamState,
                            onSaveTask = viewModel::saveTask,
                            onToggleStatus = viewModel::toggleTaskStatus,
                            onDeleteTask = viewModel::deleteTask,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.ANALYTICS -> AnalyticsScreen(
                            activeBusiness = activeBusiness,
                            customersState = customersState,
                            leadsState = leadsState,
                            adCampaignsState = adCampaignsState,
                            messagesState = messagesState,
                            tasksState = tasksState,
                            teamState = teamState,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.TEAM -> TeamManagementScreen(
                            activeBusiness = activeBusiness,
                            teamState = teamState,
                            leadsState = leadsState,
                            tasksState = tasksState,
                            onSaveMember = viewModel::saveTeamMember,
                            onDeleteMember = viewModel::deleteTeamMember,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.INTEGRATIONS -> IntegrationsCenterScreen(
                            activeBusiness = activeBusiness,
                            integrationsState = integrationsState,
                            whatsAppPhoneId = whatsAppPhoneId,
                            whatsAppToken = whatsAppToken,
                            metaAccountId = metaAccountId,
                            metaToken = metaAccessToken,
                            onUpdateIntegration = viewModel::updateIntegrationConfig,
                            onSetWhatsAppCreds = viewModel::setWhatsAppRuntimeCredentials,
                            onSetMetaCreds = viewModel::setMetaRuntimeCredentials,
                            onNavigate = viewModel::navigateTo
                        )
                        AppRoute.BILLING -> BillingScreen(
                            userProfile = userProfile,
                            plansState = plansState,
                            paymentsState = paymentsState,
                            onRequestCheckout = viewModel::requestSubscriptionCheckout
                        )
                        AppRoute.APP_INSTALL -> AppInstallScreen(
                            language = language,
                            activeBusiness = activeBusiness,
                            onNotify = viewModel::notify
                        )
                        AppRoute.SETTINGS -> SettingsScreen(
                            language = language,
                            darkMode = darkMode,
                            userEmail = viewModel.userEmail,
                            userDisplayName = viewModel.userDisplayName,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSetDarkMode = viewModel::setDarkMode,
                            onOpenAppInstall = { viewModel.navigateTo(AppRoute.APP_INSTALL) },
                            onSignOut = onSignOut
                        )
                        AppRoute.SUPER_ADMIN -> SuperAdminScreen(
                            isSuperAdmin = viewModel.isSuperAdmin,
                            allUsersState = adminAllUsersState,
                            plansState = plansState,
                            auditLogsState = auditLogsState,
                            onAdminSavePlan = viewModel::adminSavePlan,
                            onAdminUpdateUser = viewModel::adminUpdateUser
                        )
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                DrawerContentBody(onSelectRoute = { viewModel.navigateTo(it) })
                VerticalDivider()
                Box(modifier = Modifier.weight(1f)) {
                    MainScaffoldContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        DrawerContentBody(
                            onSelectRoute = { route ->
                                viewModel.navigateTo(route)
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
                MainScaffoldContent()
            }
        }
    }
}
