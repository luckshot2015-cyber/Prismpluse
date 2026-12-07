package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ads.AdsManager
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.billing.BillingManager
import com.example.data.GameRepository
import com.example.game.GameViewModel
import com.example.game.UiState
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  PLAY(R.string.nav_play, Icons.Filled.PlayArrow, Icons.Outlined.PlayArrow, "nav_play"),
  REWARDS(R.string.nav_rewards, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_rewards"),
  PRO_PASS(R.string.nav_pro_pass, Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium, "nav_pro_pass"),
}

@Composable
fun PrismPulseApp() {
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
  } else {
    val uid = user.uid
    val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Player"
    key(uid) {
      AuthenticatedShell(
        currentUserId = uid,
        displayName = displayName,
      )
    }
  }
}

@Composable
private fun AuthenticatedShell(
  currentUserId: String,
  displayName: String,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: GameViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            GameViewModel(GameRepository(db), currentUserId)
          }
        },
    )

  val billingManager =
    remember(currentUserId) {
      BillingManager(context = context, onProPassVerified = { viewModel.onProPassPurchased() })
    }

  val adsManager = remember(currentUserId) { AdsManager(context) }

  DisposableEffect(billingManager) {
    billingManager.startConnection()
    onDispose { billingManager.endConnection() }
  }

  LaunchedEffect(currentUserId) {
    viewModel.ensureProfileInitialized(displayName)
    adsManager.initialize(proPassActive = false)
  }

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val runsState by viewModel.runsState.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val billingState by billingManager.state.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(AppTab.PLAY) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusBanner) {
    val msg = statusBanner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBanner()
    }
  }

  BackHandler(enabled = currentTab != AppTab.PLAY) {
    currentTab = AppTab.PLAY
  }

  val profile = (profileState as? UiState.Success)?.data

  LaunchedEffect(profile?.proPass) {
    if (profile != null) {
      adsManager.onProPassChanged(profile.proPass)
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MidnightVoid,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = CosmicSurface) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val tint = if (tab == AppTab.PRO_PASS) SolarGold else NeonCyan
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = tint,
                    selectedTextColor = tint,
                    indicatorColor = tint.copy(alpha = 0.16f),
                  ),
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = CosmicSurface) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val tint = if (tab == AppTab.PRO_PASS) SolarGold else NeonCyan
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = tint,
                    selectedTextColor = tint,
                    indicatorColor = tint.copy(alpha = 0.16f),
                  ),
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (val state = profileState) {
            is UiState.Loading -> {
              CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
              Text(
                text = state.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
              )
            }
            is UiState.Success -> {
              when (currentTab) {
                AppTab.PLAY ->
                  PlayScreen(
                    viewModel = viewModel,
                    profile = profile,
                    adsManager = adsManager,
                  )
                AppTab.REWARDS ->
                  RewardsScreen(
                    viewModel = viewModel,
                    profile = profile,
                    adsManager = adsManager,
                    onNavigateToProPass = { currentTab = AppTab.PRO_PASS },
                  )
                AppTab.PRO_PASS ->
                  ProPassScreen(
                    profile = profile,
                    runsState = runsState,
                    billingState = billingState,
                    billingManager = billingManager,
                    onSignOut = {
                      signOut(credentialManager = credentialManager, scope = scope)
                    },
                  )
              }
            }
          }
        }
      }
    }
  }
}
