package com.findmycar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.findmycar.data.model.UserProfile
import com.findmycar.ui.auth.AuthScreen
import com.findmycar.ui.auth.AuthStatus
import com.findmycar.ui.auth.AuthViewModel
import com.findmycar.ui.map.MapScreen
import com.findmycar.ui.mycars.MyCarsScreen
import com.findmycar.ui.mycars.MyCarsViewModel
import com.findmycar.ui.park.ParkCarScreen
import com.findmycar.ui.park.ParkCarViewModel
import com.findmycar.ui.profile.ProfileScreen
import com.findmycar.ui.theme.FindMyCarTheme
import com.findmycar.ui.vehicles.VehiclesViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FindMyCarTheme {
                FindMyCarApp()
            }
        }
    }
}

@PreviewScreenSizes
@Composable
fun FindMyCarApp() {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    if (isPreview) {
        AuthenticatedAppScaffold(
            userProfile = UserProfile(name = "Usuario Demo", username = "demo"),
            authViewModel = null
        )
        return
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.provideFactory(context)
    )
    val authUiState by authViewModel.uiState.collectAsState()

    when (val status = authUiState.authStatus) {
        is AuthStatus.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is AuthStatus.Unauthenticated,
        is AuthStatus.NeedsEmailVerification,
        is AuthStatus.NeedsProfileCompletion -> {
            AuthScreen(viewModel = authViewModel)
        }

        is AuthStatus.Authenticated -> {
            AuthenticatedAppScaffold(
                userProfile = status.userProfile,
                authViewModel = authViewModel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppScaffold(
    userProfile: UserProfile,
    authViewModel: AuthViewModel?
) {
    var currentDestination by rememberSaveable(userProfile.uid) { mutableStateOf(AppDestinations.MAP) }
    var isProfileOpen by rememberSaveable(userProfile.uid) { mutableStateOf(false) }

    val parkCarViewModel: ParkCarViewModel = if (LocalInspectionMode.current) {
        viewModel()
    } else {
        viewModel(
            key = "park_${userProfile.uid}",
            factory = ParkCarViewModel.provideFactory(userProfile.uid)
        )
    }

    if (isProfileOpen && !LocalInspectionMode.current && authViewModel != null) {
        val vehiclesViewModel: VehiclesViewModel = viewModel(
            key = "vehicles_${userProfile.uid}",
            factory = VehiclesViewModel.provideFactory(userProfile.uid)
        )
        ProfileScreen(
            userProfile = userProfile,
            authViewModel = authViewModel,
            vehiclesViewModel = vehiclesViewModel,
            onBack = { isProfileOpen = false }
        )
        return
    }

    val userInitial = userProfile.name.trim().firstOrNull()?.uppercaseChar()?.toString()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Find My Car",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = { isProfileOpen = true },
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Abrir mi perfil y mis vehículos"
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            if (userInitial != null) {
                                Text(
                                    text = userInitial,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                AppDestinations.entries.forEach { destination ->
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null
                            )
                        },
                        label = { Text(destination.label) },
                        selected = destination == currentDestination,
                        onClick = { currentDestination = destination }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentDestination) {
            AppDestinations.MAP -> {
                MapScreen(
                    modifier = Modifier.padding(innerPadding),
                    onNavigateToPark = { lat, lng, spotName ->
                        parkCarViewModel.updateLocation(lat, lng)
                        parkCarViewModel.updateNotes("Aparcado en: $spotName")
                        currentDestination = AppDestinations.PARK
                    }
                )
            }
            AppDestinations.PARK -> {
                if (LocalInspectionMode.current) {
                    PlaceholderScreen("Registrar aparcamiento (Vista previa)", modifier = Modifier.padding(innerPadding))
                } else {
                    ParkCarScreen(
                        viewModel = parkCarViewModel,
                        modifier = Modifier.padding(innerPadding),
                        onManageVehiclesClick = { isProfileOpen = true }
                    )
                }
            }
            AppDestinations.MY_CARS -> {
                if (LocalInspectionMode.current) {
                    PlaceholderScreen("Mis vehículos aparcados (Vista previa)", modifier = Modifier.padding(innerPadding))
                } else {
                    val myCarsViewModel: MyCarsViewModel = viewModel(
                        key = "my_cars_${userProfile.uid}",
                        factory = MyCarsViewModel.provideFactory(userProfile.uid)
                    )
                    MyCarsScreen(
                        viewModel = myCarsViewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    MAP("Mapa", Icons.Default.Map),
    PARK("Aparcar", Icons.Default.LocalParking),
    MY_CARS("Mis plazas", Icons.Default.DirectionsCar),
}

@Composable
fun PlaceholderScreen(title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "Pantalla: $title")
    }
}

@Preview(showBackground = true)
@Composable
fun FindMyCarAppPreview() {
    FindMyCarTheme {
        FindMyCarApp()
    }
}
