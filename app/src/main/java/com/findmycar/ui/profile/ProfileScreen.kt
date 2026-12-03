package com.findmycar.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.findmycar.data.model.UserProfile
import com.findmycar.ui.auth.AuthViewModel
import com.findmycar.ui.vehicles.DeleteVehicleConfirmationDialog
import com.findmycar.ui.vehicles.EmptyVehiclesCard
import com.findmycar.ui.vehicles.VehicleCard
import com.findmycar.ui.vehicles.VehicleFormDialog
import com.findmycar.ui.vehicles.VehiclesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    authViewModel: AuthViewModel,
    vehiclesViewModel: VehiclesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val authUiState by authViewModel.uiState.collectAsState()
    val vehiclesUiState by vehiclesViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    var showSignOutDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editName by remember(userProfile) { mutableStateOf(userProfile.name) }

    BackHandler(onBack = onBack)

    LaunchedEffect(authUiState.infoMessage, authUiState.errorMessage) {
        val msg = authUiState.infoMessage ?: authUiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        authViewModel.clearMessages()
    }

    LaunchedEffect(vehiclesUiState.userMessage) {
        val message = vehiclesUiState.userMessage ?: return@LaunchedEffect
        val canUndo = vehiclesUiState.lastDeletedVehicle != null
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (canUndo) "Deshacer" else null,
            duration = if (canUndo) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && canUndo) {
            vehiclesViewModel.onUndoDeleteVehicle()
        } else {
            vehiclesViewModel.onUserMessageShown()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mi perfil",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Volver a la pantalla principal" }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showSignOutDialog = true
                        },
                        modifier = Modifier.semantics {
                            contentDescription = "Cerrar sesión"
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cerrar sesión",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    vehiclesViewModel.onAddVehicleClick()
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Añadir vehículo") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "user_header") {
                CompactUserHeaderCard(
                    userProfile = userProfile,
                    onEditNameClick = {
                        editName = userProfile.name
                        showEditNameDialog = true
                    }
                )
            }

            item(key = "vehicles_section_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Mis vehículos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (vehiclesUiState.isLoading) {
                        Text("Cargando tus vehículos guardados...")
                    }
                }
            }

            when {
                vehiclesUiState.isLoading -> {
                    item(key = "vehicles_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.semantics {
                                    contentDescription = "Cargando vehículos"
                                }
                            )
                        }
                    }
                }

                vehiclesUiState.vehicles.isEmpty() -> {
                    item(key = "vehicles_empty") {
                        EmptyVehiclesCard()
                    }
                }

                else -> {
                    items(
                        items = vehiclesUiState.vehicles,
                        key = { vehicle -> vehicle.id }
                    ) { vehicle ->
                        VehicleCard(
                            vehicle = vehicle,
                            onEditClick = { vehiclesViewModel.onEditVehicleClick(vehicle) },
                            onDeleteClick = { vehiclesViewModel.onDeleteVehicleRequested(vehicle) }
                        )
                    }
                }
            }
        }
    }

    if (vehiclesUiState.isFormDialogVisible) {
        VehicleFormDialog(
            uiState = vehiclesUiState,
            onPlateChange = vehiclesViewModel::updatePlateInput,
            onAliasChange = vehiclesViewModel::updateAliasInput,
            onTypeChange = vehiclesViewModel::updateVehicleType,
            onColorChange = vehiclesViewModel::updateColorInput,
            onSave = vehiclesViewModel::saveVehicle,
            onDismiss = vehiclesViewModel::onDismissFormDialog
        )
    }

    vehiclesUiState.vehicleToDelete?.let { vehicle ->
        DeleteVehicleConfirmationDialog(
            vehicle = vehicle,
            onConfirm = vehiclesViewModel::onConfirmDeleteVehicle,
            onDismiss = vehiclesViewModel::onDismissDeleteDialog
        )
    }

    if (showSignOutDialog) {
        SignOutConfirmationDialog(
            username = userProfile.username,
            onConfirm = {
                showSignOutDialog = false
                authViewModel.signOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    if (showEditNameDialog) {
        EditUserNameDialog(
            name = editName,
            onNameChange = { editName = it },
            onConfirm = {
                showEditNameDialog = false
                authViewModel.updateUserName(editName)
            },
            onDismiss = { showEditNameDialog = false }
        )
    }
}
